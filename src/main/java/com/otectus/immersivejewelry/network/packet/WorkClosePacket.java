package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * The player left the station they work at (Escape, the inventory key, help, a lost window, the game's own screen over it): the
 * server ends that lease, which lifts every tool, keeps the work and puts the cursor stack back. Only the lease named by both the
 * position and its token ends, so a late close of an earlier visit never ends a newer one. It travels on the same connection as
 * the block-use that opens a station again, so the server always sees them in the order they were made.
 */
public record WorkClosePacket(BlockPos pos, int token) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(token);
    }

    public static WorkClosePacket decode(FriendlyByteBuf buf) {
        return new WorkClosePacket(buf.readBlockPos(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        ServerPlayer player = context.getSender();
        context.enqueueWork(() -> {
            if (player != null) close(player, pos, token);
        });
        context.setPacketHandled(true);
    }

    /** Ends {@code player}'s lease at {@code pos} if it is the one {@code token} names (the GameTests call this directly). */
    public static void close(ServerPlayer player, BlockPos pos, int token) {
        WorkSessionManager.Lease lease = WorkSessionManager.leaseFor(player, pos);
        if (lease != null && lease.token == token) WorkSessionManager.release(player.getUUID(), player.server, null);
    }
}
