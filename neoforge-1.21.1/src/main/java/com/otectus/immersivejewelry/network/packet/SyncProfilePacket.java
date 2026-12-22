package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.effect.ClientProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

/** The wearer's summed profile values (mining speed, jump, quickdraw) for client prediction. */
public record SyncProfilePacket(Map<String, Float> values) implements CustomPacketPayload {
    public static final Type<SyncProfilePacket> TYPE = new Type<>(ImmersiveJewelry.id("sync_profile"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncProfilePacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), SyncProfilePacket::decode);

    @Override
    public Type<SyncProfilePacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeMap(values, (b, k) -> b.writeUtf(k, 64), FriendlyByteBuf::writeFloat);
    }

    public static SyncProfilePacket decode(RegistryFriendlyByteBuf buf) {
        Map<String, Float> map = buf.readMap(HashMap::new, b -> b.readUtf(64), FriendlyByteBuf::readFloat);
        return new SyncProfilePacket(map);
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> ClientProfile.set(values));
    }
}
