package com.otectus.immersivejewelry.client.workstation.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * Operator handedness helper for workstation tool orientation.
 *
 * <p>First-person and workstation-overlay player arms, hands, and sleeves are intentionally never rendered so the
 * workpiece, gemstones, and mechanical supports always remain completely unobstructed.</p>
 */
public final class Hands {
    @Nullable
    private static UUID operator;

    public static void operator(@Nullable UUID player) {
        operator = player;
    }

    /** Mirrors the tool handle vector for the operator's main hand (left vs right). */
    public static Vector3f toolBack(float x, float y, float z) {
        var mc = Minecraft.getInstance();
        var player = operator != null && mc.level != null ? mc.level.getPlayerByUUID(operator) : null;
        return new Vector3f(player != null && player.getMainArm() == HumanoidArm.LEFT ? -x : x, y, z).normalize();
    }

    public static void clear() {
        operator = null;
    }

    private Hands() {}
}
