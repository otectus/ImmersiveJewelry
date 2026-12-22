package com.otectus.immersivejewelry.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivejewelry.block.StationBlock;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.client.presentation.PresentationClock;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import com.otectus.immersivejewelry.client.workstation.StationStates;
import com.otectus.immersivejewelry.client.workstation.render.Geo;
import com.otectus.immersivejewelry.client.workstation.render.WheelPainter;
import com.otectus.immersivejewelry.client.workstation.scene.ClientStations;
import com.otectus.immersivejewelry.client.workstation.scene.SceneRendering;
import com.otectus.immersivejewelry.client.workstation.scene.StationView;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * The Lapidary Wheel's moving parts, the one renderer of them: the station's scene when it has one (the behaviour's painter with
 * whoever works there, the particles, the pointer's outline), the wheel at rest otherwise (a demonstration's wheel, or before the
 * scenes loaded). Authored north-facing (front at -z), as the scene and the block model.
 */
public class LapidaryWheelRenderer implements BlockEntityRenderer<LapidaryWheelBlockEntity> {

    public LapidaryWheelRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(LapidaryWheelBlockEntity wheel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // A demonstration's wheel (Ponder) is never a scene of the world: it is drawn at rest, from its own state.
        StationView view = PresentationClock.isPreview(wheel.getLevel()) ? null : ClientStations.get().view(wheel);
        Direction facing = wheel.getBlockState().getValue(StationBlock.FACING);
        int lit = LightTexture.pack(Math.max(LightTexture.block(light), 12), LightTexture.sky(light));
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180F - facing.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        pose.scale(1F / 16F, 1F / 16F, 1F / 16F);
        if (view != null && view.painted()) {
            view.paint(pose, buffers, lit);
            SceneRendering.extras(view, pose, buffers, lit);
        } else {
            boolean animate = ClientConfig.get(ClientConfig.WORKSTATION_ANIMATIONS);
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            boolean highDetail = cam == null || cam.getPosition().distanceToSqr(
                    wheel.getBlockPos().getX() + 0.5D, wheel.getBlockPos().getY() + 0.5D, wheel.getBlockPos().getZ() + 0.5D) <= 100.0D;
            JewelryRigs.drawing(wheel, () -> WheelPainter.draw(new Geo(pose, buffers, lit),
                    StationStates.wheel(wheel, animate ? wheel.renderAngle(partialTick) : 0F),
                    wheel.getLevel() == null ? 0F : wheel.getLevel().getGameTime() + partialTick, highDetail));
        }
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(LapidaryWheelBlockEntity wheel) {
        return wheel.renderBounds();
    }
}
