package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.client.workstation.WorkstationClient;
import com.otectus.immersivejewelry.client.workstation.WorkstationKeys;
import com.otectus.immersivejewelry.client.workstation.scene.SceneEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Losing window focus during a real grind lifts the tool without leaving the station; the station is left afterwards. */
final class WorkstationFocusLossCheck {
    private static int step;
    private static int lostAt;

    static boolean tick(Minecraft mc, int t) {
        var pos = ClientSmokeTest.wheel();
        var wheel = (LapidaryWheelBlockEntity) mc.level.getBlockEntity(pos);
        if (t == 0) {
            step = 0;
            ClientSmokeTest.stand(mc, pos, 2, 40);
            ClientSmokeTest.give(mc, wheel.hasStone() ? ItemStack.EMPTY : new ItemStack(Items.DIAMOND));
        }
        if (t == 12 && !wheel.hasStone()) ClientSmokeTest.use(mc, pos);
        if (t == 24) {
            ClientSmokeTest.give(mc, ItemStack.EMPTY);
            ClientSmokeTest.use(mc, pos);
        }
        // Input counts once the camera has arrived (as it always has): wait for that before planning or pressing anything.
        boolean arrived = com.otectus.immersivejewelry.client.workstation.scene.FocusController.get().interactive();
        if (step == 0 && t > 30 && arrived && WorkstationClient.operates(pos) && WorkstationClient.focusedView().isPresent()) {
            if (wheel.work().isEmpty()) {
                int round = Math.max(0, ClientSmokeTest.cutsForStone(mc).indexOf(ImmersiveJewelry.id("round")));
                ClientSmokeTest.event(new SceneEvent.Click("specimen_" + round, 0));
            }
            step = 1;
        } else if (step == 1 && wheel.work().isPresent()) {
            ClientSmokeTest.hold(mc, WorkstationKeys.LOWER, true);
            ClientSmokeTest.hold(mc, WorkstationKeys.APPLY, true);
            step = 2;
        } else if (step == 2 && wheel.work().map(w -> w.sim().contact()).orElse(false)) {
            ClientSmokeTest.windowActive = false;
            mc.setWindowActive(false);
            lostAt = t;
            step = 3;
        } else if (step == 3 && t > lostAt + 22) {
            ClientSmokeTest.checks.put("focus_loss_lifts_tool", !mc.isWindowActive() && WorkstationClient.operates(pos)
                    && wheel.work().map(w -> !w.sim().contact()).orElse(false));
            ClientSmokeTest.windowActive = true;
            mc.setWindowActive(true);
            ClientSmokeTest.releaseKeys(mc);
            ClientSmokeTest.escape(mc);
            step = 4;
        }
        return step == 4 && !WorkstationClient.focusActive() && mc.screen == null;
    }

    private WorkstationFocusLossCheck() {}
}
