package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.workstation.station.StagingDrawer;

/** Small checks on the staging drawer's geometry for the smoke test. */
final class StagingDrawerChecks {
    /** Whether a staged stack stands inside the drawer's walls. */
    static boolean inside(StagingDrawer.Pose pose) {
        float half = StagingDrawer.ITEM_SIZE / 2F;
        for (StagingDrawer.Surface s : StagingDrawer.SURFACES) {
            if (pose.x() >= s.x0() + half - 1.0E-3F && pose.x() <= s.x1() - half + 1.0E-3F
                    && pose.z() >= s.z0() + half - 1.0E-3F && pose.z() <= s.z1() - half + 1.0E-3F) return true;
        }
        return false;
    }

    private StagingDrawerChecks() {}
}
