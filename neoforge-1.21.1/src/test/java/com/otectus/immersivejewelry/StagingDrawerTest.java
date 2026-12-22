package com.otectus.immersivejewelry;

import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The staging drawer's geometry and the poses of its stacks: inside the walls, never inside each other, kept across saves. */
class StagingDrawerTest {

    private static boolean inside(StagingDrawer.Pose pose) {
        float half = StagingDrawer.ITEM_SIZE / 2F;
        for (StagingDrawer.Surface s : StagingDrawer.SURFACES) {
            if (pose.x() >= s.x0() + half - 1.0E-4F && pose.x() <= s.x1() - half + 1.0E-4F
                    && pose.z() >= s.z0() + half - 1.0E-4F && pose.z() <= s.z1() - half + 1.0E-4F) return true;
        }
        return false;
    }

    @Test
    void aPoseIsAlwaysInsideTheWalls() {
        float[][] tries = {{0F, 0F}, {100F, -50F}, {8.65F, 1.8F}, {7.5F, 2.3F}, {-3F, 9F}, {6.35F, 3.4F}};
        for (float[] t : tries) {
            StagingDrawer.Pose pose = StagingDrawer.clamped(t[0], t[1], 400F);
            assertNotNull(pose);
            assertTrue(inside(pose), "outside the walls: " + pose);
            assertTrue(pose.turn() >= -180F && pose.turn() <= 180F, "turn wrapped");
        }
        assertNull(StagingDrawer.clamped(Float.NaN, 2F, 0F), "a pose that is not a number is refused");
        assertNull(StagingDrawer.clamped(8F, Float.POSITIVE_INFINITY, 0F));
    }

    @Test
    void stacksNeverStandInsideEachOther() {
        StagingDrawer.Pose[] poses = new StagingDrawer.Pose[4];
        for (int i = 0; i < poses.length; i++) {
            StagingDrawer.Pose wanted = StagingDrawer.clamped(8.65F, 1.8F, 0F);
            StagingDrawer.Pose pose = StagingDrawer.nearestClear(poses, i, wanted);
            assertNotNull(pose, "the drawer holds four stacks");
            poses[i] = pose;
        }
        for (int i = 0; i < poses.length; i++) {
            assertTrue(inside(poses[i]));
            assertTrue(StagingDrawer.clear(poses, i, poses[i].x(), poses[i].z()), "stack " + i + " overlaps another");
        }
    }

    @Test
    void stacksWithoutAPoseGetTheirOwnSpots() {
        StagingDrawer.Pose[] poses = new StagingDrawer.Pose[4];
        for (int i = 0; i < poses.length; i++) poses[i] = StagingDrawer.spot(poses, i);
        for (int i = 0; i < poses.length; i++) {
            for (int j = i + 1; j < poses.length; j++) {
                assertFalse(poses[i].x() == poses[j].x() && poses[i].z() == poses[j].z(), "two stacks on one spot");
            }
            assertTrue(StagingDrawer.clear(poses, i, poses[i].x(), poses[i].z()));
        }
    }

    @Test
    void posesSurviveASave() {
        StagingDrawer.Pose[] poses = {StagingDrawer.clamped(8.6F, 2F, 30F), null, StagingDrawer.clamped(6.3F, 3F, -45F), null};
        ListTag saved = StagingDrawer.save(poses);
        assertEquals(2, saved.size());
        StagingDrawer.Pose[] back = new StagingDrawer.Pose[4];
        StagingDrawer.load(saved, back);
        assertEquals(poses[0], back[0]);
        assertNull(back[1]);
        assertEquals(poses[2], back[2]);
    }

    /** A bench of 1.3.0/1.3.1 kept its stacks' places in Diegesis' state; they come back where they stood, side by side. */
    @Test
    void diegesisPosesMigrate() {
        CompoundTag station = new CompoundTag();
        ListTag list = new ListTag();
        list.add(entry("staging", 0, 8.6F, 2.0F, 90F, -1));
        list.add(entry("staging", 2, 8.6F, 2.0F, 0F, 0)); // stood on stack 0: now beside it
        list.add(entry("supplies", 1, 1F, 1F, 0F, -1)); // another group: ignored
        station.put("poses", list);
        StagingDrawer.Pose[] poses = new StagingDrawer.Pose[4];
        StagingDrawer.migrate(station, poses);
        assertNotNull(poses[0]);
        assertNull(poses[1]);
        assertNotNull(poses[2]);
        assertNull(poses[3]);
        assertEquals(90F, poses[0].turn(), 0.01F, "the turn about the vertical is read from the quaternion");
        assertTrue(StagingDrawer.clear(poses, 0, poses[0].x(), poses[0].z()));
        assertTrue(StagingDrawer.clear(poses, 2, poses[2].x(), poses[2].z()), "a stack that stood on another stands beside it");
        assertTrue(inside(poses[0]) && inside(poses[2]));
    }

    private static CompoundTag entry(String group, int slot, float x, float z, float yawDegrees, int on) {
        CompoundTag tag = new CompoundTag();
        float half = (float) Math.toRadians(yawDegrees) / 2F;
        tag.putFloat("x", x);
        tag.putFloat("y", 14.12F);
        tag.putFloat("z", z);
        tag.putFloat("lift", 0F);
        tag.putFloat("qx", 0F);
        tag.putFloat("qy", (float) Math.sin(half));
        tag.putFloat("qz", 0F);
        tag.putFloat("qw", (float) Math.cos(half));
        tag.putFloat("scale", 1F);
        tag.putInt("on", on);
        tag.putString("Group", group);
        tag.putInt("Slot", slot);
        return tag;
    }
}
