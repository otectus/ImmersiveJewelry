package com.otectus.immersivejewelry.client.workstation.scene;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.station.SceneComfort;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** The shipped scenes read as Jewelry reads them, with every comfort option, and what the stations rely on is in them. */
class SceneDefinitionTest {

    private static JsonObject scene(String station) throws IOException {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/immersive_jewelry/workstations/" + station + ".json")))
                .getAsJsonObject();
    }

    private static final SceneComfort.Options[] EVERY = {SceneComfort.Options.AUTHORED, SceneComfort.Options.CALM,
            new SceneComfort.Options(true, true, true, true, false)};

    @Test
    void theWheelReads() throws IOException {
        for (SceneComfort.Options options : EVERY) {
            SceneDefinition wheel = SceneDefinition.parse(SceneComfort.apply(scene("lapidary_wheel"), options));
            for (String node : new String[]{"work", "handle", "collar", "stone", "cup", "loupe", "lever", "lap", "specimen_0", "specimen_5"}) {
                assertNotNull(wheel.node(node), node);
            }
            assertTrue(wheel.node("handle").strokes() && wheel.node("handle").takesItems());
            assertFalse(wheel.node("work").pickZone(), "the work node is drawn, never picked");
            assertNotNull(wheel.camera().glance("loupe"));
            assertNull(wheel.placing());
        }
    }

    @Test
    void theBenchReads() throws IOException {
        SceneDefinition bench = SceneDefinition.parse(SceneComfort.apply(scene("jewelers_bench"), SceneComfort.Options.AUTHORED));
        assertTrue(bench.node("piece").strokes() && bench.node("piece").takesItems());
        for (int i = 0; i < 3; i++) {
            SceneDefinition.Slot slot = bench.node("supply_" + i).slot();
            assertNotNull(slot, "jar " + i + " is a slot");
            assertEquals(BenchOperations.SUPPLY, slot.group());
            assertEquals(i, slot.index());
            assertTrue(slot.countsAlways());
        }
        for (int i = 0; i < 8; i++) assertTrue(bench.node("tray_" + i).takesItems(), "tray " + i);
        assertNotNull(bench.node(SceneComfort.LAMP).light(), "the lamp lights the bench");
        assertNotNull(bench.placing());
        assertTrue(bench.placing().settles(), "natural motion: stacks settle");
        assertEquals(0xFFE8C46A, bench.ui().outlineColor());
        assertEquals(SceneDefinition.Edge.BOTTOM, bench.drawer().side());
        assertEquals(0.86F, bench.drawer().align(), 1.0E-6F);

        SceneDefinition calm = SceneDefinition.parse(SceneComfort.apply(scene("jewelers_bench"), new SceneComfort.Options(true, true, true, true, false)));
        assertFalse(calm.placing().settles(), "calm: stacks stand exactly where put");
        assertNull(calm.node(SceneComfort.LAMP).light(), "the lamp switched off");
        assertEquals(0F, calm.camera().transition(), "instant transitions");
        assertEquals(0F, calm.camera().fov(), "no zoom");
        assertFalse(calm.hud().slide(), "reduced motion: no HUD slide");
    }

    @Test
    void aSceneWithoutItsCameraOrWorkIsRefused() {
        JsonObject noCamera = JsonParser.parseString("{\"nodes\":[{\"id\":\"work\",\"pickable\":false}]}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> SceneDefinition.parse(noCamera));
        JsonObject noWork = JsonParser.parseString("{\"camera\":{\"position\":[0,1,0],\"target\":[0,0,1]},\"nodes\":[]}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> SceneDefinition.parse(noWork));
        JsonObject badSlot = JsonParser.parseString("{\"camera\":{\"position\":[0,1,0],\"target\":[0,0,1]},\"nodes\":[{\"id\":\"work\"},"
                + "{\"id\":\"jar\",\"slot\":{\"slot\":\"supplies\"}}]}").getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> SceneDefinition.parse(badSlot));
    }

    @Test
    void theRayFindsTheBoxItPassesThrough() {
        Vector3f[] ray = {new Vector3f(0F, 5F, 0F), new Vector3f(0F, -1F, 0F)};
        float t = FocusInput.hit(ray, new Vector3f(-1F, 0F, -1F), new Vector3f(1F, 1F, 1F));
        assertEquals(4F, t, 1.0E-5F, "meets the top at y 1");
        assertTrue(FocusInput.hit(ray, new Vector3f(2F, 0F, 2F), new Vector3f(3F, 1F, 3F)) < 0F, "misses a box beside it");
        Vector3f[] inside = {new Vector3f(0F, 0.5F, 0F), new Vector3f(1F, 0F, 0F)};
        assertEquals(0F, FocusInput.hit(inside, new Vector3f(-1F, 0F, -1F), new Vector3f(1F, 1F, 1F)), 1.0E-6F, "from inside: at once");
    }
}
