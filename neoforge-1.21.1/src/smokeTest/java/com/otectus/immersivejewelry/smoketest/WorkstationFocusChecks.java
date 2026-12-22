package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.client.StationNotices;
import com.otectus.immersivejewelry.client.workstation.SceneLoader;
import com.otectus.immersivejewelry.client.workstation.WorkstationClient;
import com.otectus.immersivejewelry.client.workstation.scene.FocusController;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.workstation.station.JewelryStations;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The stations' own focus (1.3.2), in the real client: the HUD goes and comes back exactly as it was (F1 on or off), a stack left
 * on the cursor goes back into the inventory when the player leaves, a station whose scene a resource pack broke refuses with a
 * word and keeps the player's view, and comes back after the pack goes; losing the window lifts the tool.
 */
final class WorkstationFocusChecks {
    private static final String PACK = "ij_smoke_broken_scene";
    private static boolean hideGuiBefore;

    static void addPhases() {
        ClientSmokeTest.add("focus_hud_restored", 220, (mc, t) -> hud(mc, t, false));
        ClientSmokeTest.add("focus_hud_f1_kept", 220, (mc, t) -> hud(mc, t, true));
        ClientSmokeTest.add("focus_cursor_stack_put_away", 160, WorkstationFocusChecks::cursorStack);
        ClientSmokeTest.add("focus_broken_scene_refused", 600, WorkstationFocusChecks::brokenScene);
        ClientSmokeTest.add("window_focus_loss", 260, WorkstationFocusLossCheck::tick);
    }

    /** Enter the bench and leave it: the HUD slides away and back, and F1's choice is never touched. */
    private static boolean hud(Minecraft mc, int t, boolean f1) {
        String name = f1 ? "focus_f1" : "focus_hud";
        var pos = ClientSmokeTest.bench();
        if (t == 0) {
            ClientSmokeTest.stand(mc, pos, 2.0, 42F);
            ClientSmokeTest.give(mc, ItemStack.EMPTY);
            mc.options.hideGui = f1;
            hideGuiBefore = mc.options.hideGui;
        }
        if (t == 8) ClientSmokeTest.use(mc, pos);
        if (t == 60) {
            ClientSmokeTest.checks.put(name + "_entered", WorkstationClient.operates(pos) && FocusController.get().interactive());
            ClientSmokeTest.checks.put(name + "_hud_away", FocusController.get().hudAway() >= 1F);
            ClientSmokeTest.checks.put(name + "_f1_untouched_in", mc.options.hideGui == hideGuiBefore);
            ClientSmokeTest.shot(mc, f1 ? "smoketest_focus_f1" : "smoketest_focus_hud");
            ClientSmokeTest.escape(mc);
        }
        if (t > 70 && !WorkstationClient.focusActive()) {
            ClientSmokeTest.checks.put(name + "_back", mc.screen == null && !WorkstationClient.operates(pos) && FocusController.get().hudAway() <= 0F
                    && mc.options.hideGui == hideGuiBefore && mc.mouseHandler.isMouseGrabbed());
            mc.options.hideGui = false;
            return true;
        }
        return false;
    }

    /** A stack taken onto the cursor from the inventory strip goes back into the inventory when the player leaves. */
    private static boolean cursorStack(Minecraft mc, int t) {
        var pos = ClientSmokeTest.bench();
        if (t == 0) {
            ClientSmokeTest.stand(mc, pos, 2.0, 42F);
            ClientSmokeTest.give(mc, ItemStack.EMPTY);
            // Into the main inventory, not the hand: with compound in hand the click would put it in a jar instead of opening.
            ClientSmokeTest.server(mc, (server, player) -> player.getInventory().items.set(20, new ItemStack(ModItems.POLISHING_COMPOUND.get(), 5)));
        }
        if (t == 10) ClientSmokeTest.use(mc, pos);
        if (t == 50) {
            var view = WorkstationClient.focusedView().orElse(null);
            int slot = -1;
            for (int i = 0; i < mc.player.getInventory().items.size(); i++) {
                if (mc.player.getInventory().items.get(i).is(ModItems.POLISHING_COMPOUND.get())) slot = i;
            }
            if (view != null && slot >= 0) view.takeFromInventory(slot);
        }
        if (t == 70) {
            ClientSmokeTest.checks.put("cursor_stack_carried", mc.player.containerMenu.getCarried().is(ModItems.POLISHING_COMPOUND.get()));
            ClientSmokeTest.escape(mc);
        }
        if (t > 100 && !WorkstationClient.focusActive()) {
            int compound = 0;
            for (ItemStack s : mc.player.getInventory().items) if (s.is(ModItems.POLISHING_COMPOUND.get())) compound += s.getCount();
            ClientSmokeTest.checks.put("cursor_stack_put_away", mc.player.containerMenu.getCarried().isEmpty() && compound >= 5);
            ClientSmokeTest.server(mc, (server, player) -> player.getInventory().clearOrCountMatchingItems(
                    s -> s.is(ModItems.POLISHING_COMPOUND.get()), 5, player.inventoryMenu.getCraftSlots()));
            return true;
        }
        return false;
    }

