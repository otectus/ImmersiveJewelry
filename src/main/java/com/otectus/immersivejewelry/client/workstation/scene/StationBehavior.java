package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * A station's client half: one per station shown on this client (worked by this player, by someone else, or idle nearby). Every
 * callback runs on the render thread; a callback that throws turns the behaviour off until the next resource reload, and leaves
 * the station if this player works there, with the work kept.
 */
public interface StationBehavior {
    /** The scene's nodes are new (the view was made, or the resources reloaded): place them and set the painters. */
    default void onSceneReady(StationView view) {}

    /** This player starts working here (the lease arrived). */
    default void onOpen(StationView view) {}

    /** This player stops working here (any way out). */
    default void onClose(StationView view) {}

    /** Every frame the station is shown, with the seconds since the last one. */
    default void frame(StationView view, float deltaSeconds) {}

    default void onEvent(StationView view, SceneEvent event) {}

    /** A press with a stack on the cursor over {@code node}; true when the station took it. */
    default boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        return false;
    }

    /** The mouse wheel over the scene ({@code node} under the pointer, or null), positive away from the player. */
    default boolean onScroll(StationView view, @Nullable String node, double amount) {
        return false;
    }

    /** A key pressed with nothing laid over the scene; true when the station took it. */
    default boolean onKey(StationView view, int key, int scan, int modifiers) {
        return false;
    }

    /** A shift-click on inventory slot {@code slot} of the strip; true when the station took it. */
    default boolean onInventoryShiftClick(StationView view, int slot, ItemStack stack) {
        return false;
    }

    @FunctionalInterface
    interface Factory {
        StationBehavior create(StationView view);
    }
}
