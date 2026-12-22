package com.otectus.immersivejewelry.recipe;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.config.CommonConfig;
import com.otectus.immersivejewelry.integration.Integrations;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * {@code immersive_jewelry:fallback_blanks}: true when blanks may be crafted at a crafting table (spec 5.4 mode B):
 * Immersive Smithing is absent or its integration is off, {@code requireImmersiveSmithing} is false and
 * {@code enableFallbackBlankRecipes} is true. Common config, so it is known at the first datapack load.
 */
public final class ModConditions {
    public static final ResourceLocation FALLBACK_BLANKS = ImmersiveJewelry.id("fallback_blanks");
    public static final ResourceLocation SMITHING_BLANKS = ImmersiveJewelry.id("smithing_blanks");

    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, ImmersiveJewelry.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<FallbackBlanks>> FALLBACK_BLANKS_CODEC =
            CONDITIONS.register("fallback_blanks", () -> FallbackBlanks.CODEC);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<SmithingBlanks>> SMITHING_BLANKS_CODEC =
            CONDITIONS.register("smithing_blanks", () -> SmithingBlanks.CODEC);

    public static boolean fallbackBlanksAllowed() {
        return CommonConfig.get(CommonConfig.ENABLE_FALLBACK_BLANK_RECIPES) && !CommonConfig.get(CommonConfig.REQUIRE_SMITHING)
                && !Integrations.smithingLoaded();
    }

    /** {@code immersive_jewelry:smithing_blanks}: Immersive Smithing is installed and its integration enabled (spec 5.4 mode A). */
    public static final class SmithingBlanks implements ICondition {
        public static final SmithingBlanks INSTANCE = new SmithingBlanks();
        public static final MapCodec<SmithingBlanks> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public boolean test(IContext context) {
            return Integrations.smithingLoaded();
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    public static final class FallbackBlanks implements ICondition {
        public static final FallbackBlanks INSTANCE = new FallbackBlanks();
        public static final MapCodec<FallbackBlanks> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public boolean test(IContext context) {
            return fallbackBlanksAllowed();
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    private ModConditions() {}
}
