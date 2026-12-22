package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Particles at a station or around a wearer; purely cosmetic. */
public record StationEffectPacket(double x, double y, double z, int kind, int color, float strength) implements CustomPacketPayload {
    public static final Type<StationEffectPacket> TYPE = new Type<>(ImmersiveJewelry.id("station_effect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationEffectPacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), StationEffectPacket::decode);

    @Override
    public Type<StationEffectPacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeVarInt(kind);
        buf.writeInt(color);
        buf.writeFloat(strength);
    }

    public static StationEffectPacket decode(RegistryFriendlyByteBuf buf) {
        return new StationEffectPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readInt(), buf.readFloat());
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ClientDispatch.handle(this);
        });
    }

    private static final class ClientDispatch {
        static void handle(StationEffectPacket packet) {
            com.otectus.immersivejewelry.client.ClientPacketHandler.stationEffect(packet);
        }
    }
}
