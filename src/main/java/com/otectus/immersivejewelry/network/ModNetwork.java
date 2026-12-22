package com.otectus.immersivejewelry.network;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.network.packet.KnownDesignsPacket;
import com.otectus.immersivejewelry.network.packet.OpenJewelrySlotsPacket;
import com.otectus.immersivejewelry.network.packet.StationEffectPacket;
import com.otectus.immersivejewelry.network.packet.StationNoticePacket;
import com.otectus.immersivejewelry.network.packet.SyncDefinitionsPacket;
import com.otectus.immersivejewelry.network.packet.SyncProfilePacket;
import com.otectus.immersivejewelry.network.packet.WorkCommandPacket;
import com.otectus.immersivejewelry.network.packet.WorkInputPacket;
import com.otectus.immersivejewelry.network.packet.WorkLeasePacket;
import com.otectus.immersivejewelry.network.packet.WorkPrefsPacket;
import com.otectus.immersivejewelry.network.packet.WornAppearancePacket;
import com.otectus.immersivejewelry.network.packet.WorkClosePacket;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Small, purpose-specific packets. Clients report inputs and choices only; the server owns every outcome.
 *
 * <p>Protocol 3 (1.2.0): the minigame session packets of protocols 1 and 2 are gone. Work at a station is an operator
 * lease ({@link WorkLeasePacket}), batches of fixed-step control samples ({@link WorkInputPacket}), discrete actions
 * ({@link WorkCommandPacket}) and the player's assist wishes ({@link WorkPrefsPacket}); the work's public state reaches
 * the players tracking a station through its block entity updates. A 1.1 client or server is refused at login.</p>
 *
 * <p>Protocol 4 (1.2.2): {@link WornAppearancePacket}, the sanitized look of what a player wears in the built-in slots, so
 * other clients can draw it. A 1.2.0 or 1.2.1 client or server is refused at login.</p>
 *
 * <p>Protocol 5 (1.3.0): {@link WorkCommandPacket} carries a per-lease command sequence, and four bench commands were added at
 * the end of {@code WorkCommand} (the drawer, staging in, moving a staged stack, preparing a design's stones). A 1.2.x client or
 * server is refused at login.</p>
 *
 * <p>Protocol 6 (1.3.1) associated fallback notices with their workstation and acknowledged library closes.</p>
 *
 * <p>Protocol 7 (1.3.2): the stations are Jewelry's own, without Diegesis. The server opens one in the block's use and the lease
 * ({@link WorkLeasePacket}) is the client's signal to go over to it; {@link WorkClosePacket} ends it from the client. The bench's
 * jars and staging drawer take their slot gestures as {@link WorkCommandPacket}s (three commands added at the end of
 * {@code WorkCommand}). The close barrier and the notices' fallback position of protocol 6 are gone. A 1.3.1 or older client or
 * server is refused at login.</p>
 */
public final class ModNetwork {
    public static final String VERSION = "7";
    public static final net.minecraft.resources.ResourceLocation CHANNEL_NAME = ImmersiveJewelry.id("main");
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(CHANNEL_NAME, () -> VERSION, VERSION::equals, VERSION::equals);
    /** The wire indices of the station notice and the lease (the GameTests read them off the connection). */
    public static final int NOTICE_INDEX = 3, LEASE_INDEX = 4;

    public static void register() {
        int id = 0;
        // Server -> client
        CHANNEL.messageBuilder(SyncDefinitionsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncDefinitionsPacket::encode).decoder(SyncDefinitionsPacket::decode).consumerMainThread(SyncDefinitionsPacket::handle).add();
        CHANNEL.messageBuilder(SyncProfilePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncProfilePacket::encode).decoder(SyncProfilePacket::decode).consumerMainThread(SyncProfilePacket::handle).add();
        CHANNEL.messageBuilder(StationEffectPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StationEffectPacket::encode).decoder(StationEffectPacket::decode).consumerMainThread(StationEffectPacket::handle).add();
        if (id != NOTICE_INDEX) throw new IllegalStateException("station notices moved on the wire");
        CHANNEL.messageBuilder(StationNoticePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StationNoticePacket::encode).decoder(StationNoticePacket::decode).consumerMainThread(StationNoticePacket::handle).add();
        if (id != LEASE_INDEX) throw new IllegalStateException("the lease moved on the wire");
        CHANNEL.messageBuilder(WorkLeasePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WorkLeasePacket::encode).decoder(WorkLeasePacket::decode).consumerMainThread(WorkLeasePacket::handle).add();
        CHANNEL.messageBuilder(KnownDesignsPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(KnownDesignsPacket::encode).decoder(KnownDesignsPacket::decode).consumerMainThread(KnownDesignsPacket::handle).add();
        CHANNEL.messageBuilder(WornAppearancePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WornAppearancePacket::encode).decoder(WornAppearancePacket::decode).consumerMainThread(WornAppearancePacket::handle).add();
        // Client -> server
        CHANNEL.messageBuilder(OpenJewelrySlotsPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OpenJewelrySlotsPacket::encode).decoder(OpenJewelrySlotsPacket::decode).consumerNetworkThread(OpenJewelrySlotsPacket::handle).add();
        CHANNEL.messageBuilder(WorkInputPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WorkInputPacket::encode).decoder(WorkInputPacket::decode).consumerNetworkThread(WorkInputPacket::handle).add();
        CHANNEL.messageBuilder(WorkCommandPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WorkCommandPacket::encode).decoder(WorkCommandPacket::decode).consumerNetworkThread(WorkCommandPacket::handle).add();
        CHANNEL.messageBuilder(WorkPrefsPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WorkPrefsPacket::encode).decoder(WorkPrefsPacket::decode).consumerNetworkThread(WorkPrefsPacket::handle).add();
        CHANNEL.messageBuilder(WorkClosePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WorkClosePacket::encode).decoder(WorkClosePacket::decode).consumerNetworkThread(WorkClosePacket::handle).add();
    }

    private ModNetwork() {}
}
