package com.otectus.immersivejewelry.client.workstation.render;

import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.recipe.SettingStyle;
import com.otectus.immersivejewelry.workstation.sim.SurfaceParams;
import com.otectus.immersivejewelry.workstation.sim.SurfaceSim;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Draws a piece of jewelry face-on in its own pixels (+x right, +y up, +z towards the worker): the frame body of its
 * form, each socket's cup with prongs or a bezel rim shaped by their closure, and the stones. The surface is drawn per
 * finishing cell, so a polish follows the cloth, a burnish follows the passes and a patina darkens the recesses before
 * the high points are wiped bright. The same surface parameters map a pointer to a cell ({@link #surfaceAt}).
 */
public final class FrameRenderer {

    /** The main surface of a body: centre, angular range (radians, counter-clockwise from +x), radial range, thickness. */
    public record Surface(float cx, float cy, float a0, float a1, float rIn, float rOut, float thickness, float sx, float sy) {
        boolean full() {
            return a1 - a0 >= Mth.TWO_PI - 1.0E-3F;
        }
    }

    public static Surface surface(DesignLayout.Body body) {
        return switch (body) {
            case RING -> new Surface(0F, 0F, 0F, Mth.TWO_PI, 3.3F, 4.4F, 1.2F, 1F, 1F);
            case PENDANT, HALO -> new Surface(0F, -0.6F, 0F, Mth.TWO_PI, 0F, 3.3F, 0.5F, 1F, 1F);
            case LOCKET -> new Surface(0F, -0.6F, 0F, Mth.TWO_PI, 0F, 3.2F, 0.6F, 0.86F, 1.12F);
            case CUFF -> new Surface(0F, 1.8F, 210F * Mth.DEG_TO_RAD, 330F * Mth.DEG_TO_RAD, 3.0F, 4.7F, 1.0F, 1F, 1F);
            case LINKS -> new Surface(0F, 2.0F, 198F * Mth.DEG_TO_RAD, 342F * Mth.DEG_TO_RAD, 3.5F, 4.6F, 0.7F, 1F, 1F);
            case CIRCLET -> new Surface(0F, -0.4F, 18F * Mth.DEG_TO_RAD, 162F * Mth.DEG_TO_RAD, 4.1F, 4.8F, 0.7F, 1F, 1F);
            case DIADEM -> new Surface(0F, -0.6F, 15F * Mth.DEG_TO_RAD, 165F * Mth.DEG_TO_RAD, 3.8F, 4.6F, 0.8F, 1F, 1F);
        };
    }

    /** Mount the whole basket on the front of the metal. A thick band must not cut across the crown. */
    public static float settingDepth(DesignLayout.Body body) {
        return surface(body).thickness() * .5F;
    }

    /** The finishing cell coordinates (u, v in 0..1) of a point of the piece's front, or null when it is off the surface. */
    @Nullable
    public static float[] surfaceAt(DesignLayout.Body body, float x, float y) {
        Surface s = surface(body);
        float dx = (x - s.cx()) / s.sx();
        float dy = (y - s.cy()) / s.sy();
        float r = Mth.sqrt(dx * dx + dy * dy);
        float margin = 0.6F;
        if (r < s.rIn() - margin || r > s.rOut() + margin) return null;
        float a = (float) Math.atan2(dy, dx);
        if (a < 0F) a += Mth.TWO_PI;
        float u;
        if (s.full()) {
            u = a / Mth.TWO_PI;
        } else {
            float span = s.a1() - s.a0();
            float rel = a - s.a0();
            if (rel < -0.3F) rel += Mth.TWO_PI;
            if (rel < -0.25F || rel > span + 0.25F) return null;
            u = Mth.clamp(rel / span, 0F, 0.9999F);
        }
        float v = Mth.clamp((r - s.rIn()) / Math.max(0.1F, s.rOut() - s.rIn()), 0F, 1F);
        return new float[]{u, v};
    }

    // ------------------------------------------------------------------------------------------------ colours

    /** How the metal looks: raw matte hammered until a finish or burnish/polish sweeps over it. */
    public record Look(int metal, int recess, int highlight, @Nullable SurfaceSim surface, @Nullable SurfaceParams.Mode finished, float wear) {

        int colorAt(float u, float v) {
            int base = JewelryPalette.ALPHA_MASK | metal;
            int bright = JewelryPalette.ALPHA_MASK | highlight;
            int dark = JewelryPalette.ALPHA_MASK | recess;
            int cell = Mth.clamp((int) (u * SurfaceParams.U), 0, SurfaceParams.U - 1) * SurfaceParams.V
                    + Mth.clamp((int) (v * SurfaceParams.V), 0, SurfaceParams.V - 1);
            int raw = Geo.mix(base, dark, .35F);
            // Top-left studio directional sheen across the ring/pendant arc (u~0.125 is upper-left in scene)
            float angle = u * Mth.TWO_PI;
            float spec = Mth.clamp(0.5F + 0.5F * (Mth.cos(angle) * 0.65F + Mth.sin(angle) * 0.76F), 0F, 1F);
            float glint = spec < .4F ? 0F : spec < .85F ? .35F : 1F;
            int c;
            if (surface != null) {
                SurfaceParams p = surface.params();
                float cover = surface.cover(cell);
                int polished = Geo.mix(Geo.mix(base, bright, 0.28F + 0.34F * glint), JewelryPalette.GLINT_HIGHLIGHT, glint * 0.16F);
                int burnished = Geo.mix(base, bright, 0.16F + 0.2F * spec);
                c = switch (p.mode()) {
                    case POLISH -> Geo.mix(raw, polished, cover);
                    case BURNISH -> Geo.mix(raw, burnished, cover);
                    case PATINA -> surface.phase() == 0 ? Geo.mix(raw, dark, cover)
                            : p.high()[cell] ? Geo.mix(dark, Geo.mix(base, bright, 0.28F + 0.22F * glint), cover) : dark;
                    case REPAIR -> p.target()[cell] ? Geo.mix(Geo.scale(raw, 0.62F), Geo.mix(base, bright, 0.18F + 0.14F * spec), cover)
                            : Geo.mix(base, bright, 0.18F);
                };
            } else if (finished != null) {
                boolean high = v < 0.17F || v > 0.83F || cell % 4 == 0;
                int polished = Geo.mix(Geo.mix(base, bright, (high ? 0.36F : 0.24F) + 0.28F * glint), JewelryPalette.GLINT_HIGHLIGHT, glint * 0.16F);
                c = switch (finished) {
                    case POLISH -> polished;
                    case BURNISH -> Geo.mix(base, bright, (high ? 0.24F : 0.15F) + 0.14F * spec);
                    case PATINA -> high ? Geo.mix(base, bright, 0.32F + 0.18F * spec) : dark;
                    case REPAIR -> Geo.scale(base, 0.92F + 0.1F * spec);
                };
            } else {
                c = raw;
            }
            if (wear > 0F) c = Geo.mix(c, JewelryPalette.METAL_WEAR_TINT, Mth.clamp(wear, 0F, 0.5F));
            return c;
        }
    }

    // ------------------------------------------------------------------------------------------------ bodies

    public static void body(Geo geo, DesignLayout layout, Look look) {
        geo.plain();
        Surface s = surface(layout.body());
        itemBody(geo, layout.body(), look);
        // The sprite already supplies the head, shoulders, chain and crest. Keep the relief on its face.
        float front = settingDepth(layout.body());
        switch (layout.body()) {
            case PENDANT, LOCKET, HALO -> {
                // A short flat bail joins the last links of the chain to the plate.
                float y = layout.body() == DesignLayout.Body.LOCKET ? 1.47F : 1.12F;
                geo.centred(0, y, front + .06F, .46F, .26F, .06F, look.colorAt(.25F,.9F));
                geo.centred(-.15F, y, front + .14F, .12F, .26F, .02F, look.colorAt(.25F,1F));
                if (layout.body() == DesignLayout.Body.HALO) {
                    var c = layout.socket(0);
                    rim(geo, c.x(), c.y(), c.radius() + .16F, c.radius() + .46F, .26F, look, s);
                }
                if (layout.body() == DesignLayout.Body.LOCKET) {
                    // Recessed hinge leaves and a clasp follow the two sides of the oval.
                    for (int side : new int[]{-1,1}) {
                        geo.centred(side * 2.56F, -.72F, 0, .20F, .50F, .34F, look.colorAt(side < 0 ? .5F : 0F,.86F));
                        geo.centred(side * 2.56F, -.72F, .37F, .20F, .10F, .03F, look.colorAt(.25F,.9F));
                    }
                }
            }
            case RING, CUFF, LINKS, CIRCLET, DIADEM -> { /* Relief is cut into the metal cells below. */ }
        }
    }

    /** Posts meet the central row of the same circular strip used by the pixel stamp. */
    static float supportY(Surface band, float x, boolean lower) {
        float radius = (band.rIn() + band.rOut()) * .5F;
        return band.cy() + (lower ? -1 : 1) * Mth.sqrt(Math.max(0, radius*radius-x*x));
    }

    private interface CellColor {
        int at(float u, float v);
    }

    // Cached geometry contains coordinates only. Every draw still reads the live surface cell.
    private record MetalPixel(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f normal,
                              float u, float v, int shade) {}

    private record Stamp(Surface surface, float thickness) {}
    private static final java.util.Map<Stamp, MetalPixel[]> STAMPS =
            new java.util.LinkedHashMap<>(32, .75F, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<Stamp, MetalPixel[]> e) {
                    return size() > 128;
                }
            };

    private static float angle(Surface s, float x, float y) {
        // Normalize atan2 before unwrapping the angle relative to the finishing arc.
        float a = (float) Math.atan2(y, x);
        if (a < 0) a += Mth.TWO_PI;
        return a < s.a0() ? a + Mth.TWO_PI : a;
    }

    private static boolean inside(Surface s, float x, float y) {
        float r2 = x*x+y*y;
        if (r2 > s.rOut()*s.rOut() || r2 < s.rIn()*s.rIn()) return false;
        if (s.full()) return true;
        float a = angle(s,x,y);
        return a >= s.a0() && a <= s.a1();
    }

    private static MetalPixel[] stamp(Stamp key) {
        Surface s = key.surface();
        int radius = Mth.clamp(Math.round(s.rOut()*4), 4, 8);
        float pitch = s.rOut()/radius, half = key.thickness()*.5F;
        var pixels = new java.util.ArrayList<MetalPixel>();
        for (int row = -radius; row < radius; row++) {
            for (int column = -radius; column < radius; column++) {
                float x = (column+.5F)*pitch, y = (row+.5F)*pitch;
                if (!inside(s,x,y)) continue;
                float a = angle(s,x,y);
                float u = (a-s.a0())/(s.a1()-s.a0());
                float v = (Mth.sqrt(x*x+y*y)-s.rIn())/(s.rOut()-s.rIn());
                boolean left = !inside(s,x-pitch,y), right = !inside(s,x+pitch,y);
                boolean top = !inside(s,x,y+pitch), bottom = !inside(s,x,y-pitch);
                float x0 = s.cx()+column*pitch*s.sx(), x1 = s.cx()+(column+1)*pitch*s.sx();
                float y0 = s.cy()+row*pitch*s.sy(), y1 = s.cy()+(row+1)*pitch*s.sy();
                boolean bevel = !inside(s,x-pitch,y+pitch) || !inside(s,x-2*pitch,y) || !inside(s,x,y+2*pitch);
                boolean thin = s.rOut()-s.rIn() < 3*pitch;
                int shade = thin ? (top || left ? 3 : 1) : left || top || bottom || right ? 0
                        : bevel ? (Math.abs(column + row) <= 2 ? 4 : 3) : v < .4F ? 1 : 2;
                addCell(pixels, x0,y0,x1,y1,half,u,v,shade,left,right,top,bottom);
            }
        }
        return pixels.toArray(MetalPixel[]::new);
    }

    private static void addCell(java.util.List<MetalPixel> pixels, float x0, float y0, float x1, float y1,
                                float half, float u, float v, int shade, boolean left, boolean right,
                                boolean top, boolean bottom) {
        var bl = new Vector3f(x0,y0,half);
        var br = new Vector3f(x1,y0,half);
        var tr = new Vector3f(x1,y1,half);
        var tl = new Vector3f(x0,y1,half);
        var l = new Vector3f(x0,y0,-half);
        var r = new Vector3f(x1,y0,-half);
        var t = new Vector3f(x1,y1,-half);
        var k = new Vector3f(x0,y1,-half);
        pixels.add(new MetalPixel(bl,br,tr,tl,new Vector3f(0,0,1),u,v,shade));
        pixels.add(new MetalPixel(r,l,k,t,new Vector3f(0,0,-1),u,v,1));
        if (left) pixels.add(new MetalPixel(l,bl,tl,k,new Vector3f(-1,0,0),u,v,2));
        if (right) pixels.add(new MetalPixel(br,r,t,tr,new Vector3f(1,0,0),u,v,1));
        if (top) pixels.add(new MetalPixel(tl,tr,t,k,new Vector3f(0,1,0),u,v,3));
        if (bottom) pixels.add(new MetalPixel(l,r,br,bl,new Vector3f(0,-1,0),u,v,0));
    }

    public record Drawing(String pixels, float pitchX, float pitchY, float centerY) {
        public int shade(int x, int y) {
            if (x<0 || x>=16 || y<0 || y>=16) return -1;
            return pixels.charAt(y*16+x)-'0';
        }
    }

    public static Drawing drawing(DesignLayout.Body body) {
        return switch (body) {
            case RING -> new Drawing(ItemPixels.RING, 8.8F/13, 8.8F/14, 7.5F);
            case LOCKET -> new Drawing(ItemPixels.AMULET, .52F, .72F, 8.92F);
            case PENDANT, HALO -> new Drawing(ItemPixels.AMULET, .60F, .65F, 8.72F);
            case CUFF, LINKS -> new Drawing(ItemPixels.BRACELET, .62F, .60F, 6.70F);
            case CIRCLET, DIADEM -> new Drawing(ItemPixels.CIRCLET, .62F, .51F, 11.85F);
        };
    }

    private static final java.util.Map<DesignLayout.Body, MetalPixel[]> BODIES =
            new java.util.EnumMap<>(DesignLayout.Body.class);

    /** Accent the existing sixteen-pixel silhouettes without adding spikes or a second outline. */
    private static int accent(DesignLayout.Body body, int col, int row, int stop) {
        int x = Math.abs(col - 7);
        return switch (body) {
            case RING -> row == 4 && x == 3 ? 3 : row == 5 && x == 4 ? 1 : stop;
            case PENDANT, HALO, LOCKET -> row < 6 ? ((col + row) % 3 == 0 ? 3 : 1)
                    : row == 6 && x == 0 ? 4 : stop;
            case CUFF -> row == 10 && x > 2 && x < 6 ? 3 : row == 11 && x > 2 ? 1 : stop;
            case LINKS -> x > 1 && row >= 9 && row <= 12 && stop != 0
                    ? ((x + row) % 3 == 0 ? 1 : row % 2 == 0 ? 3 : 2) : stop;
            case CIRCLET -> row == 7 && x >= 3 && x <= 5 ? 3 : stop;
            case DIADEM -> row == 6 && x == 3 ? 4 : row == 7 && x == 3 ? 3
                    : row == 8 && x >= 2 ? 1 : stop;
        };
    }

    private static MetalPixel[] buildBody(DesignLayout.Body body) {
        var cells = new java.util.ArrayList<MetalPixel>();
        Drawing draw = drawing(body);
        Surface s = surface(body);
        for (int row=0; row<16; row++) for (int col=0; col<16; col++) {
            int shade = draw.shade(col,row);
            if (shade < 0) continue;
            shade = accent(body,col,row,shade);
            float x = (col-7)*draw.pitchX(), y = (draw.centerY()-row)*draw.pitchY();
            float dx = (x-s.cx())/s.sx(), dy = (y-s.cy())/s.sy();
            float a = angle(s,dx,dy);
            float u = Mth.clamp((a-s.a0())/(s.a1()-s.a0()),0,1);
            float v = Mth.clamp((Mth.sqrt(dx*dx+dy*dy)-s.rIn())/(s.rOut()-s.rIn()),0,1);
            addCell(cells,(col-7.5F)*draw.pitchX(),(draw.centerY()-row-.5F)*draw.pitchY(),
                    (col-6.5F)*draw.pitchX(),(draw.centerY()-row+.5F)*draw.pitchY(),
                    s.thickness()*.5F,u,v,shade,draw.shade(col-1,row)<0,draw.shade(col+1,row)<0,
                    draw.shade(col,row-1)<0,draw.shade(col,row+1)<0);
        }
        return cells.toArray(MetalPixel[]::new);
    }

    private static void itemBody(Geo geo, DesignLayout.Body body, Look look) {
        Geo.Pixels batch = geo.new Pixels();
        for (var pixel : BODIES.computeIfAbsent(body, FrameRenderer::buildBody)) {
            if (pixel.normal.dot(batch.eye()) <= 0) continue;
            int base = look.colorAt(pixel.u, pixel.v);
            int tone = switch (pixel.shade) {
                case 0 -> Geo.mix(base, Geo.opaque(look.recess()), .66F);
                case 1 -> Geo.mix(base, Geo.opaque(look.recess()), .33F);
                case 3 -> Geo.mix(base, Geo.opaque(look.highlight()), .49F);
                case 4 -> Geo.mix(base, JewelryPalette.GLINT_HIGHLIGHT, .80F);
                default -> base;
            };
            batch.face(pixel.a, pixel.b, pixel.c, pixel.d, pixel.normal, tone);
        }
    }

    private static void bandShape(Geo geo, Surface s, CellColor color, float thickness) {
        MetalPixel[] pixels = STAMPS.computeIfAbsent(new Stamp(s,thickness), FrameRenderer::stamp);
        Geo.Pixels batch = geo.new Pixels();
        for (MetalPixel pixel : pixels) {
            if (pixel.normal.dot(batch.eye()) <= 0) continue;
            int c = color.at(pixel.u, pixel.v);
            int tone = switch (pixel.shade) {
                case 0 -> Geo.scale(c,.70F);
                case 1 -> Geo.scale(c,.86F);
                case 3 -> Geo.mix(c, JewelryPalette.GLINT_HIGHLIGHT, .30F);
                case 4 -> Geo.mix(c, JewelryPalette.GLINT_HIGHLIGHT, .75F);
                default -> c;
            };
            batch.face(pixel.a, pixel.b, pixel.c, pixel.d, pixel.normal, tone);
        }
    }

    /** A raised rim ring on a plate (finished with the cells under it). */
    private static void rim(Geo geo, float cx, float cy, float rIn, float rOut, float height, Look look, Surface s) {
        Surface r = new Surface(cx, cy, 0F, Mth.TWO_PI, rIn, rOut, height, s.sx(), s.sy());
        geo.pose().pushPose();
        geo.pose().translate(0F, 0F, s.thickness() * 0.5F);
        bandShape(geo, r, (u, v) -> look.colorAt(u, 0.95F), height);
        geo.pose().popPose();
    }

    // ------------------------------------------------------------------------------------------------ settings

    /** Where the points stand: closure per point, which one is gripped or targeted. */
    public interface Points {
        float closure(int socket, int point);

        default boolean targeted(int socket, int point) { return false; }

        default boolean loose(int socket, int point) { return closure(socket, point) < 0.88F; }
    }

    /**
     * One socket's cup and its prongs or bezel rim. {@code tolerance} is the secure band's half-width (for the rim's
     * remaining-work highlight).
     */
    public static void setting(Geo geo, DesignLayout.Socket socket, int index, SettingStyle style, int points, float tolerance, Points state,
                               Look look, float seatZ, boolean highContrast) {
        geo.plain();
        float r = socket.radius();
        int metal = look.colorAt(0.5F, 0.8F);
        // Keep the seat inside the shoulder. Its edge is visible through an empty socket.
        float depth = Mth.clamp(seatZ, -.14F, .08F);
        geo.pose().pushPose();
        geo.pose().translate(socket.x(), socket.y(), depth);
        Surface seat = new Surface(0, 0, 0, Mth.TWO_PI, .38F*r, .74F*r, .20F, 1, 1);
        bandShape(geo, seat, (u, v) -> Geo.mix(metal, Geo.opaque(look.recess()), .35F), .20F);
        geo.pose().popPose();
        if (style == SettingStyle.BEZEL) {
            bezel(geo, socket, index, points, tolerance, state, metal, highContrast);
        } else {
            for (int q = 0; q < points; q++) prong(geo, socket, index, q, points, state, metal, highContrast);
        }
    }

    private static void prong(Geo geo, DesignLayout.Socket socket, int s, int q, int points, Points state, int metal, boolean highContrast) {
        float angle = Mth.PI / points + q * Mth.TWO_PI / points + socket.turn();
        float c = Mth.clamp(state.closure(s, q), 0F, 1.4F);
        float r = socket.radius();
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        // Two short steps fold over the stone's perimeter. Keep the crown clear when closed.
        float reach = prongRadius(r, c);
        float shoulder = r * .73F;
        float tipZ = prongHeight(c);
        float h = Mth.clamp(r*.105F, .085F, .16F);
        int color = JewelryPalette.ALPHA_MASK | metal;
        if (state.targeted(s, q)) {
            color = highContrast ? JewelryPalette.PRONG_TARGET_HC : Geo.mix(color, JewelryPalette.PRONG_TARGET, 0.55F);
        } else if (c > 1.12F) {
            color = Geo.mix(color, JewelryPalette.PRONG_OVERBENT, 0.35F);
        }
        float x = socket.x(), y = socket.y();
        float innerX = x + cos * shoulder, innerY = y + sin * shoulder;
        float tipX = x + cos * reach, tipY = y + sin * reach;
        geo.centred((innerX + tipX)*.5F, (innerY + tipY)*.5F, .105F,
                Math.abs(innerX-tipX)*.5F+h, Math.abs(innerY-tipY)*.5F+h, .155F, Geo.scale(color,.86F));
        geo.box(tipX-h, tipY-h, .26F, tipX+h, tipY+h, tipZ, color);
        geo.centred(tipX, tipY, tipZ+.032F, h, h, .032F, Geo.mix(color, JewelryPalette.GLINT_HIGHLIGHT, .33F));
    }

    public static float prongRadius(float radius, float closure) {
        return radius * Mth.lerp(Mth.clamp(closure, 0F, 1.4F), 1.1F, .76F);
    }

    public static float prongHeight(float closure) {
        return Mth.lerp(Mth.clamp(closure, 0F, 1.4F), .64F, .46F);
    }

    private static void bezel(Geo geo, DesignLayout.Socket socket, int s, int sectors, float tolerance, Points state, int metal, boolean highContrast) {
        float r = socket.radius();
        Surface wall = new Surface(0, 0, 0, Mth.TWO_PI, r * .72F, r * .97F, .52F, 1, 1);
        var cells = STAMPS.computeIfAbsent(new Stamp(wall,wall.thickness()), FrameRenderer::stamp);
        geo.pose().pushPose();
        geo.pose().translate(socket.x(), socket.y(), .18F);
        Geo.Pixels batch = geo.new Pixels();
        for (var cell : cells) {
            float a = cell.u * Mth.TWO_PI;
            int sector = Math.round(cell.u * sectors) % sectors;
            float closure = rimClosure(state, s, sectors, a);
            int color = JewelryPalette.ALPHA_MASK | metal;
            if (state.targeted(s, sector))
                color = highContrast ? JewelryPalette.PRONG_TARGET_HC : Geo.mix(color, JewelryPalette.PRONG_TARGET, .4F);
            if (closure > 1F + tolerance) color = Geo.mix(color, JewelryPalette.PRONG_OVERBENT, .3F);
            if (cell.normal.z > 0 && closure < 1F - tolerance)
                color = highContrast ? JewelryPalette.BEZEL_OPEN_RIM_HC : Geo.mix(color, JewelryPalette.BEZEL_OPEN_RIM, .65F);
            else if (cell.shade == 3) color = Geo.mix(color, JewelryPalette.GLINT_HIGHLIGHT, .32F);
            else if (cell.shade < 2) color = Geo.scale(color, .64F);
            // Evaluate shared corners identically so neighboring sectors cannot split during closure.
            var p0 = rimPoint(cell.a, state, s, sectors, tolerance);
            var p1 = rimPoint(cell.b, state, s, sectors, tolerance);
            var p2 = rimPoint(cell.c, state, s, sectors, tolerance);
            var p3 = rimPoint(cell.d, state, s, sectors, tolerance);
            var normal = new Vector3f(p1).sub(p0).cross(new Vector3f(p3).sub(p0)).normalize();
            if (normal.dot(batch.eye()) > 0) batch.face(p0, p1, p2, p3, normal, color);
        }
        geo.pose().popPose();
    }

    private static Vector3f rimPoint(Vector3f p, Points state, int socket, int sectors, float tolerance) {
        if (p.z < 0) return p;
        float a = (float) Math.atan2(p.y, p.x);
        if (a < 0) a += Mth.TWO_PI;
        float c = rimClosure(state, socket, sectors, a);
        float pinch = c > 1F + tolerance ? (c - 1F) * .2F * Mth.sin(a * 7F) : 0F;
        float shift = pinch - Mth.clamp(c, 0, 1.4F) * .105F;
        return new Vector3f(p.x + shift * Mth.cos(a), p.y + shift * Mth.sin(a), p.z);
    }

    /** The closure round a bezel rim at angle {@code a}, interpolated between sector centres. */
    private static float rimClosure(Points state, int s, int sectors, float a) {
        float pos = a / Mth.TWO_PI * sectors;
        int i0 = Mth.floor(pos) % sectors;
        int i1 = (i0 + 1) % sectors;
        float t = pos - Mth.floor(pos);
        return Mth.lerp(t, state.closure(s, i0), state.closure(s, i1));
    }

    private FrameRenderer() {}
}
