package com.otectus.immersivejewelry.event;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.command.JewelryCommands;
import com.otectus.immersivejewelry.villager.JewelerTrades;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

/** NeoForge-bus upkeep: operator leases and every way out of a workstation, commands and trades. */
@EventBusSubscriber(modid = ImmersiveJewelry.MOD_ID)
public final class CommonEvents {

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        WorkSessionManager.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorkSessionManager.onLogout(player);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorkSessionManager.onDeath(player);
    }

    /** Damage releases tool contact and leaves the station at once. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() > 0F && event.getEntity() instanceof ServerPlayer player) WorkSessionManager.onInterrupted(player);
    }

    /** Displacement: teleports and dimension changes end the work at once (the real body left the station). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTeleport(EntityTeleportEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player) WorkSessionManager.onInterrupted(player);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        com.otectus.immersivejewelry.recipe.DesignKnowledge.sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorkSessionManager.onInterrupted(player);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) WorkSessionManager.onInterrupted(player);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        WorkSessionManager.onServerStopping(event.getServer());
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        JewelryCommands.register(event.getDispatcher(), event.getBuildContext());
    }

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        JewelerTrades.onVillagerTrades(event);
    }

    private CommonEvents() {}
}
