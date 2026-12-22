package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.client.gui.GuiGraphics;

/**
 * A panel laid over a station's scene (the folio, the loupe's notes, the drawer's list). While one is shown it gets the clicks
 * and the wheel; a click it does not take ({@code mouseClicked} false) closes it, and so do Escape and the inventory key.
 */
public interface ScreenOverlay {
    void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);

    default boolean mouseClicked(double mouseX, double mouseY, int button) {
        return true;
    }

    default void mouseScrolled(double mouseX, double mouseY, double amount) {}

    default void onClosed() {}
}
