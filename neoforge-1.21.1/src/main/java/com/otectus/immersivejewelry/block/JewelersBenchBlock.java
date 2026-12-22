package com.otectus.immersivejewelry.block;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.registry.ModBlockEntities;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

/**
 * The Jeweler's Bench: the Jeweler's workstation.
 */
public class JewelersBenchBlock extends StationBlock {
    public static final MapCodec<JewelersBenchBlock> CODEC = simpleCodec(JewelersBenchBlock::new);

    public JewelersBenchBlock(Properties properties) {
        super(properties, Shapes.or(
                Block.box(0, 11, 5, 16, 14, 16),
                Block.box(0, 11, 1, 5, 14, 5),
                Block.box(11, 11, 1, 16, 14, 5),
                Block.box(0, 14, 15, 16, 15, 16),
                Block.box(6.5, 12.5, 0, 9.5, 13.5, 5),
                Block.box(1, 0, 1, 4, 1, 4),
                Block.box(12, 0, 1, 15, 1, 4),
                Block.box(1, 0, 12, 4, 1, 15),
                Block.box(12, 0, 12, 15, 1, 15),
                Block.box(1.5, 1, 1.5, 3.5, 11, 3.5),
                Block.box(12.5, 1, 1.5, 14.5, 11, 3.5),
                Block.box(1.5, 1, 12.5, 3.5, 11, 14.5),
                Block.box(12.5, 1, 12.5, 14.5, 11, 14.5),
                Block.box(3, 8, 8, 13, 11, 15),
                Block.box(4.5, 7.5, 1.5, 11.5, 8.5, 7.5),
                Block.box(3, 14, 12.6, 13.2, 14.6, 14.8),
                Block.box(12.4, 14, 5.2, 15.4, 14.5, 9.2),
                Block.box(5.6, 14, 6.8, 10.4, 15.5, 9.2)));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JewelersBenchBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.JEWELERS_BENCH.get(), JewelersBenchBlockEntity::serverTick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof JewelersBenchBlockEntity bench) {
            WorkSessionManager.onStationRemoved(level, pos);
            bench.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player.isSecondaryUseActive() && stack.getItem() instanceof BlockItem) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof JewelersBenchBlockEntity bench && player instanceof ServerPlayer sp) {
            BenchOperations.use(sp, bench, hand);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof JewelersBenchBlockEntity bench && player instanceof ServerPlayer sp) {
            BenchOperations.use(sp, bench, InteractionHand.MAIN_HAND);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
