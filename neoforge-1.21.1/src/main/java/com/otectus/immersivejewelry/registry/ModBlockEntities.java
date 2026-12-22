package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ImmersiveJewelry.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LapidaryWheelBlockEntity>> LAPIDARY_WHEEL =
            BLOCK_ENTITIES.register("lapidary_wheel",
                    () -> BlockEntityType.Builder.of(LapidaryWheelBlockEntity::new, ModBlocks.LAPIDARY_WHEEL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JewelersBenchBlockEntity>> JEWELERS_BENCH =
            BLOCK_ENTITIES.register("jewelers_bench",
                    () -> BlockEntityType.Builder.of(JewelersBenchBlockEntity::new, ModBlocks.JEWELERS_BENCH.get()).build(null));

    private ModBlockEntities() {}
}
