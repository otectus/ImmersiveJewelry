package com.otectus.immersivejewelry.client.workstation.render;

import com.mojang.math.Axis;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A common tip origin and handle axis for held, docked and fallback tools. */
public final class Tools {
    public static void draw(Geo geo, BenchPainter.Tool tool, Vector3f at, Vector3f back,
                            float opening, boolean active, boolean fine) {
        var rig = JewelryRigs.of(tool);
        if (rig == null) return;
        geo.pose().pushPose();
        try {
            geo.pose().translate(at.x, at.y, at.z);
            geo.pose().mulPose(new Quaternionf().rotationTo(new Vector3f(0,0,1), new Vector3f(back).normalize()));
            if (JewelryRigs.tool(geo, rig, opening, active, fine)) return;
            geo.plain();
            int steel = JewelryPalette.TOOL_STEEL[3];
            int grip = fine ? JewelryPalette.FELT[2] : JewelryPalette.LEATHER[2];
            switch (tool) {
                case TWEEZERS, PLIERS -> {
                    boolean pliers = tool == BenchPainter.Tool.PLIERS;
                    float pivot = pliers ? 1 : 3;
                    for (int side = -1; side <= 1; side += 2) {
                        geo.pose().pushPose();
                        geo.pose().translate(0, 0, pivot);
                        geo.pose().mulPose(Axis.YP.rotationDegrees(-side * opening * (pliers ? 22.5F : 6F)));
                        float x = side * 0.5F;
                        geo.centred(x, 0, 0.5F - pivot, 0.5F, 0.5F, 0.5F, steel);
                        geo.centred(x, 0, 2 - pivot, 0.5F, 0.5F, 1, pliers ? grip : steel);
                        geo.pose().popPose();
                    }
                }
                case CLOTH -> geo.centred(0, 0, active ? 1.25F : 1, 1, 0.5F, 1, JewelryPalette.CLOTH_PAD);
                default -> {
                    int tip = tool == BenchPainter.Tool.BRUSH ? JewelryPalette.BRISTLE_LIGHT :
                            tool == BenchPainter.Tool.BURNISHER ? JewelryPalette.BRASS[3] : steel;
                    geo.centred(0, 0, active ? 0.7F : 0.5F, 0.5F, 0.5F, 0.5F, tip);
                    geo.centred(0, 0, 2, 0.5F, 0.5F, 1, grip);
                }
            }
        } finally {
            geo.pose().popPose();
        }
    }

    public static void resting(Geo geo, BenchPainter.Tool tool, Vector3f at) {
        draw(geo, tool, new Vector3f(at.x, at.y, at.z - (tool == BenchPainter.Tool.CLOTH ? 1 : 1.5F)),
                new Vector3f(0, 0, 1), 0, false, false);
    }

    private Tools() {}
}
