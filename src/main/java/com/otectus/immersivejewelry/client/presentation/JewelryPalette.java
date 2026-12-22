package com.otectus.immersivejewelry.client.presentation;

/**
 * Workshop materials shared with the 1.4.1 tile exporter.
 * Decoupled from the workstation scene engine so any renderer, painter, rig, or UI layer
 * can share the exact same walnut, slate, wrought iron, tool steel, brass, copper, baize felt,
 * oiled leather, parchment, coolant water, abrasive lap, and spark/glint ramps.
 */
public final class JewelryPalette {
    public static final int[] WALNUT = {0xFF49301E, 0xFF634328, 0xFF795532, 0xFF8C673C, 0xFFA98150};
    public static final int[] SLATE = {0xFF353341, 0xFF444351, 0xFF565866, 0xFF717481, 0xFF9397A5};
    public static final int[] WROUGHT_IRON = {0xFF2C2C36, 0xFF40414B, 0xFF565865, 0xFF73788A, 0xFF9297A6};
    public static final int[] TOOL_STEEL = {0xFF343440, 0xFF565761, 0xFF90949C, 0xFFC1C5CB, 0xFFF3FAFF};
    public static final int[] BRASS = {0xFF68431F, 0xFF92602B, 0xFFBD893B, 0xFFDFB85E, 0xFFF3D989};
    public static final int[] COPPER = {0xFF854C37, 0xFFAC5B3C, 0xFFC15A36, 0xFFE77C56, 0xFFFBC3B6};
    public static final int[] FELT = {0xFF112725, 0xFF193E35, 0xFF225343, 0xFF326954, 0xFF638E69};
    public static final int[] LEATHER = {0xFF48231F, 0xFF6D3021, 0xFF94462C, 0xFFB45D35, 0xFFE59055};
    public static final int[] PARCHMENT = {0xFF6F5D5A, 0xFF897B73, 0xFFB3A091, 0xFFD4CABA, 0xFFF7F5F2};
    public static final int COOLANT_EDGE = 0xFF4D8A9E;
    public static final int COOLANT_BODY = 0xFF78B8C8;
    public static final int COOLANT_GLINT = 0xFFE6F7FA;
    public static final int[] EMERY = {0xFF3A3230, 0xFF544945, 0xFF70625C, 0xFF8F7E76};
    public static final int[] DIAMOND_LAP = {0xFF5A6573, 0xFF7A8899, 0xFFA2B1C2, 0xFFCFDCE8};
    public static final int[] SPARK = {0xFFFFFDF4, 0xFFFFE98A, 0xFFFFB534, 0xFFB8F2FF};
    public static final int LINE = 0xFF17131A;

    public static final int WHITE = 0xFFFFFFFF;
    public static final int RGB_MASK = 0xFFFFFF;
    public static final int ALPHA_MASK = 0xFF000000;

    public static final int SANDSTONE_LAP_RGB = rgb(PARCHMENT[1]);
    public static final int EMERY_LAP_RGB = rgb(EMERY[3]);
    public static final int DIAMOND_EDGE = 0xFF4AEDD9;
    public static final int DIAMOND_LAP_RGB = rgb(DIAMOND_LAP[3]);
    public static final int FALLBACK_METAL_RGB = rgb(TOOL_STEEL[3]);
    public static final int FALLBACK_GEM_RGB = rgb(TOOL_STEEL[4]);
    public static final int DAMAGED_GEM_MIX_RGB = rgb(SLATE[3]);

    public static final int ROUGH_SKIN_MIX = SLATE[2];
    public static final int CHIP_DARK_MIX = WROUGHT_IRON[1];
    public static final int SCRATCH_MIX = SLATE[3];
    public static final int WEAR_MIX = SLATE[1];

    public static final int GLINT_HIGHLIGHT = SPARK[0];
    public static final int FACET_HIGHLIGHT = SPARK[1];
    public static final int FOCUS_BRASS = BRASS[3];
    public static final int FOCUS_HIGH_CONTRAST = SPARK[1];

    public static final int PRONG_OVERBENT_MIX = COPPER[1];
    public static final int WAX_SEAT = LEATHER[1];

    public static final int COOLANT_WATER = withAlpha(COOLANT_BODY, 0x98);
    public static final int COOLANT_RIPPLE = withAlpha(COOLANT_GLINT, 0xA8);
    public static final int LOUPE_GLASS = 0x229BCDD2;
    public static final int LOUPE_GLINT = 0xB8F5FFFF;
    public static final int JAR_GLASS = withAlpha(COOLANT_GLINT, 0x38);

    public static final int SLURRY_PARTICLE = withAlpha(SLATE[3], 0xC0);
    public static final int FLECK_PARTICLE = withAlpha(PARCHMENT[2], 0xD0);
    public static final int MIST_PARTICLE = withAlpha(COOLANT_BODY, 0xD8);
    public static final int METAL_SPARK_RGB = rgb(SPARK[1]);

    public static final int GUIDE_GOLD = withAlpha(BRASS[3], 0xB0);
    public static final int GUIDE_HIGH_CONTRAST = withAlpha(SPARK[1], 0xC8);
    public static final int GUIDE_BENCH = withAlpha(BRASS[3], 0x90);
    public static final int GUIDE_BENCH_HC = withAlpha(SPARK[1], 0xC0);
    public static final int SHADOW_DECAL = withAlpha(LINE, 0xFF);

