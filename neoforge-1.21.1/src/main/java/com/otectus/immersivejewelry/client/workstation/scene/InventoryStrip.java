package com.otectus.immersivejewelry.client.workstation.scene;

import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The inventory at a station: a walnut-framed, baize-felt-lined workshop strip at one edge of the screen listing only
 * the stacks the station has a use for (plus one empty slot while carrying a stack, to put it back). Slides in when the
 * pointer reaches that edge or the tab, slides away after it leaves, and stays out while pinned (click tab or Tab).
 */
final class InventoryStrip {
    private static final int PITCH = 18, PAD = 4, COLUMNS = 9, TAB_LENGTH = 26, TAB_DEPTH = 20;
    private final List<Integer> slots = new ArrayList<>();
    private float amount, resting, away;
    private boolean open, pinned;
    private long lastFrame = Util.getNanos();
    private int left = Integer.MIN_VALUE, top = Integer.MIN_VALUE, width, height;
    private SceneDefinition.Drawer look = SceneDefinition.Drawer.DEFAULT;

    void reset() {
        slots.clear();
        amount = resting = away = 0F;
        open = pinned = false;
        left = top = Integer.MIN_VALUE;
    }

    boolean pinned() {
        return pinned;
    }

    void togglePin() {
        setPinned(!pinned);
    }

    void setPinned(boolean value) {
        pinned = value;
        if (value) open = true;
        away = 0F;
    }

    void update(StationView view, int screenWidth, int screenHeight, double mouseX, double mouseY, float arrival) {
        long now = Util.getNanos();
        float dt = Math.min((now - lastFrame) / 1.0E9F, 0.1F);
        lastFrame = now;
        look = view.scene().drawer();
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        Inventory inventory = player.getInventory();
        boolean carrying = !player.containerMenu.getCarried().isEmpty();
        if (!carrying && !over(mouseX, mouseY)) slots.removeIf(s -> inventory.getItem(s).isEmpty() || !view.listed(inventory.getItem(s)));
        for (int s = 0; s < 36; s++) {
            ItemStack stack = inventory.getItem(s);
            if (!stack.isEmpty() && !slots.contains(s) && view.listed(stack)) slots.add(s);
        }
        if (carrying && slots.stream().noneMatch(s -> inventory.getItem(s).isEmpty())) {
            for (int s = 0; s < 36; s++) {
                if (inventory.getItem(s).isEmpty()) {
                    slots.add(s);
                    break;
                }
            }
        }
        int rows = (slots.size() + COLUMNS - 1) / COLUMNS;
        width = slots.isEmpty() ? 0 : Math.min(slots.size(), COLUMNS) * PITCH + PAD * 2;
        height = slots.isEmpty() ? 0 : rows * PITCH + PAD * 2;
        boolean inside = atEdge(screenWidth, screenHeight, mouseX, mouseY) || onTab(mouseX, mouseY) || over(mouseX, mouseY);
        if (pinned) {
            open = true;
        } else if (inside) {
            away = 0F;
            resting += dt;
            if (resting >= look.openDelay()) open = true;
        } else {
            resting = 0F;
            if (open) {
                away += dt;
                if (away >= look.closeDelay()) {
                    open = false;
                    away = 0F;
                }
            }
        }
        float target = open ? 1F : 0F;
        float step = look.slideTime() <= 0F ? 1F : dt / look.slideTime();
        amount += Math.signum(target - amount) * Math.min(Math.abs(target - amount), step);
        float out = Math.min(shown(), arrival);
        int margin = Math.round(look.margin());
        int acrossX = Math.round((screenWidth - width) * look.align());
        int acrossY = Math.round((screenHeight - height) * look.align());
        switch (look.side()) {
            case LEFT -> {
                left = Math.round(-width + (width + margin) * out);
                top = acrossY;
            }
            case RIGHT -> {
                left = Math.round(screenWidth - (width + margin) * out);
                top = acrossY;
            }
            case TOP -> {
                left = acrossX;
                top = Math.round(-height + (height + margin) * out);
            }
            case BOTTOM -> {
                left = acrossX;
                top = Math.round(screenHeight - (height + margin) * out);
            }
        }
    }

