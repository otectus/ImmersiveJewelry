package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The server granted ({@code token} not 0) or ended ({@code token} 0) the player's operator lease at a station. Input
 * and commands carry the token; the server ignores any that do not match the lease it holds.
 */
public record WorkLeasePacket(BlockPos pos, int token) implements CustomPacketPayload {
    public static final Type<WorkLeasePacket> TYPE = new Type<>(ImmersiveJewelry.id("work_lease"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkLeasePacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), WorkLeasePacket::decode);

    @Override
    public Type<WorkLeasePacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(token);
    }

    public static WorkLeasePacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkLeasePacket(buf.readBlockPos(), buf.readInt());
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ClientDispatch.handle(this);
        });
    }

    private static final class ClientDispatch {
        static void handle(WorkLeasePacket packet) {
            com.otectus.immersivejewelry.client.ClientPacketHandler.workLease(packet);
        }
    }
}
