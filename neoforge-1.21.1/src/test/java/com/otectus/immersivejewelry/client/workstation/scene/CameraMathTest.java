package com.otectus.immersivejewelry.client.workstation.scene;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The focus camera's curves. */
class CameraMathTest {

    @Test
    void theFlightStartsAndEndsWhereItShouldAndNeverTurnsBack() {
        assertEquals(0F, CameraMath.flight(0F), 1.0E-4F);
        assertEquals(1F, CameraMath.flight(1F), 1.0E-4F);
        float last = 0F;
        for (int i = 1; i <= 100; i++) {
            float now = CameraMath.flight(i / 100F);
            assertTrue(now >= last - 1.0E-5F, "eased flight goes back at " + i);
            last = now;
        }
        for (float t = 0F; t <= 1F; t += 0.05F) {
            assertEquals(t, CameraMath.flightInverse(CameraMath.flight(t)), 2.0E-3F, "inverse at " + t);
        }
    }

    @Test
    void theZoomJoinsBothFieldsOfView() {
        assertEquals(70.0, CameraMath.zoom(0F, 70.0, 46.0), 1.0E-6);
        assertEquals(46.0, CameraMath.zoom(1F, 70.0, 46.0), 1.0E-6);
        double middle = CameraMath.zoom(0.5F, 70.0, 46.0);
        assertTrue(middle < 70.0 && middle > 46.0);
    }

    @Test
    void aNarrowWindowSeesAsMuchAcross() {
        assertEquals(46.0, CameraMath.keepWidth(46.0, 1.6F, 16.0 / 9.0), 1.0E-6, "wide enough: unchanged");
        double narrow = CameraMath.keepWidth(46.0, 1.6F, 1.0);
        assertTrue(narrow > 46.0 && narrow <= 170.0, "narrower windows widen the view");
        double across = Math.tan(Math.toRadians(narrow) / 2.0) * 1.0;
        double wanted = Math.tan(Math.toRadians(46.0) / 2.0) * 1.6;
        assertEquals(wanted, across, 1.0E-6, "the same width across");
    }

    @Test
    void theBowLiftsTheMiddleOfAFlight() {
        Vec3 bow = CameraMath.bow(new Vec3(3, 0, 4));
        assertTrue(bow.y > 0.4, "a tenth of the length upwards");
        assertEquals(0.0, bow.x * 3 + bow.z * 4, 1.0E-9, "perpendicular to the path");
        assertEquals(Vec3.ZERO, CameraMath.bow(Vec3.ZERO));
    }

    @Test
    void aGlanceSettles() {
        float[] state = {0F, 0F};
        for (int i = 0; i < 200; i++) CameraMath.smoothDamp(state, 1F, 0.1F, 1F / 60F);
        assertEquals(1F, state[0], 1.0E-4F);
        assertEquals(0F, state[1], 1.0E-4F);
    }

    @Test
    void directionsGiveMinecraftsAngles() {
        assertEquals(0F, CameraMath.yaw(new Vec3(0, 0, 1)), 1.0E-4F, "south is yaw 0");
        assertEquals(90F, CameraMath.yaw(new Vec3(-1, 0, 0)), 1.0E-4F, "west is yaw 90");
        assertEquals(90F, CameraMath.pitch(new Vec3(0, -1, 0)), 1.0E-4F, "down is pitch 90");
    }
}
