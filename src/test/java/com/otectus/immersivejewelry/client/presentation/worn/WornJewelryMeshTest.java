package com.otectus.immersivejewelry.client.presentation.worn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WornJewelryMeshTest {
    private static final int LIGHT = 0x00900060;

    @Test
    void everyPosedVertexUsesEnvironmentalLightAnOverlayAndAUnitNormal() {
        PoseStack poses = new PoseStack();
        poses.mulPose(new Quaternionf().rotationXYZ(.3F, .7F, -.6F));
        poses.scale(.08F, .05F, .0625F);
        for (var place : WornJewelryRenderer.Place.values()) {
            for (boolean slim : new boolean[]{false, true}) {
                for (var cut : com.otectus.immersivejewelry.client.workstation.render.GemGeometry.Profile.values()) {
                    var sink = new Capture();
                    WornJewelryMesh.render(place, slim, true, sink, poses.last(), LIGHT, new int[12], cut);
                    assertTrue(sink.vertices > 0);
                    assertEquals(0, sink.vertices % 4);
                    assertEquals(3 * sink.vertices, sink.calls);
                }
            }
        }
    }

    @Test
    void accessoriesFitTheLimbAndLeaveTheEyesAndWristClear() {
        for (boolean slim : new boolean[]{false, true}) for (boolean outer : new boolean[]{false, true}) {
            float shell = (outer ? .25F : 0F) + 1F / 64;
            float hand = (slim ? 2F : 3F) + shell;
            var left = bounds(WornJewelryRenderer.Place.RING_LEFT, slim, outer);
            var right = bounds(WornJewelryRenderer.Place.RING_RIGHT, slim, outer);
            assertEquals(left.maxX, -right.minX, .0001F);
            assertEquals(left.minX, -right.maxX, .0001F);
            assertTrue(left.maxX > hand && left.maxX < hand + .25F && left.maxY < 10F);
            var cuff = bounds(WornJewelryRenderer.Place.BRACELET, slim, outer);
            assertTrue(cuff.maxX > hand && cuff.maxX < hand + .4F && cuff.minX < -1F - shell);
            assertTrue(cuff.maxY + .7F < left.minY);
            var neck = bounds(WornJewelryRenderer.Place.NECKLACE, slim, outer);
            assertEquals(-neck.minX, neck.maxX, .0001F);
            assertEquals(-2F - shell, neck.maxZ, .0001F);
            assertTrue(neck.minZ > -2.75F && neck.minY >= 0 && neck.maxY < 6);
            var head = bounds(WornJewelryRenderer.Place.HEAD, slim, outer);
            assertTrue(head.maxY <= -5F && head.minY >= -8F);
            assertEquals(4 + (outer ? .5F : 0F) + 1F/64 + .15625F, head.maxX, .0001F);
            assertTrue(head.minZ > -5F);
        }
    }

    private static Capture bounds(WornJewelryRenderer.Place place, boolean slim, boolean outer) {
        var sink = new Capture();
        WornJewelryMesh.render(place, slim, outer, sink, new PoseStack().last(), LIGHT, new int[12],
                com.otectus.immersivejewelry.client.workstation.render.GemGeometry.Profile.ROUND);
        return sink;
    }

    private static final class Capture implements VertexConsumer {
        int vertices, calls;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;

        private void point(float x, float y, float z) {
            assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z));
            minX = Math.min(minX,x); maxX = Math.max(maxX,x);
            minY = Math.min(minY,y); maxY = Math.max(maxY,y);
            minZ = Math.min(minZ,z); maxZ = Math.max(maxZ,z);
            vertices++;
        }

        @Override public VertexConsumer vertex(double x, double y, double z) {
            point((float) x,(float) y,(float) z);
            return this;
        }
        @Override public VertexConsumer color(int red, int green, int blue, int alpha) { assertEquals(255, alpha); return this; }
        @Override public VertexConsumer uv(float u, float v) { assertTrue(u >= 0 && u <= 1 && v >= 0 && v <= 1); return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { assertEquals(OverlayTexture.NO_OVERLAY, u | v << 16); calls++; return this; }
        @Override public VertexConsumer uv2(int u, int v) { assertEquals(LIGHT, u | v << 16); calls++; return this; }
        @Override public VertexConsumer normal(float x, float y, float z) {
            assertEquals(1, x*x + y*y + z*z, .0001F);
            calls++;
            return this;
        }
        @Override public void endVertex() {}
        @Override public void defaultColor(int red, int green, int blue, int alpha) {}
        @Override public void unsetDefaultColor() {}
    }
}
