package com.otectus.immersivejewelry.client;

import java.awt.Color;
import java.util.LinkedHashMap;
import java.util.Map;

/** Cache only seed-dependent immutable values. Damage, finishes and config are applied after lookup. */
public final class MaterialRamp {
    static final int NEUTRAL = 0xB8C4CC;
    static final int FALLBACK = 0xB8BCC0;
    private static final Map<Integer,int[]> SEEDS = new LinkedHashMap<>(32, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Integer,int[]> e) { return size() > 256; }
    };

    public static int[] of(int seed) {
        return SEEDS.computeIfAbsent(seed, MaterialRamp::resolve).clone();
    }

    static void clear() { SEEDS.clear(); }

    private static int[] resolve(int seed) {
        return switch (seed) {
            case 0xC9D0D4 -> new int[]{0x36373F, 0x585858, 0x828282, 0xA8A8A8, 0xD8D8D8};
            case 0xF2C541 -> new int[]{0x752802, 0xB26411, 0xE9B115, 0xFAD64A, 0xFFFDE0};
            case 0xD98656 -> new int[]{0x6D3421, 0x9C4529, 0xC15A36, 0xE77C56, 0xFBC3B6};
            case 0x4E434C -> new int[]{0x271C1D, 0x31292A, 0x4C4143, 0x5A575A, 0x737173};
            case 0x6FE3E1 -> new int[]{0x145E53, 0x1C919A, 0x20C5B5, 0x4AEDD9, 0xD5FFF6};
            case 0x2EBD63 -> new int[]{0x002D00, 0x007B18, 0x00AA2C, 0x41F384, 0xAFFDCD};
            case 0xA36AD8 -> new int[]{0x54398A, 0x6F4FAB, 0x8D6ACC, 0xCFA0F3, 0xFECBE6};
            case 0x2B4EB0 -> new int[]{0x052463, 0x1A3D8F, 0x1C53A8, 0x5A82E2, 0x7497EA};
            case 0xEFE6DA -> new int[]{0x6F5D5A, 0x897B73, 0xB3A091, 0xD4CABA, 0xF7F5F2};
            case 0xD4213E -> new int[]{0x54152C, 0x941C3B, 0xD4213E, 0xF56061, 0xFF9FB0};
            case 0x2A55CF -> new int[]{0x152858, 0x213D93, 0x2A55CF, 0x6789F0, 0xAFC6FF};
            case 0xF0A332 -> new int[]{0x743623, 0xAF5D23, 0xF0A332, 0xF5C457, 0xFFE0A0};
            case 0x3B3143 -> new int[]{0x201D2D, 0x302637, 0x3B3143, 0x635473, 0x9A88B0};
            default -> shifted(seed);
        };
    }

    private static int[] shifted(int rgb) {
        float[] hsv = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        float s = hsv[1], v = Math.max(.18F, Math.min(.94F, hsv[2]));
        float h = s < .08F ? 215 : hsv[0] * 360;
        float cap = s < .08F ? .12F : 1;
        int d = h >= 60 && h < 240 ? 1 : -1;
        int[] out = {stop(h+16*d,Math.min(cap,s+.14F),.34F*v), stop(h+8*d,Math.min(cap,s+.07F),.65F*v),
                stop(h,s,v), stop(h-5*d,.82F*s,v+.48F*(1-v)), stop(h-10*d,.42F*s,v+.9F*(1-v))};
        for (int i = 1; i < 5; i++) {
            float min = luma(out[i-1]) + (i == 1 ? 8 : 1);
            while (luma(out[i]) < min && out[i] != 0xFFFFFF) {
                int c = out[i];
                out[i] = Math.min(255, (c>>16)+1)<<16 | Math.min(255, (c>>8 & 255)+1)<<8 | Math.min(255, (c&255)+1);
            }
        }
        return out;
    }

    private static float luma(int c) {
        return .2126F*(c>>16) + .7152F*(c>>8 & 255) + .0722F*(c&255);
    }

    private static int stop(float h, float s, float v) {
        return Color.HSBtoRGB(h/360, s, v) & 0xFFFFFF;
    }

    private MaterialRamp() {}
}
