package com.otectus.immersivejewelry.registry;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.loot.TreasureGemsModifier;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ImmersiveJewelry.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<TreasureGemsModifier>> TREASURE_GEMS =
            LOOT_MODIFIERS.register("treasure_gems", () -> TreasureGemsModifier.CODEC);

    private ModLootModifiers() {}
}
