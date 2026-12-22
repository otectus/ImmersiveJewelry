package com.otectus.immersivejewelry.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import com.otectus.immersivejewelry.client.workstation.WorkstationClient;
import com.otectus.immersivejewelry.client.workstation.scene.FocusScreen;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * Compact walnut-and-brass station notices that show results once and never duplicate an active station cue or open
 * inspection readout.
 */
@Mod.EventBusSubscriber(modid = ImmersiveJewelry.MOD_ID, value = Dist.CLIENT)
public final class StationNotices {
    private static final int MAX_NOTICES = 3;
    private static final int MAX_LINES = 2;
    private static final int FADE_MS = 600;
    private static final Set<String> CAPTION_ECHO_KEYS = Set.of(
            "message.immersive_jewelry.stones_secured",
            "message.immersive_jewelry.all_secured",
            "message.immersive_jewelry.patina_wipe"
    );

    private record Notice(Component text, boolean failure, long shownMs) {}

    private static final Deque<Notice> NOTICES = new ArrayDeque<>();

    public static void show(Component text, boolean failure) {
        Minecraft mc = Minecraft.getInstance();
        if (!failure && WorkstationClient.stationScreenShown()
                && text.getContents() instanceof TranslatableContents tc
                && CAPTION_ECHO_KEYS.contains(tc.getKey())) {
            // Unify in-progress stage transitions into the station's single contextual prompt bar instead of double-showing.
            WorkstationClient.focusedView().ifPresent(view -> view.showCaption(text, 2.2F));
            mc.getNarrator().say(text);
            return;
        }
        if (!ClientConfig.get(ClientConfig.STATION_NOTICES)) {
            mc.gui.setOverlayMessage(text, false);
        } else {
            NOTICES.removeIf(n -> n.text().getString().equals(text.getString()));
            NOTICES.addLast(new Notice(text, failure, Util.getMillis()));
            while (NOTICES.size() > MAX_NOTICES) NOTICES.removeFirst();
        }
        mc.getNarrator().say(text);
    }

    public static void clear() {
        NOTICES.clear();
    }

    /** Notices currently kept (expired ones are dropped when drawn). For the client smoke test. */
    public static int count() {
        return NOTICES.size();
    }

    /** Whether a notice with this translation key is kept now. For the client smoke test. */
    public static boolean showing(String key) {
        for (Notice notice : NOTICES) {
            if (notice.text().getContents() instanceof TranslatableContents t && t.getKey().equals(key)) return true;
        }
        return false;
    }

    static void register(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.RECORD_OVERLAY.id(), "station_notices", StationNotices::render);
    }

    private static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        if (NOTICES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        long lifetime = ClientConfig.get(ClientConfig.NOTICE_SECONDS) * 1000L;
        NOTICES.removeIf(n -> now - n.shownMs() > lifetime);
        if (NOTICES.isEmpty() || mc.options.hideGui) return;
        Font font = mc.font;
        boolean onStation = mc.screen instanceof FocusScreen;
        boolean covered = onStation && FocusScreen.covered();
        boolean corner = onStation && WorkstationClient.focusedView().map(view -> !view.scene().captions().top()).orElse(false);
        int wrap = Math.max(80, Math.min(corner ? width / 2 - 20 : width - 24, 300));
        int bottom = height - Math.max(84, Math.max(gui.leftHeight, gui.rightHeight) + 24);
        List<Notice> newestFirst = new ArrayList<>(NOTICES);
        java.util.Collections.reverse(newestFirst);
        int ceiling = height / 2 + 12;
        int y = corner ? 10 : bottom;
        for (Notice notice : newestFirst) {
            // Show results once: while the loupe/folio/drawer overlay is open, suppress redundant non-failure banners.
            if (covered && !notice.failure()) continue;
            List<FormattedCharSequence> lines = font.split(notice.text(), wrap);
            if (lines.size() > MAX_LINES) lines = lines.subList(0, MAX_LINES);
            int blockHeight = lines.size() * 10;
            if (corner ? y + blockHeight > Math.max(36, height / 4) : y != bottom && y - blockHeight < ceiling) break;
            int lineWidth = 0;
            for (FormattedCharSequence line : lines) lineWidth = Math.max(lineWidth, font.width(line));
            float fade = Mth.clamp((lifetime - (now - notice.shownMs())) / (float) FADE_MS, 0F, 1F);
            int alpha = Math.round(255 * fade);
            if (alpha < 12) continue;
            int top = corner ? y : y - blockHeight;
            int left = corner ? 10 : (width - lineWidth) / 2;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1F, 1F, 1F, fade);
            VanillaGui.hudPill(g, left - 7, top - 4, lineWidth + 14, blockHeight + 6);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            int rgb = notice.failure() ? failureColor() : JewelryPalette.rgb(JewelryPalette.UI_PILL_TEXT);
            int argb = (alpha << 24) | rgb;
            for (int i = 0; i < lines.size(); i++) {
                FormattedCharSequence line = lines.get(i);
                g.drawString(font, line, corner ? left : (width - font.width(line)) / 2, top + i * 10, argb, true);
            }
            y = corner ? top + blockHeight + 7 : top - 7;
        }
    }

    private static int failureColor() {
        return JewelryPalette.rgb(ClientConfig.get(ClientConfig.COLORBLIND_SAFE_COLORS)
                ? JewelryPalette.UI_NOTICE_FAIL_CB : JewelryPalette.UI_NOTICE_FAIL);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    private StationNotices() {}
}
