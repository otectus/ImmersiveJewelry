package com.otectus.immersivejewelry.client.workstation.scene;

import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.blockentity.StationBlockEntity;
import com.otectus.immersivejewelry.workstation.station.JewelryStations;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Every station this client shows as a scene: one {@link StationView} per station block within {@value #KEEP_RANGE} blocks of the
 * camera (and the one this player works at, wherever it is), made when it first comes near or is first drawn, advanced every
 * frame and dropped when its block entity goes, the level changes or it falls out of range. The behaviours, the scenes and the
 * screens that may open over a station are registered here.
 */
public final class ClientStations {
    /** Stations are kept as scenes this close to the camera (blocks); their renderers draw them as far as 48. */
    static final double KEEP_RANGE = 48.0;
    private static final ClientStations INSTANCE = new ClientStations();

    private final Map<ResourceLocation, StationBehavior.Factory> factories = new HashMap<>();
    private final Map<ResourceLocation, SceneDefinition> scenes = new HashMap<>();
    private final Map<BlockPos, StationView> views = new HashMap<>();
    private final List<Predicate<Screen>> childScreens = new ArrayList<>();
    @Nullable
    private Level level;
    private long lastFrame = Util.getNanos();
    private int ticks;

    public static ClientStations get() {
        return INSTANCE;
    }

    public void registerBehavior(ResourceLocation station, StationBehavior.Factory factory) {
        factories.put(station, factory);
    }

    /** The scene a station type is shown with now; every view of the type is rebuilt with it. Null takes it away. */
    public void registerScene(ResourceLocation station, @Nullable SceneDefinition scene) {
        if (scene == null) scenes.remove(station);
        else scenes.put(station, scene);
        for (Iterator<StationView> it = views.values().iterator(); it.hasNext(); ) {
            StationView view = it.next();
            if (!view.type().equals(station)) continue;
            if (scene == null) {
                if (FocusController.get().station() == view) FocusController.get().fail("IJ-S1");
                view.discard();
                it.remove();
            } else {
                view.sceneChanged(scene);
            }
        }
    }

    @Nullable
    public SceneDefinition scene(ResourceLocation station) {
        return scenes.get(station);
    }

    /** A screen another mod opens over a station (a recipe viewer's page): the station stays open beneath it. */
    public void registerChildScreen(Predicate<Screen> test) {
        childScreens.add(test);
    }

    public boolean isChildScreen(@Nullable Screen screen) {
        if (screen == null) return false;
        for (Predicate<Screen> test : childScreens) {
            try {
                if (test.test(screen)) return true;
            } catch (RuntimeException ignored) {
                // A broken test only means that screen is not a station's child.
            }
        }
        return false;
    }

    public static boolean isStationScreen(@Nullable Screen screen) {
        return screen instanceof FocusScreen;
    }

    // ------------------------------------------------------------------------------------------------ views

    @Nullable
    public StationView at(BlockPos pos) {
        return views.get(pos);
    }

    public Iterable<StationView> all() {
        return views.values();
    }

    @Nullable
    static ResourceLocation typeOf(BlockEntity entity) {
        if (entity instanceof LapidaryWheelBlockEntity) return JewelryStations.WHEEL_ID;
        if (entity instanceof JewelersBenchBlockEntity) return JewelryStations.BENCH_ID;
        return null;
    }

    /** The view of {@code station}, made now if it has none yet (null for a station of another level, or without a scene). */
    @Nullable
    public StationView view(StationBlockEntity station) {
        Level of = station.getLevel();
        Minecraft mc = Minecraft.getInstance();
        if (of == null || of != mc.level) return null;
        follow(of);
        StationView view = views.get(station.getBlockPos());
        if (view != null) return view;
        ResourceLocation type = typeOf(station);
        SceneDefinition scene = type == null ? null : scenes.get(type);
        StationBehavior.Factory factory = type == null ? null : factories.get(type);
        if (scene == null || factory == null) return null;
        view = new StationView(type, of, station.getBlockPos(), scene, factory);
        views.put(view.pos(), view);
        return view;
    }

    /** The view at {@code pos}, made now from the block entity there if needed. */
    @Nullable
    public StationView viewAt(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        StationView view = views.get(pos);
        if (view != null) return view;
        return mc.level.getBlockEntity(pos) instanceof StationBlockEntity station ? view(station) : null;
    }

    private void follow(Level now) {
        if (level == now) return;
        clear();
        level = now;
    }

    public void clear() {
        for (StationView view : views.values()) view.discard();
        views.clear();
        level = null;
    }

    /** Every frame: every view moves on (smoothing, sounds, particles, the operator's input). */
    public void frame() {
        long now = Util.getNanos();
        float dt = Math.min((now - lastFrame) / 1.0E9F, 0.1F);
        lastFrame = now;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (StationView view : List.copyOf(views.values())) view.frame(dt);
    }

    /** Every client tick: views of stations that went (or went far) are dropped; nearby stations get theirs. */
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!views.isEmpty()) clear();
            return;
        }
        follow(mc.level);
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        double far = (KEEP_RANGE + 8) * (KEEP_RANGE + 8);
        StationView focused = FocusController.get().station();
        for (Iterator<StationView> it = views.values().iterator(); it.hasNext(); ) {
            StationView view = it.next();
            if (view == focused) continue;
            boolean gone = !(mc.level.getBlockEntity(view.pos()) instanceof StationBlockEntity) || !mc.level.isLoaded(view.pos());
            if (gone || view.pos().distToCenterSqr(camera) > far) {
                view.discard();
                it.remove();
            }
        }
        if (++ticks % 10 != 0) return;
        // Stations that came near without being drawn yet (behind the player) get their scene too, so they are heard.
        int radius = (int) Math.ceil(KEEP_RANGE / 16.0);
        ChunkPos centre = new ChunkPos(BlockPos.containing(camera));
        double near = KEEP_RANGE * KEEP_RANGE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunk(centre.x + dx, centre.z + dz, false);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof StationBlockEntity station && !views.containsKey(entity.getBlockPos())
                            && entity.getBlockPos().distToCenterSqr(camera) <= near) {
                        view(station);
                    }
                }
            }
        }
    }

    private ClientStations() {}
}
