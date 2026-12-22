package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Which sketch designs the player has learned, and whether the server requires sketches at all: the design folio shows
 * every design honestly (known, or where its sketch comes from). The server still checks knowledge on every use.
 */
public record KnownDesignsPacket(List<ResourceLocation> learned, boolean requireSketches) implements CustomPacketPayload {
    public static final Type<KnownDesignsPacket> TYPE = new Type<>(ImmersiveJewelry.id("known_designs"));
    public static final int MAX = 512;
    public static final StreamCodec<RegistryFriendlyByteBuf, KnownDesignsPacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), KnownDesignsPacket::decode);

    @Override
    public Type<KnownDesignsPacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(Math.min(MAX, learned.size()));
        for (int i = 0; i < learned.size() && i < MAX; i++) buf.writeResourceLocation(learned.get(i));
        buf.writeBoolean(requireSketches);
    }

    public static KnownDesignsPacket decode(RegistryFriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > MAX) throw new IllegalArgumentException("Too many designs: " + n);
        List<ResourceLocation> list = new java.util.ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(buf.readResourceLocation());
        return new KnownDesignsPacket(list, buf.readBoolean());
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ClientDispatch.handle(this);
        });
    }

    private static final class ClientDispatch {
        static void handle(KnownDesignsPacket packet) {
            com.otectus.immersivejewelry.client.ClientPacketHandler.knownDesigns(packet);
        }
    }
}
