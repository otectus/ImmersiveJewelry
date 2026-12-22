package com.otectus.immersivejewelry.client.screen;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.cut.CutDefinition;
import com.otectus.immersivejewelry.data.finish.FinishDefinition;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.recipe.JewelryDesignRecipe;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared workshop UI kit: dark-walnut-framed parchment panels, green-baize-felt showcase wells and slots,
 * restrained brass trim, metallic finish swatches, illustrated design previews, and distinct widget states
 * (normal, hovered/focused, selected, primary action, and disabled) backed by {@code textures/gui/workshop_hud.png}.
 */
public final class VanillaGui {
    public static final ResourceLocation HUD = ImmersiveJewelry.id("textures/gui/workshop_hud.png");
    public static final int HUD_TEX_SIZE = 128;
    public static final ResourceLocation PANEL = HUD;
    public static final ResourceLocation SCROLLER = HUD;
    public static final ResourceLocation BOOK = ResourceLocation.withDefaultNamespace("textures/gui/book.png");

    private static final ResourceLocation DEFAULT_GOLD = ResourceLocation.withDefaultNamespace("gold");
    private static final String[] SIGNATURE_GEMS = {"ruby", "sapphire", "emerald", "diamond", "amethyst", "topaz", "lapis", "onyx"};

    /** Container titles and labels (Line ink on parchment: >14:1 contrast). */
    public static final int LABEL = JewelryPalette.UI_INK;
    /** Secondary text on parchment panels (>8.5:1 contrast). */
    public static final int LABEL_DIM = JewelryPalette.UI_INK_MUTED;
    /** Text on button rows. */
    public static final int ROW_TEXT = JewelryPalette.UI_INK;
    public static final int ROW_TEXT_DIM = JewelryPalette.UI_INK_MUTED;
    public static final int ROW_TEXT_DISABLED = JewelryPalette.UI_DISABLED_TEXT;
    /** Selected row text on brass-accented parchment. */
    public static final int ROW_TEXT_SELECTED = JewelryPalette.WALNUT[0];
    /** Cream ink on green-baize-felt primary action buttons. */
    public static final int PRIMARY_TEXT = JewelryPalette.UI_PRIMARY_TEXT;
    public static final int PRIMARY_TEXT_HOVER = JewelryPalette.UI_PRIMARY_TEXT_HOVER;
    /** Book / folio ink. */
    public static final int INK = JewelryPalette.UI_INK;
    public static final int INK_DIM = JewelryPalette.UI_INK_MUTED;
    /** Light text inside dark gameplay displays. */
    public static final int DISPLAY_TEXT = JewelryPalette.UI_DISPLAY_TEXT;
    public static final int DISPLAY_TEXT_DIM = JewelryPalette.UI_DISPLAY_TEXT_DIM;
    /** The fill of a dark display. */
    public static final int DISPLAY = JewelryPalette.UI_DISPLAY_BG;
    /** The empty track of a bar or gauge. */
    public static final int TRACK = JewelryPalette.UI_TRACK;

    public static final int BOOK_WIDTH = 192;
    public static final int BOOK_HEIGHT = 192;
    public static final int SCROLLBAR_WIDTH = 14;

    /** Nine-slices any sub-rectangle {@code (u, v, sw, sh)} of a {@code tw x th} texture atlas with uniform border {@code b}. */
    public static void nineSlice(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, int b, int u, int v, int sw, int sh, int tw, int th) {
        if (w <= 0 || h <= 0) return;
        int bw = Math.min(b, w / 2);
        int bh = Math.min(b, h / 2);
        int cw = Math.max(0, w - 2 * bw);
        int ch = Math.max(0, h - 2 * bh);
        int midU = sw - 2 * b;
        int midV = sh - 2 * b;
        if (bw > 0 && bh > 0) {
            g.blit(tex, x, y, bw, bh, u, v, bw, bh, tw, th);
            g.blit(tex, x + w - bw, y, bw, bh, u + sw - bw, v, bw, bh, tw, th);
            g.blit(tex, x, y + h - bh, bw, bh, u, v + sh - bh, bw, bh, tw, th);
            g.blit(tex, x + w - bw, y + h - bh, bw, bh, u + sw - bw, v + sh - bh, bw, bh, tw, th);
        }
        if (cw > 0 && bh > 0) {
            g.blit(tex, x + bw, y, cw, bh, u + b, v, midU, bh, tw, th);
            g.blit(tex, x + bw, y + h - bh, cw, bh, u + b, v + sh - bh, midU, bh, tw, th);
        }
        if (ch > 0 && bw > 0) {
            g.blit(tex, x, y + bh, bw, ch, u, v + b, bw, midV, tw, th);
            g.blit(tex, x + w - bw, y + bh, bw, ch, u + sw - bw, v + b, bw, midV, tw, th);
        }
        if (cw > 0 && ch > 0) {
            g.blit(tex, x + bw, y + bh, cw, ch, u + b, v + b, midU, midV, tw, th);
        }
    }

