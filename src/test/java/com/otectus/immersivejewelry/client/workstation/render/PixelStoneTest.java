package com.otectus.immersivejewelry.client.workstation.render;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PixelStoneTest {
    @Test
    void visibleShellHasOutwardFacesAndRestsOnTheContactPlane() {
        for (var cut : GemGeometry.Profile.values()) {
            var shape = cut == GemGeometry.Profile.ROUGH ? GemGeometry.rough(123) : GemGeometry.finished(cut,123,8);
            var shell = shape.pixels();
            assertSame(shell,shape.pixels());
            assertTrue(shell.tiles.size() > 20);
            assertTrue(shell.bond > .06F);
            for (var tile : shell.tiles) {
                assertTrue(new Vector3f(tile.b()).sub(tile.a()).cross(new Vector3f(tile.c()).sub(tile.a())).dot(tile.normal()) > 0);
                assertTrue(tile.face() >= 0 && tile.face() < shape.faces().size());
            }
            for (int i = 0; i < 48; i++) {
                var down = new Vector3f(0,i < 24 ? -1 : 1,0).rotateX(.73F).rotateY(i * .262F);
                float offset = shell.support(down) * 2;
                float lowest = Float.MAX_VALUE;
                for (var tile : shell.tiles) {
                    for (var p : new Vector3f[]{tile.a(),tile.b(),tile.c(),tile.d()})
                        lowest = Math.min(lowest,offset - 2 * p.dot(down));
                }
                assertEquals(0,lowest,.001F);
            }
        }
    }

    @Test
    void mountedCrownsClearTheFaceOfEveryFrame() {
        for (var body : DesignLayout.Body.values()) {
            float front = FrameRenderer.surface(body).thickness() * .5F;
            for (var profile : GemGeometry.Profile.values()) {
                if (profile == GemGeometry.Profile.ROUGH) continue;
                for (var tile : GemGeometry.finished(profile,123,8).pixels().tiles) {
                    if (tile.normal().y < .9F || tile.stop() == 0) continue;
                    // The setting rotates crown +Y onto the frame's +Z, before the overall piece tilt.
                    float z = FrameRenderer.settingDepth(body) + BenchPainter.STONE_FRONT + tile.a().y * 1.9F / 1.05F;
                    assertTrue(z > front, body + " " + profile + " at " + z);
                }
            }
        }
    }

    @Test
    void polishedCrownMatchesEveryOpaqueItemTexel() {
        for (var profile : GemGeometry.Profile.values()) {
            if (profile == GemGeometry.Profile.ROUGH) continue;
            var art = ItemPixels.gem(profile);
            var pixels = GemGeometry.finished(profile, 123, 8).pixels();
            var crown = pixels.tiles.stream().filter(t -> t.normal().y > .9F).toList();
            int index = 0;
            for (int i = 0; i < 256; i++) {
                if (art.charAt(i) == '.') continue;
                var cell = crown.get(index++);
                assertEquals(art.charAt(i) - '0',cell.stop(),profile.name());
                assertEquals((i%16 - 7.5F)*PixelStone.STEP,cell.a().x,.0001F,profile.name());
                assertEquals((i/16 - 6.5F)*PixelStone.STEP,cell.a().z,.0001F,profile.name());
            }
            assertEquals(index,crown.size());
        }
    }

    @Test
    void cuttingOnlyRemovesMaterialFromTheSteppedSurface() {
        float[] target = {1,1,1,1};
        float last = Float.MAX_VALUE;
        for (int i = 0; i <= 24; i++) {
            float t = i/24F;
            var shape = GemGeometry.shape(GemGeometry.Profile.BRILLIANT,17,new float[]{t,t,t,t},target,0,t);
            float volume = 0;
            for (var tile : shape.pixels().tiles) {
                var area = new Vector3f(tile.b()).sub(tile.a()).cross(new Vector3f(tile.d()).sub(tile.a()));
                volume += tile.a().dot(area) / 3;
            }
            assertTrue(volume > 0 && volume <= last+.002F);
            last = volume;
        }
    }
}
