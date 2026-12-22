package com.otectus.immersivejewelry.client.workstation.scene;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.station.JewelryStations;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A station's scene as read from {@code assets/<ns>/workstations/<station>.json} (after the player's comfort options,
 * {@code SceneComfort}): the camera and its glances, the pick zones, how the inventory strip, the captions and the HUD behave,
 * and the drawer's look. Scene pixels throughout: the north-facing station's block is 0..16 on every axis.
 *
 * <p>The format is the one the stations' scenes were written in for Diegesis, read by Jewelry itself: fields it has no use for
 * are ignored (so an older file still reads), the camera's position and target and a {@code work} node are required, and every
 * number is bounded.</p>
 */
public record SceneDefinition(Camera camera, List<Node> nodes, Drawer drawer, Captions captions, Hud hud, Ui ui, @Nullable Placing placing) {

    /** The shot: position and target in scene pixels, field of view (0: the player's own), flight seconds, glances. */
    public record Camera(Vector3fc position, Vector3fc target, float fov, float transition, float keepWidth, List<Glance> glances) {
        @Nullable
        public Glance glance(String id) {
            for (Glance glance : glances) if (glance.id().equals(id)) return glance;
            return null;
        }
    }

    /** A second shot the camera can look over to (the loupe) and back, eased over {@code time} seconds. */
    public record Glance(String id, Vector3fc position, Vector3fc target, float fov, float time) {}

    /** A pick zone: a box around the node's position (set by the behaviour), what it takes and what its tooltip says. */
    public record Node(String id, boolean pickable, boolean strokes, boolean takesItems, @Nullable Box collider, @Nullable String tooltip,
                       @Nullable Slot slot, @Nullable Light light) {
        /** Whether the pointer can rest on this node at all. */
        public boolean pickZone() {
            return pickable && (collider != null || slot != null);
        }
    }

    public record Box(Vector3fc from, Vector3fc to) {}

    /**
     * A node that shows one of the bench's loose-storage places ({@code BenchOperations} group and index) and takes that place's
     * slot gestures; {@code size} is its pick box, {@code itemSize} how large the stack is drawn, {@code countsAlways} whether the
     * count stands beside it all the time (else only under the pointer).
     */
    public record Slot(String group, int index, float size, float itemSize, boolean countsAlways) {}

    /** A scene light: brightens what the scene draws near it (the bench's work lamp). */
    public record Light(int level, float radius) {}

    /** The inventory strip: which screen edge, where along it, its colours, and its sliding. */
    public record Drawer(Edge side, float align, int background, int slotColor, float hoverZone, float openDelay, float closeDelay,
                         float slideTime, float margin) {
        public static final Drawer DEFAULT = new Drawer(Edge.BOTTOM, 0.5F, 0xD82E1C16, 0xC0182B24, 10F, 0.08F, 0.35F, 0.18F, 4F);
    }

    public enum Edge { LEFT, RIGHT, TOP, BOTTOM }

    /** Captions: at the top or bottom edge, text and background colours. */
    public record Captions(boolean top, int color, int background) {
        public static final Captions DEFAULT = new Captions(false, 0xFFF6EFD8, 0xC82E1C16);
    }

    /** The HUD while working: slides off (else is hidden at once) over {@code seconds}. */
    public record Hud(boolean slide, float seconds) {
        public static final Hud DEFAULT = new Hud(true, 0.3F);
    }

    /** The player's own body hidden, the chat hidden, the hovered zone outlined in {@code outlineColor}, item sounds. */
    public record Ui(boolean hidePlayer, boolean hideChat, boolean hoverOutline, int outlineColor, boolean sounds) {
        public static final Ui DEFAULT = new Ui(true, true, true, 0xFFE8C46A, true);
    }

    /** The staging drawer's look: how large a staged stack stands, the turn of one wheel notch, settling, counts on hover. */
    public record Placing(float itemSize, float turnStep, boolean settles, boolean countsOnHover) {}

    @Nullable
    public Node node(String id) {
        for (Node node : nodes) if (node.id().equals(id)) return node;
        return null;
    }

    // ------------------------------------------------------------------------------------------------ reading