    private static int reloadedAt = -1;
    private static int stage;

    /**
     * A resource pack replaces the wheel's scene with one that cannot be read: using the wheel then refuses (the lease goes straight
     * back, the view never moves, the player is told), and once the pack is gone the wheel opens again.
     */
    private static boolean brokenScene(Minecraft mc, int t) {
        var pos = ClientSmokeTest.wheel();
        if (t == 0) {
            stage = 0;
            ClientSmokeTest.stand(mc, pos, 2.0, 40F);
            ClientSmokeTest.give(mc, ItemStack.EMPTY);
            try {
                writePack(mc);
            } catch (IOException e) {
                ClientSmokeTest.checks.put("broken_scene_pack", e.toString());
                return true;
            }
            var repo = mc.getResourcePackRepository();
            repo.reload();
            repo.addPack("file/" + PACK);
            mc.options.updateResourcePacks(repo);
            reloadedAt = -1;
        }
        if (stage == 0 && !SceneLoader.INSTANCE.hasScene(JewelryStations.WHEEL_ID) && mc.getOverlay() == null) {
            stage = 1;
            reloadedAt = t;
            ClientSmokeTest.checks.put("broken_scene_reported", !SceneLoader.INSTANCE.problem(JewelryStations.WHEEL_ID).isEmpty());
        }
        if (stage == 1 && t == reloadedAt + 20) ClientSmokeTest.use(mc, pos);
        if (stage == 1 && t == reloadedAt + 60) {
            ClientSmokeTest.checks.put("broken_scene_refused", !WorkstationClient.focusActive() && mc.screen == null
                    && !WorkstationClient.operates(pos) && StationNotices.showing("workstation.immersive_jewelry.scene_unavailable"));
            ClientSmokeTest.shot(mc, "smoketest_broken_scene");
            var repo = mc.getResourcePackRepository();
            repo.removePack("file/" + PACK);
            mc.options.updateResourcePacks(repo);
            stage = 2;
        }
        if (stage == 2 && SceneLoader.INSTANCE.hasScene(JewelryStations.WHEEL_ID) && mc.getOverlay() == null) {
            stage = 3;
            reloadedAt = t;
        }
        if (stage == 3 && t == reloadedAt + 20) ClientSmokeTest.use(mc, pos);
        if (stage == 3 && t == reloadedAt + 70) {
            ClientSmokeTest.checks.put("scene_back_after_pack", WorkstationClient.operates(pos) && FocusController.get().interactive());
            ClientSmokeTest.escape(mc);
            stage = 4;
        }
        if (stage == 4 && !WorkstationClient.focusActive()) {
            try {
                Path dir = mc.getResourcePackDirectory().resolve(PACK);
                try (var files = Files.walk(dir)) {
                    for (Path p : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
                }
            } catch (IOException ignored) {
                // A leftover test pack in the dev run directory is harmless.
            }
            return true;
        }
        return false;
    }

    private static void writePack(Minecraft mc) throws IOException {
        Path dir = mc.getResourcePackDirectory().resolve(PACK);
        Path scene = dir.resolve("assets/immersive_jewelry/workstations/lapidary_wheel.json");
        Files.createDirectories(scene.getParent());
        Files.writeString(dir.resolve("pack.mcmeta"), "{\"pack\":{\"pack_format\":15,\"description\":\"Immersive Jewelry smoke test: a broken scene\"}}");
        Files.writeString(scene, "{\"camera\": ");
    }

    private WorkstationFocusChecks() {}
}
