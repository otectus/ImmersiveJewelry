package com.otectus.immersivejewelry.client.workstation.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Immediate-mode geometry writer for the workstations' moving parts, in pixels. Everything goes through the block
 * atlas with the entity cutout (or translucent) render type: plain coloured surfaces sample the white swatch in
 * {@code jewelry_common}, while textured parts sample 1:1 sub-regions of their station or common sheets.
 */
public final class Geo {
    public static final ResourceLocation COMMON = ImmersiveJewelry.id("block/jewelry_common");
    public static final ResourceLocation SHADOW = ImmersiveJewelry.id("block/fx_shadow");

    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final int light;
    private TextureAtlasSprite sprite;
    private boolean see;
    private int sheetW = 16;
    private int sheetH = 16;
    private boolean hasSubRect;
    private float ru0, rv0, ru1 = 1F, rv1 = 1F;

    public Geo(PoseStack pose, MultiBufferSource buffers, int light) {
        this.pose = pose;
        this.buffers = buffers;
        this.light = light;
        plain();
    }

    public PoseStack pose() { return pose; }
    public int light() { return light; }
    public MultiBufferSource buffers() { return buffers; }

    public static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
    }

    /** Plain colour from here on (opaque white tint swatch on {@code jewelry_common}). */
    public Geo plain() {
        sheet(COMMON, 32, 32);
        uvRect(28.5F, 28.5F, 31.5F, 31.5F);
        see = false;
        return this;
    }

    /** A block texture from here on (full 0..1 sprite). */
    public Geo texture(ResourceLocation id) {
        sprite = sprite(id);
        see = false;
        sheetW = 16;
        sheetH = 16;
        resetUvRect();
        return this;
    }

    /** A station or prop sprite sheet with explicit texel dimensions. */
    public Geo sheet(ResourceLocation id, int texW, int texH) {
        sprite = sprite(id);
        see = false;
        sheetW = Math.max(1, texW);
        sheetH = Math.max(1, texH);
        resetUvRect();
        return this;
    }

    /** A textured surface whose alpha blends with the work behind it (water, glass). */
    public Geo translucentTexture(ResourceLocation id) {
        texture(id);
        see = true;
        return this;
    }

    /** A translucent station or prop sprite sheet with explicit texel dimensions. */
    public Geo translucentSheet(ResourceLocation id, int texW, int texH) {
        sheet(id, texW, texH);
        see = true;
        return this;
    }

    /** Restrict subsequent UV 0..1 calls to the given texel sub-rect on the active sheet. */
    public Geo uvRect(float tx0, float ty0, float tx1, float ty1) {
        ru0 = tx0 / sheetW;
        rv0 = ty0 / sheetH;
        ru1 = tx1 / sheetW;
        rv1 = ty1 / sheetH;
        hasSubRect = true;
        return this;
    }

    public Geo resetUvRect() {
        ru0 = 0F;
        rv0 = 0F;
        ru1 = 1F;
        rv1 = 1F;
        hasSubRect = false;
        return this;
    }

    /** See-through plain colour from here on (gems when translucency is enabled, ghost guides). */
    public Geo glass() {
        sheet(COMMON, 32, 32);
        uvRect(28.5F, 28.5F, 31.5F, 31.5F);
        see = true;
        return this;
    }

    /** Soft ground contact shadow projected slightly above {@code y} in scene pixels. */
    public void shadow(float cx, float y, float cz, float radius, float alpha) {
        int a = Mth.clamp(Math.round(alpha * 255F), 0, 255);
        if (a <= 2 || radius <= 0.01F) return;
        boolean prevSee = see;
        TextureAtlasSprite prevSprite = sprite;
        int prevW = sheetW, prevH = sheetH;
        boolean prevHas = hasSubRect;
        float pu0 = ru0, pv0 = rv0, pu1 = ru1, pv1 = rv1;
        translucentTexture(SHADOW);
        int argb = argb(a, JewelryPalette.SHADOW_DECAL);
        float sy = y + 0.015F;
        quad(new Vector3f(cx - radius, sy, cz - radius),
                new Vector3f(cx - radius, sy, cz + radius),
                new Vector3f(cx + radius, sy, cz + radius),
                new Vector3f(cx + radius, sy, cz - radius),
                new Vector3f(0F, 1F, 0F), argb, 0F, 0F, 1F, 1F);
        sprite = prevSprite;
        see = prevSee;
        sheetW = prevW;
        sheetH = prevH;
        hasSubRect = prevHas;
        ru0 = pu0;
        rv0 = pv0;
        ru1 = pu1;
        rv1 = pv1;
    }

    private VertexConsumer out() {
        // BufferSource can end its shared builder on a render-type change. Reacquire for every primitive, including
        // when our own glass/solid surfaces alternate; a cached consumer may belong to an already finished batch.
        return buffers.getBuffer(see ? RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS)
                : RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
    }

    /** All pixels of one opaque or translucent shell share the same swatch and pose.
     * Never retain this batch across another draw call or a render type change. */
    final class Pixels {
        private final Matrix4f matrix = pose.last().pose();
        private final Matrix3f normals = pose.last().normal();
        private final Vector3f normal = new Vector3f();
        private final VertexConsumer vertices = out();
        private final float tx = u(.5F), ty = v(.5F);
        private final Vector3f eye = new Vector3f(-matrix.m30(), -matrix.m31(), -matrix.m32())
                .mulTranspose(normals).normalize();

        Vector3f eye() { return eye; }

        void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f n, int color) {
            normals.transform(normal.set(n)).normalize();
            vertex(vertices, matrix, a, normal, color, tx, ty);
            vertex(vertices, matrix, b, normal, color, tx, ty);
            vertex(vertices, matrix, c, normal, color, tx, ty);
            vertex(vertices, matrix, d, normal, color, tx, ty);
        }
    }

    /** One quad, corners counter-clockwise seen from outside, with a face normal and texture-space UVs 0..1. */
    public void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f normal, int argb, float u0, float v0, float u1, float v1) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        Vector3f nn = n.transform(new Vector3f(normal)).normalize();
        VertexConsumer vc = out();
        vertex(vc, m, a, nn, argb, u(u0), v(v1));
        vertex(vc, m, b, nn, argb, u(u1), v(v1));
        vertex(vc, m, c, nn, argb, u(u1), v(v0));
        vertex(vc, m, d, nn, argb, u(u0), v(v0));
    }

    /** One quad with its own normal per corner (smooth shading). */
    public void quadSmooth(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f na, Vector3f nb, Vector3f nc, Vector3f nd, int argb) {
        quadSmooth(a, b, c, d, na, nb, nc, nd, argb, 0.5F, 0.5F, 0.5F, 0.5F);
    }

    private void quadSmooth(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f na, Vector3f nb, Vector3f nc, Vector3f nd,
                            int argb, float u0, float v0, float u1, float v1) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        VertexConsumer vc = out();
        vertex(vc, m, a, n.transform(new Vector3f(na)).normalize(), argb, u(u1), v(v1));
        vertex(vc, m, b, n.transform(new Vector3f(nb)).normalize(), argb, u(u0), v(v1));
        vertex(vc, m, c, n.transform(new Vector3f(nc)).normalize(), argb, u(u0), v(v0));
        vertex(vc, m, d, n.transform(new Vector3f(nd)).normalize(), argb, u(u1), v(v0));
    }

    /** One continuous top-down texture across a circular surface, rather than one stretched copy per wedge. */
    private void discQuad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Vector3f normal,
                          int argb, float cx, float cz, float radius) {
        Matrix4f m = pose.last().pose();
        Vector3f n = pose.last().normal().transform(new Vector3f(normal)).normalize();
        VertexConsumer vc = out();
        float diameter = Math.max(0.001F, radius * 2F);
        for (Vector3f p : new Vector3f[]{a, b, c, d}) {
            vertex(vc, m, p, n, argb, u(0.5F + (p.x - cx) / diameter), v(0.5F + (p.z - cz) / diameter));
        }
    }

    /** A flat quad of one colour: the normal follows the winding. */
    public void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int argb) {
        Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
        if (normal.lengthSquared() < 1.0E-10F) normal = new Vector3f(d).sub(a).cross(new Vector3f(c).sub(a));
        if (normal.lengthSquared() < 1.0E-10F) normal.set(0, 1, 0);
        quad(a, b, c, d, normal.normalize(), argb, 0F, 0F, 1F, 1F);
    }

    public void triangle(Vector3f a, Vector3f b, Vector3f c, int argb) {
        face(a, b, c, c, argb);
    }

    private float u(float t) {
        float mapped = hasSubRect ? Mth.lerp(t, ru0, ru1) : t;
        return sprite.getU(mapped * 16F);
    }

    private float v(float t) {
        float mapped = hasSubRect ? Mth.lerp(t, rv0, rv1) : t;
        return sprite.getV(mapped * 16F);
    }

    // The full vertex overload lets BufferBuilder write a complete entity vertex in one pass.
    // Keep the scratch position local to this draw, never to an atlas or a cached mesh.
    private final Vector3f position = new Vector3f();

    private void vertex(VertexConsumer vc, Matrix4f m, Vector3f p, Vector3f n, int argb, float u, float v) {
        m.transformPosition(p, position);
        vc.vertex(position.x, position.y, position.z, ((argb >> 16) & 255) / 255F, ((argb >> 8) & 255) / 255F,
                (argb & 255) / 255F, (argb >>> 24) / 255F, u, v, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }

    // ------------------------------------------------------------------------------------------------ solids

    /** An axis-aligned box from (x0,y0,z0) to (x1,y1,z1), every face textured with the current sprite/sub-rect. */
    public void box(float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
        Vector3f p000 = new Vector3f(x0, y0, z0), p100 = new Vector3f(x1, y0, z0), p110 = new Vector3f(x1, y1, z0), p010 = new Vector3f(x0, y1, z0);
        Vector3f p001 = new Vector3f(x0, y0, z1), p101 = new Vector3f(x1, y0, z1), p111 = new Vector3f(x1, y1, z1), p011 = new Vector3f(x0, y1, z1);
        float du = hasSubRect ? 1F : Math.min(1F, Math.abs(x1 - x0) / 16F);
        float dv = hasSubRect ? 1F : Math.min(1F, Math.abs(y1 - y0) / 16F);
        float dw = hasSubRect ? 1F : Math.min(1F, Math.abs(z1 - z0) / 16F);
        quad(p100, p000, p010, p110, new Vector3f(0, 0, -1), argb, 0, 0, du, dv);   // north (-z)
        quad(p001, p101, p111, p011, new Vector3f(0, 0, 1), argb, 0, 0, du, dv);    // south (+z)
        quad(p000, p001, p011, p010, new Vector3f(-1, 0, 0), argb, 0, 0, dw, dv);   // west (-x)
        quad(p101, p100, p110, p111, new Vector3f(1, 0, 0), argb, 0, 0, dw, dv);    // east (+x)
        quad(p010, p011, p111, p110, new Vector3f(0, 1, 0), argb, 0, 0, du, dw);    // up
        quad(p001, p000, p100, p101, new Vector3f(0, -1, 0), argb, 0, 0, du, dw);   // down
    }

    /** Tile coordinates follow the fixed block faces, including the north and east reversals. */
    public void tileBox(ResourceLocation tile, float x, float y, float z, float X, float Y, float Z) {
        texture(tile);
        Vector3f a = new Vector3f(x,y,z), b = new Vector3f(X,y,z), c = new Vector3f(X,Y,z), d = new Vector3f(x,Y,z);
        Vector3f e = new Vector3f(x,y,Z), f = new Vector3f(X,y,Z), g = new Vector3f(X,Y,Z), h = new Vector3f(x,Y,Z);
        int white = JewelryPalette.WHITE;
        uvRect(16-X,16-Y,16-x,16-y).face(b,a,d,c,white);
        uvRect(x,16-Y,X,16-y).face(e,f,g,h,white);
        uvRect(z,16-Y,Z,16-y).face(a,e,h,d,white);
        uvRect(16-Z,16-Y,16-z,16-y).face(f,b,c,g,white);
        uvRect(x,z,X,Z).face(h,g,c,d,white);
        uvRect(x,16-Z,X,16-z).face(a,b,f,e,white);
        plain();
    }

    /** A box centred on (cx,cy,cz) with half sizes. */
    public void centred(float cx, float cy, float cz, float hx, float hy, float hz, int argb) {
        box(cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz, argb);
    }

    /** A cylinder along local +y from y0 to y1, with caps. */
    public void cylinder(float cx, float cz, float radius, float y0, float y1, int segments, int argb) {
        ring(cx, cz, radius, radius, y0, y1, segments, argb, true);
    }

    /**
     * A tube or cylinder along +y: {@code r0} at the bottom, {@code r1} at the top (a cone when they differ); with
     * {@code caps} the ends are closed.
     */
    public void ring(float cx, float cz, float r0, float r1, float y0, float y1, int segments, int argb, boolean caps) {
        float slope = (r0 - r1) / Math.max(1.0E-4F, y1 - y0);
        float vMax = hasSubRect ? 1F : Math.min(1F, (y1 - y0) / 16F);
        for (int i = 0; i < segments; i++) {
            float a0 = Mth.TWO_PI * i / segments, a1 = Mth.TWO_PI * (i + 1) / segments;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            Vector3f b0 = new Vector3f(cx + c0 * r0, y0, cz + s0 * r0), b1 = new Vector3f(cx + c1 * r0, y0, cz + s1 * r0);
            Vector3f t0 = new Vector3f(cx + c0 * r1, y1, cz + s0 * r1), t1 = new Vector3f(cx + c1 * r1, y1, cz + s1 * r1);
            Vector3f n0 = new Vector3f(c0, slope, s0).normalize(), n1 = new Vector3f(c1, slope, s1).normalize();
            quadSmooth(b1, b0, t0, t1, n1, n0, n0, n1, argb, (float) i / segments, 0F, (float) (i + 1) / segments, vMax);
            if (caps) {
                Vector3f top = new Vector3f(cx, y1, cz), bottom = new Vector3f(cx, y0, cz);
                discQuad(t0, top, top, t1, new Vector3f(0, 1, 0), argb, cx, cz, r1);
                discQuad(b1, bottom, bottom, b0, new Vector3f(0, -1, 0), argb, cx, cz, r0);
            }
        }
    }

    /** A flat annulus in the xz plane at height {@code y}, facing up. */
    public void annulus(float cx, float cz, float inner, float outer, float y, int segments, int argb) {
        for (int i = 0; i < segments; i++) {
            float a0 = Mth.TWO_PI * i / segments, a1 = Mth.TWO_PI * (i + 1) / segments;
            Vector3f i0 = new Vector3f(cx + Mth.cos(a0) * inner, y, cz + Mth.sin(a0) * inner);
            Vector3f i1 = new Vector3f(cx + Mth.cos(a1) * inner, y, cz + Mth.sin(a1) * inner);
            Vector3f o0 = new Vector3f(cx + Mth.cos(a0) * outer, y, cz + Mth.sin(a0) * outer);
            Vector3f o1 = new Vector3f(cx + Mth.cos(a1) * outer, y, cz + Mth.sin(a1) * outer);
            discQuad(i0, i1, o1, o0, new Vector3f(0, 1, 0), argb, cx, cz, outer);
        }
    }

    /** A thin rod from {@code a} to {@code b} with a square cross-section of {@code thickness}. */
    public void rod(Vector3f a, Vector3f b, float thickness, int argb) {
        Vector3f dir = new Vector3f(b).sub(a);
        float length = dir.length();
        if (length < 1.0E-4F) return;
        dir.div(length);
        Vector3f side = Math.abs(dir.y) < 0.9F ? new Vector3f(0, 1, 0).cross(dir).normalize() : new Vector3f(1, 0, 0).cross(dir).normalize();
        Vector3f up = new Vector3f(dir).cross(side).normalize();
        float h = thickness * 0.5F;
        Vector3f[] corners = new Vector3f[8];
        int k = 0;
        for (Vector3f end : new Vector3f[]{a, b}) {
            for (int[] s : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
                corners[k++] = new Vector3f(end).add(new Vector3f(side).mul(s[0] * h)).add(new Vector3f(up).mul(s[1] * h));
            }
        }
        float u0 = hasSubRect ? 0F : 0.5F - Math.min(0.5F, thickness / 32F);
        float u1 = hasSubRect ? 1F : 0.5F + Math.min(0.5F, thickness / 32F);
        float v0 = hasSubRect ? 0F : 0.5F - Math.min(0.5F, length / 32F);
        float v1 = hasSubRect ? 1F : 0.5F + Math.min(0.5F, length / 32F);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            Vector3f normal = new Vector3f(corners[j]).sub(corners[i]).cross(dir).normalize();
            quad(corners[i], corners[j], corners[4 + j], corners[4 + i], normal, argb, u0, v0, u1, v1);
        }
        float cu0 = hasSubRect ? 0F : 0.5F - Math.min(0.5F, thickness / 32F);
        float cu1 = hasSubRect ? 1F : 0.5F + Math.min(0.5F, thickness / 32F);
        quad(corners[3], corners[2], corners[1], corners[0], new Vector3f(dir).negate(), argb, cu0, cu0, cu1, cu1);
        quad(corners[4], corners[5], corners[6], corners[7], dir, argb, cu0, cu0, cu1, cu1);
    }

    // ------------------------------------------------------------------------------------------------ colour

    public static int argb(int alpha, int rgb) {
        return ((alpha & 255) << 24) | (rgb & JewelryPalette.RGB_MASK);
    }

    public static int opaque(int rgb) {
        return JewelryPalette.ALPHA_MASK | (rgb & JewelryPalette.RGB_MASK);
    }

    public static int mix(int a, int b, float t) {
        t = Mth.clamp(t, 0F, 1F);
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, aa = a >>> 24;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255, ba = b >>> 24;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    public static int scale(int argb, float f) {
        int r = Mth.clamp(Math.round(((argb >> 16) & 255) * f), 0, 255);
        int g = Mth.clamp(Math.round(((argb >> 8) & 255) * f), 0, 255);
        int b = Mth.clamp(Math.round((argb & 255) * f), 0, 255);
        return (argb & JewelryPalette.ALPHA_MASK) | (r << 16) | (g << 8) | b;
    }
}
