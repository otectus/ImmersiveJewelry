package com.otectus.immersivejewelry.workstation.station;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;


/**
 * The station scenes' comfort transform: the authored scene JSON with one player's presentation options applied, before the
 * client reads it ({@code SceneDefinition}). Pure JSON in, JSON out, with no client class, so the GameTests read exactly what a
 * client uses (normal and calm). The client's {@code SceneLoader} is its only other caller.
 *
 * <p>What it changes, and only this: no zoom keeps the player's field of view (and the loupe look where the shot is); instant
 * transitions cut instead of easing; reduced motion or instant transitions stop the HUD sliding; calm loose items drops
 * {@code placing.physics}, so staged stacks stand exactly where they are put (the same stacks, the same stored poses); the
 * work lamp switched off drops the lamp node's light. Nothing here reaches an item, a work or an outcome.</p>
 */
public final class SceneComfort {
    /** The node whose light is the bench's work lamp. */
    public static final String LAMP = "lamp";

    /** One player's presentation options. */
    public record Options(boolean noZoom, boolean instantTransitions, boolean reducedMotion, boolean calmLooseItems, boolean workLamp) {
        public static final Options AUTHORED = new Options(false, false, false, false, true);
        public static final Options CALM = new Options(false, false, true, true, true);
    }

    /** Applies {@code options} to {@code json} in place and returns it. */
    public static JsonObject apply(JsonObject json, Options options) {
        boolean noZoom = options.noZoom();
        boolean instant = options.instantTransitions();
        JsonObject camera = json.has("camera") ? json.getAsJsonObject("camera") : new JsonObject();
        if (noZoom) camera.addProperty("fov", 0);
        if (instant) camera.addProperty("transition", 0);
        if (camera.has("glances")) {
            for (JsonElement e : camera.getAsJsonArray("glances")) {
                JsonObject glance = e.getAsJsonObject();
                if (noZoom) {
                    glance.addProperty("fov", 0);
                    // Without magnification the loupe look stays where the station's own shot is.
                    if (glance.has("id") && glance.get("id").getAsString().equals("loupe") && camera.has("position") && camera.has("target")) {
                        glance.add("position", camera.get("position").deepCopy());
                        glance.add("target", camera.get("target").deepCopy());
                    }
                }
                if (instant) glance.addProperty("time", 0.01);
            }
        }
        json.add("camera", camera);
        JsonObject hud = json.has("hud") ? json.getAsJsonObject("hud") : new JsonObject();
        if (options.reducedMotion() || instant) hud.addProperty("slide", false);
        json.add("hud", hud);
        if (options.calmLooseItems() && json.has("placing")) json.getAsJsonObject("placing").remove("physics");
        if (!options.workLamp() && json.has("nodes")) {
            for (JsonElement e : json.getAsJsonArray("nodes")) {
                JsonObject node = e.getAsJsonObject();
                if (node.has("id") && LAMP.equals(node.get("id").getAsString())) node.remove("light");
            }
        }
        return json;
    }

    private SceneComfort() {}
}
