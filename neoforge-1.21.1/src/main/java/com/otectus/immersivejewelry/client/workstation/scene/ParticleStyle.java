package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How one kind of scene particle looks and moves: sprite frames from the particle atlas (played over its life), a tint, a size
 * and a life drawn between two bounds, gravity and drag in scene pixels per second, a sideways wobble, streaks along the motion,
 * full brightness and fading. Purely cosmetic: particles never reach the work.
 */
public record ParticleStyle(List<ResourceLocation> sprites, int color, float minSize, float maxSize, float minLife, float maxLife,
                            float gravity, float drag, float wobble, boolean stretch, boolean emissive, boolean fade) {
    private static final Map<ResourceLocation, ParticleStyle> STYLES = new HashMap<>();

    public ParticleStyle {
        if (sprites.isEmpty()) throw new IllegalArgumentException("a particle style needs at least one sprite");
        sprites = List.copyOf(sprites);
    }

    public static void register(ResourceLocation id, ParticleStyle style) {
        STYLES.put(id, style);
    }

    public static ParticleStyle get(ResourceLocation id) {
        return STYLES.get(id);
    }

    public static Builder builder(ResourceLocation... sprites) {
        return new Builder(List.of(sprites));
    }

    public static final class Builder {
        private final List<ResourceLocation> sprites;
        private int color = -1;
        private float minSize = 0.4F, maxSize = 0.6F, minLife = 0.5F, maxLife = 1F, gravity, drag = 0.5F, wobble;
        private boolean stretch, emissive, fade = true;

        private Builder(List<ResourceLocation> sprites) {
            this.sprites = sprites;
        }

        public Builder color(int argb) { color = argb; return this; }
        public Builder size(float min, float max) { minSize = min; maxSize = max; return this; }
        public Builder life(float min, float max) { minLife = min; maxLife = max; return this; }
        /** Pixels per second squared, positive upwards (so falling grit is negative). */
        public Builder gravity(float pixelsPerSecondSquared) { gravity = pixelsPerSecondSquared; return this; }
        public Builder drag(float value) { drag = value; return this; }
        public Builder wobble(float pixels) { wobble = pixels; return this; }
        public Builder stretch() { stretch = true; return this; }
        public Builder emissive() { emissive = true; return this; }
        /** No fade: the particle holds its look and vanishes at the end. */
        public Builder pop() { fade = false; return this; }

        public ParticleStyle build() {
            return new ParticleStyle(sprites, color, minSize, maxSize, minLife, maxLife, gravity, drag, wobble, stretch, emissive, fade);
        }
    }
}
