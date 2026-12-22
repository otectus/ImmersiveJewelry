package com.otectus.immersivejewelry.workstation.station;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.blockentity.StationBlockEntity;
import com.otectus.immersivejewelry.util.Feedback;
import com.otectus.immersivejewelry.workstation.StationAccess;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The two hands-on workstations on the common side: their ids, the names of the bench's two loose-storage groups, and opening
 * one for a player. Immersive Jewelry runs the stations itself (since 1.3.2): the server decides, in the block's own use, what a
 * click does ({@code BenchOperations.use}, {@code WheelOperations.use}: put a held item down when the station takes it right
 * now, take with a sneak and an empty hand, otherwise work there) and grants the operator lease; the client's focus camera,
 * scene and controls start when the lease arrives and end when it does ({@code client/workstation/scene}). The stations are
 * exclusive: one operator, everyone else watches.
 *
 * <p>The wheel has no loose storage: its stone and lap move only through {@code WheelOperations}. The bench has two groups of
 * loose stacks, both its own arrays: {@value #SUPPLIES}, the three supply jars, and {@value #STAGING}, the four stacks of the
 * staging drawer. Their slot gestures (click, split, shift-click, gathering, the wheel, spreading, placing in the drawer) are
 * station commands checked by {@code BenchStorage}; the clamp, the sockets, the tray and the dock stay
 * {@code BenchOperations} moves.</p>
 */
public final class JewelryStations {
    public static final ResourceLocation WHEEL_ID = ImmersiveJewelry.id("lapidary_wheel");
    public static final ResourceLocation BENCH_ID = ImmersiveJewelry.id("jewelers_bench");
    /** The bench's fixed supply jars. */
    public static final String SUPPLIES = "supplies";
    /** The bench's staging drawer: loose, hand-placed stacks. */
    public static final String STAGING = "staging";

    /**
     * Starts {@code player}'s work at {@code station}: refused, with one message saying why, when someone else works there or the
     * player may not act there now (reach, protection, line of sight); otherwise the lease is granted and sent, and the client
     * goes over to the station when it arrives. Fake players never work a station.
     */
    public static boolean open(ServerPlayer player, StationBlockEntity station) {
        if (player instanceof FakePlayer) return false;
        if (WorkSessionManager.heldByOther(player, station.getBlockPos())) {
            Feedback.fail(player, "station_in_use");
            return false;
        }
        String refusal = StationAccess.refusal(player, station.getBlockPos());
        if (refusal != null) {
            Feedback.fail(player, refusal);
            ImmersiveJewelry.LOGGER.debug("Refused workstation at {} {} for {}: {}", player.level().dimension().location(),
                    station.getBlockPos(), player.getGameProfile().getName(), refusal);
            return false;
        }
        return WorkSessionManager.acquire(player, station) != null;
    }

    private JewelryStations() {}
}
