package com.otectus.immersivejewelry.client.workstation;

import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import com.otectus.immersivejewelry.client.workstation.scene.ScreenOverlay;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The loupe's inspection card at the side of the screen (never covering the workpiece or clear aperture).
 *
 * <p>Highlights the active facet or cup in a prominent brass-accented header callout, groups identical facet/cup
 * observations into compact scannable summary lines by default, and keeps every individual facet's details accessible
 * via an interactive toggle ({@code Tab} or clicking the toggle button) with mouse-wheel/arrow scrolling.</p>
 */
final class InspectionOverlay implements ScreenOverlay {
    record Report(
            @Nullable Component activeLine,
            List<Component> groupedLines,
            List<Component> detailLines,
            int activeDetailIndex
    ) {
        static Report simple(List<Component> lines) {
            return new Report(null, List.copyOf(lines), List.of(), -1);
        }

        boolean hasDetailsToggle() {
            return detailLines.size() > 1 && !detailLines.equals(groupedLines);
        }
    }

    private final Report report;
    private final Runnable onClosed;
    private boolean showDetails;
    private int scroll;
    private int toggleX, toggleY, toggleW, toggleH;
    private int panelX, panelY, panelW, panelH;

    InspectionOverlay(Report report, Runnable onClosed) {
        this.report = report;
        this.onClosed = onClosed;
    }

