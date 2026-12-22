package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The player left the station they work at: the server ends that lease, lifts every tool, keeps the work and puts
 * the cursor stack back.
 */
public record WorkClosePacket(BlockPos pos, int token) implements CustomPacketPayload {
    public static final Type<WorkClosePacket> TYPE = new Type<>(ImmersiveJewelry.id("work_close"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkClosePacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), WorkClosePacket::decode);

    @Override
    public Type<WorkClosePacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(token);
    }

    public static WorkClosePacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkClosePacket(buf.readBlockPos(), buf.readInt());
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) close(player, pos, token);
        });
    }

    /** Ends {@code player}'s lease at {@code pos} if it is the one {@code token} names (the GameTests call this directly). */
    public static void close(ServerPlayer player, BlockPos pos, int token) {
        WorkSessionManager.Lease lease = WorkSessionManager.leaseFor(player, pos);
        if (lease != null && lease.token == token) WorkSessionManager.release(player.getUUID(), player.server, null);
    }
}
