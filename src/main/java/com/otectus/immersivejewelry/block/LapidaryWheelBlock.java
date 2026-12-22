package com.otectus.immersivejewelry.block;

import com.mojang.serialization.MapCodec;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.registry.ModBlockEntities;
import com.otectus.immersivejewelry.workstation.WheelOperations;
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
 * The Lapidary Wheel: a faceting machine.
 */
public class LapidaryWheelBlock extends StationBlock {
    public static final MapCodec<LapidaryWheelBlock> CODEC = simpleCodec(LapidaryWheelBlock::new);

    public LapidaryWheelBlock(Properties properties) {
        super(properties, Shapes.or(
                Block.box(1, 0, 1, 4, 1, 4),
                Block.box(12, 0, 1, 15, 1, 4),
                Block.box(1, 0, 12, 4, 1, 15),
                Block.box(12, 0, 12, 15, 1, 15),
                Block.box(1.5, 1, 1.5, 3.5, 10, 3.5),
                Block.box(12.5, 1, 1.5, 14.5, 10, 3.5),
                Block.box(1.5, 1, 12.5, 3.5, 10, 14.5),
                Block.box(12.5, 1, 12.5, 14.5, 10, 14.5),
                Block.box(2, 4, 3, 14, 10, 13),
                Block.box(0.5, 10, 0.5, 15.5, 11, 15.5),
                Block.box(3.5, 11, 3, 14.5, 13, 14),
                Block.box(0.8, 11, 9.3, 2.8, 19, 12.3),
                Block.box(4.5, 11, 10.5, 5.5, 17, 14.5)));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LapidaryWheelBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? createTickerHelper(type, ModBlockEntities.LAPIDARY_WHEEL.get(), LapidaryWheelBlockEntity::clientTick)
                : createTickerHelper(type, ModBlockEntities.LAPIDARY_WHEEL.get(), LapidaryWheelBlockEntity::serverTick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel) {
            WorkSessionManager.onStationRemoved(level, pos);
            wheel.dropContents();
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player.isSecondaryUseActive() && stack.getItem() instanceof BlockItem) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel && player instanceof ServerPlayer sp) {
            WheelOperations.use(sp, wheel, hand);
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel && player instanceof ServerPlayer sp) {
            WheelOperations.use(sp, wheel, InteractionHand.MAIN_HAND);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof LapidaryWheelBlockEntity wheel && wheel.hasStone() ? 15 : 0;
    }
}
