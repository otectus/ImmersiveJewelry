package com.otectus.immersivejewelry.client.workstation.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.StationNotices;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.network.ModNetwork;
import com.otectus.immersivejewelry.network.packet.WorkClosePacket;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * This player's work at a station, on the client: the camera's flight over to the station's shot and back, its glances and field
 * of view, the HUD sliding away and back, the player standing still with the hand and the block outline gone, and the lifecycle.
 *
 * <p>The lease is the only thing that starts it: the server grants one in the block's use ({@code JewelryStations.open}) and the
 * client flies over when it arrives ({@link #enter}); it ends when the player leaves (Escape and the other ways out: the close
 * goes to the server first, {@link #requestExit}) or when the server ends the lease ({@link #leaseEnded}). Whatever ends it, the
 * camera flies back to the player's eyes, the HUD comes back as it was (F1 included: this class never touches it) and the
 * station's screen closes.</p>
 *
 * <p>No mixin: the camera is placed in Forge's camera-angle event (its position through an access transformer), the field of view
 * in the field-of-view event, the HUD moved or hidden per overlay, the hand, the outline and movement through their events.</p>
 */
public final class FocusController {
    public static final String OWNER_ID = "immersive_jewelry";
    private static final FocusController INSTANCE = new FocusController();

    private enum Phase { IDLE, ENTERING, FOCUSED, EXITING }

    private record Pose(Vec3 position, float yaw, float pitch) {}

    private Phase phase = Phase.IDLE;
    @Nullable
    private StationView station;
    private int token;
    private float progress;
    private long lastFrame = Util.getNanos();
    private float startYaw, startPitch, eyeYaw, eyePitch;
    @Nullable
    private Pose lastPose, exitFrom;
    private double lastFov, exitFromFov;
    // Glances (the loupe): the shot looked at, one waiting, and how far over the camera is.
    @Nullable
    private SceneDefinition.Glance glanceShot, glanceNext;
    private boolean glanceOut;
    private final float[] glance = new float[2];
    // The HUD: 0 in place .. 1 gone.
    private float hud, hudTarget;
    private float hudSeconds = 0.3F;
    private final Set<ResourceLocation> slid = new HashSet<>();
    // The last frame's matrices, for the pointer's rays and for putting scene points on the screen.
    private final Matrix4f viewProjection = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private Vec3 cameraPos = Vec3.ZERO;
    private boolean matrices;
    private boolean coordinatorHeld;
    private String lastOutcome = "idle";
    private int visits;

    public static FocusController get() {
        return INSTANCE;
    }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent e) -> {
            if (e.phase == TickEvent.Phase.START) INSTANCE.frame();
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, INSTANCE::onFov);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, INSTANCE::onCamera);
        MinecraftForge.EVENT_BUS.addListener(INSTANCE::onHand);
        MinecraftForge.EVENT_BUS.addListener(INSTANCE::onHighlight);
        MinecraftForge.EVENT_BUS.addListener(INSTANCE::onMovement);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, INSTANCE::onOverlayPre);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, INSTANCE::onOverlayPost);
        MinecraftForge.EVENT_BUS.addListener(INSTANCE::onStage);
        MinecraftForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) INSTANCE.reset();
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.Clone e) -> INSTANCE.reset());
    }

    // ------------------------------------------------------------------------------------------------ state

    @Nullable
    public StationView station() {
        return phase == Phase.IDLE ? null : station;
    }

    /** Working at a station: flying over or arrived (not flying back). */
    public boolean engaged() {
        return phase == Phase.ENTERING || phase == Phase.FOCUSED;
    }

    /** Arrived: the station takes the pointer and the keys. */
    public boolean interactive() {
        return phase == Phase.FOCUSED;
    }

    /** Anything of the focus is on screen (also while flying back). */
    public boolean active() {
        return phase != Phase.IDLE;
    }

    /** The lease token this client holds at {@code pos}, or 0. */
    public int token(BlockPos pos) {
        return engaged() && station != null && station.pos().equals(pos) ? token : 0;
    }

    /** One line for {@code /jewelryfocus}. */
    public String status() {
        if (phase == Phase.IDLE || station == null) return "idle; last: " + lastOutcome + "; visits " + visits;
        return phase + " " + station.type() + " at " + station.pos().toShortString() + " progress " + String.format("%.2f", progress)
                + (token != 0 ? " (lease held)" : " (no lease)") + "; last: " + lastOutcome;
    }

    // ------------------------------------------------------------------------------------------------ lifecycle

    /** The server granted the lease at {@code view}'s station: fly over and take the controls. */
    public void enter(StationView view, int leaseToken) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || leaseToken == 0) return;
        if (station == view && engaged()) {
            token = leaseToken;
            return;
        }
        if (phase == Phase.EXITING && station == view) {
            FocusCoordinatorBridge.acquire(OWNER_ID, this::forceAbortFocus);
            coordinatorHeld = true;
            // Back to the station it is still flying away from: the flight turns round where it is.
            float at = blend();
            progress = CameraMath.flightInverse(at);
            startYaw = eyeYaw;
            startPitch = eyePitch;
            exitFrom = null;
        } else {
            if (phase != Phase.IDLE) resetInternal(false);
            FocusCoordinatorBridge.acquire(OWNER_ID, this::forceAbortFocus);
            coordinatorHeld = true;
            station = view;
            progress = 0F;
            lastPose = exitFrom = null;
            Camera camera = mc.gameRenderer.getMainCamera();
            startYaw = eyeYaw = camera.getYRot();
            startPitch = eyePitch = camera.getXRot();
            glanceShot = glanceNext = null;
            glanceOut = false;
            glance[0] = glance[1] = 0F;
            lookAtStation(player, view);
        }
        token = leaseToken;
        phase = Phase.ENTERING;
        lastFrame = Util.getNanos();
        visits++;
        lastOutcome = "entered " + view.type() + " at " + view.pos().toShortString();
        SceneDefinition.Hud options = view.scene().hud();
        hudSeconds = options.seconds();
        hudTarget = 1F;
        if (!options.slide()) hud = 1F;
        FocusInput.reset();
        mc.setScreen(new FocusScreen());
        StationBehavior behavior = view.behavior();
        if (behavior != null) view.run("onOpen", () -> behavior.onOpen(view));
        ImmersiveJewelry.LOGGER.debug("Workstation focus {} at {} (lease granted)", view.type(), view.pos());
    }

    /** The server ended the lease at {@code pos}: fly back (nothing more to tell it). */
    public void leaseEnded(BlockPos pos) {
        if (station != null && station.pos().equals(pos) && engaged()) exit(false, null);
    }

    /** The player leaves (Escape, the inventory key, help, a lost screen): the server hears it first, then the camera flies back. */
    public void requestExit() {
        exit(true, null);
    }

    /** The station cannot go on on this client (its behaviour failed, its scene is gone): leave with the work kept, and say so. */
    public void fail(String code) {
        exit(true, code);
    }

    private void exit(boolean tellServer, @Nullable String code) {
        if (!engaged() || station == null) return;
        Minecraft mc = Minecraft.getInstance();
        StationView view = station;
        StationBehavior behavior = view.behavior();
        // The behaviour still holds the lease here, so its last samples go out before the close.
        if (behavior != null) view.run("onClose", () -> behavior.onClose(view));
        if (tellServer && token != 0 && mc.getConnection() != null) ModNetwork.CHANNEL.sendToServer(new WorkClosePacket(view.pos(), token));
        token = 0;
        FocusInput.cancel();
        FocusScreen.showOverlay(view, null);
        glanceBack();
        exitFrom = lastPose;
        exitFromFov = lastFov;
        if (phase == Phase.ENTERING) progress = 1F - CameraMath.flightInverse(1F - blend());
        phase = Phase.EXITING;
        hudTarget = 0F;
        if (!view.scene().hud().slide()) hud = 0F;
        if (mc.screen instanceof FocusScreen) mc.setScreen(null);
        lastOutcome = (code == null ? "left " : "left (" + code + ") ") + view.type() + " at " + view.pos().toShortString();
        if (code != null) StationNotices.show(Component.translatable("workstation.immersive_jewelry.recovered", code), true);
    }

    /** Ends everything at once (leaving the world, a new level): no flight back. */
    public void reset() {
        resetInternal(true);
    }

    /** Immediately aborts active focus, exit glide, and HUD slide when preempted by another focus owner. */
    public void forceAbortFocus() {
        resetInternal(false);
    }

    private void resetInternal(boolean releaseCoordinator) {
        Minecraft mc = Minecraft.getInstance();
        if (engaged() && station != null) {
            StationView view = station;
            StationBehavior behavior = view.behavior();
            if (behavior != null) view.run("onClose", () -> behavior.onClose(view));
            if (token != 0 && mc.getConnection() != null) ModNetwork.CHANNEL.sendToServer(new WorkClosePacket(view.pos(), token));
        }
        if (station != null) FocusScreen.showOverlay(station, null);
        if (mc != null && mc.screen instanceof FocusScreen) mc.setScreen(null);
        FocusInput.cancel();
        phase = Phase.IDLE;
        station = null;
        token = 0;
        lastPose = exitFrom = null;
        hud = hudTarget = 0F;
        slid.clear();
        matrices = false;
        coordinatorHeld = false;
        if (releaseCoordinator) FocusCoordinatorBridge.release(OWNER_ID);
    }

    private static void lookAtStation(LocalPlayer player, StationView view) {
        Vec3 dir = view.pos().getCenter().add(0, 0.3, 0).subtract(player.getEyePosition());
        player.setYRot(CameraMath.yaw(dir));
        player.setXRot(CameraMath.pitch(dir));
        player.yHeadRot = player.getYRot();
    }

    // ------------------------------------------------------------------------------------------------ per frame

    private void frame() {
        long now = Util.getNanos();
        float dt = Math.min((now - lastFrame) / 1.0E9F, 0.1F);
        lastFrame = now;
        float step = dt / Math.max(hudSeconds, 0.01F);
        hud = hud < hudTarget ? Math.min(hudTarget, hud + step) : Math.max(hudTarget, hud - step);
        if (phase == Phase.IDLE) {
            if (coordinatorHeld && hud <= 0F) {
                coordinatorHeld = false;
                FocusCoordinatorBridge.release(OWNER_ID);
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || station == null || station.level() != mc.level) {
            reset();
            return;
        }
        advanceGlance(dt);
        float duration = Math.max(station.scene().camera().transition(), 0.01F);
        if (phase == Phase.ENTERING) {
            progress = Math.min(1F, progress + dt / duration);
            if (progress >= 1F) phase = Phase.FOCUSED;
        } else if (phase == Phase.EXITING) {
            progress = Math.max(0F, progress - dt / duration);
            if (progress <= 0F) {
                phase = Phase.IDLE;
                station = null;
                lastPose = exitFrom = null;
                if (coordinatorHeld && hud <= 0F) {
                    coordinatorHeld = false;
                    FocusCoordinatorBridge.release(OWNER_ID);
                }
                return;
            }
        }
        if (engaged()) {
            // Another screen took over (not one that opens over a station, such as a recipe viewer's page), the player died,
            // took damage, or the station is gone: leave it.
            if (!(mc.screen instanceof FocusScreen) && !ClientStations.get().isChildScreen(mc.screen)) requestExit();
            else if (!mc.player.isAlive() || mc.player.hurtTime > 0 || station.blockEntity() == null) requestExit();
        }
    }

    private float blend() {
        return phase == Phase.EXITING ? 1F - CameraMath.flight(1F - progress) : CameraMath.flight(progress);
    }

    // ------------------------------------------------------------------------------------------------ glances

    /** Looks over to the scene's glance {@code id}; false when it has none. */
    boolean glance(String id) {
        if (station == null) return false;
        SceneDefinition.Glance shot = station.scene().camera().glance(id);
        if (shot == null) return false;
        if (glanceShot != null && !glanceShot.id().equals(id)) {
            glanceNext = shot;
            glanceOut = false;
        } else {
            glanceShot = shot;
            glanceNext = null;
            glanceOut = true;
        }
        return true;
    }

    void glanceBack() {
        glanceNext = null;
        glanceOut = false;
    }

    @Nullable
    String currentGlance() {
        SceneDefinition.Glance current = glanceNext != null ? glanceNext : glanceOut ? glanceShot : null;
        return current == null ? null : current.id();
    }

    private void advanceGlance(float dt) {
        if (!glanceOut && glanceNext != null && glance[0] <= 0F) {
            glanceShot = glanceNext;
            glanceNext = null;
            glanceOut = true;
        }
        if (glanceShot == null) return;
        boolean instant = ClientConfig.get(ClientConfig.REDUCED_MOTION) || ClientConfig.get(ClientConfig.INSTANT_TRANSITIONS);
        if (instant) {
            glance[0] = glanceOut ? 1F : 0F;
            glance[1] = 0F;
        } else {
            CameraMath.smoothDamp(glance, glanceOut ? 1F : 0F, glanceShot.time() * 0.3F, dt);
            glance[0] = Mth.clamp(glance[0], 0F, 1F);
        }
        if (!glanceOut && glance[0] <= 0.0005F && glanceNext == null) {
            glance[0] = 0F;
            glanceShot = null;
        }
    }

    private float glanceAmount() {
        return glanceShot == null ? 0F : glance[0];
    }

    /** Synchronized 0..1 glance amount for {@code view} and {@code id}, for driving physical mechanisms like the folding loupe. */
    float glanceProgress(StationView view, String id) {
        if (station != view || glanceShot == null || !glanceShot.id().equals(id)) return 0F;
        return glance[0];
    }

    // ------------------------------------------------------------------------------------------------ the camera

    /** The station's shot now, in the world: the authored one, eased towards a glance, mirrored for the left working side. */
    private Pose rigPose() {
        SceneDefinition.Camera camera = station.scene().camera();
        Vector3f position = new Vector3f(camera.position());
        Vector3f target = new Vector3f(camera.target());
        float plane = station.cameraMirror();
        if (Float.isFinite(plane)) {
            position.x = 2F * plane - position.x;
            target.x = 2F * plane - target.x;
        }
        float look = glanceAmount();
        if (look > 0F && glanceShot != null) {
            if ("loupe".equals(glanceShot.id())) {
                Vector3f[] sight = station.loupeSightline(glanceShot.position(), glanceShot.target());
                position.lerp(sight[0], look);
                target.lerp(sight[1], look);
            } else {
                Vector3f gPos = new Vector3f(glanceShot.position());
                Vector3f gTarget = new Vector3f(glanceShot.target());
                if (Float.isFinite(plane)) {
                    gPos.x = 2F * plane - gPos.x;
                    gTarget.x = 2F * plane - gTarget.x;
                }
                position.lerp(gPos, look);
                target.lerp(gTarget, look);
            }
        }
        Vec3 from = station.toWorld(position.x, position.y, position.z);
        Vec3 to = station.toWorld(target.x, target.y, target.z);
        Vec3 dir = to.subtract(from);
        return new Pose(from, CameraMath.yaw(dir), CameraMath.pitch(dir));
    }

    private Pose cameraPose(Vec3 eye) {
        float t = blend();
        Pose to = rigPose();
        Pose from;
        if (phase == Phase.EXITING) {
            from = new Pose(eye, eyeYaw, eyePitch);
            if (exitFrom != null) to = exitFrom;
        } else {
            from = new Pose(eye, startYaw, startPitch);
        }
        Vec3 path = to.position().subtract(from.position());
        Vec3 at = from.position().add(path.scale(t)).add(CameraMath.bow(path).scale(Math.sin(Math.PI * t)));
        float yaw = from.yaw() + Mth.wrapDegrees(to.yaw() - from.yaw()) * t;
        float pitch = Mth.lerp(t, from.pitch(), to.pitch());
        Pose pose = new Pose(at, yaw, pitch);
        if (phase != Phase.EXITING) lastPose = pose;
        return pose;
    }

    private void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (FocusCoordinatorBridge.hasOtherOwner(OWNER_ID) || phase == Phase.IDLE || station == null) return;
        Camera camera = event.getCamera();
        eyeYaw = event.getYaw();
        eyePitch = event.getPitch();
        Pose pose = cameraPose(camera.getPosition());
        event.setYaw(pose.yaw());
        event.setPitch(pose.pitch());
        event.setRoll(0F);
        camera.setPosition(pose.position());
        // The player's own body stays out of the shot (as in first person), whatever the camera mode.
        if (station.scene().ui().hidePlayer()) camera.detached = false;
    }

    private void onFov(ViewportEvent.ComputeFov event) {
        if (FocusCoordinatorBridge.hasOtherOwner(OWNER_ID) || phase == Phase.IDLE || station == null || !event.usedConfiguredFov()) return;
        double original = event.getFOV();
        SceneDefinition.Camera camera = station.scene().camera();
        float fov = camera.fov();
        float look = glanceAmount();
        if (look > 0F && glanceShot != null && glanceShot.fov() > 0F) fov = Mth.lerp(look, fov <= 0F ? (float) original : fov, glanceShot.fov());
        var window = Minecraft.getInstance().getWindow();
        double aspect = window.getHeight() > 0 ? (double) window.getWidth() / window.getHeight() : camera.keepWidth();
        double there = fov <= 0F ? original : CameraMath.keepWidth(fov, camera.keepWidth(), aspect);
        double result = phase == Phase.EXITING && exitFrom != null ? CameraMath.zoom(blend(), original, exitFromFov)
                : CameraMath.zoom(blend(), original, there);
        if (phase != Phase.EXITING) lastFov = result;
        event.setFOV(result);
    }

    private void onHand(RenderHandEvent event) {
        if (FocusCoordinatorBridge.hasOtherOwner(OWNER_ID)) return;
        if (phase == Phase.FOCUSED || phase != Phase.IDLE && blend() > 0.05F) event.setCanceled(true);
    }

    private void onHighlight(RenderHighlightEvent.Block event) {
        if (FocusCoordinatorBridge.hasOtherOwner(OWNER_ID)) return;
        if (phase != Phase.IDLE) event.setCanceled(true);
    }

    /** The player stands still while working (not while the camera flies back: they may walk off at once). */
    private void onMovement(MovementInputUpdateEvent event) {
        if (FocusCoordinatorBridge.hasOtherOwner(OWNER_ID) || !engaged()) return;
        Input input = event.getInput();
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
        input.forwardImpulse = input.leftImpulse = 0F;
    }

    // ------------------------------------------------------------------------------------------------ the HUD

    private enum Edge { KEEP, HIDE, DOWN, UP, LEFT, RIGHT, UNKNOWN }

    private static final Map<ResourceLocation, Edge> EDGES = new HashMap<>();

    static {
        for (VanillaGuiOverlay o : new VanillaGuiOverlay[]{VanillaGuiOverlay.VIGNETTE, VanillaGuiOverlay.SPYGLASS, VanillaGuiOverlay.HELMET,
                VanillaGuiOverlay.FROSTBITE, VanillaGuiOverlay.PORTAL, VanillaGuiOverlay.SLEEP_FADE, VanillaGuiOverlay.DEBUG_TEXT,
                VanillaGuiOverlay.FPS_GRAPH, VanillaGuiOverlay.SUBTITLES, VanillaGuiOverlay.RECORD_OVERLAY}) EDGES.put(o.id(), Edge.KEEP);
        for (VanillaGuiOverlay o : new VanillaGuiOverlay[]{VanillaGuiOverlay.HOTBAR, VanillaGuiOverlay.PLAYER_HEALTH, VanillaGuiOverlay.ARMOR_LEVEL,
                VanillaGuiOverlay.FOOD_LEVEL, VanillaGuiOverlay.AIR_LEVEL, VanillaGuiOverlay.MOUNT_HEALTH, VanillaGuiOverlay.JUMP_BAR,
                VanillaGuiOverlay.EXPERIENCE_BAR, VanillaGuiOverlay.ITEM_NAME}) EDGES.put(o.id(), Edge.DOWN);
        EDGES.put(VanillaGuiOverlay.CROSSHAIR.id(), Edge.HIDE);
        EDGES.put(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), Edge.UP);
        EDGES.put(VanillaGuiOverlay.PLAYER_LIST.id(), Edge.UP);
        EDGES.put(VanillaGuiOverlay.POTION_ICONS.id(), Edge.RIGHT);
        EDGES.put(VanillaGuiOverlay.SCOREBOARD.id(), Edge.RIGHT);
        EDGES.put(VanillaGuiOverlay.CHAT_PANEL.id(), Edge.LEFT);
        // Messages stay readable while working (the mod's own notices, and the action bar for players who turned those off):
        // refusals and interruptions must be seen at the station too. Subtitles stay for accessibility, F3 for its readers.
        EDGES.put(ImmersiveJewelry.id("station_notices"), Edge.KEEP);
    }

    /** Whether the HUD is moved or hidden at all now (the strip and captions sit where the hotbar was). */
    public float hudAway() {
        return hud;
    }

    private void onOverlayPre(RenderGuiOverlayEvent.Pre event) {
        if (FocusCoordinatorBridge.hasOtherOwner(OWNER_ID) || hud <= 0F) return;
        ResourceLocation id = event.getOverlay().id();
        Edge edge = EDGES.getOrDefault(id, Edge.UNKNOWN);
        if (edge == Edge.KEEP) return;
        if (edge == Edge.LEFT && station != null && !station.scene().ui().hideChat()) return;
        if (edge == Edge.HIDE || edge == Edge.UNKNOWN && hud > 0.5F || hud >= 1F) {
            event.setCanceled(true);
            return;
        }
        if (edge == Edge.UNKNOWN) return;
        float eased = hud * hud * (3F - 2F * hud);
        var g = event.getGuiGraphics();
        float w = g.guiWidth(), h = g.guiHeight();
        float dx = 0F, dy = 0F;
        switch (edge) {
            case DOWN -> dy = 96F * eased;
            case UP -> dy = -(h / 2F + 8F) * eased;
            case RIGHT -> dx = (w / 2F + 8F) * eased;
            case LEFT -> dx = -(w * 0.75F + 8F) * eased;
            default -> {
            }
        }
        g.pose().pushPose();
        g.pose().translate(dx, dy, 0F);
        slid.add(id);
    }

    private void onOverlayPost(RenderGuiOverlayEvent.Post event) {
        if (slid.remove(event.getOverlay().id())) event.getGuiGraphics().pose().popPose();
    }

    // ------------------------------------------------------------------------------------------------ the pointer's rays

    private void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        PoseStack pose = event.getPoseStack();
        event.getProjectionMatrix().mul(pose.last().pose(), viewProjection);
        viewProjection.invert(inverse);
        cameraPos = event.getCamera().getPosition();
        matrices = true;
    }

    /** The ray through GUI point {@code x, y} in the world (origin, direction), from last frame's camera; null before one. */
    @Nullable
    Vec3[] rayAt(double x, double y) {
        if (!matrices) return null;
        var window = Minecraft.getInstance().getWindow();
        float ndcX = (float) (2.0 * x / window.getGuiScaledWidth() - 1.0);
        float ndcY = (float) (1.0 - 2.0 * y / window.getGuiScaledHeight());
        Vector4f near = inverse.transform(new Vector4f(ndcX, ndcY, -1F, 1F));
        Vector4f far = inverse.transform(new Vector4f(ndcX, ndcY, 0F, 1F));
        Vec3 a = new Vec3(near.x / near.w, near.y / near.w, near.z / near.w);
        Vec3 b = new Vec3(far.x / far.w, far.y / far.w, far.z / far.w);
        Vec3 dir = b.subtract(a).normalize();
        return new Vec3[]{cameraPos.add(a), dir};
    }

    /** Where a world point stands on the GUI, or null behind the camera. */
    @Nullable
    Vector2f toScreen(Vec3 world) {
        if (!matrices) return null;
        Vector4f clip = viewProjection.transform(new Vector4f((float) (world.x - cameraPos.x), (float) (world.y - cameraPos.y),
                (float) (world.z - cameraPos.z), 1F));
        if (clip.w <= 1.0E-4F) return null;
        var window = Minecraft.getInstance().getWindow();
        return new Vector2f((clip.x / clip.w + 1F) * 0.5F * window.getGuiScaledWidth(), (1F - clip.y / clip.w) * 0.5F * window.getGuiScaledHeight());
    }

    private FocusController() {}
}