    private float shown() {
        float inv = 1F - Mth.clamp(amount, 0F, 1F);
        return 1F - inv * inv * inv;
    }

    private boolean atEdge(int w, int h, double x, double y) {
        float zone = look.hoverZone();
        if (zone <= 0F) return false;
        return switch (look.side()) {
            case LEFT -> x < zone;
            case RIGHT -> x >= w - zone;
            case TOP -> y < zone;
            case BOTTOM -> y >= h - zone;
        };
    }

    private int[] tab() {
        return switch (look.side()) {
            case LEFT -> new int[]{left + width, top + (height - TAB_LENGTH) / 2, TAB_DEPTH, TAB_LENGTH};
            case RIGHT -> new int[]{left - TAB_DEPTH, top + (height - TAB_LENGTH) / 2, TAB_DEPTH, TAB_LENGTH};
            case TOP -> new int[]{left + (width - TAB_LENGTH) / 2, top + height, TAB_LENGTH, TAB_DEPTH};
            case BOTTOM -> new int[]{left + (width - TAB_LENGTH) / 2, top - TAB_DEPTH, TAB_LENGTH, TAB_DEPTH};
        };
    }

    boolean onTab(double x, double y) {
        if (left == Integer.MIN_VALUE) return false;
        int[] t = tab();
        return x >= t[0] && x < t[0] + t[2] && y >= t[1] && y < t[1] + t[3];
    }

    boolean over(double x, double y) {
        return left != Integer.MIN_VALUE && width > 0 && shown() > 0.05F && x >= left && x < left + width && y >= top && y < top + height;
    }

    boolean ready() {
        return shown() >= 0.98F;
    }

    private int[] centre(int index) {
        return new int[]{left + PAD + index % COLUMNS * PITCH + 9, top + PAD + index / COLUMNS * PITCH + 9};
    }

    int slotAt(double x, double y) {
        if (!over(x, y) || !ready()) return -1;
        for (int i = 0; i < slots.size(); i++) {
            int[] c = centre(i);
            if (x >= c[0] - 9 && x < c[0] + 9 && y >= c[1] - 9 && y < c[1] + 9) return slots.get(i);
        }
        return -1;
    }

    void render(GuiGraphics g, Font font, int hoveredSlot, List<Integer> spread, double mouseX, double mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || left == Integer.MIN_VALUE) return;
        g.pose().pushPose();
        g.pose().translate(0F, 0F, 100F);
        if (width > 0 && shown() > 0F) {
            VanillaGui.panel(g, left, top, width, height);
            for (int i = 0; i < slots.size(); i++) {
                int[] c = centre(i);
                int slot = slots.get(i);
                VanillaGui.feltSlot(g, c[0] - 9, c[1] - 9);
                ItemStack stack = player.getInventory().getItem(slot);
                if (!stack.isEmpty()) {
                    g.renderItem(stack, c[0] - 8, c[1] - 8);
                    g.renderItemDecorations(font, stack, c[0] - 8, c[1] - 8);
                }
                if (slot == hoveredSlot || spread.contains(slot)) {
                    g.fillGradient(RenderType.guiOverlay(), c[0] - 8, c[1] - 8, c[0] + 8, c[1] + 8,
                            JewelryPalette.UI_SLOT_HOVER, JewelryPalette.UI_SLOT_HOVER, 0);
                    g.renderOutline(c[0] - 9, c[1] - 9, 18, 18, JewelryPalette.BRASS[3]);
                }
            }
        }
        int[] t = tab();
        boolean hot = onTab(mouseX, mouseY);
        VanillaGui.control(g, t[0], t[1], t[2], t[3], true, hot, pinned, false);
        VanillaGui.drawerIcon(g, t[0] + (t[2] - 14) / 2, t[1] + (t[3] - 14) / 2);
        g.pose().popPose();
    }

    int bottomClearance(int screenHeight) {
        if (left == Integer.MIN_VALUE || look.side() != SceneDefinition.Edge.BOTTOM) return screenHeight;
        return Math.min(screenHeight, top - TAB_DEPTH);
    }
}