    public static final int BENCH_LAMP_SHADE = FELT[2];
    public static final int BENCH_LAMP_BULB = SPARK[1];
    public static final int JAR_CORK = LEATHER[2];
    public static final int FOLIO_PAGE = PARCHMENT[3];
    public static final int FOLIO_COVER = LEATHER[1];
    public static final int POUCH_TIE = WALNUT[0];

    public static final int METAL_RAW_MIX = SLATE[3];
    public static final int METAL_WEAR_TINT = SLATE[1];
    public static final int PRONG_TARGET = SPARK[0];
    public static final int PRONG_TARGET_HC = SPARK[1];
    public static final int PRONG_OVERBENT = COPPER[1];
    public static final int BEZEL_OPEN_RIM = PARCHMENT[4];
    public static final int BEZEL_OPEN_RIM_HC = WHITE;

    public static final int BRISTLE_LIGHT = WALNUT[2];
    public static final int BRISTLE_DARK = WALNUT[0];
    public static final int CLOTH_PAD = PARCHMENT[3];
    public static final int CLOTH_SHADOW = PARCHMENT[1];

    public static final int PIP_BASE = SLATE[1];
    public static final int PIP_SILVER = TOOL_STEEL[3];
    public static final int PIP_GOLD = BRASS[3];
    public static final int PIP_MASTERWORK = SPARK[3];

    public static final int WORK_BENCH_PATINA = withAlpha(SLATE[1], 0xC0);
    public static final int WORK_BENCH_CLOTH = withAlpha(PARCHMENT[3], 0xC0);
    public static final int WORK_BENCH_GLINT = SPARK[1];
    public static final int WORK_BENCH_CHIP = TOOL_STEEL[4];

    public static final int COUNT_TEXT = WHITE;
    public static final int COUNT_BG = withAlpha(LINE, 0x40);

    public static final int UI_INK = LINE;
    public static final int UI_INK_MUTED = WALNUT[1];
    public static final int UI_PARCHMENT_LIGHT = PARCHMENT[3];
    public static final int UI_BRASS_ACCENT = BRASS[3];

    public static final int UI_PANEL_BG = PARCHMENT[3];
    public static final int UI_PANEL_BORDER = WALNUT[1];
    public static final int UI_ROW_SELECTED = withAlpha(BRASS[3], 0x58);
    public static final int UI_ROW_SELECTED_HC = BRASS[1];
    public static final int UI_DISPLAY_BG = WROUGHT_IRON[0];
    public static final int UI_DISPLAY_TEXT = PARCHMENT[3];
    public static final int UI_DISPLAY_TEXT_DIM = PARCHMENT[1];
    public static final int UI_TRACK = WALNUT[0];
    public static final int UI_RULE_DARK = PARCHMENT[0];
    public static final int UI_RULE_LIGHT = PARCHMENT[4];
    public static final int UI_INSET_BG = PARCHMENT[2];
    public static final int UI_INSET_SHADOW = WALNUT[1];
    public static final int UI_INSET_HIGHLIGHT = PARCHMENT[4];
    public static final int UI_DISABLED_TEXT = SLATE[1];
    public static final int UI_HC_BG = withAlpha(LINE, 0xF0);
    public static final int UI_HC_BUTTON = WROUGHT_IRON[1];
    public static final int UI_HC_BUTTON_HOVER = BRASS[1];
    public static final int UI_HC_TEXT = WHITE;
    public static final int UI_ACCENT_HEADER = WALNUT[0];
    public static final int UI_SCHEMATIC_BG = FELT[0];
    public static final int UI_SCHEMATIC_METAL = BRASS[2];
    public static final int UI_SCHEMATIC_BEZEL = BRASS[4];
    public static final int UI_SCHEMATIC_PRONG = COOLANT_GLINT;
    public static final int UI_NOTICE_FAIL = COPPER[3];
    public static final int UI_NOTICE_FAIL_CB = BRASS[3];
    public static final int UI_INVENTORY_RING_GEM = COPPER[3];
    public static final int UI_SWATCH_BORDER = WALNUT[0];
    public static final int UI_HIGHLIGHT_OVERLAY = withAlpha(PARCHMENT[4], 0x60);
    public static final int UI_SLOT_HOVER = withAlpha(BRASS[4], 0x68);
    public static final int UI_PRIMARY_TEXT = PARCHMENT[4];
    public static final int UI_PRIMARY_TEXT_HOVER = SPARK[0];
    public static final int UI_PILL_TEXT = PARCHMENT[4];
    public static final int UI_PILL_DIM = PARCHMENT[2];
    public static final int UI_STATUS_OK = FELT[1];
    public static final int UI_STATUS_WARN = COPPER[1];
    public static final int UI_TOOLTIP_BG = withAlpha(WALNUT[0], 0xF2);
    public static final int UI_TOOLTIP_BORDER_TOP = BRASS[2];
    public static final int UI_TOOLTIP_BORDER_BOTTOM = WALNUT[2];

    public static int rgb(int argb) {
        return argb & RGB_MASK;
    }

    public static int withAlpha(int argb, int alpha) {
        return ((alpha & 0xFF) << 24) | (argb & RGB_MASK);
    }

    private JewelryPalette() {}
}
