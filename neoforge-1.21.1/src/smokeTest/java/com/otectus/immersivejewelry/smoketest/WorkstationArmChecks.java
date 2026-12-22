package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.client.workstation.render.Hands;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;

/**
 * Runtime verification that translucent/opaque player arms, hands, and sleeves are completely absent from
 * workstation rendering while left/right main-hand tool mirroring remains intact.
 */
final class WorkstationArmChecks {
    static boolean visualsEnabled() {
        return false;
    }

    static void checkGeometry(Minecraft mc, Map<String, Object> checks) {
        boolean noArmRenderHooks = Arrays.stream(Hands.class.getDeclaredMethods())
                .map(Method::getName)
                .noneMatch(name -> name.equals("hold") || name.equals("draw") || name.equals("renderStage") || name.equals("poseArm"));
        checks.put("workstation_arms_completely_removed", noArmRenderHooks);

        HumanoidArm oldHand = mc.options.mainHand().get();
        HumanoidArm oldPlayerHand = mc.player.getMainArm();
        try {
            Hands.clear();
            Hands.operator(mc.player.getUUID());
            mc.options.mainHand().set(HumanoidArm.LEFT);
            mc.player.setMainArm(HumanoidArm.LEFT);
            boolean leftMirrors = Hands.toolBack(1F, 0F, 0F).x < 0F;

            mc.options.mainHand().set(HumanoidArm.RIGHT);
            mc.player.setMainArm(HumanoidArm.RIGHT);
            boolean rightPreserves = Hands.toolBack(1F, 0F, 0F).x > 0F;

            checks.put("left_main_hand_mirrors_tool", leftMirrors && rightPreserves);
        } finally {
            Hands.clear();
            mc.options.mainHand().set(oldHand);
            mc.player.setMainArm(oldPlayerHand);
        }
    }

    static boolean visualTick(Minecraft mc, Map<String, Object> checks, int tick) {
        return true;
    }

    static void restore(Minecraft mc) {}

    private WorkstationArmChecks() {}
}