    InspectionOverlay(List<Component> lines, Runnable onClosed) {
        this(Report.simple(lines), onClosed);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        boolean contrast = ClientConfig.get(ClientConfig.HIGH_CONTRAST_MINIGAMES);
        int screenW = g.guiWidth();
        int screenH = g.guiHeight();
        int innerW = Math.min(186, Math.max(128, screenW / 3 - 12));
        int cardW = innerW + 14;
        int cardX = screenW - cardW - 8;
        int cardY = 10;

        List<FormattedCharSequence> activeWrapped = report.activeLine() == null
                ? List.of() : font.split(report.activeLine(), innerW - 8);

        List<Component> bodySource = showDetails && report.hasDetailsToggle() ? report.detailLines() : report.groupedLines();
        List<RowLine> allBody = new ArrayList<>();
        for (int i = 0; i < bodySource.size(); i++) {
            boolean activeRow = showDetails && i == report.activeDetailIndex();
            for (FormattedCharSequence seq : font.split(bodySource.get(i), innerW - 4)) {
                allBody.add(new RowLine(seq, activeRow));
            }
        }

        int activeBoxH = activeWrapped.isEmpty() ? 0 : activeWrapped.size() * 10 + 7;
        int toggleRowH = report.hasDetailsToggle() ? 15 : 0;
        int chromeH = 21 + (activeBoxH > 0 ? activeBoxH + 4 : 0) + toggleRowH + 17;
        int maxBodyLines = Math.max(2, (screenH - 24 - chromeH) / 10);
        int maxScroll = Math.max(0, allBody.size() - maxBodyLines);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        int visibleCount = Math.min(allBody.size() - scroll, maxBodyLines);
        int bodyH = Math.max(1, visibleCount) * 10;
        int cardH = chromeH + bodyH;

        panelX = cardX;
        panelY = cardY;
        panelW = cardW;
        panelH = cardH;

        if (contrast) {
            g.fill(cardX, cardY, cardX + cardW, cardY + cardH, JewelryPalette.UI_HC_BG);
            g.renderOutline(cardX, cardY, cardW, cardH, JewelryPalette.UI_HC_TEXT);
        } else {
            VanillaGui.panel(g, cardX, cardY, cardW, cardH);
            VanillaGui.rule(g, cardX + 6, cardY + 17, cardW - 12);
        }

        int headerColor = contrast ? JewelryPalette.BRASS[3] : JewelryPalette.UI_ACCENT_HEADER;
        int bodyColor = contrast ? JewelryPalette.UI_HC_TEXT : JewelryPalette.UI_INK;
        int mutedColor = contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED;

        int cx = cardX + 7;
        int cy = cardY + 6;
        g.drawString(font, VanillaGui.clipped(font, Component.translatable("workstation.immersive_jewelry.loupe.title"), innerW),
                cx, cy, headerColor, false);
        cy = cardY + 21;

        // Active facet / socket callout box
        if (!activeWrapped.isEmpty()) {
            if (contrast) {
                g.fill(cx, cy, cx + innerW, cy + activeBoxH, JewelryPalette.UI_ROW_SELECTED_HC);
                g.renderOutline(cx, cy, innerW, activeBoxH, JewelryPalette.BRASS[3]);
            } else {
                VanillaGui.control(g, cx, cy, innerW, activeBoxH, true, false, true, false);
            }
            for (int i = 0; i < activeWrapped.size(); i++) {
                g.drawString(font, activeWrapped.get(i), cx + 5, cy + 4 + i * 10,
                        contrast ? JewelryPalette.UI_HC_TEXT : VanillaGui.ROW_TEXT_SELECTED, false);
            }
            cy += activeBoxH + 4;
        }

        // Grouped or detailed facet rows
        for (int i = 0; i < visibleCount; i++) {
            RowLine row = allBody.get(scroll + i);
            int ry = cy + i * 10;
            if (row.active()) {
                g.fill(cx, ry - 1, cx + innerW, ry + 9, contrast ? JewelryPalette.UI_ROW_SELECTED_HC : JewelryPalette.UI_ROW_SELECTED);
            }
            g.drawString(font, row.text(), cx + 2, ry, row.active() ? headerColor : bodyColor, false);
        }
        cy += bodyH + 2;

        // Interactive Summary <-> Details toggle button
        toggleW = 0;
        if (report.hasDetailsToggle()) {
            toggleX = cx;
            toggleY = cy;
            toggleW = innerW;
            toggleH = 13;
            boolean hot = mouseX >= toggleX && mouseX < toggleX + toggleW && mouseY >= toggleY && mouseY < toggleY + toggleH;
            Component label = Component.literal(showDetails ? "▾ [Tab] " : "▸ [Tab] ")
                    .append(Component.literal(showDetails ? "(" + report.detailLines().size() + ")" : "(" + report.groupedLines().size() + " → " + report.detailLines().size() + ")"));
            if (contrast) {
                g.fill(toggleX, toggleY, toggleX + toggleW, toggleY + toggleH, hot ? JewelryPalette.UI_HC_BUTTON_HOVER : JewelryPalette.UI_HC_BUTTON);
                g.renderOutline(toggleX, toggleY, toggleW, toggleH, JewelryPalette.UI_HC_TEXT);
                VanillaGui.centered(g, font, label, toggleX + toggleW / 2, toggleY + 3, JewelryPalette.UI_HC_TEXT);
            } else {
                VanillaGui.control(g, toggleX, toggleY, toggleW, toggleH, true, hot, showDetails, false);
                VanillaGui.centered(g, font, label, toggleX + toggleW / 2, toggleY + 3,
                        VanillaGui.controlTextColor(true, hot, showDetails, false));
            }
            cy += 15;
        }

        g.drawString(font, VanillaGui.clipped(font, Component.translatable("workstation.immersive_jewelry.loupe.close"), innerW),
                cx, cy + 1, mutedColor, false);
    }

    private record RowLine(FormattedCharSequence text, boolean active) {}

    boolean key(int key, int scan, boolean repeat) {
        if (report.hasDetailsToggle() && key == GLFW.GLFW_KEY_TAB) {
            if (!repeat) {
                showDetails = !showDetails;
                scroll = 0;
            }
            return true;
        }
        if (WorkstationKeys.RAISE.matches(key, scan)) {
            scroll = Math.max(0, scroll - 1);
            return true;
        }
        if (WorkstationKeys.LOWER.matches(key, scan)) {
            scroll++;
            return true;
        }
        return false;
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double amount) {
        if (amount != 0) {
            scroll = Math.max(0, scroll - (int) Math.signum(amount));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (toggleW > 0 && mouseX >= toggleX && mouseX < toggleX + toggleW && mouseY >= toggleY && mouseY < toggleY + toggleH) {
            showDetails = !showDetails;
            scroll = 0;
            return true;
        }
        // Clicking anywhere outside the toggle button (including the scene) closes the loupe cleanly.
        return false;
    }

    @Override
    public void onClosed() {
        onClosed.run();
    }
}
