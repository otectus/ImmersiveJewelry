package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A station message (status, instruction or failure). The client keeps it readable above the hotbar for its configured
 * time instead of letting the next action-bar message replace it; {@code failure} marks problems the player must act on.
 */
public record StationNoticePacket(Component message, boolean failure) implements CustomPacketPayload {
    public static final Type<StationNoticePacket> TYPE = new Type<>(ImmersiveJewelry.id("station_notice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationNoticePacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), StationNoticePacket::decode);

    @Override
    public Type<StationNoticePacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, message);
        buf.writeBoolean(failure);
    }

    public static StationNoticePacket decode(RegistryFriendlyByteBuf buf) {
        return new StationNoticePacket(ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf), buf.readBoolean());
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ClientDispatch.handle(this);
        });
    }

    private static final class ClientDispatch {
        static void handle(StationNoticePacket packet) {
            com.otectus.immersivejewelry.client.ClientPacketHandler.stationNotice(packet);
        }
    }
}
