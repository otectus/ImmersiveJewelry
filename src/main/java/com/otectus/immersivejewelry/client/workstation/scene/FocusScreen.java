package com.otectus.immersivejewelry.client.workstation.scene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The screen of the station this player works at: it frees the pointer over the scene and draws what lies over it (the inventory
 * strip, the captions, the tooltips, the carried stack, an overlay). Pointer gestures go to {@link FocusInput}; keys go to the
 * station first ({@code StationBehavior.onKey}; the station's own overlays get theirs earlier, from {@code WorkstationClient}),
 * then: the inventory key and Escape leave (Escape first unpins the strip), Tab pins the strip. It never pauses the game and draws
 * no background. Closing it in any way is leaving the station; a screen that opens over a station (a recipe viewer's page) leaves
 * it open and returns to it.
 */
public final class FocusScreen extends Screen {
    private static final InventoryStrip STRIP = new InventoryStrip();
    @Nullable
    private static ScreenOverlay overlay;
    @Nullable
    private static StationView overlayOwner;

    FocusScreen() {
        super(Component.translatable("workstation.immersive_jewelry.screen"));
        STRIP.reset();
    }

    /** Lays {@code next} over {@code view}'s scene (null: none); the one shown before hears that it closed. */
    static void showOverlay(StationView view, @Nullable ScreenOverlay next) {
        ScreenOverlay before = overlay;
        StationView owner = overlayOwner;
        overlay = next;
        overlayOwner = next == null ? null : view;
        if (before != null && before != next && owner != null) owner.run("overlay closed", before::onClosed);
    }

    /** Whether an overlay lies over the scene now. */
    public static boolean covered() {
        return overlay != null;
    }

    /** The stack under the pointer at the station (the strip's, a jar's, a staged one), or empty. */
    public static ItemStack hoveredStack() {
        StationView view = FocusController.get().station();
        if (view == null || !(Minecraft.getInstance().screen instanceof FocusScreen) || overlay != null) return ItemStack.EMPTY;
        return FocusInput.hoveredStack(view);
    }

    @Nullable
    private static StationView station() {
        FocusController focus = FocusController.get();
        return focus.engaged() ? focus.station() : null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {}

    @Override
    public void tick() {
        if (!FocusController.get().engaged() && minecraft != null && minecraft.screen == this) minecraft.setScreen(null);
    }

    // ------------------------------------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        StationView view = station();
        if (view == null) return;
        FocusController focus = FocusController.get();
        boolean covered = overlay != null;
        int pointerX = covered ? -10000 : mouseX, pointerY = covered ? -10000 : mouseY;
        STRIP.update(view, width, height, pointerX, pointerY, focus.interactive() ? 1F : 0F);
        boolean overStrip = STRIP.over(pointerX, pointerY) || STRIP.onTab(pointerX, pointerY);
        int slot = STRIP.slotAt(pointerX, pointerY);
        if (!covered && focus.interactive()) FocusInput.frame(view, pointerX, pointerY, overStrip, slot);
        STRIP.render(g, font, slot, FocusInput.spreading(FocusInput.Target.Kind.STRIP), pointerX, pointerY);
        if (!covered) renderCaption(g, view);
        ItemStack carried = minecraft == null || minecraft.player == null ? ItemStack.EMPTY : minecraft.player.containerMenu.getCarried();
        if (!carried.isEmpty() && !covered) {
            g.pose().pushPose();
            g.pose().translate(0F, 0F, 232F);
            // Over the drawer the stack stands in the scene where it would go: only its count stays at the pointer.
            if (FocusInput.preview() == null) g.renderItem(carried, mouseX - 8, mouseY - 8);
            g.renderItemDecorations(font, carried, mouseX - 8, mouseY - 8);
            g.pose().popPose();
        } else if (!covered && !FocusInput.busy()) {
            renderTooltip(g, view, slot, mouseX, mouseY);
        }
        if (covered) {
            g.pose().pushPose();
            g.pose().translate(0F, 0F, 400F);
            ScreenOverlay shown = overlay;
            StationView owner = overlayOwner != null ? overlayOwner : view;
            owner.run("overlay render", () -> shown.render(g, mouseX, mouseY, partialTick));
            g.pose().popPose();
        }
    }

    private void renderTooltip(GuiGraphics g, StationView view, int slot, int mouseX, int mouseY) {
        if (STRIP.onTab(mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("container.inventory"), mouseX, mouseY);
            return;
        }
        ItemStack stack = slot >= 0 && minecraft != null && minecraft.player != null ? minecraft.player.getInventory().getItem(slot) : FocusInput.hoveredStack(view);
        if (!stack.isEmpty()) {
            g.renderTooltip(font, stack, mouseX, mouseY);
            return;
        }
        NodeView node = FocusInput.hovered();
        Component text = node == null ? null : node.tooltip();
        if (text != null && !text.getString().isEmpty()) g.renderTooltip(font, font.split(text, 200), mouseX, mouseY);
    }

    private void renderCaption(GuiGraphics g, StationView view) {
        Component text = view.caption();
        if (text == null) return;
        float alphaF = view.captionAlpha();
        int alpha = Math.round(alphaF * 255F);
        if (alpha < 12) return;
        SceneDefinition.Captions look = view.scene().captions();
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(text, Math.max(120, Math.min(320, width - 48)));
        if (lines.size() > 2) lines = lines.subList(0, 2);
        int lineHeight = 10;
        int block = lines.size() * lineHeight;
        int y = look.top() ? 10 : Math.min(height - 12 - block, STRIP.bottomClearance(height) - 8 - block);
        int widest = 0;
        for (var line : lines) widest = Math.max(widest, font.width(line));
        int x = (width - widest) / 2;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1F, 1F, 1F, alphaF);
        VanillaGui.hudPill(g, x - 8, y - 4, widest + 16, block + 6);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        int color = JewelryPalette.withAlpha(look.color(), alpha);
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            g.drawString(font, line, (width - font.width(line)) / 2, y + i * lineHeight, color, true);
        }
    }

    // ------------------------------------------------------------------------------------------------ the pointer

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        StationView view = station();
        if (view == null) return true;
        if (overlay != null) {
            ScreenOverlay shown = overlay;
            StationView owner = overlayOwner != null ? overlayOwner : view;
            if (!owner.ask("overlay click", () -> shown.mouseClicked(mouseX, mouseY, button))) showOverlay(view, null);
            return true;
        }
        if (!FocusController.get().interactive()) return true;
        if (STRIP.onTab(mouseX, mouseY)) {
            STRIP.togglePin();
            return true;
        }
        boolean overStrip = STRIP.over(mouseX, mouseY);
        FocusInput.press(view, mouseX, mouseY, button, hasShiftDown(), overStrip, STRIP.slotAt(mouseX, mouseY));
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        StationView view = station();
        if (view != null && overlay == null && FocusController.get().interactive()) {
            FocusInput.drag(view, mouseX, mouseY, STRIP.over(mouseX, mouseY), STRIP.slotAt(mouseX, mouseY));
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        StationView view = station();
        if (view != null && overlay == null && FocusController.get().interactive()) {
            FocusInput.release(view, mouseX, mouseY, button, STRIP.over(mouseX, mouseY), STRIP.slotAt(mouseX, mouseY));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        StationView view = station();
        if (view == null) return true;
        if (overlay != null) {
            ScreenOverlay shown = overlay;
            StationView owner = overlayOwner != null ? overlayOwner : view;
            owner.run("overlay scroll", () -> shown.mouseScrolled(mouseX, mouseY, amount));
            return true;
        }
        if (FocusController.get().interactive()) FocusInput.scroll(view, mouseX, mouseY, amount);
        return true;
    }

    // ------------------------------------------------------------------------------------------------ keys

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        StationView view = station();
        if (view == null) return super.keyPressed(key, scan, modifiers);
        boolean inventoryKey = minecraft != null && minecraft.options.keyInventory.matches(key, scan);
        if (overlay != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || inventoryKey) {
                showOverlay(view, null);
                return true;
            }
            return true;
        }
        StationBehavior behavior = view.behavior();
        if (FocusController.get().interactive() && behavior != null && view.ask("onKey", () -> behavior.onKey(view, key, scan, modifiers))) return true;
        if (inventoryKey) {
            onClose();
            return true;
        }
        if (minecraft != null && minecraft.options.keyCommand.matches(key, scan)) {
            onClose();
            minecraft.tell(() -> {
                if (minecraft.screen == null && minecraft.player != null) minecraft.setScreen(new ChatScreen("/"));
            });
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            STRIP.togglePin();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && STRIP.pinned()) {
            STRIP.setPinned(false);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    /** Leaving the station: the server hears it, the camera flies back. */
    @Override
    public void onClose() {
        FocusController.get().requestExit();
    }

    @Override
    public void removed() {
        // Nothing ends here: a screen opened over the station (a recipe page) closes this one for a while and returns to it.
    }
}
