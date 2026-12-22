package com.otectus.immersivejewelry.network;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.network.packet.KnownDesignsPacket;
import com.otectus.immersivejewelry.network.packet.OpenJewelrySlotsPacket;
import com.otectus.immersivejewelry.network.packet.StationEffectPacket;
import com.otectus.immersivejewelry.network.packet.StationNoticePacket;
import com.otectus.immersivejewelry.network.packet.SyncDefinitionsPacket;
import com.otectus.immersivejewelry.network.packet.SyncProfilePacket;
import com.otectus.immersivejewelry.network.packet.WorkClosePacket;
import com.otectus.immersivejewelry.network.packet.WorkCommandPacket;
import com.otectus.immersivejewelry.network.packet.WorkInputPacket;
import com.otectus.immersivejewelry.network.packet.WorkLeasePacket;
import com.otectus.immersivejewelry.network.packet.WorkPrefsPacket;
import com.otectus.immersivejewelry.network.packet.WornAppearancePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Small, purpose-specific NeoForge 1.21 {@link CustomPacketPayload}s. Clients report inputs and choices only;
 * the server owns every outcome.
 */
public final class ModNetwork {
    public static final String VERSION = "7";
    public static final ResourceLocation CHANNEL_NAME = ImmersiveJewelry.id("main");

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        // Server -> client
        registrar.playToClient(SyncDefinitionsPacket.TYPE, SyncDefinitionsPacket.STREAM_CODEC, SyncDefinitionsPacket::handle);
        registrar.playToClient(SyncProfilePacket.TYPE, SyncProfilePacket.STREAM_CODEC, SyncProfilePacket::handle);
        registrar.playToClient(StationEffectPacket.TYPE, StationEffectPacket.STREAM_CODEC, StationEffectPacket::handle);
        registrar.playToClient(StationNoticePacket.TYPE, StationNoticePacket.STREAM_CODEC, StationNoticePacket::handle);
        registrar.playToClient(WorkLeasePacket.TYPE, WorkLeasePacket.STREAM_CODEC, WorkLeasePacket::handle);
        registrar.playToClient(KnownDesignsPacket.TYPE, KnownDesignsPacket.STREAM_CODEC, KnownDesignsPacket::handle);
        registrar.playToClient(WornAppearancePacket.TYPE, WornAppearancePacket.STREAM_CODEC, WornAppearancePacket::handle);
        // Client -> server
        registrar.playToServer(OpenJewelrySlotsPacket.TYPE, OpenJewelrySlotsPacket.STREAM_CODEC, OpenJewelrySlotsPacket::handle);
        registrar.playToServer(WorkInputPacket.TYPE, WorkInputPacket.STREAM_CODEC, WorkInputPacket::handle);
        registrar.playToServer(WorkCommandPacket.TYPE, WorkCommandPacket.STREAM_CODEC, WorkCommandPacket::handle);
        registrar.playToServer(WorkPrefsPacket.TYPE, WorkPrefsPacket.STREAM_CODEC, WorkPrefsPacket::handle);
        registrar.playToServer(WorkClosePacket.TYPE, WorkClosePacket.STREAM_CODEC, WorkClosePacket::handle);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendToAll(CustomPacketPayload payload) {
        PacketDistributor.sendToAllPlayers(payload);
    }

    public static void sendToTrackingAndSelf(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendToNear(ServerLevel level, double x, double y, double z, double radius, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, radius, payload);
    }

    public static void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    private ModNetwork() {}
}
