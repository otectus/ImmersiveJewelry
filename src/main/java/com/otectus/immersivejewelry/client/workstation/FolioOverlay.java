package com.otectus.immersivejewelry.client.workstation;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.BlankData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import com.otectus.immersivejewelry.client.workstation.scene.ScreenOverlay;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.finish.FinishDefinition;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.JewelryBlankItem;
import com.otectus.immersivejewelry.item.JewelryItem;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.jewelry.JewelryNames;
import com.otectus.immersivejewelry.recipe.JewelryDesignRecipe;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.util.Inventories;
import com.otectus.immersivejewelry.workstation.WorkCommand;
import com.otectus.immersivejewelry.workstation.order.BenchWork;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Centered, content-sized workshop design folio for the Jeweler's Bench.
 *
 * <p>Pairs a searchable, filterable list of illustrated jewelry designs on the left with a green-baize-felt live 2x
 * preview well, illustrated material counts, true metallic finish swatches, and one unmistakable primary action button
 * on the right. Rework actions open when a finished piece is clamped. Every control is reachable by mouse and keyboard.</p>
 */
final class FolioOverlay implements ScreenOverlay {
    private enum Page { DESIGNS, PREPARE, REWORK }

    private static final int MAX_QUERY = 48;
    private static final int MAX_CANDIDATES = 5;
    private static final int LIST_WIDTH = 144;
    private static final int ROW_PITCH = 16;

    private final BenchBehavior bench;
    private final Runnable onClosed;
    private Page page;
    private boolean favouritesOnly;
    private boolean knownOnly;
    private boolean fitsFrame = true;
    private boolean haveStones;
    @Nullable
    private ResourceLocation selected;
    private int finishChoice = -1;
    private int scroll;
    private final List<Control> controls = new ArrayList<>();
    private final EditBox search;
    private long lastTick;
    // Preparation
    @Nullable
    private ResourceLocation gemChoice;
    private final List<Integer> preferred = new ArrayList<>();
    private boolean fromStaging;
    private int candidateCursor;
    // Cached filtered list
    private List<JewelryDesignRecipe> results = List.of();
    @Nullable
    private Object resultStamp;
    // Last rendered panel bounds (in unscaled GUI units after panelScale)
    private int lastX0, lastY0, lastW, lastH;
    private int listScrollX = -1, listScrollY, listScrollH, listMaxScroll;

    private record Control(int x, int y, int w, int h, Component label, Runnable action,
                           boolean enabled, boolean selected, boolean primary,
                           @Nullable FinishDefinition swatchFinish, int swatchMetalRgb) {
        Control(int x, int y, int w, int h, Component label, Runnable action, boolean enabled, boolean selected, boolean primary) {
            this(x, y, w, h, label, action, enabled, selected, primary, null, 0);
        }

        boolean over(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private record Candidate(boolean staged, int index, GemData gem, int count) {}

    FolioOverlay(BenchBehavior bench, Runnable onClosed) {
        this.bench = bench;
        this.onClosed = onClosed;
        JewelersBenchBlockEntity be = bench.bench();
        this.page = be != null && be.clamp().getItem() instanceof JewelryItem && bench.work() == null ? Page.REWORK : Page.DESIGNS;
        BenchWork work = bench.work();
        if (work != null) selected = work.design();
        Font font = Minecraft.getInstance().font;
        search = new EditBox(font, 0, 0, LIST_WIDTH - 8, 12, Component.translatable("workstation.immersive_jewelry.folio.search"));
        search.setBordered(false);
        search.setTextColor(JewelryPalette.rgb(JewelryPalette.UI_PILL_TEXT));
        search.setTextColorUneditable(JewelryPalette.rgb(JewelryPalette.UI_DISPLAY_TEXT_DIM));
        search.setMaxLength(MAX_QUERY);
        search.setFocused(false);
    }

    // ------------------------------------------------------------------------------------------------ data

    @Nullable
    private ResourceLocation clampForm() {
        JewelersBenchBlockEntity be = bench.bench();
        if (be == null) return null;
        ItemStack frame = be.clamp();
        if (frame.getItem() instanceof JewelryBlankItem blank) return blank.form();
        if (frame.getItem() instanceof JewelryItem item) return item.form();
        return null;
    }

    @Nullable
    private MetalRef clampMetal() {
        JewelersBenchBlockEntity be = bench.bench();
        if (be == null || be.clamp().isEmpty()) return null;
        ItemStack frame = be.clamp();
        return JewelryData.get(frame).map(JewelryData::metal)
                .or(() -> BlankData.get(frame).map(BlankData::metal))
                .orElse(null);
    }

    private int baseMetalRgb() {
        JewelryDefinitions defs = JewelryDefinitions.client();
        MetalRef ref = clampMetal();
        return ref != null ? JewelryColors.metalColor(defs, ref) : JewelryColors.metalColor(defs, JewelryFactory.metal(defs, new ResourceLocation("minecraft", "gold")));
    }

    private List<JewelryDesignRecipe> designs() {
        var player = Minecraft.getInstance().player;
        JewelersBenchBlockEntity be = bench.bench();
        ResourceLocation form = fitsFrame ? clampForm() : null;
        List<? extends String> favourites = ClientConfig.FOLIO_FAVORITES.get();
        Object stamp = List.of(FolioCatalogue.version(), search.getValue(), favouritesOnly, knownOnly, haveStones, Objects.toString(form),
                favourites.hashCode(), WorkstationClient.knownVersion(), haveStones && player != null ? player.getInventory().getTimesChanged() : 0,
                haveStones && be != null ? be.clientVersion() : 0);
        if (stamp.equals(resultStamp)) return results;
        String[] words = FolioCatalogue.words(search.getValue());
        List<JewelryDesignRecipe> out = new ArrayList<>();
        for (FolioCatalogue.Entry e : FolioCatalogue.all()) {
            JewelryDesignRecipe r = e.design();
            if (form != null && !r.form().equals(form)) continue;
            if (favouritesOnly && !favourites.contains(r.getId().toString())) continue;
            if (knownOnly && !WorkstationClient.knows(r)) continue;
            if (!e.matches(words)) continue;
            if (haveStones && bestFamilyCount(r) < r.stones()) continue;
            out.add(r);
        }
        results = List.copyOf(out);
        resultStamp = stamp;
        return results;
    }

    @Nullable
    private JewelryDesignRecipe current() {
        List<JewelryDesignRecipe> designs = designs();
        if (selected == null && !designs.isEmpty()) selected = designs.get(0).getId();
        for (JewelryDesignRecipe d : designs) if (d.getId().equals(selected)) return d;
        return null;
    }

    private int selectedIndex(List<JewelryDesignRecipe> designs) {
        for (int i = 0; i < designs.size(); i++) if (designs.get(i).getId().equals(selected)) return i;
        return -1;
    }

    private void move(int by) {
        List<JewelryDesignRecipe> designs = designs();
        if (designs.isEmpty()) return;
        int at = selectedIndex(designs);
        int next = at < 0 ? 0 : Mth.clamp(at + by, 0, designs.size() - 1);
        selected = designs.get(next).getId();
    }

    private List<FinishDefinition> finishes(@Nullable JewelryDesignRecipe design) {
        List<FinishDefinition> out = new ArrayList<>();
        for (FinishDefinition f : JewelryDefinitions.client().finishes()) if (design == null || design.allowsFinish(f.id())) out.add(f);
        return out;
    }

    @Nullable
    private GemData benchStone(JewelryDesignRecipe design) {
        JewelersBenchBlockEntity be = bench.bench();
        if (be == null) return null;
        BenchWork work = bench.work();
        if (work != null && design.getId().equals(work.design())) {
            for (int s = 0; s < design.stones(); s++) {
                GemData g = CutGemItem.data(be.socket(s)).orElse(null);
                if (g != null && design.accepts(g)) return g;
            }
        }
        for (int i = 0; i < JewelersBenchBlockEntity.TRAY; i++) {
            GemData g = CutGemItem.data(be.tray(i)).orElse(null);
            if (g != null && design.accepts(g)) return g;
        }
        return null;
    }

    @Nullable
    private ResourceLocation benchFamily(JewelryDesignRecipe design) {
        GemData stone = benchStone(design);
        return stone == null ? null : stone.gem();
    }

    private int onBench(JewelryDesignRecipe design) {
        JewelersBenchBlockEntity be = bench.bench();
        if (be == null) return 0;
        ResourceLocation family = benchFamily(design);
        if (family == null) return 0;
        int have = 0;
        BenchWork work = bench.work();
        if (work != null && design.getId().equals(work.design())) {
            for (int s = 0; s < design.stones(); s++) {
                GemData g = CutGemItem.data(be.socket(s)).orElse(null);
                if (g != null && design.accepts(g) && g.gem().equals(family)) have++;
            }
        }
        for (int i = 0; i < JewelersBenchBlockEntity.TRAY; i++) {
            GemData g = CutGemItem.data(be.tray(i)).orElse(null);
            if (g != null && design.accepts(g) && g.gem().equals(family)) have += be.tray(i).getCount();
        }
        return have;
    }

    private List<Candidate> candidates(JewelryDesignRecipe design, boolean withStaged) {
        List<Candidate> out = new ArrayList<>();
        var player = Minecraft.getInstance().player;
        if (player == null) return out;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            GemData g = CutGemItem.data(inv.items.get(i)).orElse(null);
            if (g != null && design.accepts(g)) out.add(new Candidate(false, i, g, inv.items.get(i).getCount()));
        }
        JewelersBenchBlockEntity be = bench.bench();
        if (withStaged && be != null) {
            for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) {
                GemData g = CutGemItem.data(be.staged(i)).orElse(null);
                if (g != null && design.accepts(g)) out.add(new Candidate(true, i, g, be.staged(i).getCount()));
            }
        }
        out.sort((a, b) -> Float.compare(b.gem().cutQuality(), a.gem().cutQuality()));
        return out;
    }