    /** A walnut-framed parchment panel with restrained brass corner pins. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, HUD, x, y, w, h, 4, 0, 0, 48, 48, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** A slim-bordered walnut/parchment backdrop suitable for JEI recipe cards with slots near the edge. */
    public static void jeiBackdrop(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, HUD, x, y, w, h, 2, 92, 0, 32, 32, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** A dark-walnut and restrained-brass baize green felt showcase well. */
    public static void feltWell(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, HUD, x, y, w, h, 3, 92, 34, 32, 24, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** A compact dark-walnut and brass contextual prompt / notice pill. */
    public static void hudPill(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, HUD, x, y, w, h, 3, 92, 60, 32, 20, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** A recessed field in walnut and warm cream bevel. */
    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, JewelryPalette.UI_INSET_BG);
        g.fill(x, y, x + w - 1, y + 1, JewelryPalette.UI_INSET_SHADOW);
        g.fill(x, y, x + 1, y + h - 1, JewelryPalette.UI_INSET_SHADOW);
        g.fill(x + 1, y + h - 1, x + w, y + h, JewelryPalette.UI_INSET_HIGHLIGHT);
        g.fill(x + w - 1, y + 1, x + w, y + h, JewelryPalette.UI_INSET_HIGHLIGHT);
    }

    /** A recessed dark display for readouts that need high-luminance colour swatches. */
    public static void display(GuiGraphics g, int x, int y, int w, int h) {
        inset(g, x, y, w, h);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, DISPLAY);
    }

