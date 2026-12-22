package com.otectus.immersivejewelry.client.workstation;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.workstation.scene.ParticleStyle;
import net.minecraft.resources.ResourceLocation;

/**
 * Scene particles of the workstations, drawn inside the station's scene (they turn with it and stay put on it). Purely
 * cosmetic and local: density follows the client's particle option and never changes an outcome. Gravity is in scene pixels
 * per second squared, positive upwards: grit, chips and splashes fall, dust and flecks settle slowly.
 */
public final class WorkEffects {
    /** Wet grit thrown off where the stone meets the lap. */
    public static final ResourceLocation SLURRY = ImmersiveJewelry.id("slurry");
    /** Fine stone dust in the gem's colour. */
    public static final ResourceLocation STONE_DUST = ImmersiveJewelry.id("stone_dust");
    /** A chip flying off. */
    public static final ResourceLocation CHIP = ImmersiveJewelry.id("chip");
    /** A brief glint on a new face or a polished edge. */
    public static final ResourceLocation GLINT = ImmersiveJewelry.id("glint");
    /** Flecks of compound or patina lifted by the cloth. */
    public static final ResourceLocation FLECK = ImmersiveJewelry.id("fleck");
    /** Water thrown up when the stone is dipped in the cooling cup. */
    public static final ResourceLocation SPLASH = ImmersiveJewelry.id("splash");
    /** Fine coolant mist thrown off a spinning wet lap. */
    public static final ResourceLocation WATER_MIST = ImmersiveJewelry.id("water_mist");
    /** Metallic sparks from setting pressure or burnishing contact. */
    public static final ResourceLocation METAL_SPARK = ImmersiveJewelry.id("metal_spark");

    static void register() {
        ResourceLocation[] dust = {ImmersiveJewelry.id("gem_dust_0"), ImmersiveJewelry.id("gem_dust_1"),
                ImmersiveJewelry.id("gem_dust_2"), ImmersiveJewelry.id("gem_dust_3")};
        ResourceLocation[] sparkle = {ImmersiveJewelry.id("gem_sparkle_0"), ImmersiveJewelry.id("gem_sparkle_1"),
                ImmersiveJewelry.id("gem_sparkle_2"), ImmersiveJewelry.id("gem_sparkle_3")};
        ResourceLocation[] mist = {ImmersiveJewelry.id("water_mist_0"), ImmersiveJewelry.id("water_mist_1"),
                ImmersiveJewelry.id("water_mist_2"), ImmersiveJewelry.id("water_mist_3")};
        ResourceLocation[] spark = {ImmersiveJewelry.id("metal_spark_0"), ImmersiveJewelry.id("metal_spark_1"),
                ImmersiveJewelry.id("metal_spark_2"), ImmersiveJewelry.id("metal_spark_3")};

        ParticleStyle.register(SLURRY, ParticleStyle.builder(dust).color(JewelryPalette.SLURRY_PARTICLE).size(0.12F, 0.22F).life(0.35F, 0.7F)
                .gravity(-30F).drag(0.6F).stretch().build());
        ParticleStyle.register(STONE_DUST, ParticleStyle.builder(dust).size(0.08F, 0.16F).life(0.6F, 1.3F)
                .gravity(-4F).drag(0.85F).wobble(0.15F).build());
        ParticleStyle.register(CHIP, ParticleStyle.builder(dust).size(0.18F, 0.3F).life(0.4F, 0.8F)
                .gravity(-45F).drag(0.3F).build());
        ParticleStyle.register(GLINT, ParticleStyle.builder(sparkle).size(0.2F, 0.38F).life(0.2F, 0.2F)
                .pop().build());
        ParticleStyle.register(FLECK, ParticleStyle.builder(dust).color(JewelryPalette.FLECK_PARTICLE).size(0.06F, 0.12F).life(0.4F, 0.9F)
                .gravity(-6F).drag(0.8F).wobble(0.1F).build());
        ParticleStyle.register(SPLASH, ParticleStyle.builder(mist).color(JewelryPalette.COOLANT_WATER).size(0.35F, 0.65F).life(0.35F, 0.65F)
                .gravity(-40F).drag(0.3F).pop().build());
        ParticleStyle.register(WATER_MIST, ParticleStyle.builder(mist).color(JewelryPalette.MIST_PARTICLE).size(0.16F, 0.32F).life(0.28F, 0.52F)
                .gravity(-22F).drag(0.55F).stretch().build());
        ParticleStyle.register(METAL_SPARK, ParticleStyle.builder(spark).color(JewelryPalette.SPARK[1]).size(0.14F, 0.26F).life(0.2F, 0.42F)
                .gravity(-42F).drag(0.25F).stretch().build());
    }

    private WorkEffects() {}
}
