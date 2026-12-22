package com.otectus.immersivejewelry.client.workstation;

import org.joml.Vector3f;

/** North-facing model pixels. Never share a mutable result with a scene or a pose. */
public final class StationVisualLayout {
    public record Anchor(float x, float y, float z) {
        public Vector3f point() { return new Vector3f(x, y, z); }
    }

    public static final Anchor LAP = new Anchor(9, 13, 9), PIVOT = new Anchor(2, 16, 11),
            CONTACT = new Anchor(8.5F, 13, 7.5F), CUP = new Anchor(2, 13, 2), RACK = new Anchor(13, 12, 1),
            LOUPE = new Anchor(1.5F, 15, 5.5F), LEVER = new Anchor(1.5F, 14, 10),
            PIECE = new Anchor(8, 17, 7.6F), DOCK = new Anchor(2, 14, 6), FOLIO = new Anchor(13.5F, 14.5F, 7),
            POUCH = new Anchor(2, 14.5F, 11), LAMP_HEAD = new Anchor(13, 15.5F, 13);
    public static final float SCALE = 0.4F;

    public static Vector3f tray(int i) { return new Vector3f(14.5F - i % 4, 14, 1.5F + 2 * (i / 4)); }
    public static Vector3f supply(int i) { return new Vector3f(1 + i * 1.5F, 14, 2); }
    public static Vector3f rear(int i) { return new Vector3f(11 - i * 2, 14.5F, 13.5F); }
    public static Vector3f lever(float pull) {
        return new Vector3f(0, 1, -0.5F).rotateX((float) (-Math.PI / 4) * pull).add(LEVER.point());
    }

    public static Vector3f scene(float x, float y, float z, float tilt) {
        return new Vector3f(x,y,z).rotateX((float) Math.toRadians(tilt)).mul(-SCALE, SCALE, -SCALE).add(PIECE.point());
    }

    public static Vector3f piece(Vector3f scene, float tilt) {
        return new Vector3f(scene).sub(PIECE.point()).mul(-1 / SCALE, 1 / SCALE, -1 / SCALE)
                .rotateX((float) Math.toRadians(-tilt));
    }

    public static Vector3f intersect(Vector3f camera, Vector3f cursor, float tilt) {
        return intersect(camera, cursor, tilt, 0F);
    }

    public static Vector3f intersect(Vector3f camera, Vector3f cursor, float tilt, float depth) {
        Vector3f origin = piece(camera, tilt);
        Vector3f ray = piece(cursor, tilt).sub(origin);
        if (Math.abs(ray.z) < 1e-4F) return null;
        float t = (depth - origin.z) / ray.z;
        return t < 0 ? null : origin.fma(t, ray);
    }

    private StationVisualLayout() {}
}