    /** The 18x18 workshop parchment/walnut container slot; the item goes at {@code (x + 1, y + 1)}. */
    public static void slot(GuiGraphics g, int x, int y) {
        g.blit(HUD, x, y, 48, 0, 18, 18, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** An 18x18 green-baize-felt and restrained-brass jewelry/showcase slot; the item goes at {@code (x + 1, y + 1)}. */
    public static void feltSlot(GuiGraphics g, int x, int y) {
        g.blit(HUD, x, y, 66, 0, 18, 18, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** Crisp 8x8 pixel-art ring icon for the inventory jewelry-slots button. */
    public static void ringIcon(GuiGraphics g, int x, int y) {
        g.blit(HUD, x, y, 48, 20, 8, 8, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** Crisp 14x14 pixel-art felt jewelry drawer icon for the station inventory strip tab. */
    public static void drawerIcon(GuiGraphics g, int x, int y) {
        g.blit(HUD, x, y, 48, 32, 14, 14, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** A workshop button or list row with distinct disabled, normal, hovered/focused, selected, and primary-action states. */
    public static void control(GuiGraphics g, int x, int y, int w, int h, boolean enabled, boolean focusedOrHovered,
                               boolean selected, boolean primary) {
        int u = 0;
        int v;
        if (!enabled) {
            v = 108;
        } else if (primary) {
            u = 64;
            v = focusedOrHovered ? 108 : 88;
        } else if (selected) {
            v = 88;
        } else if (focusedOrHovered) {
            v = 68;
        } else {
            v = 48;
        }
        nineSlice(g, HUD, x, y, w, h, 3, u, v, 64, 20, HUD_TEX_SIZE, HUD_TEX_SIZE);
        if (enabled && selected && focusedOrHovered && w > 6 && h > 4) {
            g.renderOutline(x + 1, y + 1, w - 2, h - 2, JewelryPalette.BRASS[4]);
        }
    }

    /** Backwards-compatible row helper delegating to {@link #control}. */
    public static void row(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean highlighted) {
        control(g, x, y, w, h, active, highlighted, false, false);
    }

    /** Text color matching a {@link #control} state. */
    public static int controlTextColor(boolean enabled, boolean focusedOrHovered, boolean selected, boolean primary) {
        if (!enabled) return ROW_TEXT_DISABLED;
        if (primary) return focusedOrHovered ? PRIMARY_TEXT_HOVER : PRIMARY_TEXT;
        if (selected) return ROW_TEXT_SELECTED;
        return ROW_TEXT;
    }

    /** Workshop dark-wood and brass recipe arrow (22 x 15). */
    public static void arrow(GuiGraphics g, int x, int y) {
        g.blit(HUD, x, y, 68, 60, 22, 15, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** Renders a true multi-stop metallic finish swatch (never -1 white) reflecting Polish sheen, Burnish satin, or Antique patina. */
    public static void finishSwatch(GuiGraphics g, int x, int y, int size, int baseMetalRgb, @Nullable FinishDefinition finish) {
        int[] stops = JewelryColors.metal(baseMetalRgb, finish);
        boolean patina = finish != null && "patina".equals(finish.visualProfile());
        boolean polish = finish != null && "polish".equals(finish.visualProfile());
        g.fill(x, y, x + size, y + size, JewelryPalette.UI_SWATCH_BORDER);
        if (size <= 2) return;
        int ix0 = x + 1, iy0 = y + 1, iw = size - 2, ih = size - 2;
        if (patina) {
            // Darkened recesses with wiped bright center ridge
            g.fill(ix0, iy0, ix0 + iw, iy0 + ih, JewelryPalette.ALPHA_MASK | stops[0]);
            g.fill(ix0 + 1, iy0 + 1, ix0 + iw - 1, iy0 + ih - 1, JewelryPalette.ALPHA_MASK | stops[2]);
            g.fill(ix0 + 1, iy0 + 1, ix0 + Math.max(2, iw / 2), iy0 + Math.max(2, ih / 2), JewelryPalette.ALPHA_MASK | stops[3]);
        } else {
            g.fill(ix0, iy0, ix0 + iw, iy0 + ih, JewelryPalette.ALPHA_MASK | stops[2]);
            g.fill(ix0, iy0 + ih - 1, ix0 + iw, iy0 + ih, JewelryPalette.ALPHA_MASK | stops[1]);
            g.fill(ix0 + iw - 1, iy0, ix0 + iw, iy0 + ih, JewelryPalette.ALPHA_MASK | stops[1]);
            g.fill(ix0, iy0, ix0 + iw - 1, iy0 + 1, JewelryPalette.ALPHA_MASK | stops[3]);
            g.fill(ix0, iy0, ix0 + 1, iy0 + ih - 1, JewelryPalette.ALPHA_MASK | stops[3]);
            if (polish && iw >= 4 && ih >= 4) {
                g.fill(ix0 + 1, iy0 + 1, ix0 + 3, iy0 + 3, JewelryPalette.ALPHA_MASK | stops[4]);
            }
        }
    }

    /** Builds a representative finished jewelry ItemStack for illustrated design lists, live folio previews, and handbook cards. */
    public static ItemStack previewStack(JewelryDefinitions defs, JewelryDesignRecipe design,
                                         @Nullable MetalRef metalOverride,
                                         @Nullable GemData stoneOverride,
                                         @Nullable ResourceLocation gemFamilyOverride,
                                         @Nullable ResourceLocation finishOverride) {
        MetalRef metal = metalOverride != null ? metalOverride : JewelryFactory.metal(defs, DEFAULT_GOLD);
        GemData stone = stoneOverride != null && design.accepts(stoneOverride) ? stoneOverride : null;
        if (stone == null) {
            GemDefinition gemDef = null;
            if (gemFamilyOverride != null && design.allowsGem(gemFamilyOverride)) {
                gemDef = defs.gem(gemFamilyOverride);
            }
            if (gemDef == null && !design.allowedGems().isEmpty()) {
                for (ResourceLocation gid : design.allowedGems()) {
                    gemDef = defs.gem(gid);
                    if (gemDef != null) break;
                }
            }
            if (gemDef == null) {
                int pick = Math.floorMod(design.getId().getPath().hashCode(), SIGNATURE_GEMS.length);
                for (int k = 0; k < SIGNATURE_GEMS.length && gemDef == null; k++) {
                    ResourceLocation candidate = ImmersiveJewelry.id(SIGNATURE_GEMS[(pick + k) % SIGNATURE_GEMS.length]);
                    if (design.allowsGem(candidate)) gemDef = defs.gem(candidate);
                }
            }
            if (gemDef == null && !defs.gems().isEmpty()) {
                gemDef = defs.gems().iterator().next();
            }
            if (gemDef != null) {
                CutDefinition cutDef = null;
                for (CutDefinition c : defs.cutsFor(gemDef)) {
                    if (design.allowsCut(c.id())) {
                        cutDef = c;
                        if (gemDef.favors(c.id())) break;
                    }
                }
                if (cutDef == null && !defs.cuts().isEmpty()) {
                    cutDef = defs.cuts().iterator().next();
                }
                if (cutDef != null) {
                    stone = JewelryFactory.sampleCut(gemDef, cutDef, 0.88F);
                }
            }
        }
        ResourceLocation finish = finishOverride != null && design.allowsFinish(finishOverride) ? finishOverride : null;
        if (finish == null) {
            for (FinishDefinition f : defs.finishes()) {
                if (design.allowsFinish(f.id())) {
                    finish = f.id();
                    break;
                }
            }
        }
        if (finish == null) finish = ImmersiveJewelry.id("polished");
        List<GemData> gems = new ArrayList<>(design.stones());
        if (stone != null) {
            for (int i = 0; i < design.stones(); i++) gems.add(stone);
        }
        return JewelryFactory.jewelry(design.form(), metal, gems, design.getId(), finish, 0.85F, 0.88F, null);
    }

    /** A workshop scroll bar: recessed track and brass scroller thumb. */
    public static void scrollbar(GuiGraphics g, int x, int y, int h, float position, boolean enabled) {
        inset(g, x, y, SCROLLBAR_WIDTH, h);
        int travel = Math.max(0, h - 17);
        int thumb = y + 1 + Math.round(travel * Math.max(0F, Math.min(1F, position)));
        g.blit(HUD, x + 1, thumb, enabled ? 68 : 80, 40, 12, 15, HUD_TEX_SIZE, HUD_TEX_SIZE);
    }

    /** True when (mx, my) is on a scroll bar drawn with {@link #scrollbar}. */
    public static boolean onScrollbar(double mx, double my, int x, int y, int h) {
        return mx >= x && mx < x + SCROLLBAR_WIDTH && my >= y && my < y + h;
    }

    /** The scroll offset (0..max) for a pointer at {@code my} on a scroll bar drawn with {@link #scrollbar}. */
    public static int scrollAt(double my, int y, int h, int max) {
        int travel = Math.max(1, h - 17);
        float position = (float) ((my - y - 8.5) / travel);
        return Math.max(0, Math.min(max, Math.round(position * max)));
    }

    /** A workshop-style bar: recessed track, flat fill and a top sheen. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float fraction, int color) {
        inset(g, x - 1, y - 1, w + 2, h + 2);
        g.fill(x, y, x + w, y + h, TRACK);
        int filled = Math.round(w * Math.max(0F, Math.min(1F, fraction)));
        if (filled > 0) {
            g.fill(x, y, x + filled, y + h, color);
            if (h > 2) g.fill(x, y, x + filled, y + 1, JewelryPalette.UI_HIGHLIGHT_OVERLAY);
        }
    }

    /** A thin separating rule in the parchment's own shading. */
    public static void rule(GuiGraphics g, int x, int y, int width) {
        g.fill(x, y, x + width, y + 1, JewelryPalette.UI_RULE_DARK);
        g.fill(x, y + 1, x + width, y + 2, JewelryPalette.UI_RULE_LIGHT);
    }

    /** Vertical separating rule in parchment shading. */
    public static void verticalRule(GuiGraphics g, int x, int y, int height) {
        g.fill(x, y, x + 1, y + height, JewelryPalette.UI_RULE_DARK);
        g.fill(x + 1, y, x + 2, y + height, JewelryPalette.UI_RULE_LIGHT);
    }

    /** The left half of the vanilla book: a cream page with its leather edge (192 x 192). */
    public static void bookPage(GuiGraphics g, int x, int y) {
        g.blit(BOOK, x, y, 0, 0, BOOK_WIDTH, BOOK_HEIGHT);
    }

    public static Button button(int x, int y, int width, int height, Component label, Button.OnPress onPress) {
        return Button.builder(label, onPress).bounds(x, y, width, height).build();
    }

    /** The text cut to {@code width} with an ellipsis; the full text belongs in a tooltip. */
    public static String clipped(Font font, Component text, int width) {
        if (font.width(text) <= width) return text.getString();
        return font.plainSubstrByWidth(text.getString(), Math.max(0, width - font.width("..."))) + "...";
    }

    public static boolean isClipped(Font font, Component text, int width) {
        return font.width(text) > width;
    }

    /** Wrapped text, at most {@code maxLines} lines; returns the number of lines drawn. */
    public static int wrapped(GuiGraphics g, Font font, Component text, int x, int y, int width, int color, int maxLines) {
        List<FormattedCharSequence> lines = font.split(text, width);
        int n = Math.min(lines.size(), Math.max(0, maxLines));
        for (int i = 0; i < n; i++) g.drawString(font, lines.get(i), x, y + i * 10, color, false);
        return n;
    }

    /** Centred wrapped text, at most {@code maxLines} lines; returns the number of lines drawn. */
    public static int wrappedCentered(GuiGraphics g, Font font, Component text, int centerX, int y, int width, int color, int maxLines) {
        List<FormattedCharSequence> lines = font.split(text, width);
        int n = Math.min(lines.size(), Math.max(0, maxLines));
        for (int i = 0; i < n; i++) {
            g.drawString(font, lines.get(i), centerX - font.width(lines.get(i)) / 2, y + i * 10, color, false);
        }
        return n;
    }

    public static void centered(GuiGraphics g, Font font, Component text, int centerX, int y, int color) {
        g.drawString(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    private VanillaGui() {}
}
