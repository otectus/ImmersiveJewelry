package com.otectus.immersivejewelry.client.workstation.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivejewelry.blockentity.JewelersBenchBlockEntity;
import com.otectus.immersivejewelry.blockentity.LapidaryWheelBlockEntity;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.workstation.render.Geo;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.workstation.station.StagingDrawer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What a station's renderer draws of its scene besides the painters, in the station's frame (scene pixels): the particles of the
 * work, and at the station this player works at a subtle target-specific brass workshop cue under the pointer. Also the bench's
 * drawer as the scene shows it (how far in, whether its stacks show, which one is under the pointer, the carried stack's spot).
 */
public final class SceneRendering {

    /** Particles, and a subtle target-specific brass cue for the hovered zone at the focused station. */
    public static void extras(StationView view, PoseStack pose, MultiBufferSource buffers, int light) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        float yaw = (float) Math.toRadians(switch (view.facing()) {
            case EAST -> 90F;
            case SOUTH -> 180F;
            case WEST -> 270F;
            default -> 0F;
        });
        Quaternionf toLocal = new Quaternionf().rotationY(yaw);
        Vector3f right = toLocal.transform(new Vector3f(camera.getLeftVector()).negate());
        Vector3f up = toLocal.transform(new Vector3f(camera.getUpVector()));
        Vector3f look = toLocal.transform(new Vector3f(camera.getLookVector()));
        view.particles().render(pose, buffers, right, up, look, light);

        if (!view.isFocused() || !FocusController.get().interactive() || FocusScreen.covered()) return;
        if (!view.scene().ui().hoverOutline() || FocusInput.busy()) return;
        if (!carried(view).isEmpty()) {
            // Placement hints (placeHint / drawer preview) already highlight valid drop targets while carrying an item.
            return;
        }

        int color = ClientConfig.get(ClientConfig.HIGH_CONTRAST_MINIGAMES)
                ? JewelryPalette.GUIDE_HIGH_CONTRAST : JewelryPalette.GUIDE_GOLD;
        Geo geo = new Geo(pose, buffers, light);

        FocusInput.Target target = FocusInput.hoveredTarget();
        if (target != null && target.kind() == FocusInput.Target.Kind.STAGING
                && view.blockEntity() instanceof JewelersBenchBlockEntity bench
                && !bench.staged(target.index()).isEmpty()) {
            Vector3f[] box = FocusInput.stagedBox(view, bench, target.index());
            flatCorners(geo, box[0].x - 0.05F, box[0].z - 0.05F, box[1].x + 0.05F, box[1].z + 0.05F,
                    box[0].y + 0.025F, 0.22F, 0.055F, color);
            return;
        }

        NodeView hovered = FocusInput.hovered();
        if (hovered == null || !hovered.isEnabled()) return;
        Vector3f[] box = FocusInput.box(hovered);
        if (box == null) return;

        String id = hovered.id();
        switch (id) {
            case "lap" -> {
                // Empty-hand clicking the lap does nothing; keep the spinning disc clean.
            }
            case "piece" -> {
                if (view.blockEntity() instanceof JewelersBenchBlockEntity bench
                        && bench.work() == null && !bench.clamp().isEmpty()) {
                    // Subtle vise-pad corner ticks when a finished or unworked piece can be picked up; zero box over the piece.
                    flatCorners(geo, 6.8F, 6.85F, 9.2F, 8.35F, 15.02F, 0.30F, 0.06F, color);
                }
            }
            case "stone" -> {
                if (view.blockEntity() instanceof LapidaryWheelBlockEntity wheel
                        && wheel.hasStone() && wheel.work().isEmpty()) {
                    float cx = (box[0].x + box[1].x) * 0.5F;
                    float cz = (box[0].z + box[1].z) * 0.5F;
                    flatCorners(geo, cx - 0.56F, cz - 0.56F, cx + 0.56F, cz + 0.56F, box[0].y + 0.14F, 0.22F, 0.055F, color);
                }
            }
            case "handle", "collar", "lever", "loupe", "drawer" -> {
                Vector3f center = new Vector3f(box[0]).add(box[1]).mul(0.5F);
                float rx = "drawer".equals(id) ? 0.95F : "loupe".equals(id) ? 0.62F : 0.48F;
                float ry = "drawer".equals(id) ? 0.34F : "loupe".equals(id) ? 0.52F : 0.44F;
                billboardReticle(geo, center, right, up, look, rx, ry, 0.17F, 0.045F, color);
            }
            default -> {
                float deckFloor = view.blockEntity() instanceof LapidaryWheelBlockEntity
                        ? (id.startsWith("specimen_") ? 12.025F : 13.025F)
                        : 14.025F;
                float y = Math.max(deckFloor, box[0].y + 0.025F);
                float span = Math.min(box[1].x - box[0].x, box[1].z - box[0].z);
                float tick = Math.max(0.14F, Math.min(0.30F, span * 0.28F));
                flatCorners(geo, box[0].x, box[0].z, box[1].x, box[1].z, y, tick, 0.055F, color);
            }
        }
    }

    /** Four crisp low-profile L-corner brackets on a horizontal support surface. */
    private static void flatCorners(Geo geo, float x0, float z0, float x1, float z1, float y, float tick, float w, int color) {
        geo.glass();
        float y1 = y + 0.025F;
        // North-west & north-east corners
        geo.box(x0, y, z0, x0 + tick, y1, z0 + w, color);
        geo.box(x0, y, z0 + w, x0 + w, y1, z0 + tick, color);
        geo.box(x1 - tick, y, z0, x1, y1, z0 + w, color);
        geo.box(x1 - w, y, z0 + w, x1, y1, z0 + tick, color);
        // South-west & south-east corners
        geo.box(x0, y, z1 - w, x0 + tick, y1, z1, color);
        geo.box(x0, y, z1 - tick, x0 + w, y1, z1 - w, color);
        geo.box(x1 - tick, y, z1 - w, x1, y1, z1, color);
        geo.box(x1 - w, y, z1 - tick, x1, y1, z1 - w, color);
        geo.plain();
    }

    /** Compact camera-facing 4-corner reticle for elevated grips, collars, levers, and pulls. */
    private static void billboardReticle(Geo geo, Vector3f center, Vector3f right, Vector3f up, Vector3f look,
                                         float rx, float ry, float tick, float w, int color) {
        geo.glass();
        Vector3f normal = new Vector3f(look).negate().normalize();
        Vector3f frontCenter = new Vector3f(center).fma(0.28F, normal);
        for (int sx : new int[]{-1, 1}) {
            for (int sy : new int[]{-1, 1}) {
                // Horizontal leg
                quad2D(geo, frontCenter, right, up, normal,
                        sx < 0 ? -rx : rx - tick, sy < 0 ? -ry : ry - w,
                        sx < 0 ? -rx + tick : rx, sy < 0 ? -ry + w : ry, color);
                // Vertical leg
                quad2D(geo, frontCenter, right, up, normal,
                        sx < 0 ? -rx : rx - w, sy < 0 ? -ry + w : ry - tick,
                        sx < 0 ? -rx + w : rx, sy < 0 ? -ry + tick : ry - w, color);
            }
        }
        geo.plain();
    }

    private static void quad2D(Geo geo, Vector3f origin, Vector3f rx, Vector3f uy, Vector3f normal,
                               float u0, float v0, float u1, float v1, int color) {
        Vector3f a = new Vector3f(origin).fma(u0, rx).fma(v0, uy);
        Vector3f b = new Vector3f(origin).fma(u1, rx).fma(v0, uy);
        Vector3f c = new Vector3f(origin).fma(u1, rx).fma(v1, uy);
        Vector3f d = new Vector3f(origin).fma(u0, rx).fma(v1, uy);
        geo.quad(a, b, c, d, normal, color, 0F, 0F, 1F, 1F);
    }

    /** How far the bench's drawer is in, as its scene shows it (scene pixels; 0 open). */
    public static float drawerShut(@Nullable StationView view, JewelersBenchBlockEntity bench) {
        if (view == null) return bench.drawerOpen() ? 0F : StagingDrawer.TRAVEL;
        return view.surfaceOffset(0).z;
    }

    /** Whether the drawer's stacks show (it is out at all). */
    public static boolean drawerShown(@Nullable StationView view, JewelersBenchBlockEntity bench) {
        if (view == null) return bench.drawerOpen();
        return view.placingShown();
    }

    /** The staged stack under this player's pointer at {@code view}, or -1. */
    public static int hoveredStaged(@Nullable StationView view) {
        if (view == null || !view.isFocused()) return -1;
        FocusInput.Target target = FocusInput.hoveredTarget();
        return target != null && target.kind() == FocusInput.Target.Kind.STAGING ? target.index() : -1;
    }

    /** Where this player's carried stack would stand in the drawer at {@code view}, or null. */
    @Nullable
    public static StagingDrawer.Pose preview(@Nullable StationView view) {
        if (view == null || !view.isFocused() || FocusScreen.covered()) return null;
        return FocusInput.preview();
    }

    /** This player's carried stack while they work at {@code view}. */
    public static ItemStack carried(@Nullable StationView view) {
        var player = Minecraft.getInstance().player;
        return view == null || !view.isFocused() || player == null ? ItemStack.EMPTY : player.containerMenu.getCarried();
    }

    private SceneRendering() {}
}
