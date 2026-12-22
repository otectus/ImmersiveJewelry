package com.otectus.immersivejewelry.client.workstation;

import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import com.otectus.immersivejewelry.client.workstation.scene.ScreenOverlay;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Centered, content-sized keyboard and pointer list for the bench's four-slot green-baize-felt staging drawer.
 */
final class DrawerOverlay implements ScreenOverlay {
    private static final int ROW_STEP = 22;

    private final BenchBehavior bench;
    private final Runnable onClosed;
    private int selected;
    private final List<Control> controls = new ArrayList<>();
    private int lastX0, lastY0, lastW, lastH;

    private record Control(int x, int y, int w, int h, Component label, Runnable action,
                           boolean enabled, boolean selected, boolean primary) {
        boolean over(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    DrawerOverlay(BenchBehavior bench, Runnable onClosed) {
        this.bench = bench;
        this.onClosed = onClosed;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        JewelersBenchBlockEntity be = bench.bench();
        Font font = Minecraft.getInstance().font;
        boolean contrast = ClientConfig.get(ClientConfig.HIGH_CONTRAST_MINIGAMES);
        int w = Math.min(284, Math.max(210, g.guiWidth() - 24));
        int h = 34 + JewelersBenchBlockEntity.STAGING * ROW_STEP + 20;
        int x0 = Math.max(4, (g.guiWidth() - w) / 2);
        int y0 = Math.max(4, (g.guiHeight() - h) / 2);
        lastX0 = x0;
        lastY0 = y0;
        lastW = w;
        lastH = h;

        if (contrast) {
            g.fill(x0, y0, x0 + w, y0 + h, JewelryPalette.UI_HC_BG);
            g.renderOutline(x0, y0, w, h, JewelryPalette.UI_HC_TEXT);
        } else {
            VanillaGui.panel(g, x0, y0, w, h);
            VanillaGui.rule(g, x0 + 6, y0 + 28, w - 12);
            VanillaGui.rule(g, x0 + 6, y0 + h - 16, w - 12);
        }

        controls.clear();
        if (be == null) return;
        int headerColor = contrast ? JewelryPalette.BRASS[3] : JewelryPalette.UI_ACCENT_HEADER;
        int bodyColor = contrast ? JewelryPalette.UI_HC_TEXT : JewelryPalette.UI_INK;
        int mutedColor = contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED;

        g.drawString(font, Component.translatable("workstation.immersive_jewelry.drawer.title").withStyle(ChatFormatting.BOLD),
                x0 + 7, y0 + 6, headerColor, false);
        Component state = Component.translatable(be.drawerOpen() ? "workstation.immersive_jewelry.drawer.open"
                : "workstation.immersive_jewelry.drawer.shut");
        g.drawString(font, VanillaGui.clipped(font, state, w - 82), x0 + 7, y0 + 17, mutedColor, false);
        controls.add(new Control(x0 + w - 70, y0 + 6, 63, 14,
                Component.translatable(be.drawerOpen() ? "workstation.immersive_jewelry.drawer.shut_it"
                        : "workstation.immersive_jewelry.drawer.open_it"),
                bench::toggleDrawer, true, be.drawerOpen(), false));

        int y = y0 + 33;
        for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) {
            ItemStack stack = be.staged(i);
            boolean isSelected = i == selected;
            boolean rowHover = mouseX >= x0 + 6 && mouseX < x0 + w - 130 && mouseY >= y - 1 && mouseY < y + 19;
            if (contrast) {
                if (isSelected) g.fill(x0 + 6, y - 1, x0 + w - 6, y + 19, JewelryPalette.UI_ROW_SELECTED_HC);
            } else {
                VanillaGui.control(g, x0 + 6, y - 1, w - 12, 20, true, rowHover, isSelected, false);
            }
            g.drawString(font, Component.literal((i + 1) + "."), x0 + 10, y + 5, mutedColor, false);
            if (!contrast) VanillaGui.feltSlot(g, x0 + 21, y);
            if (stack.isEmpty()) {
                g.drawString(font, Component.translatable("workstation.immersive_jewelry.drawer.empty"), x0 + 43, y + 5, mutedColor, false);
            } else {
                g.renderItem(stack, x0 + 22, y + 1);
                g.renderItemDecorations(font, stack, x0 + 22, y + 1);
                String name = VanillaGui.clipped(font, stack.getHoverName(), Math.max(40, w - 174));
                g.drawString(font, name, x0 + 43, y + 5, isSelected && !contrast ? VanillaGui.ROW_TEXT_SELECTED : bodyColor, false);
                int index = i;
                controls.add(new Control(x0 + w - 122, y + 2, 56, 14,
                        Component.translatable("workstation.immersive_jewelry.drawer.to_work"),
                        () -> bench.moveStaged(index, true), true, false, true));
                controls.add(new Control(x0 + w - 64, y + 2, 55, 14,
                        Component.translatable("workstation.immersive_jewelry.drawer.to_inventory"),
                        () -> bench.moveStaged(index, false), true, false, false));
            }
            int index = i;
            controls.add(new Control(x0 + 6, y - 1, w - 130, 20, Component.empty(), () -> selected = index, true, false, false));
            y += ROW_STEP;
        }

        Component footer = Component.translatable("workstation.immersive_jewelry.drawer.keys",
                WorkstationKeys.name(WorkstationKeys.CONFIRM),
                WorkstationKeys.name(WorkstationKeys.APPLY),
                WorkstationKeys.name(WorkstationKeys.TOOL));
        g.drawString(font, VanillaGui.clipped(font, footer, w - 14), x0 + 7, y0 + h - 12, mutedColor, false);

        for (Control c : controls) {
            if (c.label().getString().isEmpty()) continue;
            boolean hover = c.over(mouseX, mouseY);
            if (contrast) {
                g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + c.h(), hover ? JewelryPalette.UI_HC_BUTTON_HOVER : JewelryPalette.UI_HC_BUTTON);
                g.renderOutline(c.x(), c.y(), c.w(), c.h(), c.primary() ? JewelryPalette.BRASS[3] : JewelryPalette.UI_HC_TEXT);
                g.drawString(font, VanillaGui.clipped(font, c.label(), c.w() - 4),
                        c.x() + (c.w() - Math.min(c.w() - 4, font.width(c.label()))) / 2,
                        c.y() + (c.h() - 8) / 2, JewelryPalette.UI_HC_TEXT, false);
            } else {
                VanillaGui.control(g, c.x(), c.y(), c.w(), c.h(), c.enabled(), hover, c.selected(), c.primary());
                int color = VanillaGui.controlTextColor(c.enabled(), hover, c.selected(), c.primary());
                String text = VanillaGui.clipped(font, c.label(), c.w() - 4);
                g.drawString(font, text, c.x() + (c.w() - font.width(text)) / 2, c.y() + (c.h() - 8) / 2, color, c.primary());
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Control c : List.copyOf(controls)) {
            if (c.over(mouseX, mouseY)) {
                if (c.enabled()) c.action().run();
                return true;
            }
        }
        if (lastW <= 0 || lastH <= 0) {
            var win = Minecraft.getInstance().getWindow();
            int w = Math.min(284, Math.max(210, win.getGuiScaledWidth() - 24));
            int h = 34 + JewelersBenchBlockEntity.STAGING * ROW_STEP + 20;
            int x0 = Math.max(4, (win.getGuiScaledWidth() - w) / 2);
            int y0 = Math.max(4, (win.getGuiScaledHeight() - h) / 2);
            return mouseX >= x0 && mouseX < x0 + w && mouseY >= y0 && mouseY < y0 + h;
        }
        return mouseX >= lastX0 && mouseX < lastX0 + lastW && mouseY >= lastY0 && mouseY < lastY0 + lastH;
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double amount) {
        selected = Mth.clamp(selected - (int) Math.signum(amount), 0, JewelersBenchBlockEntity.STAGING - 1);
    }

    boolean key(int key, int scan, boolean repeat) {
        if (WorkstationKeys.RAISE.matches(key, scan)) {
            selected = Math.max(0, selected - 1);
            return true;
        }
        if (WorkstationKeys.LOWER.matches(key, scan)) {
            selected = Math.min(JewelersBenchBlockEntity.STAGING - 1, selected + 1);
            return true;
        }
        @Nullable Runnable once = null;
        if (WorkstationKeys.CONFIRM.matches(key, scan)) once = () -> bench.moveStaged(selected, true);
        else if (WorkstationKeys.APPLY.matches(key, scan)) once = () -> bench.moveStaged(selected, false);
        else if (WorkstationKeys.TOOL.matches(key, scan)) once = bench::toggleDrawer;
        else if (WorkstationKeys.DRAWER.matches(key, scan)) once = bench::closeDrawerList;
        if (once == null) return false;
        if (!repeat) once.run();
        return true;
    }

    @Override
    public void onClosed() {
        onClosed.run();
    }
}
