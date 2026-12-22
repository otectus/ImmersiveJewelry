package com.otectus.immersivejewelry.workstation;

import com.otectus.immersivejewelry.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Whether a player may work a station: from their real body, never from where the camera floats. Alive, not a
 * spectator, in the station's dimension, within reach, allowed to interact there (spawn protection, adventure mode,
 * claims that hook the vanilla check) and, for discrete actions, with a line of sight to the station.
 */
public final class StationAccess {

    public static boolean inReach(ServerPlayer player, BlockPos pos) {
        double max = ServerConfig.get(ServerConfig.MAX_STATION_DISTANCE);
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= max * max;
    }

    /** The checks for continuous input (cheap enough for every batch). */
    public static boolean mayWork(ServerPlayer player, BlockPos pos) {
        return player.isAlive() && !player.isSpectator() && !player.hasDisconnected() && player.level().isLoaded(pos)
                && inReach(player, pos) && player.mayInteract(player.level(), pos);
    }

    /** The checks for discrete actions: {@link #mayWork} and a line of sight from the player's eyes to the station. */
    public static boolean mayAct(ServerPlayer player, BlockPos pos) {
        return mayWork(player, pos) && canSee(player, pos);
    }

    /**
     * Why {@code player} may not start working the station at {@code pos} now, as the key of the message that says so, or null
     * when nothing stands in the way. The checks of {@link #mayAct}, in that order, so the message names the first that failed.
     */
    @org.jetbrains.annotations.Nullable
    public static String refusal(ServerPlayer player, BlockPos pos) {
        if (!player.isAlive() || player.isSpectator() || player.hasDisconnected() || !player.level().isLoaded(pos)) return "workstation_open_failed";
        if (!inReach(player, pos)) return "station_too_far";
        if (!player.mayInteract(player.level(), pos)) return "station_protected";
        if (!canSee(player, pos)) return "station_out_of_sight";
        return null;
    }

    public static boolean canSee(ServerPlayer player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 centre = Vec3.atCenterOf(pos);
        BlockHitResult hit = player.level().clip(new ClipContext(eye, centre, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private StationAccess() {}
}
