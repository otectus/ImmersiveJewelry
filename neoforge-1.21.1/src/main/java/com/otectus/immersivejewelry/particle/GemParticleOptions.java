package com.otectus.immersivejewelry.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A particle tinted in a gem's colour (gem dust, sparkles). */
public record GemParticleOptions(ParticleType<GemParticleOptions> type, int color, float scale) implements ParticleOptions {

    public static ParticleType<GemParticleOptions> type(boolean overrideLimiter) {
        return new ParticleType<>(overrideLimiter) {
            private final MapCodec<GemParticleOptions> codec = RecordCodecBuilder.mapCodec(inst -> inst.group(
                    Codec.INT.fieldOf("color").forGetter(GemParticleOptions::color),
                    Codec.FLOAT.fieldOf("scale").forGetter(GemParticleOptions::scale)
            ).apply(inst, (color, scale) -> new GemParticleOptions(this, color, scale)));

            private final StreamCodec<RegistryFriendlyByteBuf, GemParticleOptions> streamCodec = StreamCodec.composite(
                    ByteBufCodecs.INT, GemParticleOptions::color,
                    ByteBufCodecs.FLOAT, GemParticleOptions::scale,
                    (color, scale) -> new GemParticleOptions(this, color, scale));

            @Override
            public MapCodec<GemParticleOptions> codec() {
                return codec;
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, GemParticleOptions> streamCodec() {
                return streamCodec;
            }
        };
    }

    @Override
    public ParticleType<?> getType() {
        return type;
    }
}