    private int bestFamilyCount(JewelryDesignRecipe design) {
        ResourceLocation family = benchFamily(design);
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        for (Candidate c : candidates(design, true)) counts.merge(c.gem().gem(), c.count(), Integer::sum);
        int benchCount = onBench(design);
        if (family != null) return benchCount + counts.getOrDefault(family, 0);
        int best = 0;
        for (int n : counts.values()) best = Math.max(best, n);
        return best;
    }

    // ------------------------------------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float scale = panelScale();
        g.pose().pushPose();
        try {
            g.pose().scale(scale, scale, 1);
            drawPanel(g, (int) (mouseX / scale), (int) (mouseY / scale), partialTick, scale);
        } finally {
            g.pose().popPose();
        }
    }

    private static float panelScale() {
        var window = Minecraft.getInstance().getWindow();
        double available = Math.min(window.getWidth() / 428D, window.getHeight() / 248D);
        double pixels = available >= 1 ? Math.floor(available) : available;
        return (float) Math.min(1, pixels / window.getGuiScale());
    }

    private int computePanelWidth(int screenW) {
        int target = page == Page.REWORK ? 344 : 418;
        return Math.min(target, Math.max(240, screenW - 16));
    }

    private int computePanelHeight(int screenH) {
        int target = page == Page.REWORK ? 182 : 228;
        return Math.min(target, Math.max(156, screenH - 16));
    }

    private void drawPanel(GuiGraphics g, int mouseX, int mouseY, float partialTick, float scale) {
        Font font = Minecraft.getInstance().font;
        boolean contrast = ClientConfig.get(ClientConfig.HIGH_CONTRAST_MINIGAMES);
        long now = Util.getMillis();
        if (now - lastTick >= 50L) {
            search.tick();
            lastTick = now;
        }
        int screenW = (int) (g.guiWidth() / scale);
        int screenH = (int) (g.guiHeight() / scale);
        int w = computePanelWidth(screenW);
        int h = computePanelHeight(screenH);
        int x0 = Math.max(4, (screenW - w) / 2);
        int y0 = Math.max(4, (screenH - h) / 2);
        lastX0 = x0;
        lastY0 = y0;
        lastW = w;
        lastH = h;
        listScrollX = -1;

        if (contrast) {
            g.fill(x0, y0, x0 + w, y0 + h, JewelryPalette.UI_HC_BG);
            g.renderOutline(x0, y0, w, h, JewelryPalette.UI_HC_TEXT);
        } else {
            VanillaGui.panel(g, x0, y0, w, h);
            VanillaGui.rule(g, x0 + 6, y0 + 20, w - 12);
            VanillaGui.rule(g, x0 + 6, y0 + h - 16, w - 12);
        }

        controls.clear();
        tab(font, x0 + 6, y0 + 5, Component.translatable("workstation.immersive_jewelry.folio.designs"), page != Page.REWORK, () -> page = Page.DESIGNS);
        boolean piece = bench.bench() != null && bench.bench().clamp().getItem() instanceof JewelryItem;
        if (piece) {
            int tabOffset = font.width(Component.translatable("workstation.immersive_jewelry.folio.designs")) + 22;
            tab(font, x0 + tabOffset, y0 + 5, Component.translatable("workstation.immersive_jewelry.folio.rework"), page == Page.REWORK,
                    () -> page = Page.REWORK);
        }
        controls.add(new Control(x0 + w - 76, y0 + 5, 14, 13, Component.literal("?"), () -> {
            JewelersBenchBlockEntity station = bench.bench();
            bench.closeFolio();
            if (station != null) com.otectus.immersivejewelry.client.guide.HandbookNavigator.help(station, bench::releaseAll, false, false);
        }, true, false, false));
        controls.add(new Control(x0 + w - 60, y0 + 5, 54, 13,
                Component.translatable(favouritesOnly ? "workstation.immersive_jewelry.folio.starred" : "workstation.immersive_jewelry.folio.all"),
                () -> favouritesOnly = !favouritesOnly, true, favouritesOnly, false));

        if (page == Page.REWORK) {
            reworkPage(g, font, x0, y0 + 24, w, h - 42, contrast);
        } else {
            designsPage(g, font, x0, y0 + 24, w, h - 42, mouseX, mouseY, contrast, partialTick);
        }

        for (Control c : controls) {
            drawControl(g, font, c, c.over(mouseX, mouseY), contrast);
        }

        Component keys = search.isFocused()
                ? Component.translatable("workstation.immersive_jewelry.folio.typing")
                : Component.translatable("workstation.immersive_jewelry.folio.keys",
                WorkstationKeys.name(WorkstationKeys.CONFIRM), WorkstationKeys.name(WorkstationKeys.APPLY));
        g.drawString(font, VanillaGui.clipped(font, keys, w - 14), x0 + 7, y0 + h - 12,
                contrast ? JewelryPalette.UI_HC_TEXT : JewelryPalette.UI_INK_MUTED, false);
    }

    private void designsPage(GuiGraphics g, Font font, int x0, int y0, int w, int bodyH, int mouseX, int mouseY,
                             boolean contrast, float partialTick) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        int listW = LIST_WIDTH;
        // Search field: dark-walnut recessed well with crisp cream text and distinct brass focus rim
        int sx = x0 + 6;
        int sy = y0;
        if (contrast) {
            g.fill(sx, sy, sx + listW, sy + 14, JewelryPalette.UI_HC_BUTTON);
            g.renderOutline(sx, sy, listW, 14, search.isFocused() ? JewelryPalette.BRASS[3] : JewelryPalette.UI_HC_TEXT);
            search.setTextColor(JewelryPalette.rgb(JewelryPalette.UI_HC_TEXT));
        } else {
            g.fill(sx, sy, sx + listW, sy + 14, JewelryPalette.WALNUT[0]);
            g.renderOutline(sx, sy, listW, 14, search.isFocused() ? JewelryPalette.BRASS[3] : JewelryPalette.WALNUT[2]);
            search.setTextColor(JewelryPalette.rgb(JewelryPalette.UI_PILL_TEXT));
        }
        if (search.getValue().isEmpty() && !search.isFocused()) {
            Component hint = Component.translatable("workstation.immersive_jewelry.folio.search_hint");
            g.drawString(font, VanillaGui.clipped(font, hint, listW - 10), sx + 4, sy + 3,
                    contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.PARCHMENT[0], false);
        }
        search.setX(sx + 4);
        search.setY(sy + 3);
        search.setWidth(listW - 8);
        search.render(g, mouseX, mouseY, partialTick);

        // Filter chips with distinct selected state
        int fy = y0 + 16;
        int chipW = (listW - 4) / 3;
        chip(sx, fy, chipW, "workstation.immersive_jewelry.folio.filter_known", knownOnly, () -> knownOnly = !knownOnly);
        chip(sx + chipW + 2, fy, chipW, "workstation.immersive_jewelry.folio.filter_frame", fitsFrame, () -> fitsFrame = !fitsFrame);
        chip(sx + (chipW + 2) * 2, fy, listW - (chipW + 2) * 2, "workstation.immersive_jewelry.folio.filter_stones", haveStones, () -> haveStones = !haveStones);

        // Illustrated searchable design list
        List<JewelryDesignRecipe> designs = designs();
        List<? extends String> favourites = ClientConfig.FOLIO_FAVORITES.get();
        int listY = y0 + 31;
        int listH = Math.max(ROW_PITCH, bodyH - 31);
        int rows = Math.max(1, listH / ROW_PITCH);
        boolean hasScrollbar = designs.size() > rows;
        int rowW = hasScrollbar ? listW - VanillaGui.SCROLLBAR_WIDTH - 2 : listW;

        int at = selectedIndex(designs);
        int maxScroll = Math.max(0, designs.size() - rows);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        if (at >= 0 && at < scroll) scroll = at;
        if (at >= scroll + rows) scroll = at - rows + 1;

        if (hasScrollbar) {
            listScrollX = sx + rowW + 2;
            listScrollY = listY;
            listScrollH = rows * ROW_PITCH;
            listMaxScroll = maxScroll;
            float pos = maxScroll <= 0 ? 0F : scroll / (float) maxScroll;
            VanillaGui.scrollbar(g, listScrollX, listScrollY, listScrollH, pos, true);
        }

        MetalRef metal = clampMetal();
        for (int i = scroll; i < designs.size() && i < scroll + rows; i++) {
            JewelryDesignRecipe d = designs.get(i);
            int ry = listY + (i - scroll) * ROW_PITCH;
            boolean isSelected = i == at;
            boolean isHovered = mouseX >= sx && mouseX < sx + rowW && mouseY >= ry && mouseY < ry + ROW_PITCH - 1;
            boolean known = WorkstationClient.knows(d);

            if (contrast) {
                int bg = isSelected ? JewelryPalette.UI_ROW_SELECTED_HC : isHovered ? JewelryPalette.UI_HC_BUTTON_HOVER : JewelryPalette.UI_HC_BUTTON;
                g.fill(sx, ry, sx + rowW, ry + ROW_PITCH - 1, bg);
                if (isSelected) g.renderOutline(sx, ry, rowW, ROW_PITCH - 1, JewelryPalette.BRASS[3]);
            } else {
                VanillaGui.control(g, sx, ry, rowW, ROW_PITCH - 1, true, isHovered, isSelected, false);
            }

            FinishDefinition rowFinish = chosenFinish(d);
            ItemStack preview = VanillaGui.previewStack(defs, d, metal, benchStone(d), benchFamily(d),
                    rowFinish != null ? rowFinish.id() : null);
            g.pose().pushPose();
            try {
                g.pose().translate(sx + 3, ry + 1.5F, 0);
                g.pose().scale(0.75F, 0.75F, 1F);
                g.renderItem(preview, 0, 0);
            } finally {
                g.pose().popPose();
            }

            boolean starred = favourites.contains(d.getId().toString());
            int textColor = known
                    ? (contrast ? JewelryPalette.UI_HC_TEXT : (isSelected ? VanillaGui.ROW_TEXT_SELECTED : VanillaGui.ROW_TEXT))
                    : (contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED);
            int rightPad = starred ? 10 : (!known ? 8 : 3);
            g.drawString(font, VanillaGui.clipped(font, d.name(), rowW - 18 - rightPad), sx + 17, ry + 4, textColor, false);
            if (starred) {
                g.drawString(font, "★", sx + rowW - 9, ry + 4, JewelryPalette.BRASS[1], false);
            } else if (!known) {
                g.drawString(font, "×", sx + rowW - 8, ry + 4, JewelryPalette.COPPER[1], false);
            }

            ResourceLocation id = d.getId();
            controls.add(new Control(sx, ry, rowW, ROW_PITCH - 1, Component.empty(), () -> {
                selected = id;
                preferred.clear();
            }, true, false, false));
        }

        if (designs.isEmpty()) {
            VanillaGui.wrapped(g, font, Component.translatable(search.getValue().isBlank() ? "workstation.immersive_jewelry.folio.none"
                    : "workstation.immersive_jewelry.folio.no_match"), sx + 2, listY + 4, listW - 4,
                    contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED, 3);
        }

        if (!contrast) {
            VanillaGui.verticalRule(g, x0 + listW + 9, y0, bodyH);
        }

        JewelryDesignRecipe design = current();
        if (design == null) return;
        int dx = x0 + listW + 15;
        int dw = w - listW - 21;
        if (page == Page.PREPARE) {
            preparePage(g, font, dx, y0, dw, bodyH, design, contrast);
        } else {
            designPage(g, font, dx, y0, dw, bodyH, design, contrast);
        }
    }

    private void designPage(GuiGraphics g, Font font, int dx, int y0, int dw, int bodyH, JewelryDesignRecipe design, boolean contrast) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        int headerColor = contrast ? JewelryPalette.BRASS[3] : JewelryPalette.UI_ACCENT_HEADER;
        int bodyColor = contrast ? JewelryPalette.UI_HC_TEXT : JewelryPalette.UI_INK;
        int mutedColor = contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED;

        // 1. Title + compact star button in top-right corner
        boolean starred = ClientConfig.FOLIO_FAVORITES.get().contains(design.getId().toString());
        controls.add(new Control(dx + dw - 18, y0 - 1, 18, 13, Component.literal(starred ? "★" : "☆"),
                () -> star(design), true, starred, false));
        Component title = design.name().copy().withStyle(ChatFormatting.BOLD);
        g.drawString(font, VanillaGui.clipped(font, title, dw - 22), dx, y0 + 2, headerColor, false);

        // 2. Live 2x finished preview well on dark green baize felt (left) + illustrated material counts (right)
        int topY = y0 + 16;
        int wellSize = 54;
        if (contrast) {
            g.fill(dx, topY, dx + wellSize, topY + wellSize, JewelryPalette.UI_HC_BG);
            g.renderOutline(dx, topY, wellSize, wellSize, JewelryPalette.UI_HC_TEXT);
        } else {
            VanillaGui.feltWell(g, dx, topY, wellSize, wellSize);
        }
        FinishDefinition activeFinish = chosenFinish(design);
        ItemStack livePiece = VanillaGui.previewStack(defs, design, clampMetal(), benchStone(design), benchFamily(design),
                activeFinish != null ? activeFinish.id() : null);
        g.pose().pushPose();
        try {
            g.pose().translate(dx + (wellSize - 32) / 2F, topY + 6F, 10F);
            g.pose().scale(2F, 2F, 1F);
            g.renderItem(livePiece, 0, 0);
        } finally {
            g.pose().popPose();
        }
        // Compact setting badge along bottom of felt well
        Component settingBadge = Component.literal(design.stones() + "× ")
                .append(Component.translatable("workstation.immersive_jewelry.folio.style." + design.style().id()));
        String badgeText = VanillaGui.clipped(font, settingBadge, wellSize - 6);
        g.drawString(font, badgeText, dx + (wellSize - font.width(badgeText)) / 2, topY + wellSize - 11,
                JewelryPalette.UI_PILL_TEXT, true);

        // Illustrated material count rows beside the live preview well
        int mx = dx + wellSize + 8;
        int mw = dw - wellSize - 8;
        int my = topY + 1;

        // Row A: Frame blank status
        boolean frameReady = clampForm() != null && clampForm().equals(design.form())
                && bench.bench() != null && bench.bench().clamp().getItem() instanceof JewelryBlankItem;
        Item blankItem = JewelryFactory.blankItemFor(design.form());
        ItemStack blankStack = blankItem == null ? ItemStack.EMPTY
                : JewelryFactory.blank(blankItem, clampMetal() != null ? clampMetal() : JewelryFactory.metal(defs, new ResourceLocation("minecraft", "gold")), 0.85F);
        drawMiniIcon(g, blankStack, mx, my - 1);
        Component frameLine = JewelryNames.formName(defs, design.form()).copy()
                .append(Component.literal(frameReady ? " 1/1" : " 0/1"));
        g.drawString(font, VanillaGui.clipped(font, frameLine, mw - 16), mx + 15, my + 2,
                frameReady ? (contrast ? JewelryPalette.FELT[3] : JewelryPalette.UI_STATUS_OK) : mutedColor, false);

        // Row B: Gemstones count + inline Stage... secondary button
        my += 15;
        int trayHave = onBench(design);
        int totalAvail = bestFamilyCount(design);
        boolean stonesReady = trayHave >= design.stones();
        GemData sampleStone = benchStone(design);
        ItemStack gemIconStack = sampleStone != null ? CutGemItem.create(sampleStone) : new ItemStack(ModItems.CUT_GEM.get());
        drawMiniIcon(g, gemIconStack, mx, my - 1);
        Component stageLabel = Component.translatable("workstation.immersive_jewelry.folio.stage");
        int stageBtnW = Math.min(72, Math.max(46, font.width(stageLabel) + 8));
        controls.add(new Control(mx + mw - stageBtnW, my - 1, stageBtnW, 13, stageLabel, this::openPrepare, true, false, false));
        String stoneCountStr = trayHave + "/" + design.stones() + (totalAvail > trayHave ? " (" + totalAvail + ")" : "");
        g.drawString(font, VanillaGui.clipped(font, Component.literal(stoneCountStr), mw - stageBtnW - 18), mx + 15, my + 2,
                stonesReady ? (contrast ? JewelryPalette.FELT[3] : JewelryPalette.UI_STATUS_OK) : bodyColor, false);

        // Row C: Finish reagent count
        my += 15;
        if (activeFinish == null || activeFinish.cost() == null || activeFinish.costCount() <= 0 || Inventories.isEmpty(activeFinish.cost())) {
            drawMiniIcon(g, new ItemStack(ModItems.JEWELERS_PLIERS.get()), mx, my - 1);
            Component freeText = Component.translatable("workstation.immersive_jewelry.folio.prepare_finish_free",
                    activeFinish != null ? JewelryNames.finish(defs, activeFinish.id()) : Component.empty());
            g.drawString(font, VanillaGui.clipped(font, freeText, mw - 16), mx + 15, my + 2, mutedColor, false);
        } else {
            ItemStack costDisplay = Inventories.display(activeFinish.cost(), activeFinish.costCount());
            int inJars = countFinishSupply(activeFinish);
            boolean supplyReady = inJars >= activeFinish.costCount();
            drawMiniIcon(g, costDisplay, mx, my - 1);
            Component reagentLine = Component.literal(inJars + "/" + activeFinish.costCount() + " ").append(costDisplay.getHoverName());
            g.drawString(font, VanillaGui.clipped(font, reagentLine, mw - 16), mx + 15, my + 2,
                    supplyReady ? (contrast ? JewelryPalette.FELT[3] : JewelryPalette.UI_STATUS_OK) : mutedColor, false);
        }

        // Accepted cuts & sketch status summary strip below preview + material rows
        int infoY = topY + wellSize + 5;
        Component cutsLine = Component.translatable("workstation.immersive_jewelry.folio.cuts", cuts(design));
        g.drawString(font, VanillaGui.clipped(font, cutsLine, dw), dx, infoY, mutedColor, false);
        infoY += 11;
        if (design.sketch()) {
            boolean knows = WorkstationClient.knows(design);
            int sketchColor = contrast
                    ? (knows ? JewelryPalette.FELT[3] : JewelryPalette.BRASS[3])
                    : (knows ? JewelryPalette.UI_STATUS_OK : JewelryPalette.UI_STATUS_WARN);
            Component sketchText = Component.translatable(knows ? "workstation.immersive_jewelry.folio.sketch_known"
                    : "workstation.immersive_jewelry.folio.sketch_unknown");
            g.drawString(font, VanillaGui.clipped(font, sketchText, dw), dx, infoY, sketchColor, false);
            infoY += 11;
        }

        // 3. Finish swatches (Polished, Burnished, Antique)
        int finishY = Math.max(infoY + 2, y0 + bodyH - 46);
        g.drawString(font, Component.translatable("workstation.immersive_jewelry.folio.finish"), dx, finishY, headerColor, false);
        finishY += 10;
        List<FinishDefinition> finishes = finishes(design);
        int metalRgb = baseMetalRgb();
        int fx = dx;
        int chipCount = Math.max(1, finishes.size());
        int maxChipW = (dw - (chipCount - 1) * 4) / chipCount;
        for (int i = 0; i < finishes.size(); i++) {
            FinishDefinition f = finishes.get(i);
            Component label = JewelryNames.finish(defs, f.id());
            int bw = Math.min(maxChipW, Math.max(48, font.width(label) + 22));
            boolean on = activeFinish != null && f.id().equals(activeFinish.id());
            int index = i;
            controls.add(new Control(fx, finishY, bw, 14, label, () -> chooseFinish(finishes, index),
                    true, on, false, f, metalRgb));
            fx += bw + 4;
        }

        // 4. One clear primary action at the bottom of the right pane (+ quiet secondary cancel/pack only during active work)
        int actionY = y0 + bodyH - 16;
        BenchWork work = bench.work();
        boolean knows = WorkstationClient.knows(design);
        boolean usable = frameReady && knows && (work == null || !work.irreversible());
        boolean hasSecondary = work != null;
        int primaryW = hasSecondary ? dw - 82 : dw;
        controls.add(new Control(dx, actionY, primaryW, 16,
                Component.translatable("workstation.immersive_jewelry.folio.use"),
                () -> use(design), usable, false, true));
        if (work != null) {
            if (!work.irreversible()) {
                controls.add(new Control(dx + primaryW + 4, actionY + 1, 78, 14,
                        Component.translatable("workstation.immersive_jewelry.folio.cancel"),
                        () -> bench.send(WorkCommand.CANCEL_PLAN, new CompoundTag()), true, false, false));
            } else {
                controls.add(new Control(dx + primaryW + 4, actionY + 1, 78, 14,
                        Component.translatable("workstation.immersive_jewelry.folio.pack"),
                        bench::pack, true, false, false));
            }
        }
    }

    private int countFinishSupply(FinishDefinition finish) {
        int inJars = 0;
        JewelersBenchBlockEntity be = bench.bench();
        if (be != null && finish.cost() != null) {
            for (int i = 0; i < JewelersBenchBlockEntity.SUPPLIES; i++) {
                if (finish.cost().test(be.supply(i))) inJars += be.supply(i).getCount();
            }
        }
        return inJars;
    }

    private static void drawMiniIcon(GuiGraphics g, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        try {
            g.pose().translate(x, y, 0);
            g.pose().scale(0.75F, 0.75F, 1F);
            g.renderItem(stack, 0, 0);
        } finally {
            g.pose().popPose();
        }
    }

    private void preparePage(GuiGraphics g, Font font, int dx, int y0, int dw, int bodyH, JewelryDesignRecipe design, boolean contrast) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        int y = y0;
        int headerColor = contrast ? JewelryPalette.BRASS[3] : JewelryPalette.UI_ACCENT_HEADER;
        int bodyColor = contrast ? JewelryPalette.UI_HC_TEXT : JewelryPalette.UI_INK;
        int mutedColor = contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED;

        g.drawString(font, VanillaGui.clipped(font,
                Component.translatable("workstation.immersive_jewelry.folio.prepare_title", design.name()).withStyle(ChatFormatting.BOLD), dw),
                dx, y, headerColor, false);
        y += 11;
        int have = onBench(design);
        int need = Math.max(0, design.stones() - have);
        g.drawString(font, VanillaGui.clipped(font,
                Component.translatable("workstation.immersive_jewelry.folio.prepare_need", design.stones(), have, need), dw),
                dx, y, bodyColor, false);
        y += 12;

        ResourceLocation fixed = benchFamily(design);
        List<Candidate> all = candidates(design, fromStaging);
        Map<ResourceLocation, Integer> families = new LinkedHashMap<>();
        for (Candidate c : all) if (fixed == null || fixed.equals(c.gem().gem())) families.merge(c.gem().gem(), c.count(), Integer::sum);
        if (fixed != null) gemChoice = fixed;
        else if (gemChoice != null && !families.containsKey(gemChoice)) gemChoice = null;

        int fx = dx;
        if (fixed == null) {
            Component best = Component.translatable("workstation.immersive_jewelry.folio.prepare_best");
            int bw = font.width(best) + 10;
            controls.add(new Control(fx, y, bw, 12, best, () -> {
                gemChoice = null;
                preferred.clear();
            }, true, gemChoice == null, false));
            fx += bw + 3;
        }
        for (Map.Entry<ResourceLocation, Integer> family : families.entrySet()) {
            Component label = Component.translatable("workstation.immersive_jewelry.folio.prepare_gem",
                    JewelryNames.gem(defs, family.getKey()), family.getValue());
            int bw = Math.min(dw, font.width(label) + 10);
            if (fx + bw > dx + dw) {
                fx = dx;
                y += 13;
            }
            ResourceLocation gem = family.getKey();
            controls.add(new Control(fx, y, bw, 12, label, () -> {
                gemChoice = gem;
                preferred.removeIf(slot -> !candidateGem(design, slot, gem));
            }, fixed == null, gem.equals(gemChoice), false));
            fx += bw + 3;
        }
        y += 15;

        List<Candidate> shown = new ArrayList<>();
        for (Candidate c : all) if (gemChoice == null || gemChoice.equals(c.gem().gem())) shown.add(c);
        if (shown.isEmpty()) {
            g.drawString(font, VanillaGui.clipped(font, Component.translatable("workstation.immersive_jewelry.folio.prepare_none"), dw),
                    dx, y + 2, mutedColor, false);
            y += 14;
        }
        candidateCursor = Mth.clamp(candidateCursor, 0, Math.max(0, Math.min(shown.size(), MAX_CANDIDATES) - 1));
        for (int i = 0; i < shown.size() && i < MAX_CANDIDATES; i++) {
            Candidate c = shown.get(i);
            int order = c.staged() ? -1 : preferred.indexOf(c.index());
            boolean isCursor = i == candidateCursor;
            if (contrast) {
                if (isCursor) g.fill(dx, y, dx + dw, y + 13, JewelryPalette.UI_ROW_SELECTED_HC);
            } else {
                VanillaGui.control(g, dx, y, dw, 13, true, false, isCursor || order >= 0, false);
            }
            drawMiniIcon(g, CutGemItem.create(c.gem()), dx + 2, y + 1);
            Component where = Component.translatable(c.staged() ? "workstation.immersive_jewelry.folio.prepare_in_drawer"
                    : "workstation.immersive_jewelry.folio.prepare_in_inventory");
            Component line = Component.translatable("workstation.immersive_jewelry.folio.prepare_stone", order >= 0 ? (order + 1) + "." : "·",
                    JewelryNames.gem(defs, c.gem().gem()), JewelryNames.cut(defs, c.gem().cut()), Math.round(c.gem().cutQuality() * 100F),
                    c.gem().damage().displayName(), String.format(java.util.Locale.ROOT, "%.2f", c.gem().size()), where);
            int rowColor = order >= 0 ? headerColor : bodyColor;
            g.drawString(font, VanillaGui.clipped(font, line, dw - 18), dx + 16, y + 3, rowColor, false);
            if (!c.staged()) {
                int index = i;
                controls.add(new Control(dx, y, dw, 13, Component.empty(), () -> {
                    candidateCursor = index;
                    togglePreferred(c);
                }, true, false, false));
            }
            y += 14;
        }

        int bottomY = y0 + bodyH - 16;
        int toggleY = Math.min(y + 2, bottomY - 16);
        controls.add(new Control(dx, toggleY, dw, 13,
                Component.translatable(fromStaging ? "workstation.immersive_jewelry.folio.prepare_staged_on"
                        : "workstation.immersive_jewelry.folio.prepare_staged_off"),
                () -> fromStaging = !fromStaging, true, fromStaging, false));

        int primaryW = dw - 62;
        controls.add(new Control(dx, bottomY, primaryW, 16,
                Component.translatable("workstation.immersive_jewelry.folio.prepare_go", need),
                () -> prepare(design), need > 0, false, true));
        controls.add(new Control(dx + primaryW + 4, bottomY + 1, 58, 14,
                Component.translatable("workstation.immersive_jewelry.folio.back"),
                () -> page = Page.DESIGNS, true, false, false));
    }

    private boolean candidateGem(JewelryDesignRecipe design, int slot, ResourceLocation gem) {
        var player = Minecraft.getInstance().player;
        if (player == null || slot < 0 || slot >= player.getInventory().items.size()) return false;
        GemData g = CutGemItem.data(player.getInventory().items.get(slot)).orElse(null);
        return g != null && design.accepts(g) && gem.equals(g.gem());
    }

    private void togglePreferred(Candidate c) {
        if (c.staged()) return;
        if (!preferred.remove((Integer) c.index()) && preferred.size() < com.otectus.immersivejewelry.workstation.BenchOperations.MAX_PREFERRED) {
            preferred.add(c.index());
            if (gemChoice == null) gemChoice = c.gem().gem();
        }
    }

    @Nullable
    private FinishDefinition chosenFinish(JewelryDesignRecipe design) {
        BenchWork work = bench.work();
        if (work != null && work.finish() != null && design.getId().equals(work.design())) {
            return JewelryDefinitions.client().finish(work.finish());
        }
        List<FinishDefinition> finishes = finishes(design);
        if (finishChoice >= 0 && finishChoice < finishes.size()) return finishes.get(finishChoice);
        return finishes.isEmpty() ? null : finishes.get(0);
    }

    private void reworkPage(GuiGraphics g, Font font, int x0, int y0, int w, int bodyH, boolean contrast) {
        JewelersBenchBlockEntity be = bench.bench();
        JewelryData data = be == null ? null : JewelryData.get(be.clamp()).orElse(null);
        int headerColor = contrast ? JewelryPalette.BRASS[3] : JewelryPalette.UI_ACCENT_HEADER;
        int mutedColor = contrast ? JewelryPalette.UI_DISPLAY_TEXT_DIM : JewelryPalette.UI_INK_MUTED;
        if (data == null) {
            g.drawString(font, Component.translatable("workstation.immersive_jewelry.folio.no_piece"), x0 + 8, y0 + 4, mutedColor, false);
            return;
        }
        // Live clamped piece badge on green felt slot
        if (!contrast) VanillaGui.feltSlot(g, x0 + 7, y0 - 1);
        g.renderItem(be.clamp(), x0 + 8, y0);
        g.drawString(font, VanillaGui.clipped(font, be.clamp().getHoverName().copy().withStyle(ChatFormatting.BOLD), w - 34),
                x0 + 29, y0 + 4, headerColor, false);

        int y = y0 + 21;
        reworkRow(g, font, x0 + 7, y, w - 14, "retighten", mutedColor, true);
        reworkRow(g, font, x0 + 7, y += 18, w - 14, "repair", mutedColor, false);
        reworkRow(g, font, x0 + 7, y += 18, w - 14, "remove", mutedColor, false);

        y += 22;
        g.drawString(font, Component.translatable("workstation.immersive_jewelry.folio.refinish"), x0 + 7, y, headerColor, false);
        y += 11;
        int fx = x0 + 7;
        int metalRgb = JewelryColors.metalColor(JewelryDefinitions.client(), data.metal());
        for (FinishDefinition f : JewelryDefinitions.client().finishes()) {
            if (f.id().equals(data.finish())) continue;
            Component label = JewelryNames.finish(JewelryDefinitions.client(), f.id());
            int bw = Math.min(w - 14, font.width(label) + 24);
            if (fx + bw > x0 + w - 7) {
                fx = x0 + 7;
                y += 16;
            }
            CompoundTag args = new CompoundTag();
            args.putString("Kind", "refinish");
            args.putString("Finish", f.id().toString());
            controls.add(new Control(fx, y, bw, 14, label, () -> {
                bench.send(WorkCommand.BEGIN, args);
                bench.closeFolio();
            }, true, false, false, f, metalRgb));
            fx += bw + 4;
        }
    }

    private void reworkRow(GuiGraphics g, Font font, int x, int y, int totalW, String kind, int mutedColor, boolean primary) {
        CompoundTag args = new CompoundTag();
        args.putString("Kind", kind);
        Component label = Component.translatable("workstation.immersive_jewelry.folio.rework." + kind);
        int btnW = Math.min(138, totalW / 2);
        controls.add(new Control(x, y, btnW, 15, label, () -> {
            bench.send(WorkCommand.BEGIN, args);
            bench.closeFolio();
        }, true, false, primary));
        Component about = Component.translatable("workstation.immersive_jewelry.folio.rework." + kind + ".about");
        g.drawString(font, VanillaGui.clipped(font, about, totalW - btnW - 8), x + btnW + 7, y + 4, mutedColor, false);
    }

    private void tab(Font font, int x, int y, Component label, boolean selected, Runnable action) {
        int w = font.width(label) + 12;
        controls.add(new Control(x, y, w, 13, label, action, true, selected, false));
    }

    private void chip(int x, int y, int w, String key, boolean selected, Runnable action) {
        controls.add(new Control(x, y, w, 13, Component.translatable(key), action, true, selected, false));
    }

    private static void drawControl(GuiGraphics g, Font font, Control c, boolean hover, boolean contrast) {
        if (c.label().getString().isEmpty() && c.swatchFinish() == null) return;
        int color;
        if (contrast) {
            int bg = !c.enabled() ? JewelryPalette.SLATE[0]
                    : c.selected() ? JewelryPalette.UI_ROW_SELECTED_HC
                    : hover ? JewelryPalette.UI_HC_BUTTON_HOVER : JewelryPalette.UI_HC_BUTTON;
            g.fill(c.x(), c.y(), c.x() + c.w(), c.y() + c.h(), bg);
            g.renderOutline(c.x(), c.y(), c.w(), c.h(), c.primary() ? JewelryPalette.BRASS[3] : JewelryPalette.UI_HC_TEXT);
            color = c.enabled() ? JewelryPalette.UI_HC_TEXT : JewelryPalette.UI_DISABLED_TEXT;
        } else {
            VanillaGui.control(g, c.x(), c.y(), c.w(), c.h(), c.enabled(), hover, c.selected(), c.primary());
            color = VanillaGui.controlTextColor(c.enabled(), hover, c.selected(), c.primary());
        }
        int swatchOffset = 0;
        if (c.swatchFinish() != null) {
            VanillaGui.finishSwatch(g, c.x() + 4, c.y() + (c.h() - 8) / 2, 8, c.swatchMetalRgb(), c.swatchFinish());
            swatchOffset = 11;
        }
        int availW = c.w() - 6 - swatchOffset;
        String text = VanillaGui.clipped(font, c.label(), availW);
        Component shown = text.equals(c.label().getString()) ? c.label() : Component.literal(text);
        int tx = c.x() + swatchOffset + (c.w() - swatchOffset - font.width(shown)) / 2;
        int ty = c.y() + (c.h() - 8) / 2;
        g.drawString(font, shown, tx, ty, color, c.primary() && c.enabled());
    }

    private Component cuts(JewelryDesignRecipe design) {
        if (design.allowedCuts().isEmpty()) return Component.translatable("workstation.immersive_jewelry.folio.any_cut");
        var out = Component.empty();
        for (int i = 0; i < design.allowedCuts().size(); i++) {
            if (i > 0) out.append(", ");
            out.append(JewelryNames.cut(JewelryDefinitions.client(), design.allowedCuts().get(i)));
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ actions

    private void use(JewelryDesignRecipe design) {
        CompoundTag args = new CompoundTag();
        args.putString("Design", design.getId().toString());
        bench.send(WorkCommand.SELECT_DESIGN, args);
        if (finishChoice >= 0) {
            List<FinishDefinition> finishes = finishes(design);
            if (finishChoice < finishes.size()) {
                CompoundTag f = new CompoundTag();
                f.putString("Finish", finishes.get(finishChoice).id().toString());
                bench.send(WorkCommand.SELECT_FINISH, f);
            }
        }
    }

    private void chooseFinish(List<FinishDefinition> finishes, int index) {
        finishChoice = index;
        BenchWork work = bench.work();
        if (work != null && index < finishes.size()) {
            CompoundTag args = new CompoundTag();
            args.putString("Finish", finishes.get(index).id().toString());
            bench.send(WorkCommand.SELECT_FINISH, args);
        }
    }

    private void openPrepare() {
        page = Page.PREPARE;
        candidateCursor = 0;
    }

    private void prepare(JewelryDesignRecipe design) {
        CompoundTag args = new CompoundTag();
        args.putString("Design", design.getId().toString());
        if (gemChoice != null) args.putString("Gem", gemChoice.toString());
        int[] prefer = preferred.stream().mapToInt(Integer::intValue)
                .limit(com.otectus.immersivejewelry.workstation.BenchOperations.MAX_PREFERRED).toArray();
        args.put("Prefer", new IntArrayTag(prefer));
        args.putBoolean("FromStaging", fromStaging);
        bench.send(WorkCommand.PREPARE, args);
        preferred.clear();
    }

    private void star(JewelryDesignRecipe design) {
        List<String> favourites = new ArrayList<>(ClientConfig.FOLIO_FAVORITES.get());
        String id = design.getId().toString();
        if (!favourites.remove(id)) favourites.add(id);
        ClientConfig.FOLIO_FAVORITES.set(favourites);
        ClientConfig.SPEC.save();
    }

    // ------------------------------------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float scale = panelScale();
        mouseX /= scale;
        mouseY /= scale;
        if (page != Page.REWORK && mouseX >= search.getX() - 4 && mouseX < search.getX() + search.getWidth() + 4
                && mouseY >= search.getY() - 3 && mouseY < search.getY() + 11) {
            focusSearch(true);
            search.mouseClicked(mouseX, mouseY, button);
            return true;
        }
        focusSearch(false);
        if (listScrollX >= 0 && VanillaGui.onScrollbar(mouseX, mouseY, listScrollX, listScrollY, listScrollH)) {
            scroll = VanillaGui.scrollAt(mouseY, listScrollY, listScrollH, listMaxScroll);
            return true;
        }
        for (Control c : List.copyOf(controls)) {
            if (c.over(mouseX, mouseY)) {
                if (c.enabled()) c.action().run();
                return true;
            }
        }
        if (lastW <= 0 || lastH <= 0) {
            var win = Minecraft.getInstance().getWindow();
            int sw = (int) (win.getGuiScaledWidth() / scale);
            int sh = (int) (win.getGuiScaledHeight() / scale);
            int w = computePanelWidth(sw);
            int h = computePanelHeight(sh);
            int x0 = Math.max(4, (sw - w) / 2);
            int y0 = Math.max(4, (sh - h) / 2);
            return mouseX >= x0 && mouseX < x0 + w && mouseY >= y0 && mouseY < y0 + h;
        }
        return mouseX >= lastX0 && mouseX < lastX0 + lastW && mouseY >= lastY0 && mouseY < lastY0 + lastH;
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double amount) {
        scroll(amount);
    }

    void scroll(double amount) {
        if (page == Page.PREPARE) candidateCursor = Math.max(0, candidateCursor - (int) Math.signum(amount));
        else move(-(int) Math.signum(amount));
    }

    boolean typing() {
        return search.isFocused();
    }

    private void focusSearch(boolean focused) {
        if (focused && !search.isFocused()) bench.releaseAll();
        search.setFocused(focused);
        if (focused) page = page == Page.REWORK ? Page.DESIGNS : page;
    }

    boolean typed(int codePoint, int modifiers) {
        if (!search.isFocused()) return false;
        if (Character.charCount(codePoint) == 1) {
            search.charTyped((char) codePoint, modifiers);
        } else {
            for (char c : Character.toChars(codePoint)) search.charTyped(c, modifiers);
        }
        return true;
    }

    boolean key(int key, int scan, int modifiers, boolean repeat) {
        if (search.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (!repeat) focusSearch(false);
                return true;
            }
            search.keyPressed(key, scan, modifiers);
            return true;
        }
        if (page != Page.REWORK && (key == GLFW.GLFW_KEY_SLASH || key == GLFW.GLFW_KEY_F && Screen.hasControlDown())) {
            if (!repeat) focusSearch(true);
            return true;
        }
        if (page == Page.PREPARE) return prepareKey(key, scan, repeat);
        if (WorkstationKeys.RAISE.matches(key, scan)) {
            move(-1);
            return true;
        }
        if (WorkstationKeys.LOWER.matches(key, scan)) {
            move(1);
            return true;
        }
        JewelryDesignRecipe design = current();
        if (WorkstationKeys.LEFT.matches(key, scan) || WorkstationKeys.RIGHT.matches(key, scan)) {
            List<FinishDefinition> finishes = finishes(design);
            if (!finishes.isEmpty() && !repeat) {
                int next = Math.floorMod(Math.max(finishChoice, 0) + (WorkstationKeys.RIGHT.matches(key, scan) ? 1 : -1), finishes.size());
                chooseFinish(finishes, next);
            }
            return true;
        }
        Runnable once = null;
        if (WorkstationKeys.CONFIRM.matches(key, scan) && design != null) once = () -> use(design);
        else if (WorkstationKeys.APPLY.matches(key, scan) && design != null) once = () -> star(design);
        else if (WorkstationKeys.TOOL.matches(key, scan)) once = () -> page = page == Page.DESIGNS ? Page.REWORK : Page.DESIGNS;
        else if (WorkstationKeys.NEXT.matches(key, scan) && design != null) once = this::openPrepare;
        else if (WorkstationKeys.FOLIO.matches(key, scan)) once = bench::closeFolio;
        if (once == null) return false;
        if (!repeat) once.run();
        return true;
    }

    private boolean prepareKey(int key, int scan, boolean repeat) {
        JewelryDesignRecipe design = current();
        if (design == null) return false;
        List<Candidate> shown = new ArrayList<>();
        for (Candidate c : candidates(design, fromStaging)) if (gemChoice == null || gemChoice.equals(c.gem().gem())) shown.add(c);
        if (WorkstationKeys.RAISE.matches(key, scan)) {
            candidateCursor = Math.max(0, candidateCursor - 1);
            return true;
        }
        if (WorkstationKeys.LOWER.matches(key, scan)) {
            candidateCursor = Math.min(Math.max(0, Math.min(shown.size(), MAX_CANDIDATES) - 1), candidateCursor + 1);
            return true;
        }
        Runnable once = null;
        if (WorkstationKeys.APPLY.matches(key, scan) && candidateCursor < shown.size()) {
            Candidate c = shown.get(candidateCursor);
            once = () -> togglePreferred(c);
        } else if (WorkstationKeys.CONFIRM.matches(key, scan) || WorkstationKeys.NEXT.matches(key, scan)) {
            once = () -> prepare(design);
        } else if (WorkstationKeys.TOOL.matches(key, scan)) {
            once = () -> page = Page.DESIGNS;
        } else if (WorkstationKeys.FOLIO.matches(key, scan)) {
            once = bench::closeFolio;
        }
        if (once == null) return false;
        if (!repeat) once.run();
        return true;
    }

    @Override
    public void onClosed() {
        search.setFocused(false);
        onClosed.run();
    }
}
