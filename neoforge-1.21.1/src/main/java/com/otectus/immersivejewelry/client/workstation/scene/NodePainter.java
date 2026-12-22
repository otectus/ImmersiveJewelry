package com.otectus.immersivejewelry.client.workstation.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

/** Draws a node's look in scene pixels (the station's {@code work} node draws every moving part). */
@FunctionalInterface
public interface NodePainter {
    void paint(PoseStack pose, MultiBufferSource buffers, int light);
}