    /** Reads a scene; throws {@link IllegalArgumentException} naming what is wrong when it cannot be used. */
    public static SceneDefinition parse(JsonObject json) {
        JsonObject camera = object(json, "camera");
        if (camera == null || !camera.has("position") || !camera.has("target")) {
            throw new IllegalArgumentException("missing workstation camera position or target");
        }
        List<Glance> glances = new ArrayList<>();
        if (camera.has("glances")) {
            for (JsonElement e : camera.getAsJsonArray("glances")) {
                JsonObject g = e.getAsJsonObject();
                glances.add(new Glance(string(g, "id", "glance"), vec(g, "position"), vec(g, "target"), clamp(number(g, "fov", 0F), 0F, 170F),
                        clamp(number(g, "time", 0.35F), 0F, 5F)));
            }
        }
        Camera shot = new Camera(vec(camera, "position"), vec(camera, "target"), clamp(number(camera, "fov", 0F), 0F, 170F),
                clamp(number(camera, "transition", 0.4F), 0F, 5F), clamp(number(camera, "keep_width", 0F), 0F, 4F), List.copyOf(glances));

        List<Node> nodes = new ArrayList<>();
        boolean work = false;
        if (json.has("nodes")) {
            for (JsonElement e : json.getAsJsonArray("nodes")) {
                Node node = node(e.getAsJsonObject());
                work |= node.id().equals("work");
                nodes.add(node);
            }
        }
        if (!work) throw new IllegalArgumentException("missing workstation work node");

        JsonObject d = object(json, "inventory_drawer");
        Drawer drawer = d == null ? Drawer.DEFAULT : new Drawer(edge(string(d, "side", "bottom")), clamp(number(d, "align", 0.5F), 0F, 1F),
                color(d, "background", Drawer.DEFAULT.background()), color(d, "slot_color", Drawer.DEFAULT.slotColor()),
                clamp(number(d, "hover_zone", 10F), 0F, 64F), clamp(number(d, "open_delay", 0.08F), 0F, 2F),
                clamp(number(d, "close_delay", 0.35F), 0F, 5F), clamp(number(d, "slide_time", 0.18F), 0F, 2F), clamp(number(d, "margin", 4F), 0F, 64F));
        JsonObject c = object(json, "captions");
        Captions captions = c == null ? Captions.DEFAULT : new Captions("top".equals(string(c, "edge", "bottom")),
                color(c, "color", Captions.DEFAULT.color()), color(c, "background", Captions.DEFAULT.background()));
        JsonObject h = object(json, "hud");
        Hud hud = h == null ? Hud.DEFAULT : new Hud(bool(h, "slide", true), clamp(number(h, "seconds", 0.3F), 0F, 3F));
        JsonObject u = object(json, "interface");
        Ui ui = u == null ? Ui.DEFAULT : new Ui(bool(u, "hide_player", true), bool(u, "hide_chat", true), bool(u, "hover_outline", true),
                color(u, "outline_color", Ui.DEFAULT.outlineColor()), bool(u, "sounds", true));
        JsonObject p = object(json, "placing");
        Placing placing = p == null ? null : new Placing(clamp(number(p, "item_size", 1.05F), 0.3F, 8F), clamp(number(p, "turn_step", 15F), 1F, 180F),
                p.has("physics"), !"never".equals(string(p, "counts", "hover")));
        return new SceneDefinition(shot, List.copyOf(nodes), drawer, captions, hud, ui, placing);
    }

    private static Node node(JsonObject n) {
        String id = string(n, "id", "");
        if (id.isEmpty()) throw new IllegalArgumentException("a node without an id");
        Box collider = null;
        if (n.has("collider")) {
            JsonObject box = n.getAsJsonObject("collider");
            Vector3f from = vec(box, "from"), to = vec(box, "to");
            collider = new Box(new Vector3f(Math.min(from.x, to.x), Math.min(from.y, to.y), Math.min(from.z, to.z)),
                    new Vector3f(Math.max(from.x, to.x), Math.max(from.y, to.y), Math.max(from.z, to.z)));
        }
        Slot slot = null;
        if (n.has("slot")) {
            JsonObject s = n.getAsJsonObject("slot");
            String ref = string(s, "slot", "");
            int open = ref.indexOf('['), close = ref.indexOf(']');
            if (open <= 0 || close <= open) throw new IllegalArgumentException("node " + id + ": slot '" + ref + "' is not group[index]");
            String group = ref.substring(0, open);
            int index;
            try {
                index = Integer.parseInt(ref.substring(open + 1, close).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("node " + id + ": slot '" + ref + "' is not group[index]");
            }
            // The scenes name the bench's groups as the station declares them; the custody code names the jars "supply".
            if (group.equals(JewelryStations.SUPPLIES)) group = BenchOperations.SUPPLY;
            else if (group.equals(JewelryStations.STAGING)) group = BenchOperations.STAGING;
            slot = new Slot(group, index, clamp(number(s, "size", 1.3F), 0.2F, 8F), clamp(number(s, "item_size", 0.9F), 0.1F, 8F),
                    "always".equals(string(s, "counts", "always")));
        }
        Light light = null;
        if (n.has("light")) {
            JsonObject l = n.getAsJsonObject("light");
            light = new Light(Mth.clamp((int) number(l, "level", 9F), 0, 15), clamp(number(l, "radius", 8F), 0F, 64F));
        }
        boolean pickable = bool(n, "pickable", true);
        return new Node(id, pickable, bool(n, "strokes", false), bool(n, "takes_items", false), collider,
                n.has("tooltip") ? n.get("tooltip").getAsString() : null, slot, light);
    }

    @Nullable
    private static JsonObject object(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonObject() ? json.getAsJsonObject(key) : null;
    }

    private static Vector3f vec(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonArray()) throw new IllegalArgumentException("missing " + key);
        JsonArray a = json.getAsJsonArray(key);
        if (a.size() != 3) throw new IllegalArgumentException(key + " is not [x, y, z]");
        Vector3f v = new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
        if (!v.isFinite() || Math.abs(v.x) > 256F || Math.abs(v.y) > 256F || Math.abs(v.z) > 256F) throw new IllegalArgumentException(key + " is out of range");
        return v;
    }

    private static float number(JsonObject json, String key, float fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsFloat() : fallback;
    }

    private static boolean bool(JsonObject json, String key, boolean fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsBoolean() : fallback;
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : fallback;
    }

    private static float clamp(float value, float min, float max) {
        return Float.isFinite(value) ? Mth.clamp(value, min, max) : min;
    }

    private static Edge edge(String name) {
        try {
            return Edge.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Edge.BOTTOM;
        }
    }

    /** {@code #AARRGGBB} or {@code #RRGGBB} (opaque). */
    private static int color(JsonObject json, String key, int fallback) {
        if (!json.has(key)) return fallback;
        String text = json.get(key).getAsString().trim();
        if (text.startsWith("#")) text = text.substring(1);
        try {
            long value = Long.parseLong(text, 16);
            return text.length() <= 6 ? (int) (0xFF000000L | value) : (int) value;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
