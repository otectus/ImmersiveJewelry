package com.otectus.immersivejewelry.client.workstation.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.workstation.scene.SceneDefinition;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The real stacks the bench keeps loose, drawn as themselves in the bench's own frame (scene pixels): the supply jars' contents
 * standing in the glass with their counts turned to the viewer, the staging drawer's stacks lying where they were put (a cut stone
 * as the stone, anything else as its item), and the carried stack where it would stand in the drawer. Everyone sees the same, from
 * the bench's synced arrays and poses; the drawer's stacks slide with it and are hidden while it is shut.
 *
 * <p>Natural motion (the scene's placing has physics; {@code looseItemMotion} NATURAL, or AUTO without reduced motion) lets a
 * stack that was just put down settle from a hand's height onto the felt; calm motion puts it there at once. A watcher who arrives
 * later sees every stack at rest.</p>
 */
public final class BenchItems {
    /** How high above the felt a stack is let go, and how long it takes to settle (natural motion). */
    private static final float DROP = 0.5F, SETTLE_SECONDS = 0.16F;
    private static final Map<JewelersBenchBlockEntity, float[][]> SETTLES = new WeakHashMap<>();

    /** What the scene says about this bench's look, or the built-in values without one. */
    public record Look(float jarItemSize, boolean countsAlways, float stagedSize, boolean settles, boolean countsOnHover, int lamp) {
        public static final Look DEFAULT = new Look(0.9F, true, StagingDrawer.ITEM_SIZE, false, true, 0);

        public static Look of(@Nullable SceneDefinition scene) {
            if (scene == null) return DEFAULT;
            SceneDefinition.Node jar = scene.node("supply_0");
            SceneDefinition.Node lamp = scene.node(com.otectus.immersivejewelry.workstation.station.SceneComfort.LAMP);
            SceneDefinition.Placing placing = scene.placing();
            return new Look(jar != null && jar.slot() != null ? jar.slot().itemSize() : DEFAULT.jarItemSize(),
                    jar == null || jar.slot() == null || jar.slot().countsAlways(), placing != null ? placing.itemSize() : DEFAULT.stagedSize(),
                    placing != null && placing.settles(), placing == null || placing.countsOnHover(),
                    lamp != null && lamp.light() != null ? lamp.light().level() : 0);
        }
    }

    /** {@code light} brightened by the bench's work lamp (a light of the bench's own parts only; the world stays as it is). */
    public static int lit(int light, Look look) {
        if (look.lamp() <= 0) return light;
        return LightTexture.pack(Math.max(LightTexture.block(light), look.lamp()), LightTexture.sky(light));
    }

    /**
     * Draws the jars' and the drawer's stacks. {@code drawerShut} is how far the drawer is in (scene pixels, 0 open) and
     * {@code drawerShown} whether its stacks show; {@code hoveredStaged} a staged stack under the pointer (its count shows), or -1.
     */
    public static void draw(JewelersBenchBlockEntity bench, PoseStack pose, MultiBufferSource buffers, int light, Look look, Direction facing,
                            float drawerShut, boolean drawerShown, int hoveredStaged) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        float local = yawOf(facing) - camera.getYRot();
        Quaternionf facingCamera = new Quaternionf().rotationY((float) Math.toRadians(yawOf(facing))).mul(camera.rotation());
        for (int i = 0; i < JewelersBenchBlockEntity.SUPPLIES; i++) {
            ItemStack stack = bench.supply(i);
            if (stack.isEmpty()) continue;
            Vector3f at = BenchPainter.supplySlot(i);
            pose.pushPose();
            pose.translate(at.x, at.y + look.jarItemSize() / 2F + 0.02F, at.z);
            pose.mulPose(Axis.YP.rotationDegrees(local + 180F));
            pose.scale(look.jarItemSize(), look.jarItemSize(), look.jarItemSize());
            mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, bench.getLevel(),
                    (int) bench.getBlockPos().asLong() + i);
            pose.popPose();
            if (look.countsAlways() && stack.getCount() > 1) count(pose, buffers, stack.getCount(), new Vector3f(at.x, 15.75F, at.z), facingCamera, light);
        }
        if (!drawerShown) return;
        float[][] settles = SETTLES.computeIfAbsent(bench, b -> new float[JewelersBenchBlockEntity.STAGING][]);
        long now = Util.getMillis();
        JewelryDefinitions defs = JewelryDefinitions.client();
        float height = StagingDrawer.SURFACES.get(0).height();
        for (int i = 0; i < JewelersBenchBlockEntity.STAGING; i++) {
            ItemStack stack = bench.staged(i);
            if (stack.isEmpty()) {
                settles[i] = null;
                continue;
            }
            StagingDrawer.Pose at = bench.stagedPose(i);
            float lift = settle(settles, i, at, now, look.settles());
            float x = at.x(), z = at.z() + drawerShut;
            GemData gem = CutGemItem.data(stack).orElse(null);
            if (lift > 0.02F) {
                Geo g = new Geo(pose, buffers, light);
                g.shadow(x, height + 0.01F, z, 0.55F + lift * 0.25F, Mth.clamp(0.45F - lift * 0.45F, 0.08F, 0.45F));
            }
            pose.pushPose();
            if (gem != null) {
                BenchPainter.looseStone(new Geo(pose, buffers, light), new Vector3f(x, height + lift, z), gem, defs, 0.45F,
                        (float) Math.toRadians(at.turn()));
            } else {
                pose.translate(x, height + 0.04F + lift, z);
                pose.mulPose(Axis.YP.rotationDegrees(at.turn()));
                pose.mulPose(Axis.XP.rotationDegrees(-90F));
                pose.scale(look.stagedSize(), look.stagedSize(), look.stagedSize());
                mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, bench.getLevel(),
                        (int) bench.getBlockPos().asLong() + 10 + i);
            }
            pose.popPose();
            if (stack.getCount() > 1 && (look.countsOnHover() && i == hoveredStaged)) {
                count(pose, buffers, stack.getCount(), new Vector3f(x, height + 0.9F, z), facingCamera, light);
            }
        }
    }

    /**
     * The carried stack where it would be put down in the open drawer: held a little above the felt at that spot, turned as it would
     * stand (the pointer keeps only its count).
     */
    public static void preview(JewelersBenchBlockEntity bench, ItemStack carried, StagingDrawer.Pose at, PoseStack pose, MultiBufferSource buffers,
                               int light, Look look, float drawerShut) {
        if (carried.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        float height = StagingDrawer.SURFACES.get(0).height();
        float z = at.z() + drawerShut;
        GemData gem = CutGemItem.data(carried).orElse(null);
        Geo previewGeo = new Geo(pose, buffers, light);
        previewGeo.shadow(at.x(), height + 0.01F, z, 0.65F, 0.25F);
        pose.pushPose();
        if (gem != null) {
            BenchPainter.looseStone(previewGeo, new Vector3f(at.x(), height + DROP, z), gem, JewelryDefinitions.client(), 0.45F,
                    (float) Math.toRadians(at.turn()));
        } else {
            pose.translate(at.x(), height + 0.04F + DROP, z);
            pose.mulPose(Axis.YP.rotationDegrees(at.turn()));
            pose.mulPose(Axis.XP.rotationDegrees(-90F));
            pose.scale(look.stagedSize(), look.stagedSize(), look.stagedSize());
            mc.getItemRenderer().renderStatic(carried, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, bench.getLevel(), 7);
        }
        pose.popPose();
    }

    /** How high a staged stack still is above the felt (natural motion: it settles after it moved; calm: never). */
    private static float settle(float[][] settles, int i, StagingDrawer.Pose at, long now, boolean natural) {
        float[] seen = settles[i];
        if (seen == null) {
            // First sight of this stack: it is already at rest, whatever happened before.
            settles[i] = new float[]{at.x(), at.z(), at.turn(), Float.NEGATIVE_INFINITY};
            return 0F;
        }
        if (seen[0] != at.x() || seen[1] != at.z() || seen[2] != at.turn()) {
            boolean moved = seen[0] != at.x() || seen[1] != at.z();
            settles[i] = seen = new float[]{at.x(), at.z(), at.turn(), moved && natural ? now : Float.NEGATIVE_INFINITY};
        }
        if (!natural || !Float.isFinite(seen[3])) return 0F;
        float t = Mth.clamp((now - seen[3]) / 1000F / SETTLE_SECONDS, 0F, 1F);
        float eased = 1F - (1F - t) * (1F - t);
        return DROP * (1F - eased);
    }

    /** A stack's count standing in the scene, turned to the viewer. */
    private static void count(PoseStack pose, MultiBufferSource buffers, int count, Vector3f at, Quaternionf facingCamera, int light) {
        Font font = Minecraft.getInstance().font;
        String text = String.valueOf(count);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(facingCamera);
        float scale = 0.032F;
        pose.scale(-scale, -scale, scale);
        float x = -font.width(text) / 2F;
        font.drawInBatch(text, x, 0F, JewelryPalette.COUNT_TEXT, true, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, JewelryPalette.COUNT_BG, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** The bench's turn about the vertical for its facing (north 0, east 90, south 180, west 270 degrees). */
    static float yawOf(Direction facing) {
        return switch (facing) {
            case EAST -> 90F;
            case SOUTH -> 180F;
            case WEST -> 270F;
            default -> 0F;
        };
    }

    private BenchItems() {}
}
