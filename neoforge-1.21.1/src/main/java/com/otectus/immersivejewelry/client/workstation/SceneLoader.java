package com.otectus.immersivejewelry.client.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.workstation.scene.ClientStations;
import com.otectus.immersivejewelry.client.workstation.scene.SceneDefinition;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.workstation.station.JewelryStations;
import com.otectus.immersivejewelry.workstation.station.SceneComfort;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The workstations' scenes: {@code assets/immersive_jewelry/workstations/<station>.json} (resource packs restyle them as usual),
 * read with this player's comfort options applied ({@link SceneComfort}: no zoom, instant transitions, reduced motion, calm loose
 * items, the work lamp) and handed to the stations ({@link ClientStations#registerScene}). A changed option rebuilds them at once,
 * the scene of the station in use included. A scene that cannot be read leaves its station without one: using the block then
 * says so, and everything on it stays put.
 */
public final class SceneLoader extends SimplePreparableReloadListener<Map<ResourceLocation, SceneLoader.Source>> {
    public static final SceneLoader INSTANCE = new SceneLoader();
    private static final String DIR = "workstations/";
    static final List<ResourceLocation> STATIONS = List.of(JewelryStations.WHEEL_ID, JewelryStations.BENCH_ID);

    record Source(@Nullable JsonObject json, String problem) {}

    private Map<ResourceLocation, Source> authored = Map.of();
    private final Map<ResourceLocation, SceneDefinition> built = new HashMap<>();
    private final Map<ResourceLocation, String> problems = new HashMap<>();
    @Nullable
    private SceneComfort.Options registered;

    @Override
    protected Map<ResourceLocation, Source> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Source> out = new HashMap<>();
        for (ResourceLocation station : STATIONS) {
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(station.getNamespace(), DIR + station.getPath() + ".json");
            var resource = manager.getResource(file);
            if (resource.isEmpty()) {
                ImmersiveJewelry.LOGGER.warn("Missing workstation scene {}", file);
                out.put(station, new Source(null, "missing " + file));
                continue;
            }
            try (Reader reader = resource.get().openAsReader()) {
                out.put(station, new Source(JsonParser.parseReader(reader).getAsJsonObject(), ""));
            } catch (java.io.IOException | RuntimeException e) {
                ImmersiveJewelry.LOGGER.error("Could not read workstation scene {}", file, e);
                out.put(station, new Source(null, "unreadable " + file));
            }
        }
        return Map.copyOf(out);
    }

    @Override
    protected void apply(Map<ResourceLocation, Source> loaded, ResourceManager manager, ProfilerFiller profiler) {
        authored = loaded;
        rebuild();
    }

    /** The client options changed: rebuilds the scenes when an option they depend on did; true when one did. */
    public boolean refresh() {
        SceneComfort.Options now = options();
        if (now.equals(registered)) return false;
        rebuild();
        return true;
    }

    private void rebuild() {
        SceneComfort.Options options = options();
        registered = options;
        built.clear();
        problems.clear();
        for (ResourceLocation station : STATIONS) {
            Source source = authored.get(station);
            SceneDefinition scene = null;
            if (source == null || source.json() == null) {
                problems.put(station, source == null ? "scene not loaded" : source.problem());
            } else {
                try {
                    scene = SceneDefinition.parse(SceneComfort.apply(source.json().deepCopy(), options));
                    built.put(station, scene);
                } catch (RuntimeException e) {
                    problems.put(station, e.getMessage() == null ? e.toString() : e.getMessage());
                    ImmersiveJewelry.LOGGER.error("Could not build workstation scene {}", station, e);
                }
            }
            ClientStations.get().registerScene(station, scene);
        }
    }

    /** Whether a station's scene is there. */
    public boolean hasScene(ResourceLocation station) {
        return built.containsKey(station);
    }

    /** Why a station has no scene ("" when it has one). */
    public String problem(ResourceLocation station) {
        return problems.getOrDefault(station, built.containsKey(station) ? "" : "scene not loaded");
    }

    /** Whether the bench's scene has the drawer's surfaces (else the drawer is its list). */
    public boolean hasPlacing(ResourceLocation station) {
        SceneDefinition scene = built.get(station);
        return scene != null && scene.placing() != null;
    }

    /** Whether the bench's scene shows the jars as slots (else Jewelry's own clicks and placements move their stacks). */
    public boolean hasJarSlots(ResourceLocation station) {
        SceneDefinition scene = built.get(station);
        if (scene == null) return false;
        for (SceneDefinition.Node node : scene.nodes()) if (node.slot() != null) return true;
        return false;
    }

    /** This player's presentation options, as the comfort transform takes them. */
    static SceneComfort.Options options() {
        return new SceneComfort.Options(ClientConfig.get(ClientConfig.NO_ZOOM), ClientConfig.get(ClientConfig.INSTANT_TRANSITIONS),
                ClientConfig.get(ClientConfig.REDUCED_MOTION), ClientConfig.calmLooseItems(), ClientConfig.get(ClientConfig.WORK_LAMP));
    }

    /** The plane the camera is mirrored across for this player: the block's middle for the left working side, none (NaN) else. */
    public static float mirrorPlane() {
        return ClientConfig.get(ClientConfig.WORKING_SIDE) == ClientConfig.WorkingSide.LEFT ? 8F : Float.NaN;
    }

    /**
     * The camera a station's scene is seen through now (position and target in scene pixels), for mapping pointer motion: the
     * authored shot, reflected across {@code mirror} (x' = 2p - x; NaN: as authored).
     */
    @Nullable
    public float[] camera(ResourceLocation station, float mirror) {
        float[] authoredShot = camera(station);
        if (authoredShot == null || !Float.isFinite(mirror)) return authoredShot;
        authoredShot[0] = 2F * mirror - authoredShot[0];
        authoredShot[3] = 2F * mirror - authoredShot[3];
        return authoredShot;
    }

    /** The authored camera of a station's scene (position and target in scene pixels). */
    @Nullable
    public float[] camera(ResourceLocation station) {
        Source source = authored.get(station);
        JsonObject json = source == null ? null : source.json();
        if (json == null || !json.has("camera")) return null;
        JsonObject camera = json.getAsJsonObject("camera");
        if (!camera.has("position") || !camera.has("target")) return null;
        JsonArray p = camera.getAsJsonArray("position");
        JsonArray t = camera.getAsJsonArray("target");
        return new float[]{p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat(),
                t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat()};
    }

    private SceneLoader() {}
}
