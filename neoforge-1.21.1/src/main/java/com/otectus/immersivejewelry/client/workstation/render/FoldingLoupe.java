package com.otectus.immersivejewelry.client.workstation.render;

import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shared kinematics and renderer for the articulated brass-framed folding loupe on both workstations.
 *
 * <p>At {@code progress == 0} the loupe rests folded on its corner pivot collar (with zero duplicate geometry in the
 * static world block model or tool rack). As {@code progress -> 1} a rigid two-link brass swing arm lifts and
 * pivots the eleven-pixel stepped brass bezel directly over the live workpiece, aligning the clear center aperture
 * perpendicular to the active camera sightline while keeping the entire brass rim outside the task area and visible
 * inside the viewport.</p>
 */
public final class FoldingLoupe {
    public static final Vector3f WHEEL_BASE = new Vector3f(0.75F, 12.0F, 5.75F);
    public static final Vector3f BENCH_BASE = new Vector3f(1.125F, 14.75F, 13.125F);

    public static final Vector3f WHEEL_PARKED_LENS = new Vector3f(2.0F, 15.4F, 5.125F);
    public static final Vector3f BENCH_PARKED_LENS = new Vector3f(1.95F, 16.65F, 12.35F);

    public static final Vector3f WHEEL_DEFAULT_EYE = new Vector3f(8.5F, 24.0F, 2.2F);
    public static final Vector3f WHEEL_DEFAULT_TARGET = new Vector3f(8.5F, 16.8F, 7.5F);
    public static final Vector3f BENCH_DEFAULT_EYE = new Vector3f(8.0F, 23.8F, 0.4F);
    public static final Vector3f BENCH_DEFAULT_TARGET = new Vector3f(8.0F, 17.2F, 7.6F);

    private static final float WHEEL_LINK = 6.0F;
    private static final float BENCH_LINK = 6.35F;

    public static final float WHEEL_OUTER_RADIUS = 1.82F;
    public static final float BENCH_OUTER_RADIUS = 1.96F;
    public static final float WHEEL_INNER_RADIUS = WHEEL_OUTER_RADIUS * 9F / 11F;
    public static final float BENCH_INNER_RADIUS = BENCH_OUTER_RADIUS * 9F / 11F;

    private static final float WHEEL_ABOVE_WORK = 4.90F;
    private static final float BENCH_ABOVE_WORK = 5.20F;

    public record Pose(
            Vector3f base,
            Vector3f elbow,
            Vector3f neck,
            Vector3f lensCenter,
            Vector3f right,
            Vector3f up,
            Vector3f normal,
            Vector3f hitTarget,
            float innerRadius,
            float outerRadius,
            float linkLength
    ) {
        /** Test a projection on the lens plane against the stepped bore, including the corner steps. */
        public boolean inAperture(Vector3f projection) {
            Vector3f offset = new Vector3f(projection).sub(lensCenter);
            float pixel = outerRadius * 2F / 11F;
            int row = Math.round(Math.abs(offset.dot(up)) / pixel);
            return row < BORE.length && Math.abs(offset.dot(right)) < (BORE[row] + .5F) * pixel;
        }

        /** The pick box is wider than the rim. Keep its inside edge clear of the working aperture. */
        public Vector3f pickPoint() {
            float deployed = Math.min(1F, hitTarget.distance(lensCenter) / outerRadius);
            return new Vector3f(hitTarget).lerp(elbow, .4F * deployed);
        }
    }

