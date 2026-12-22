package com.otectus.immersivejewelry.client.workstation.scene;

import com.otectus.immersivejewelry.config.ClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.StationBlockEntity;
import com.otectus.immersivejewelry.block.StationBlock;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * One station as this client shows it: its scene's nodes (placed by the behaviour), its behaviour, the captions, sounds and
 * particles of the work there, and, for the bench, where its drawer's surfaces stand. A view exists for every station near this
 * player ({@link ClientStations}); the station's block entity renderer draws it, whoever works there. Only the view of the station
 * this player works at takes input ({@link FocusController}).
 *
 * <p>Every call into the behaviour goes through {@link #run}/{@link #ask}: a behaviour that throws is turned off until the next
 * resource reload, logged once, and the player leaves the station with the work kept; nothing escapes into the render thread.</p>
 */
public final class StationView {
    private final ResourceLocation type;
    private final Level level;
    private final BlockPos pos;
    private SceneDefinition scene;
    private final Map<String, NodeView> nodes = new LinkedHashMap<>();
    @Nullable
    private StationBehavior behavior;
    private boolean broken;
    private final long created = Util.getNanos();
    private float age;
    private long lastRendered = Util.getMillis();
    @Nullable
    private Component caption;
    private long captionStart;
    private long captionEnd;
    private final Map<String, StationLoop> loops = new HashMap<>();
    private final SceneParticles particles = new SceneParticles();
    private float mirror = Float.NaN;
    private Predicate<ItemStack> inventoryFilter = stack -> true;
    private final Matrix4f[] surfaceMoves = {new Matrix4f(), new Matrix4f()};
    private final boolean[] surfaceShown = {true, true};
    private boolean placingShown = true;
    private float loupeProgress;
    private float workingLoupe;
    private float loupeHold;
    private boolean loupeRaised;
    @Nullable
    private Vector3f loupeWorkpiece;

    StationView(ResourceLocation type, Level level, BlockPos pos, SceneDefinition scene, StationBehavior.Factory factory) {
        this.type = type;
        this.level = level;
        this.pos = pos.immutable();
        this.scene = scene;
        rebuildNodes();
        try {
            behavior = factory.create(this);
        } catch (RuntimeException | LinkageError e) {
            fail("construction", e);
        }
        run("onSceneReady", () -> behavior.onSceneReady(this));
    }

    // ------------------------------------------------------------------------------------------------ identity

    public ResourceLocation type() {
        return type;
    }

    public Level level() {
        return level;
    }

    public BlockPos pos() {
        return pos;
    }

    public Direction facing() {
        var state = level.getBlockState(pos);
        return state.hasProperty(StationBlock.FACING) ? state.getValue(StationBlock.FACING) : Direction.NORTH;
    }

    public SceneDefinition scene() {
        return scene;
    }

    @Nullable
    public StationBlockEntity blockEntity() {
        return level.getBlockEntity(pos) instanceof StationBlockEntity station ? station : null;
    }

    /** Whether this player works here now (the station's controls are theirs). */
    public boolean isFocused() {
        return FocusController.get().station() == this && FocusController.get().engaged();
    }

    /** Whether someone works at the station (as the server says). */
    public boolean isInUse() {
        StationBlockEntity station = blockEntity();
        return station != null && station.isOperated();
    }

    /** Seconds since this view was made: the clock the painters animate by. */
    public float age() {
        return age;
    }

    @Nullable
    StationBehavior behavior() {
        return broken ? null : behavior;
    }

    // ------------------------------------------------------------------------------------------------ nodes and geometry

    public Optional<NodeView> node(String id) {
        return Optional.ofNullable(nodes.get(id));
    }

    Iterable<NodeView> nodes() {
        return nodes.values();
    }

    private void rebuildNodes() {
        nodes.clear();
        for (SceneDefinition.Node node : scene.nodes()) nodes.put(node.id(), new NodeView(this, node));
    }

    /** The scene was read again (a resource reload or changed options): new nodes, placed again by the behaviour. */
    void sceneChanged(SceneDefinition next) {
        scene = next;
        rebuildNodes();
        if (broken) {
            broken = false;
            ImmersiveJewelry.LOGGER.info("Immersive Jewelry: the {} at {} is tried again after the reload", type, pos);
        }
        run("onSceneReady", () -> behavior.onSceneReady(this));
    }

    /** Station space (scene pixels, north-facing) to the block's own space (blocks, relative to its corner). */
    public Matrix4f stationToWorld(Matrix4f dest) {
        float yaw = switch (facing()) {
            case EAST -> 90F;
            case SOUTH -> 180F;
            case WEST -> 270F;
            default -> 0F;
        };
        return dest.identity().translate(0.5F, 0F, 0.5F).rotateY((float) Math.toRadians(-yaw)).translate(-0.5F, 0F, -0.5F).scale(1F / 16F);
    }

    /** A point of the scene (pixels) in the world. */
    public Vec3 toWorld(float x, float y, float z) {
        Vector3f p = stationToWorld(new Matrix4f()).transformPosition(new Vector3f(x, y, z));
        return new Vec3(pos.getX() + p.x, pos.getY() + p.y, pos.getZ() + p.z);
    }

    // ------------------------------------------------------------------------------------------------ the camera (while focused)

    /** Mirrors this player's shot across the plane x = {@code plane} (scene pixels; NaN: as authored). */
    public void mirrorCamera(float plane) {
        mirror = Float.isFinite(plane) ? plane : Float.NaN;
    }

    public float cameraMirror() {
        return mirror;
    }

    /** Looks over to glance {@code id} of the scene; false when the scene has none of that name (or nobody works here). */
    public boolean glance(String id) {
        return isFocused() && FocusController.get().glance(id);
    }

    public void glanceBack() {
        if (isFocused()) FocusController.get().glanceBack();
    }

    public Optional<String> currentGlance() {
        return isFocused() ? Optional.ofNullable(FocusController.get().currentGlance()) : Optional.empty();
    }

    /** Live 0..1 deployment of the folding loupe, synchronized with the glance camera and decaying cleanly on exit. */
    public float loupeProgress() {
        float eased = workingLoupe * workingLoupe * (3F - 2F * workingLoupe);
        return Math.max(loupeProgress, eased);
    }

    /** A short dwell keeps the hinge still between adjacent strokes. Inspection can take over at any point. */
    public void workLoupe(boolean engaged, boolean hasWork, float dt) {
        if (!hasWork) loupeHold = 0;
        else if (engaged) loupeHold = .48F;
        else loupeHold = Math.max(0F, loupeHold - dt);
        boolean moving = ClientConfig.get(ClientConfig.WORKSTATION_ANIMATIONS) && !ClientConfig.get(ClientConfig.REDUCED_MOTION);
        float target = loupeHold > 0 && moving ? 1F : 0F;
        float step = dt * 2.8F;
        workingLoupe = !moving || ClientConfig.get(ClientConfig.INSTANT_TRANSITIONS) ? target
                : workingLoupe + Math.max(-step, Math.min(step, target - workingLoupe));
        boolean raised = loupeProgress() >= .5F;
        if (raised != loupeRaised && moving && isFocused()) {
            playSound(net.minecraft.sounds.SoundEvents.CHAIN_STEP, "loupe", .18F, raised ? 1.55F : 1.25F);
        }
        loupeRaised = raised;
    }

    /** Sets the live workpiece center in unmirrored north-facing scene pixels for the folding loupe (null: authored glance target). */
    public void setLoupeWorkpiece(@Nullable Vector3f workpiece) {
        if (workpiece == null) {
            loupeWorkpiece = null;
        } else if (loupeWorkpiece == null) {
            loupeWorkpiece = new Vector3f(workpiece);
        } else {
            loupeWorkpiece.set(workpiece);
        }
    }

    /** Keep the glass square to the actual work view, including the transition to inspection. */
    public Vector3f[] lensSightline(Vector3fc fallbackEye, Vector3fc fallbackTarget) {
        Vector3f[] sight = loupeSightline(fallbackEye, fallbackTarget);
        Vector3f eye = new Vector3f(scene.camera().position());
        if (Float.isFinite(mirror)) eye.x = 2F * mirror - eye.x;
        sight[0] = eye.lerp(sight[0], loupeProgress);
        return sight;
    }

    /** Computes the active loupe glance eye and target in north-facing scene pixels (accounting for cameraMirror & live workpiece). */
    public Vector3f[] loupeSightline(Vector3fc fallbackEye, Vector3fc fallbackTarget) {
        SceneDefinition.Glance shot = scene.camera().glance("loupe");
        Vector3fc authoredEye = shot != null ? shot.position() : fallbackEye;
        Vector3fc authoredTarget = shot != null ? shot.target() : fallbackTarget;
        Vector3f target = new Vector3f(loupeWorkpiece != null ? loupeWorkpiece : authoredTarget);
        Vector3f offset = new Vector3f(authoredEye).sub(authoredTarget);
        if (Float.isFinite(mirror)) {
            offset.x = -offset.x;
        }
        Vector3f eye = new Vector3f(target).add(offset);
        return new Vector3f[]{eye, target};
    }

    /** Keeps the stroke that is ending held as if the button were still down, until the next press (sticky drag). */
    public void holdStroke() {
        if (isFocused()) FocusInput.holdStroke(this);
    }

    // ------------------------------------------------------------------------------------------------ the screen (while focused)

    public void showCaption(@Nullable Component text, float seconds) {
        long now = Util.getMillis();
        if (text == null || !text.equals(caption)) captionStart = now;
        caption = text;
        captionEnd = seconds > 0F ? now + (long) (seconds * 1000F) : Long.MAX_VALUE;
    }

    @Nullable
    Component caption() {
        return caption != null && Util.getMillis() < captionEnd ? caption : null;
    }

    float captionAlpha() {
        long now = Util.getMillis();
        float in = (now - captionStart) / 200F;
        float out = captionEnd == Long.MAX_VALUE ? 1F : (captionEnd - now) / 300F;
        return Mth.clamp(Math.min(in, out), 0F, 1F);
    }

    /** Lays {@code overlay} over the scene (null: takes the current one away). Only for the station this player works at. */
    public void showOverlay(@Nullable ScreenOverlay overlay) {
        if (isFocused() || overlay == null) FocusScreen.showOverlay(this, overlay);
    }

    /** Picks inventory slot {@code slot}'s stack up onto the cursor, as a click on the strip does (the game's own inventory click). */
    public void takeFromInventory(int slot) {
        if (isFocused()) FocusInput.inventoryClick(slot, 0, net.minecraft.world.inventory.ClickType.PICKUP);
    }

    /** The stack on the cursor goes back into the inventory (the server puts it away). */
    public void putAwayCarried() {
        if (isFocused()) com.otectus.immersivejewelry.client.workstation.WorkstationClient.sendCommand(pos,
                com.otectus.immersivejewelry.workstation.WorkCommand.PUT_AWAY, new net.minecraft.nbt.CompoundTag());
    }

    /** Which inventory stacks the strip lists while working here. */
    public void setInventoryFilter(Predicate<ItemStack> filter) {
        inventoryFilter = filter;
    }

    boolean listed(ItemStack stack) {
        return ask("inventory filter", () -> inventoryFilter.test(stack));
    }

    // ------------------------------------------------------------------------------------------------ the bench's drawer

    /** Moves drawer surface {@code surface} (0, 1) with the stacks on it: the translation of {@code transform} is used. */
    public void setSurfaceTransform(int surface, Matrix4fc transform) {
        if (surface >= 0 && surface < surfaceMoves.length) surfaceMoves[surface].set(transform);
    }

    public void setSurfaceVisible(int surface, boolean visible) {
        if (surface >= 0 && surface < surfaceShown.length) surfaceShown[surface] = visible;
    }

    /** Whether the drawer's stacks are shown and take the pointer this frame. */
    public void setPlacingVisible(boolean visible) {
        placingShown = visible;
    }

    /** How far the drawer's stacks stand from where they were written (scene pixels; the drawer is open at 0). */
    Vector3f surfaceOffset(int surface) {
        return surfaceMoves[Math.max(0, Math.min(surface, surfaceMoves.length - 1))].getTranslation(new Vector3f());
    }

    boolean placingShown() {
        return placingShown && surfaceShown[0] && surfaceShown[1];
    }

    /** Whether the open drawer has a free place for one more stack. */
    public boolean hasRoomFor(ItemStack stack) {
        return blockEntity() instanceof JewelersBenchBlockEntity bench && bench.firstEmptyStaging() >= 0;
    }

    // ------------------------------------------------------------------------------------------------ sound and particles

    public void playSound(@Nullable SoundEvent sound, @Nullable String node, float volume, float pitch) {
        if (sound == null || volume <= 0F) return;
        Vec3 at = node == null ? pos.getCenter() : node(node).map(NodeView::worldPosition).orElse(pos.getCenter());
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.BLOCKS, volume, pitch, level.getRandom(), at.x, at.y, at.z));
    }

    /** Keeps loop {@code name} playing {@code sound} at {@code volume} (0 or no sound: it fades out). */
    public void loopSound(String name, @Nullable SoundEvent sound, float volume, float pitch) {
        StationLoop loop = loops.get(name);
        if (loop != null && (loop.done() || sound != null && !loop.getLocation().equals(sound.getLocation()))) {
            if (!loop.done()) loop.fadeOut();
            loops.remove(name);
            loop = null;
        }
        if (loop == null) {
            if (sound == null || volume <= 0F) return;
            Vec3 at = pos.getCenter();
            BooleanSupplier alive = () -> ClientStations.get().at(pos) == this;
            loop = new StationLoop(sound, at.x, at.y, at.z, pitch, alive);
            loops.put(name, loop);
            Minecraft.getInstance().getSoundManager().play(loop);
        }
        if (sound == null) loop.fadeOut();
        else loop.want(volume, pitch);
    }

    void stopSounds() {
        for (StationLoop loop : loops.values()) loop.fadeOut();
        loops.clear();
    }

    /** {@code count} particles of style {@code effect} at {@code at} (scene pixels) flying off with {@code velocity}. */
    public void spawnParticles(ResourceLocation effect, Vector3fc at, Vector3fc velocity, float spread, int count, int color) {
        ParticleStyle style = ParticleStyle.get(effect);
        if (style != null && count > 0) particles.spawn(style, at, velocity, spread, count, color);
    }

    SceneParticles particles() {
        return particles;
    }

    // ------------------------------------------------------------------------------------------------ frames and drawing

    /** Advances the view by {@code dt} seconds (every frame while it is kept). */
    void frame(float dt) {
        age = (Util.getNanos() - created) / 1.0E9F;
        if (isFocused()) {
            loupeProgress = FocusController.get().glanceProgress(this, "loupe");
        } else if (loupeProgress > 0F) {
            boolean instant = com.otectus.immersivejewelry.config.ClientConfig.get(com.otectus.immersivejewelry.config.ClientConfig.REDUCED_MOTION)
                    || com.otectus.immersivejewelry.config.ClientConfig.get(com.otectus.immersivejewelry.config.ClientConfig.INSTANT_TRANSITIONS);
            loupeProgress = instant ? 0F : Math.max(0F, loupeProgress - dt * 3.5F);
        }
        for (NodeView node : nodes.values()) node.frame(dt);
        particles.update(dt);
        run("frame", () -> behavior.frame(this, dt));
    }

    /** Draws the work node's painter (with its shake) in the station's frame; {@code pose} is already in scene pixels. */
    public void paint(PoseStack pose, MultiBufferSource buffers, int light) {
        lastRendered = Util.getMillis();
        NodeView work = nodes.get("work");
        NodePainter painter = work == null ? null : work.painter();
        if (painter == null || broken) return;
        Vector3f shake = work.shakeOffset(age);
        pose.pushPose();
        pose.translate(shake.x, shake.y, shake.z);
        PoseStack.Pose caller = pose.last();
        try {
            painter.paint(pose, buffers, light);
        } catch (RuntimeException | LinkageError e) {
            fail("work painter", e);
        } finally {
            // A tool renderer can throw several transforms deep: the caller's stack is unwound to where it was.
            while (pose.last() != caller && !pose.clear()) pose.popPose();
            pose.popPose();
        }
    }

    long lastRendered() {
        return lastRendered;
    }

    public boolean painted() {
        NodeView work = nodes.get("work");
        return !broken && work != null && work.painter() != null;
    }

    // ------------------------------------------------------------------------------------------------ guarding the behaviour

    /** Runs a behaviour callback; one that throws turns the behaviour off (see the class comment). */
    void run(String where, Runnable action) {
        if (broken || behavior == null) return;
        try {
            action.run();
        } catch (RuntimeException | LinkageError e) {
            fail(where, e);
        }
    }

    boolean ask(String where, BooleanSupplier action) {
        if (broken || behavior == null) return false;
        try {
            return action.getAsBoolean();
        } catch (RuntimeException | LinkageError e) {
            fail(where, e);
            return false;
        }
    }

    private void fail(String where, Throwable error) {
        if (broken) return;
        broken = true;
        ImmersiveJewelry.LOGGER.error("Immersive Jewelry: the {} at {} failed in {}; it is off until the resources reload (the work is kept)",
                type, pos, where, error);
        stopSounds();
        particles.clear();
        if (FocusController.get().station() == this) FocusController.get().fail("IJ-B1");
    }

    public boolean broken() {
        return broken;
    }

    /** The view is no longer kept: its sounds stop and its behaviour hears nothing more. */
    void discard() {
        stopSounds();
        particles.clear();
    }
}
