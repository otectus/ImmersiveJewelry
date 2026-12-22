package com.otectus.immersivejewelry.client.presentation;

import com.otectus.immersivejewelry.client.presentation.anim.JewelerPoses;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client wiring of the stations' presentation libraries: the GeckoLib rigs (resource reload, forgetting a world) and the
 * jeweler's body poses on playerAnimator (the per-player layer factory, the tick that picks clips), only when playerAnimator
 * runs ({@link OptionalLibraries}). Reached only from {@code ClientSetup}.
 */
public final class Presentation {
    public static void init(IEventBus modBus) {
        modBus.addListener(Presentation::onClientSetup);
        modBus.addListener(Presentation::onReloadListeners);
        modBus.addListener(Presentation::onAddLayers);
        if (OptionalLibraries.bodyPoses()) NeoForge.EVENT_BUS.addListener(JewelerPoses::onClientTick);
        NeoForge.EVENT_BUS.addListener(Presentation::onLogout);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        if (OptionalLibraries.bodyPoses()) event.enqueueWork(JewelerPoses::register);
        // Curios draws its own slots through the shared worn-jewelry renderer.
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            event.enqueueWork(com.otectus.immersivejewelry.client.presentation.worn.CuriosWornRenderers::register);
        }
    }

    /** The built-in slots' worn-jewelry layer on both player models (wide and slim). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void onAddLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            net.minecraft.client.renderer.entity.LivingEntityRenderer renderer = event.getSkin(skin);
            if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer player) {
                player.addLayer(new com.otectus.immersivejewelry.client.presentation.worn.WornJewelryLayer(player));
            }
        }
    }

    private static void onReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((barrier, manager, prep, apply, prepExec, applyExec) ->
                barrier.wait(null).thenRunAsync(() -> {
                    JewelryRigs.reload();
                    if (OptionalLibraries.bodyPoses()) JewelerPoses.reload();
                }, applyExec));
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (OptionalLibraries.bodyPoses()) JewelerPoses.reset();
        JewelryRigs.forget();
        com.otectus.immersivejewelry.client.presentation.worn.WornAppearance.clear();
    }

    private Presentation() {}
}
