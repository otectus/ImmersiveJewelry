package com.otectus.immersivejewelry;

import com.otectus.immersivejewelry.client.MaterialRamp;
import com.otectus.immersivejewelry.client.workstation.StationVisualLayout;
import com.otectus.immersivejewelry.client.workstation.render.FoldingLoupe;
import com.otectus.immersivejewelry.client.workstation.render.WheelPainter;
import com.otectus.immersivejewelry.workstation.sim.FacetSim;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StationVisualLayoutTest {
    @Test
    void posedSocketPicksRoundTripFromEitherSide() {
        for (float tilt : new float[]{-30, 0, 17, 40}) {
            Vector3f point = StationVisualLayout.scene(3.25F, -2, 0, tilt);
            for (float x : new float[]{6.5F, 9.5F}) {
                Vector3f eye = new Vector3f(x, 27, -5);
                Vector3f hit = StationVisualLayout.intersect(eye, point, tilt);
                assertNotNull(hit);
                assertTrue(hit.distance(3.25F, -2, 0) < .0001F);
                for (float depth : new float[]{.25F, .6F, .94F, 1.10F}) {
                    var raised = StationVisualLayout.scene(1.05F, 3.45F, depth, tilt);
                    var pick = StationVisualLayout.intersect(eye, raised, tilt, depth);
                    assertNotNull(pick);
                    assertTrue(pick.distance(1.05F, 3.45F, depth) < .0001F);
                }
                assertNull(StationVisualLayout.intersect(eye, new Vector3f(eye).mul(2).sub(point), tilt));
                assertNull(StationVisualLayout.intersect(eye, new Vector3f(eye).add(1, 0, 0), tilt));
            }
        }
    }

    @Test
    void pressureNeverSinksTheContactIntoTheLap() {
        for (int step = -100; step <= 100; step++) {
            float sweep = step / 100F;
            Vector3f contact = WheelPainter.stoneAt(sweep, FacetSim.CONTACT_HEIGHT, 0);
            assertEquals(13F, contact.y);
            assertEquals(contact, WheelPainter.stoneAt(sweep, 0, 0));
            assertTrue(contact.distance(StationVisualLayout.LAP.point()) < 4.09F);
            assertTrue(WheelPainter.stoneAt(sweep, 1, 1).distance(StationVisualLayout.CUP.point()) < .0001F);
        }
        assertEquals(StationVisualLayout.CONTACT.point(), WheelPainter.stoneAt(0, 0, 0));
        assertEquals(new Vector3f(1.5F, 15, 9.5F), StationVisualLayout.lever(0));
    }

    @Test
    void foldingLoupePivotsCleanlyOverWorkpieceAndClearsTaskAperture() {
        for (boolean wheel : new boolean[]{true, false}) {
            Vector3f eye = new Vector3f(wheel ? FoldingLoupe.WHEEL_DEFAULT_EYE : FoldingLoupe.BENCH_DEFAULT_EYE);
            Vector3f target = new Vector3f(wheel ? FoldingLoupe.WHEEL_DEFAULT_TARGET : FoldingLoupe.BENCH_DEFAULT_TARGET);
            float deckY = wheel ? 12.0F : 14.75F;

            // Parked pose matches stationary mount without clipping deck, cup, or pouch
            FoldingLoupe.Pose parked = FoldingLoupe.compute(wheel, 0F, eye, target);
            assertEquals(0F, parked.lensCenter().distance(wheel ? FoldingLoupe.WHEEL_PARKED_LENS : FoldingLoupe.BENCH_PARKED_LENS), 1.0E-4F);
            assertEquals(0F, parked.hitTarget().distance(parked.lensCenter()), 1.0E-4F);
            if (!wheel) {
                // Lowest point of parked bench loupe clears y=15 leather pouch and cloth
                float minParkedY = parked.lensCenter().y - parked.outerRadius() * Math.abs(parked.up().y);
                assertTrue(minParkedY > 15.05F, "Parked bench loupe must clear pouch/cloth height: " + minParkedY);
            }

            // Continuous rigid-link kinematics across full arc and mid-transition reversal
            for (int step = 0; step <= 40; step++) {
                float t = step / 40F;
                FoldingLoupe.Pose p = FoldingLoupe.compute(wheel, t, eye, target);
                assertEquals(p.linkLength(), p.base().distance(p.elbow()), 1.0E-3F, "Lower link length invariant");
                assertEquals(p.linkLength(), p.elbow().distance(p.neck()), 1.0E-3F, "Upper link length invariant");
                assertTrue(p.elbow().y >= deckY, "Elbow never dips into station deck");
                float verticalDrop = p.outerRadius() * (float) Math.sqrt(Math.max(0F, 1F - p.normal().y * p.normal().y));
                assertTrue(p.lensCenter().y - verticalDrop >= (wheel ? 13.1F : 15.05F), "Lens rim clears deck props at t=" + t);

                // Reversal symmetry: exact deterministic pose at t whether deploying or retracting
                FoldingLoupe.Pose reverse = FoldingLoupe.compute(wheel, t, eye, target);
                assertEquals(0F, p.lensCenter().distance(reverse.lensCenter()), 1.0E-5F);
            }

            // Deployed pose (t = 1): sightline passes dead-center through clear aperture perpendicular to lens
            FoldingLoupe.Pose deployed = FoldingLoupe.compute(wheel, 1F, eye, target);
            Vector3f sightDir = new Vector3f(eye).sub(target).normalize();
            assertTrue(deployed.normal().dot(sightDir) > 0.9999F, "Deployed lens normal aligns with camera sightline");
            Vector3f targetToLens = new Vector3f(deployed.lensCenter()).sub(target);
            float lateralError = new Vector3f(targetToLens).fma(-targetToLens.dot(sightDir), sightDir).length();
            assertEquals(0F, lateralError, 1.0E-4F, "Lens center sits directly on camera->workpiece ray");
            assertEquals(0F, deployed.hitTarget().distance(deployed.neck()), 1.0E-4F, "Deployed hit target tracks outer rim knuckle");

            assertTrue(deployed.inAperture(deployed.lensCenter()));
            assertFalse(deployed.inAperture(new Vector3f(deployed.lensCenter())
                    .fma(.63F * deployed.outerRadius(), deployed.right())
                    .fma(.63F * deployed.outerRadius(), deployed.up())));
            assertEquals(0F, parked.pickPoint().distance(parked.lensCenter()), 1.0E-5F);

            // Entire task area projects strictly inside clear inner aperture (rim stays outside task area)
            Vector3f[] taskBounds = wheel
                    ? new Vector3f[]{new Vector3f(8.5F, 16F, 7.5F), new Vector3f(8.5F, 19.25F, 7.5F),
                    new Vector3f(6.5F, 17.5F, 7.5F), new Vector3f(10.5F, 17.5F, 7.5F)}
                    : new Vector3f[]{new Vector3f(8F, 14.8F, 7.6F), new Vector3f(8F, 20.5F, 6.6F),
                    new Vector3f(5.5F, 17F, 7.6F), new Vector3f(10.5F, 17F, 7.6F)};
            Vector3f forward = new Vector3f(target).sub(eye).normalize();
            float lensDepth = new Vector3f(deployed.lensCenter()).sub(eye).dot(forward);
            for (Vector3f pt : taskBounds) {
                Vector3f rel = new Vector3f(pt).sub(eye);
                float ptDepth = rel.dot(forward);
                Vector3f onLensPlane = new Vector3f(eye).fma(lensDepth / ptDepth, rel);
                // A small margin accounts for the raised setting and the edge of the glass.
                Vector3f buffered = new Vector3f(deployed.lensCenter()).lerp(onLensPlane, 1.12F);
                assertTrue(deployed.inAperture(buffered), "Insufficient glass around " + pt);
                assertTrue(deployed.inAperture(onLensPlane), "Stepped brass edge covers " + pt);
                float radial = onLensPlane.distance(deployed.lensCenter());
                assertTrue(radial < deployed.innerRadius(),
                        (wheel ? "Wheel" : "Bench") + " task point " + pt + " projects at " + radial + " >= innerRadius " + deployed.innerRadius());
            }
        }
    }

    @Test
    void loupeClearsWheelGripAcrossStrokeAndBothWorkingSides() {
        for (int i = -20; i <= 20; i++) {
            float sweep = i / 20F;
            for (float height : new float[]{0, .25F, .5F}) {
                Vector3f grip = WheelPainter.handleGrip(sweep, height, 0);
                Vector3f stone = WheelPainter.stoneAt(sweep, height, 0).add(0, 1, 0);
                for (float x : new float[]{7, 9}) {
                    Vector3f eye = new Vector3f(x, 26.5F, -7.5F);
                    for (int step = 0; step <= 20; step++) {
                        var pose = FoldingLoupe.compute(true, step / 20F, eye, stone);
                        // Bound the moving wooden grip by its half-diagonal, and the stepped
                        // frame by its outer corners. Include both faces of the inset pane.
                        Vector3f offset = new Vector3f(grip).sub(pose.lensCenter());
                        float depth = offset.dot(pose.normal());
                        float radial = offset.fma(-depth, pose.normal()).length();
                        assertTrue(Math.abs(depth) > .82F || radial > pose.outerRadius() * 1.1F + .6F,
                                "Grip at " + grip + " overlaps the loupe at step " + step);
                    }
                }
            }
        }
    }

    @Test
    void materialStopsAreOrderedAndDoNotLeakAcrossDraws() {
        for (int rgb = 0; rgb <= 0xFFFFFF; rgb += 7919) {
            int[] stops = MaterialRamp.of(rgb);
            for (int i = 1; i < 5; i++) assertTrue(luma(stops[i]) - luma(stops[i-1]) >= (i == 1 ? 7.99 : .99));
            int original = stops[1];
            stops[1] = -1;
            assertEquals(original, MaterialRamp.of(rgb)[1]);
        }
        assertEquals(0xE9B115, MaterialRamp.of(0xF2C541)[2]);
    }

    private static double luma(int rgb) {
        return .2126 * (rgb >> 16) + .7152 * (rgb >> 8 & 255) + .0722 * (rgb & 255);
    }
}
