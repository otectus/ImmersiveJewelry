package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The focus camera's curves: the flight's ease (a gentle start, a long settle), the bow of its path, the field of view's zoom and
 * the widening that keeps a narrow window seeing as much of the station across as a wide one. Pure functions, unit-tested.
 */
public final class CameraMath {
    /** The flight's ease: the cubic Bézier (0.25, 0.1) (0.25, 1), solved for x. */
    public static float flight(float t) {
        t = Mth.clamp(t, 0F, 1F);
        return bezier(solve(t, 0.25F, 0.25F), 0.1F, 1F);
    }

    /** The inverse of {@link #flight}: the progress at which the flight reaches {@code value}. */
    public static float flightInverse(float value) {
        value = Mth.clamp(value, 0F, 1F);
        return bezier(solve(value, 0.1F, 1F), 0.25F, 0.25F);
    }

    private static float bezier(float s, float p1, float p2) {
        float inv = 1F - s;
        return 3F * inv * inv * s * p1 + 3F * inv * s * s * p2 + s * s * s;
    }

    private static float solve(float value, float p1, float p2) {
        float low = 0F, high = 1F;
        for (int i = 0; i < 24; i++) {
            float mid = (low + high) / 2F;
            if (bezier(mid, p1, p2) < value) low = mid;
            else high = mid;
        }
        return (low + high) / 2F;
    }

    /** The upward bow added to a flight along {@code path} at its middle: a tenth of its length, at least 0.12 blocks. */
    public static Vec3 bow(Vec3 path) {
        double length = path.length();
        if (length < 1.0E-4) return Vec3.ZERO;
        Vec3 along = path.scale(1.0 / length);
        Vec3 up = new Vec3(0, 1, 0).subtract(along.scale(along.y));
        double size = up.length();
        return size < 0.001 ? Vec3.ZERO : up.scale(Math.max(0.12, length * 0.1) / size);
    }

    /** A field of view between {@code from} and {@code to} at {@code t}, interpolated as a zoom (in the tangent of the half angle). */
    public static double zoom(float t, double from, double to) {
        double a = Math.tan(Math.toRadians(Mth.clamp(from, 1.0, 179.0)) / 2.0);
        double b = Math.tan(Math.toRadians(Mth.clamp(to, 1.0, 179.0)) / 2.0);
        return 2.0 * Math.toDegrees(Math.atan(a * Math.pow(b / a, t)));
    }

    /**
     * The vertical field of view that shows as much across as {@code fov} does at the aspect {@code keep} when the window is
     * narrower ({@code aspect} below it); unchanged otherwise, and never above 170 degrees.
     */
    public static double keepWidth(double fov, float keep, double aspect) {
        if (keep <= 0F || aspect >= keep || aspect <= 0) return fov;
        double wider = 2.0 * Math.toDegrees(Math.atan(Math.tan(Math.toRadians(fov) / 2.0) * keep / aspect));
        return Math.min(wider, 170.0);
    }

    /** The yaw (degrees, Minecraft's convention) of a direction. */
    public static float yaw(Vec3 dir) {
        return (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
    }

    /** The pitch (degrees, down positive) of a direction. */
    public static float pitch(Vec3 dir) {
        return (float) -Math.toDegrees(Math.atan2(dir.y, Math.sqrt(dir.x * dir.x + dir.z * dir.z)));
    }

    /**
     * One step of a critically damped spring from {@code value} towards {@code goal} ({@code state[0]} the value, {@code state[1]}
     * its speed) that settles in about {@code smoothTime} seconds; returns the new value.
     */
    public static float smoothDamp(float[] state, float goal, float smoothTime, float dt) {
        if (smoothTime <= 0F) {
            state[0] = goal;
            state[1] = 0F;
            return goal;
        }
        float omega = 2F / smoothTime;
        float x = omega * dt;
        float decay = 1F / (1F + x + 0.48F * x * x + 0.235F * x * x * x);
        float change = state[0] - goal;
        float temp = (state[1] + omega * change) * dt;
        state[1] = (state[1] - omega * temp) * decay;
        state[0] = goal + (change + temp) * decay;
        if (Math.abs(goal - state[0]) < 0.002F && Math.abs(state[1]) < 0.02F) {
            state[0] = goal;
            state[1] = 0F;
        }
        return state[0];
    }

    private CameraMath() {}
}
