package com.otectus.immersivejewelry.client.workstation.render;

import com.otectus.immersivejewelry.api.gem.GemDamage;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.util.Mth;
import org.joml.Vector3f;


/**
 * Draws a stone's {@link Polyhedron}: the rough skin matte and dull, ground regions in the gem's colour with
 * directional top-left planar contrast and specular flashes on completed facets, broad stepped highlights on domes.
 * Opaque by default; see-through only with the client's gem-translucency option, so it reads without shaders.
 */
public final class GemRenderer {
    private static final Vector3f LIGHT_DIR = new Vector3f(-0.45F, 0.78F, -0.43F).normalize();

    public static int damageMask(GemDamage damage) {
        return switch (damage) {
            case CHIPPED -> 1;
            case FRACTURED -> 5;
            default -> 0;
        };
    }

    public static Regions damage(GemDamage damage) {
        if (damage == GemDamage.NONE) return Regions.NONE;
        return new Regions() {
            @Override public float scratch(int region) { return damage == GemDamage.SCRATCHED ? 0.18F : 0.08F; }
        };
    }

    /** How each region looks: its brightness boost (a passing glint), scratch and whether it is in its window. */
    public interface Regions {
        Regions NONE = new Regions() {};

        default float glint(int region) { return 0F; }
        default float scratch(int region) { return 0F; }
        default boolean inWindow(int region) { return false; }
        default boolean over(int region) { return false; }
        default boolean highlighted(int region) { return false; }
    }

    /**
     * @param size     girdle radius in pixels
     * @param color    the gem's colour (RGB)
     * @param opaque   the gem is opaque by nature (onyx, lapis): never see-through
     * @param smooth   broad dome planes (cabochon)
     * @param sparkle  0..1 extra brightness of worked faces (cut quality)
     */
    public static void draw(Geo geo, Polyhedron shape, float size, int[] color, boolean opaque, boolean smooth, float sparkle, Regions regions) {
        boolean see = !opaque && ClientConfig.get(ClientConfig.GEM_TRANSLUCENCY);
        if (see) geo.glass();
        else geo.plain();
        int alpha = see ? 0xD8 : 0xFF;
        float sparkleScale = (float) ClientConfig.get(ClientConfig.GEM_SPARKLE_INTENSITY);
        int[] tints = new int[shape.faces().size()];
        float flash = ClientConfig.get(ClientConfig.REDUCED_MOTION) ? 0F : sparkleScale;
        for (int i = 0; i < tints.length; i++) {
            tints[i] = faceColor(shape.faces().get(i), color, smooth, sparkle * sparkleScale, regions, flash);
        }
        // Ink belongs to the silhouette of the three-dimensional shell, never a second enlarged mesh.
        geo.pose().pushPose();
        try {
            geo.pose().scale(size, size, size);
            Geo.Pixels batch = geo.new Pixels();
            Vector3f eye = batch.eye();
            int[] drawing = new int[5];
            for (int k = 0; k < 5; k++) drawing[k] = Geo.opaque(color[k]);
            // Avoid shading the item's darkest stop a second time under Minecraft's directional light.
            drawing[0] = Geo.mix(drawing[0], drawing[2], .35F);
            drawing[1] = Geo.mix(drawing[1], drawing[2], .18F);
            if (sparkleScale <= 0) drawing[4] = drawing[2];
            for (var pixel : shape.pixels().tiles) {
                if (pixel.normal().dot(eye) <= 0) continue;
                int tag = shape.faces().get(pixel.face()).tag();
                int tint = drawing[pixel.stop()];
                if (tag == Polyhedron.CHIP) tint = drawing[0];
                else if (tag >= 0) {
                    float feedback = regions.highlighted(tag) || regions.inWindow(tag) || regions.over(tag) ? .68F : .18F;
                    tint = Geo.mix(tint, tints[pixel.face()], feedback);
                    if (regions.glint(tag) * flash > .1F) tint = drawing[4];
                } else if (tag == Polyhedron.ROUGH) tint = Geo.mix(tint, tints[pixel.face()], .16F);
                batch.face(pixel.a(), pixel.b(), pixel.c(), pixel.d(), pixel.normal(), Geo.argb(alpha, tint));
            }
        } finally {
            geo.pose().popPose();
            geo.plain();
        }
    }

    private static int faceColor(Polyhedron.Face face, int[] stops, boolean dome, float sparkle,
                                 Regions regions, float glintScale) {
        int tag = face.tag();
        float light = face.normal().dot(LIGHT_DIR);
        if (tag == Polyhedron.ROUGH) return Geo.mix(Geo.opaque(stops[light > .35F ? 2 : 1]), JewelryPalette.ROUGH_SKIN_MIX, .28F);
        if (tag == Polyhedron.CHIP) return Geo.opaque(stops[0]);
        if (tag == Polyhedron.PAVILION) return Geo.opaque(stops[light > .3F ? 1 : 0]);
        if (tag == Polyhedron.GIRDLE) return Geo.opaque(stops[light > .5F ? 3 : 1]);
        if (tag == Polyhedron.TABLE) return Geo.opaque(stops[3]);
        int plane = light < -.35F ? 0 : light < .12F ? 1 : light < (dome ? .6F : .48F) ? 2 : 3;
        if (light > .88F && sparkle > .3F) plane = 4;
        if (regions.inWindow(tag)) plane = Math.max(3, plane);
        if (regions.over(tag)) plane = Math.max(0, plane - 1);
        int c = Geo.opaque(stops[plane]);
        float scratch = Mth.clamp(regions.scratch(tag) * 1.5F, 0F, .6F);
        if (scratch > 0F) c = Geo.mix(c, JewelryPalette.SCRATCH_MIX, scratch);
        if (regions.glint(tag) * glintScale > .1F) c = Geo.opaque(stops[4]);
        if (regions.highlighted(tag)) c = Geo.mix(c, JewelryPalette.FACET_HIGHLIGHT, .28F);
        return c;
    }

    /** Trace the selected cut on the live crown and base, including when the entire target is inside the rough. */
    static void guide(Geo geo, Polyhedron live, GemGeometry.Profile cut, float size, int argb) {
        String mask = ItemPixels.gem(cut);
        float pitch = PixelStone.STEP * size;
        float width = pitch * .18F;
        geo.glass();
        for (var tile : live.pixels().tiles) {
            if (tile.normal().y == 0) continue;
            float x = tile.a().x * size;
            float z = Math.min(tile.a().z, tile.c().z) * size;
            int i = Math.round(x/pitch + 7.5F) + 16*Math.round(z/pitch + 7.5F);
            if (mask.charAt(i) != '0') continue;
            // All item silhouettes have a transparent margin. Offset the inlay by a fraction of a cell.
            float y = tile.a().y*size + tile.normal().y*width;
            if (mask.charAt(i-1) == '.') geo.box(x,y-width/2,z,x+width,y+width/2,z+pitch,argb);
            if (mask.charAt(i+1) == '.') geo.box(x+pitch-width,y-width/2,z,x+pitch,y+width/2,z+pitch,argb);
            float left = mask.charAt(i-1) == '.' ? x+width : x;
            float right = mask.charAt(i+1) == '.' ? x+pitch-width : x+pitch;
            if (mask.charAt(i-16) == '.') geo.box(left,y-width/2,z,right,y+width/2,z+width,argb);
            if (mask.charAt(i+16) == '.') geo.box(left,y-width/2,z+pitch-width,right,y+width/2,z+pitch,argb);
        }
        geo.plain();
    }

    private GemRenderer() {}
}
