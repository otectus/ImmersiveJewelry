package com.otectus.immersivejewelry.workstation.station;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Jeweler's Bench's staging drawer as both sides know it: its two felt compartments (scene pixels of the north-facing bench,
 * written where the drawer stands open), how far it slides, how large a staged stack stands, and where each of the four staged
 * stacks stands ({@link Pose}). The painter draws the drawer from the same numbers, the client aims a carried stack with them and
 * the server clamps every pose it is sent into them, so a pose can never put a stack outside the drawer's walls.
 *
 * <p>Poses are presentation: they never decide which stack is where (the bench's {@code staging} array does) and a stack without
 * one stands at the first free {@link #spot}. A pose is dropped when its stack leaves or changes identity.</p>
 */
public final class StagingDrawer {
    /** One felt compartment: its floor rectangle and height. */
    public record Surface(float x0, float z0, float x1, float z1, float height) {
        public boolean holds(float x, float z, float margin) {
            return x >= x0 - margin && x <= x1 + margin && z >= z0 - margin && z <= z1 + margin;
        }

        public float centreX() { return (x0 + x1) / 2F; }
        public float centreZ() { return (z0 + z1) / 2F; }
    }

    /** The two compartments, right (from the worker) then left, either side of the divider at x 7.5. */
    public static final List<Surface> SURFACES = List.of(
            new Surface(7.6F, 1.25F, 9.7F, 3.45F, 14F),
            new Surface(5.3F, 1.25F, 7.4F, 3.45F, 14F));
    /** How far the drawer slides (scene pixels, along +z as it shuts into its case). */
    public static final float TRAVEL = 3F;
    /** The width a staged stack is drawn at, and its footprint (scene pixels). */
    public static final float ITEM_SIZE = 1.05F;
    /** How far apart two staged stacks' centres must stand (scene pixels). */
    public static final float SPACING = 0.95F;
    /** A turn of a staged stack, one notch of the mouse wheel (degrees). */
    public static final float TURN_STEP = 15F;
    /** Where stacks without a pose stand: two rows in each compartment. */
    private static final float[][] SPOTS = {{8.65F, 1.8F}, {6.35F, 1.8F}, {8.65F, 2.9F}, {6.35F, 2.9F}};

    /**
     * Where a staged stack stands: {@code x}, {@code z} on a compartment's felt (drawer open) and its turn about the vertical in
     * degrees.
     */
    public record Pose(float x, float z, float turn) {
        public Pose {
            turn = Mth.wrapDegrees(turn);
        }

        public CompoundTag save(int slot) {
            CompoundTag tag = new CompoundTag();
            tag.putByte("Slot", (byte) slot);
            tag.putFloat("X", x);
            tag.putFloat("Z", z);
            tag.putFloat("Turn", turn);
            return tag;
        }

        @Nullable
        public static Pose load(CompoundTag tag) {
            return clamped(tag.getFloat("X"), tag.getFloat("Z"), tag.getFloat("Turn"));
        }

        public Pose turned(float degrees) {
            return new Pose(x, z, turn + degrees);
        }
    }

    /** The compartment a point is over (with a little margin), or null. */
    @Nullable
    public static Surface surfaceAt(float x, float z) {
        for (Surface surface : SURFACES) if (surface.holds(x, z, 0.4F)) return surface;
        return null;
    }

    /**
     * A pose inside the drawer's walls: the point is moved onto the nearest compartment and kept half a footprint from its walls.
     * Null for a value that is not a number.
     */
    @Nullable
    public static Pose clamped(float x, float z, float turn) {
        if (!Float.isFinite(x) || !Float.isFinite(z) || !Float.isFinite(turn)) return null;
        Surface best = SURFACES.get(0);
        float bestD = Float.MAX_VALUE;
        for (Surface surface : SURFACES) {
            float dx = Math.max(0F, Math.max(surface.x0() - x, x - surface.x1()));
            float dz = Math.max(0F, Math.max(surface.z0() - z, z - surface.z1()));
            float d = dx * dx + dz * dz;
            if (d < bestD) {
                bestD = d;
                best = surface;
            }
        }
        float half = ITEM_SIZE / 2F;
        float cx = Mth.clamp(x, best.x0() + half, best.x1() - half);
        float cz = Mth.clamp(z, best.z0() + half, best.z1() - half);
        return new Pose(cx, cz, turn);
    }

    /** Whether a stack centred at {@code x}, {@code z} would stand clear of every other placed pose (index {@code self} aside). */
    public static boolean clear(@Nullable Pose[] poses, int self, float x, float z) {
        if (poses == null) return true;
        for (int i = 0; i < poses.length; i++) {
            Pose other = poses[i];
            if (i == self || other == null) continue;
            float dx = other.x() - x, dz = other.z() - z;
            if (dx * dx + dz * dz < SPACING * SPACING) return false;
        }
        return true;
    }

    /**
     * The clear spot nearest {@code wanted} on its compartment (or on the other one), searched on a fine grid; null when no place
     * of the drawer is clear. Used so a stack is never put down inside another one.
     */
    @Nullable
    public static Pose nearestClear(@Nullable Pose[] poses, int self, Pose wanted) {
        if (clear(poses, self, wanted.x(), wanted.z())) return wanted;
        Pose best = null;
        float bestD = Float.MAX_VALUE;
        float half = ITEM_SIZE / 2F;
        for (Surface surface : SURFACES) {
            for (float x = surface.x0() + half; x <= surface.x1() - half + 1.0E-3F; x += 0.1F) {
                for (float z = surface.z0() + half; z <= surface.z1() - half + 1.0E-3F; z += 0.1F) {
                    if (!clear(poses, self, x, z)) continue;
                    float dx = x - wanted.x(), dz = z - wanted.z();
                    float d = dx * dx + dz * dz;
                    if (d < bestD) {
                        bestD = d;
                        best = new Pose(x, z, wanted.turn());
                    }
                }
            }
        }
        return best;
    }

    /** Where a stack without a pose stands: the first of the drawer's own spots clear of the others, or the first spot. */
    public static Pose spot(@Nullable Pose[] poses, int self) {
        for (float[] spot : SPOTS) {
            if (clear(poses, self, spot[0], spot[1])) return new Pose(spot[0], spot[1], 0F);
        }
        float[] spot = SPOTS[Math.floorMod(self, SPOTS.length)];
        Pose near = nearestClear(poses, self, new Pose(spot[0], spot[1], 0F));
        return near != null ? near : new Pose(spot[0], spot[1], 0F);
    }

    /** Saves the poses of the places that have one. */
    public static ListTag save(Pose[] poses) {
        ListTag list = new ListTag();
        for (int i = 0; i < poses.length; i++) if (poses[i] != null) list.add(poses[i].save(i));
        return list;
    }

    /** Reads saved poses into {@code into} (cleared first); entries for places out of range or not numbers are skipped. */
    public static void load(ListTag list, Pose[] into) {
        java.util.Arrays.fill(into, null);
        for (Tag t : list) {
            if (!(t instanceof CompoundTag entry)) continue;
            int slot = entry.getByte("Slot");
            if (slot >= 0 && slot < into.length) into[slot] = Pose.load(entry);
        }
    }

    /**
     * The poses a bench saved by Immersive Jewelry 1.3.0 or 1.3.1 kept in Diegesis' part of its state ({@code Station}: a list
     * {@code poses} of {@code Group}, {@code Slot}, {@code x}, {@code z} and a rotation quaternion {@code qx..qw}). Only the
     * drawer's entries are read; the turn about the vertical is taken from the quaternion and whatever a stack stood on is
     * forgotten (stacks stand on the felt now), so every migrated stack stands where it stood, side by side.
     */
    public static void migrate(CompoundTag station, Pose[] into) {
        Pose[] read = new Pose[into.length];
        for (Tag t : station.getList("poses", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            if (!JewelryStations.STAGING.equals(entry.getString("Group"))) continue;
            int slot = entry.getInt("Slot");
            if (slot < 0 || slot >= read.length) continue;
            float qx = entry.getFloat("qx"), qy = entry.getFloat("qy"), qz = entry.getFloat("qz"), qw = entry.getFloat("qw");
            // The yaw of the rotation: the heading the quaternion gives the x axis, measured about +y.
            float yaw = (float) Math.toDegrees(Math.atan2(2.0 * (qw * qy + qx * qz), 1.0 - 2.0 * (qy * qy + qx * qx)));
            read[slot] = clamped(entry.getFloat("x"), entry.getFloat("z"), Float.isFinite(yaw) ? yaw : 0F);
        }
        // In order of their places: the first keeps its spot, one that stood on it (or inside it) steps beside it.
        java.util.Arrays.fill(into, null);
        for (int i = 0; i < read.length; i++) {
            if (read[i] == null) continue;
            Pose clear = nearestClear(into, i, read[i]);
            into[i] = clear != null ? clear : read[i];
        }
    }

    private StagingDrawer() {}
}