    /** Computes the synchronized loupe pose for {@code progress} in {@code [0, 1]}. */
    public static Pose compute(boolean wheel, float progress, Vector3f eye, Vector3f target) {
        float t = Mth.clamp(progress, 0F, 1F);
        Vector3f base = new Vector3f(wheel ? WHEEL_BASE : BENCH_BASE);
        Vector3f parked = new Vector3f(wheel ? WHEEL_PARKED_LENS : BENCH_PARKED_LENS);
        float rIn = wheel ? WHEEL_INNER_RADIUS : BENCH_INNER_RADIUS;
        float rOut = wheel ? WHEEL_OUTER_RADIUS : BENCH_OUTER_RADIUS;
        float link = wheel ? WHEEL_LINK : BENCH_LINK;
        float distAbove = wheel ? WHEEL_ABOVE_WORK : BENCH_ABOVE_WORK;

        Vector3f toEye = new Vector3f(eye).sub(target);
        if (toEye.lengthSquared() < 1.0E-5F) toEye.set(0F, 0.7F, -0.7F);
        Vector3f deployedNormal = new Vector3f(toEye).normalize();
        Vector3f deployedLens = new Vector3f(target).fma(distAbove, deployedNormal);

        // Smooth overhead clearance arc so the brass frame never clips cup, pouch, tools, dop or workpiece.
        float liftArc = Mth.sin(Mth.PI * t) * (wheel ? 1.55F : 2.10F);
        float lateralArc = Mth.sin(Mth.PI * t) * (wheel ? -0.35F : -0.45F);
        Vector3f lensCenter = new Vector3f(parked).lerp(deployedLens, t).add(lateralArc, liftArc, 0F);

        // Sweep in front of the quill before crossing the lap. The extra offset
        // vanishes at both ends so the deployed pane remains on the sightline.
        if (wheel) lensCenter.z -= 2.25F * Mth.sin(Mth.PI * t);

        Quaternionf q0 = basisRotation(wheel
                ? new Vector3f(0F, 0.08F, -1F).normalize()
                : new Vector3f(0.10F, 0.76F, -0.65F).normalize());
        Quaternionf q1 = basisRotation(deployedNormal);
        Quaternionf q = new Quaternionf(q0).slerp(q1, t);

        Vector3f right = new Vector3f(1F, 0F, 0F).rotate(q).normalize();
        Vector3f up = new Vector3f(0F, 1F, 0F).rotate(q).normalize();
        Vector3f normal = new Vector3f(0F, 0F, 1F).rotate(q).normalize();

        // Fold the bench swivel under the near corner of the rim. This keeps the return
        // link beside the glass until the arm clears the rack and can follow the mount.
        Vector3f toBasePlanar = new Vector3f(base).sub(lensCenter);
        toBasePlanar.fma(-toBasePlanar.dot(normal), normal);
        if (!wheel) toBasePlanar.fma(-1.4F * Math.max(0F, 1F - 2F * t), right);
        if (toBasePlanar.lengthSquared() < 1.0E-4F) {
            toBasePlanar.set(right);
        } else {
            toBasePlanar.normalize();
        }
        Vector3f neck = new Vector3f(lensCenter).fma(rOut + 0.14F, toBasePlanar);

        // Analytical 2-link rigid inverse kinematics (constant link lengths at every t).
        Vector3f chord = new Vector3f(neck).sub(base);
        float dist = chord.length();
        Vector3f chordDir = dist < 1.0E-4F ? new Vector3f(0F, 1F, 0F) : new Vector3f(chord).div(dist);
        float clamped = Math.min(dist, 2F * link - 0.02F);
        float half = clamped * 0.5F;
        float bendHeight = Mth.sqrt(Math.max(0F, link * link - half * half));

        Vector3f hint = wheel ? new Vector3f(-0.24F, 0.82F, 0.52F) : new Vector3f(.72F, .35F, .72F).lerp(new Vector3f(-.12F, .42F, .90F), t);
        Vector3f bendDir = new Vector3f(hint).fma(-hint.dot(chordDir), chordDir);
        if (bendDir.lengthSquared() < 1.0E-5F) bendDir.set(0F, 1F, 0F);
        bendDir.normalize();

        Vector3f mid = new Vector3f(base).fma(half, chordDir);
        Vector3f elbow = new Vector3f(mid).fma(bendHeight, bendDir);
        Vector3f actualNeck = dist <= 2F * link - 0.02F ? neck : new Vector3f(base).fma(clamped, chordDir);

        float rimShift = Mth.clamp((t - 0.45F) / 0.55F, 0F, 1F);
        rimShift = rimShift * rimShift * (3F - 2F * rimShift);
        Vector3f hitTarget = new Vector3f(lensCenter).lerp(actualNeck, rimShift);

        return new Pose(base, elbow, actualNeck, lensCenter, right, up, normal, hitTarget, rIn, rOut, link);
    }

