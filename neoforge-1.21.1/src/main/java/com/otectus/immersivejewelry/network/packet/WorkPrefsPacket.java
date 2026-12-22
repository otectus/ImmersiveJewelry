package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The player's gameplay-assist wishes (wider windows, a gentler work rate), sent on joining and when they change.
 */
public record WorkPrefsPacket(boolean widerWindows, boolean gentlerRate) implements CustomPacketPayload {
    public static final Type<WorkPrefsPacket> TYPE = new Type<>(ImmersiveJewelry.id("work_prefs"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkPrefsPacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), WorkPrefsPacket::decode);

    @Override
    public Type<WorkPrefsPacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(widerWindows);
        buf.writeBoolean(gentlerRate);
    }

    public static WorkPrefsPacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkPrefsPacket(buf.readBoolean(), buf.readBoolean());
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                WorkSessionManager.setPreferences(player, new WorkSessionManager.Preferences(widerWindows, gentlerRate));
            }
        });
    }
}
