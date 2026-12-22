package com.otectus.immersivejewelry.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Shared plumbing of the two workstations.
 */
public abstract class StationBlockEntity extends BlockEntity implements GeoBlockEntity {
    private static final int SYNC_INTERVAL = 2;
    private final AABB renderBounds;
    @Nullable
    private UUID operator;
    @Nullable
    private String operatorName;
    private int ackStep;
    private boolean syncPending;
    private long lastSync;
    private int clientVersion;
    private final AnimatableInstanceCache rigCache = GeckoLibUtil.createInstanceCache(this);

    protected StationBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        renderBounds = new AABB(pos).inflate(3D / 16D).expandTowards(0, 0.5, 0);
    }

    public AABB renderBounds() {
        return renderBounds;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return rigCache;
    }

    @Nullable
    public UUID operator() {
        return operator;
    }

    @Nullable
    public String operatorName() {
        return operatorName;
    }

    public boolean isOperated() {
        return operator != null;
    }

    public boolean isOperatedByOther(UUID player) {
        return operator != null && !operator.equals(player);
    }

    public void setOperator(@Nullable UUID player, @Nullable String name) {
        operator = player;
        operatorName = player == null ? null : name;
        sync();
    }

    public int ackStep() {
        return ackStep;
    }

    public void setAckStep(int step) {
        ackStep = step;
    }

    public boolean isWorking() {
        return operator != null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        writeTransient(tag);
        return tag;
    }

    protected void writeTransient(CompoundTag tag) {
        if (operator != null) {
            tag.putUUID("Operator", operator);
            if (operatorName != null) tag.putString("OperatorName", operatorName);
        }
        tag.putInt("AckStep", ackStep);
    }

    protected void readTransient(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        loadAdditional(tag, registries);
        operator = tag.hasUUID("Operator") ? tag.getUUID("Operator") : null;
        operatorName = tag.contains("OperatorName") ? tag.getString("OperatorName") : null;
        ackStep = tag.getInt("AckStep");
        readTransient(tag);
        clientVersion++;
        onClientUpdate();
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        if (tag != null) handleUpdateTag(tag, registries);
    }

    public int clientVersion() {
        return clientVersion;
    }

    protected void onClientUpdate() {}

    protected void sync() {
        setChanged();
        syncPending = false;
        if (level != null && !level.isClientSide) {
            lastSync = level.getGameTime();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void syncSoon() {
        setChanged();
        syncPending = true;
    }

    protected void flushSync() {
        if (!syncPending || level == null || level.isClientSide) return;
        if (level.getGameTime() - lastSync < SYNC_INTERVAL) return;
        sync();
    }
}