    private static Quaternionf basisRotation(Vector3f normal) {
        Vector3f worldUp = Math.abs(normal.y) > 0.985F ? new Vector3f(0F, 0F, -1F) : new Vector3f(0F, 1F, 0F);
        Vector3f right = new Vector3f(worldUp).cross(normal).normalize();
        Vector3f up = new Vector3f(normal).cross(right).normalize();
        Matrix3f m = new Matrix3f(
                right.x, right.y, right.z,
                up.x, up.y, up.z,
                normal.x, normal.y, normal.z
        );
        return new Quaternionf().setFromNormalized(m);
    }

    // Widths of the outer contour and the clear bore, from the equator to the pole.
    private static final int[] OUTSIDE = {5, 5, 5, 4, 3, 2};
    private static final int[] BORE = {4, 4, 3, 2, 1, -1};

    public static void draw(Geo geo, Pose pose) {
        geo.plain();
        Vector3f b = pose.base(), k = pose.elbow(), n = pose.neck();
        int[] brass = JewelryPalette.BRASS;
        geo.rod(b, k, .52F, brass[1]);
        geo.rod(k, n, .46F, brass[2]);
        geo.rod(b, new Vector3f(b).lerp(k, .20F), .68F, brass[2]);
        geo.rod(new Vector3f(k).lerp(n, .83F), n, .62F, brass[1]);
        geo.centred(b.x, b.y + .18F, b.z, .48F, .24F, .48F, brass[2]);
        geo.centred(k.x, k.y, k.z, .48F, .48F, .42F, brass[3]);
        geo.centred(k.x, k.y, k.z, .28F, .28F, .54F, JewelryPalette.WROUGHT_IRON[1]);
        geo.centred(k.x, k.y, k.z - .58F, .21F, .20F, .06F, JewelryPalette.TOOL_STEEL[3]);
        geo.centred(k.x, k.y, k.z - .65F, .16F, .055F, .02F, JewelryPalette.TOOL_STEEL[0]);
        geo.centred(n.x, n.y, n.z, .32F, .32F, .32F, brass[2]);

        // Draw in pixel coordinates in the lens plane. The two faces of the inset
        // pane have opposite winding so the glass only blends once from either side.
        var stack = geo.pose();
        stack.pushPose();
        Vector3f c = pose.lensCenter();
        stack.translate(c.x, c.y, c.z);
        stack.mulPose(basisRotation(pose.normal()));
        float pixel = pose.outerRadius() * 2 / 11;
        stack.scale(pixel, pixel, pixel);
        for (int y = -5; y <= 5; ++y) {
            int row = Math.abs(y), outer = OUTSIDE[row], inner = BORE[row];
            for (int x = -outer; x <= outer; ++x) {
                if (Math.abs(x) <= inner) continue;
                int light = y - x;
                int shade = light >= 6 ? 4 : light >= 2 ? 3 : light >= -3 ? 2 : 1;
                geo.centred(x, y, 0, .5F, .5F, .66F, brass[shade]);
            }
        }
        geo.glass();
        for (int y = -4; y <= 4; ++y) {
            float edge = BORE[Math.abs(y)] + .5F;
            int glint = switch (y) {
                case 3 -> -1;
                case 2 -> -2;
                case -1 -> 3;
                case -2 -> 2;
                default -> 8;
            };
            if (glint == 8) {
                pane(geo, -edge, edge, y, JewelryPalette.LOUPE_GLASS);
            } else {
                pane(geo, -edge, glint - .5F, y, JewelryPalette.LOUPE_GLASS);
                pane(geo, glint - .5F, glint + .5F, y, JewelryPalette.LOUPE_GLINT);
                pane(geo, glint + .5F, edge, y, JewelryPalette.LOUPE_GLASS);
            }
        }
        stack.popPose();
        geo.plain();
    }

    private static void pane(Geo geo, float left, float right, int y, int color) {
        Vector3f a = new Vector3f(left, y - .5F, 0);
        Vector3f b = new Vector3f(right, y - .5F, 0);
        Vector3f c = new Vector3f(right, y + .5F, 0);
        Vector3f d = new Vector3f(left, y + .5F, 0);
        geo.face(a, b, c, d, color);
        geo.face(d, c, b, a, color);
    }

    private FoldingLoupe() {}
}
