package com.otectus.immersivejewelry.client.screen;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.equipment.builtin.JewelrySlotsMenu;
import com.otectus.immersivejewelry.equipment.builtin.SlotType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The built-in jewelry slots (when Curios is not the equipment system), as a vanilla container: the standard panel and
 * slots, dark grey labels, and an outline of each piece in its empty slot, like the armour slots.
 */
public class JewelrySlotsScreen extends AbstractContainerScreen<JewelrySlotsMenu> {

    public JewelrySlotsScreen(JewelrySlotsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        VanillaGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        // Green-baize-felt velvet jewelry case surrounding the 2 ring slots (44, 62) and 3 ornament slots (86, 104, 122)
        VanillaGui.feltWell(g, leftPos + 38, topPos + 15, 108, 26);
        // Subtle restrained-brass partition pin between rings and amulet/bracelet/circlet
        g.fill(leftPos + 82, topPos + 19, leftPos + 83, topPos + 37, JewelryPalette.BRASS[2]);
        VanillaGui.rule(g, leftPos + 8, topPos + 67, imageWidth - 16);

        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x - 1;
            int y = topPos + slot.y - 1;
            if (slot.index < SlotType.TOTAL) {
                if (slot.hasItem()) {
                    VanillaGui.feltSlot(g, x, y);
                } else {
                    VanillaGui.slot(g, x, y);
                    ResourceLocation icon = ResourceLocation.fromNamespaceAndPath(ImmersiveJewelry.MOD_ID,
                            "textures/gui/slot/empty_" + SlotType.forIndex(slot.index).id() + ".png");
                    g.blit(icon, x + 1, y + 1, 0, 0, 16, 16, 16, 16);
                }
            } else {
                VanillaGui.slot(g, x, y);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, VanillaGui.LABEL, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, VanillaGui.LABEL, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && hoveredSlot.index < SlotType.TOTAL && !hoveredSlot.hasItem()) {
            g.renderTooltip(font, Component.translatable("slot.immersive_jewelry." + SlotType.forIndex(hoveredSlot.index).id()), mouseX, mouseY);
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }
}
