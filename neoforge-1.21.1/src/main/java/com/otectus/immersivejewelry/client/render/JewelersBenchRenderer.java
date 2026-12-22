package com.otectus.immersivejewelry.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivejewelry.block.StationBlock;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.client.presentation.PresentationClock;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import com.otectus.immersivejewelry.client.workstation.StationStates;
import com.otectus.immersivejewelry.client.workstation.render.BenchItems;
import com.otectus.immersivejewelry.client.workstation.render.BenchPainter;
import com.otectus.immersivejewelry.client.workstation.render.Geo;
import com.otectus.immersivejewelry.client.workstation.scene.ClientStations;
import com.otectus.immersivejewelry.client.workstation.scene.SceneRendering;
import com.otectus.immersivejewelry.client.workstation.scene.StationView;
import com.otectus.immersivejewelry.workstation.station.JewelryStations;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * The Jeweler's Bench, the one renderer of everything on it: the station's scene when it has one (the behaviour's painter with
 * whoever works there, the particles, the pointer's outline), the idle bench otherwise (a demonstration's bench, or before the
 * scenes loaded), and always the real stacks in its jars and drawer.
 */
public class JewelersBenchRenderer implements BlockEntityRenderer<JewelersBenchBlockEntity> {

    public JewelersBenchRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(JewelersBenchBlockEntity bench, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // A demonstration's bench (Ponder) is never a scene of the world: it is drawn idle, from its own state.
        StationView view = PresentationClock.isPreview(bench.getLevel()) ? null : ClientStations.get().view(bench);
        Direction facing = bench.getBlockState().getValue(StationBlock.FACING);
        BenchItems.Look look = BenchItems.Look.of(view != null ? view.scene() : ClientStations.get().scene(JewelryStations.BENCH_ID));
        int lit = BenchItems.lit(light, look);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180F - facing.toYRot()));
        pose.translate(-0.5, 0, -0.5);
        pose.scale(1F / 16F, 1F / 16F, 1F / 16F);
        if (view != null && view.painted()) {
            view.paint(pose, buffers, lit);
        } else {
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            boolean highDetail = cam == null || cam.getPosition().distanceToSqr(
                    bench.getBlockPos().getX() + 0.5D, bench.getBlockPos().getY() + 0.5D, bench.getBlockPos().getZ() + 0.5D) <= 100.0D;
            JewelryRigs.drawing(bench, () -> BenchPainter.draw(new Geo(pose, buffers, lit), StationStates.bench(bench), 0F, highDetail));
        }
        float shut = SceneRendering.drawerShut(view, bench);
        BenchItems.draw(bench, pose, buffers, lit, look, facing, shut, SceneRendering.drawerShown(view, bench), SceneRendering.hoveredStaged(view));
        StagingDrawer.Pose spot = SceneRendering.preview(view);
        if (spot != null) BenchItems.preview(bench, SceneRendering.carried(view), spot, pose, buffers, lit, look, shut);
        if (view != null) SceneRendering.extras(view, pose, buffers, lit);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(JewelersBenchBlockEntity bench) {
        return bench.renderBounds();
    }
}
