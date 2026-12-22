package com.otectus.immersivejewelry.client.workstation.render;

import com.otectus.immersivejewelry.client.workstation.StationVisualLayout;
import com.mojang.math.Axis;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.gem.GemDamage;
import com.otectus.immersivejewelry.api.jewelry.BlankData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.api.jewelry.SettingDefect;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.cut.CutDefinition;
import com.otectus.immersivejewelry.data.finish.FinishDefinition;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.item.CutGemItem;
import com.otectus.immersivejewelry.item.JewelryBlankItem;
import com.otectus.immersivejewelry.item.JewelryItem;
import com.otectus.immersivejewelry.recipe.SettingStyle;
import com.otectus.immersivejewelry.workstation.BenchOperations;
import com.otectus.immersivejewelry.workstation.order.BenchWork;
import com.otectus.immersivejewelry.workstation.sim.SettingSim;
import com.otectus.immersivejewelry.workstation.sim.SurfaceParams;
import com.otectus.immersivejewelry.workstation.sim.SurfaceSim;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Jeweler's Bench's moving parts in scene pixels: the padded clamp with the support for the piece's form, the piece
 * itself (frame, cups, prongs or bezel rims, stones and finish), the numbered stone tray, the supply wells, the pliers
 * dock, the rack of built-in tools, the folio and the pouch; and the tool in the worker's hand at its working pose. The
 * piece stands upright in the clamp facing the worker; its own frame is mapped into the scene by {@link #toScene}.
 */
public final class BenchPainter {
    public static final Vector3f PIECE = StationVisualLayout.PIECE.point();
    public static final float PIECE_SCALE = StationVisualLayout.SCALE;
    private static final ResourceLocation BOARD = ImmersiveJewelry.id("block/drawer");
    static final float STONE_FRONT = .34F;
    public static final Vector3f FOLIO = StationVisualLayout.FOLIO.point();
    public static final Vector3f POUCH = StationVisualLayout.POUCH.point();
    public static final Vector3f DOCK = StationVisualLayout.DOCK.point();
    /** How far the staging drawer slides (scene pixels, along +z when it shuts into its case). */
    public static final float DRAWER_TRAVEL = com.otectus.immersivejewelry.workstation.station.StagingDrawer.TRAVEL;
    /** The drawer's two compartments ({@code StagingDrawer.SURFACES}), written where the drawer stands open. */
    public static final int DRAWER_SURFACES = 2;
    /** Where the work lamp's light comes from: the shade over the back of the bench, aimed at the vise. */
    public static final Vector3f LAMP_HEAD = StationVisualLayout.LAMP_HEAD.point();

    /** The tools on the bench. */
    public enum Tool {
        NONE, TWEEZERS, PLIERS, PUSHER, CLOTH, BURNISHER, BRUSH;

        /** Where the tool rests on the rack (pliers rest in the dock). */
        public Vector3f rest() {
            return switch (this) {
                case TWEEZERS -> StationVisualLayout.rear(0);
                case PUSHER -> StationVisualLayout.rear(1);
                case BURNISHER -> StationVisualLayout.rear(2);
                case BRUSH -> StationVisualLayout.rear(3);
                case CLOTH -> StationVisualLayout.rear(4);
                case PLIERS -> new Vector3f(DOCK);
                case NONE -> new Vector3f(PIECE);
            };
        }
    }

    /** Where tray position {@code i} is. */
    public static Vector3f tray(int i) {
        return StationVisualLayout.tray(i);
    }

    public static Vector3f supply(int i) {
        return StationVisualLayout.supply(i);
    }

    public static Vector3f supplySlot(int i) {
        return supply(i);
    }

    /** The drawer's handle (its front's middle) at shown position {@code open} (0 shut .. 1 open). */
    public static Vector3f drawerHandle(float open) {
        return new Vector3f(7.5F, 13.5F, 1F + (1F - open) * DRAWER_TRAVEL);
    }

    /** A point of the piece's own frame (x right, y up, z towards the worker) in scene pixels. */
    public static Vector3f toScene(float x, float y, float z) {
        return StationVisualLayout.scene(x, y, z, 0);
    }

    public static Vector3f toPiece(Vector3f scene) {
        return StationVisualLayout.piece(scene, 0);
    }

    /** Everything the bench draws this frame. */
    public record State(ItemStack clamp, ItemStack[] sockets, ItemStack[] tray, ItemStack[] supplies, ItemStack dock, @Nullable BenchWork work,
                        @Nullable DesignLayout layout, SettingStyle style, int points, float tolerance, Tool tool, @Nullable Vector3f toolAt,
                        float travel, boolean contact, int targetSocket, int targetPoint, int heldTray, float heldTurn, @Nullable Vector3f guide,
                        boolean highContrast, boolean hands, float relax, float tilt, float drawer,
                        float loupe, Vector3f loupeEye, Vector3f loupeTarget) {}

    public static void draw(Geo geo, State s, float time) {
        draw(geo, s, time, true);
    }

    public static void draw(Geo geo, State s, float time, boolean highDetail) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        clamp(geo, s);
        piece(geo, s, defs, highDetail);
        tray(geo, s, defs, highDetail);
        supplies(geo, s);
        drawer(geo, s.drawer());
        dock(geo, s);
        rack(geo, s);
        FoldingLoupe.draw(geo, FoldingLoupe.compute(false, s.loupe(), s.loupeEye(), s.loupeTarget()));
        pouch(geo, s);
        qualityPips(geo, s, highDetail);
        held(geo, s, defs, highDetail);
    }

    // ------------------------------------------------------------------------------------------------ the clamp and supports

    private static void clamp(Geo geo, State s) {
        String form = s.clamp().isEmpty() ? "" : formPath(s.clamp());
        boolean posts = form.equals("circlet") || form.equals("bracelet");
        var surface = s.layout() == null ? null : FrameRenderer.surface(s.layout().body());
        float half = surface == null ? 0.3F : surface.thickness() * PIECE_SCALE * .5F;
        float bottom = surface == null ? 15 : PIECE.y + (surface.cy() - surface.rOut() * surface.sy()) * PIECE_SCALE;
        // Keep the lower lip of a pendant in the vise and the stone above the pads.
        float jawY = Math.min(15, bottom - (form.equals("amulet") ? .30F : 0F));
        if (s.clamp().getItem() instanceof JewelryItem && s.work() == null) {
            presentation(geo, form);
            return;
        }
        boolean rigged = JewelryRigs.vise(geo, form, s.relax(), half, jawY);
        geo.plain();
        int steel = JewelryPalette.WROUGHT_IRON[2];
        if (!rigged) {
            geo.box(6,14,7,7,15,9,steel);
            geo.box(9,14,7,10,15,9,steel);
            if (posts || form.isEmpty()) geo.box(7,14,7,9,15,9,steel);
            geo.box(10,14,7,11,15,8,JewelryPalette.BRASS[1]);
            if (!posts) {
                float gap = half + (form.isEmpty() ? 0.5F : s.relax()*0.08F);
                for (int side : new int[]{-1,1})
                    geo.centred(8,jawY+0.5F,PIECE.z+side*(gap+0.5F),1,0.5F,0.5F,JewelryPalette.LEATHER[2]);
            }
        }
        if (posts && surface != null) {
            // The two sliding supports end behind the visible arc, clear of its sockets.
            float dx = form.equals("bracelet") ? 3.1F : 4.1F;
            float y = PIECE.y + FrameRenderer.supportY(surface, dx, form.equals("bracelet")) * PIECE_SCALE;
            for (int side : new int[]{-1,1}) {
                float x = PIECE.x + side * dx * PIECE_SCALE;
                float rear = PIECE.z + half;
                geo.box(x-0.36F,15,rear+0.25F,x+0.36F,y,rear+0.95F,steel);
                geo.centred(x,y,rear+0.125F,0.4F,0.3F,0.125F,JewelryPalette.LEATHER[1]);
            }
        }
    }

    /** A stepped velvet bust on the vise saddle. Keep the face behind even the deepest gallery. */
    private static void presentation(Geo geo, String form) {
        boolean band = form.equals("circlet") || form.equals("bracelet");
        float span = band ? 2.75F : form.equals("amulet") ? 2.25F : 1.75F;
        float shoulder = band ? 17.75F : 18.5F;
        geo.plain();
        geo.box(6, 14, 7.25F, 10, 14.75F, 10, JewelryPalette.WALNUT[0]);
        geo.box(6.25F, 14.75F, 7.5F, 9.75F, 15, 9.75F, JewelryPalette.BRASS[2]);
        geo.box(7, 15, 8, 9, 16, 9.5F, JewelryPalette.FELT[0]);
        geo.box(8 - span, 16, 8.25F, 8 + span, shoulder, 9.25F, JewelryPalette.FELT[0]);
        geo.box(8.5F - span, shoulder, 8.25F, 7.5F + span, shoulder + .5F, 9.25F, JewelryPalette.FELT[1]);
        for (int side : new int[]{-1, 1}) {
            float x = 8 + side * (band ? 1.5F : form.equals("amulet") ? 1F : .5F);
            geo.centred(x, band ? 16.5F : 16F, 8F, .25F, .25F, .35F, JewelryPalette.LEATHER[1]);
        }
    }

    private static String formPath(ItemStack stack) {
        if (stack.getItem() instanceof JewelryBlankItem blank) return blank.form().getPath();
        if (stack.getItem() instanceof JewelryItem item) return item.form().getPath();
        return "";
    }

    // ------------------------------------------------------------------------------------------------ the piece

    private static void piece(Geo geo, State s, JewelryDefinitions defs, boolean highDetail) {
        ItemStack frame = s.clamp();
        if (frame.isEmpty() || s.layout() == null) return;
        MetalRef metal = null;
        FinishDefinition finish = null;
        JewelryData finished = JewelryData.get(frame).orElse(null);
        if (finished != null) {
            metal = finished.metal();
            finish = defs.finish(finished.finish());
        } else {
            BlankData blank = BlankData.get(frame).orElse(null);
            if (blank != null) metal = blank.metal();
        }
        int metalColor = metal != null ? JewelryColors.metalColor(defs, metal) : JewelryPalette.FALLBACK_METAL_RGB;
        BenchWork work = s.work();
        SurfaceSim surface = work != null ? work.surface() : null;
        FinishDefinition shownFinish = finish;
        if (work != null && work.finish() != null) shownFinish = defs.finish(work.finish());
        int[] metalStops = JewelryColors.metal(metalColor, shownFinish);
        SurfaceParams.Mode finishedMode = finished != null && surface == null && finish != null
                ? SurfaceParams.Mode.forFinish(finish.visualProfile()) : null;
        float wear = finished != null ? (1F - finished.integrity()) * 0.6F : 0F;
        FrameRenderer.Look look = new FrameRenderer.Look(metalStops[2], metalStops[1], metalStops[4], surface, finishedMode, wear);

        if (highDetail) geo.shadow(PIECE.x, 14.02F, PIECE.z, 1.35F, 0.15F);
        geo.pose().pushPose();
        geo.pose().translate(PIECE.x, PIECE.y, PIECE.z);
        geo.pose().mulPose(Axis.YP.rotationDegrees(180F));
        if (s.tilt() != 0F) geo.pose().mulPose(Axis.XP.rotationDegrees(s.tilt()));
        geo.pose().scale(PIECE_SCALE, PIECE_SCALE, PIECE_SCALE);
        FrameRenderer.body(geo, s.layout(), look);
        DesignLayout layout = s.layout();
        geo.pose().translate(0, 0, FrameRenderer.settingDepth(layout.body()));
        SettingSim sim = work != null ? work.setting() : null;
        int sockets = work != null || finished != null ? layout.sockets().size() : 0;
        for (int i = 0; i < sockets; i++) {
            GemData stone = stoneAt(s, finished, work, i);
            // Blanks acquire their settings only after a design is selected.
            float seatZ = stone == null ? -.5F : stone(geo, layout.socket(i), stone, defs, sim, i);
            int index = i;
            FrameRenderer.Points points = new FrameRenderer.Points() {
                @Override
                public float closure(int socket, int point) {
                    if (sim != null && socket < sim.params().sockets() && point < sim.params().points()) return sim.closure(socket, point);
                    if (finished != null) return finished.defects().contains(SettingDefect.LOOSE) && point == 1 ? 0.8F : 1F;
                    return 0F;
                }

                @Override
                public boolean targeted(int socket, int point) {
                    return socket == s.targetSocket() && point == s.targetPoint() && (s.tool() == Tool.PLIERS || s.tool() == Tool.PUSHER);
                }
            };
            FrameRenderer.setting(geo, layout.socket(i), index, s.style(), s.points(), s.tolerance(), points, look, seatZ, s.highContrast());
        }
        geo.pose().popPose();
    }

    @Nullable
    private static GemData stoneAt(State s, @Nullable JewelryData finished, @Nullable BenchWork work, int i) {
        if (finished != null) {
            if (work != null && work.kind() == BenchWork.Kind.REMOVE && work.lifted(i)) return null;
            if (work != null && work.kind() == BenchWork.Kind.REMOVE && i < work.original().size()) return work.original().get(i);
            return i < finished.gems().size() ? finished.gems().get(i) : null;
        }
        return i < s.sockets().length ? CutGemItem.data(s.sockets()[i]).orElse(null) : null;
    }

    /** A stone in its cup, crown to the worker; a resting, poorly seated stone sits tilted until it is held. */
    private static float stone(Geo geo, DesignLayout.Socket socket, GemData data, JewelryDefinitions defs, @Nullable SettingSim sim, int i) {
        CutDefinition cut = defs.cut(data.cut());
        GemGeometry.Profile profile = cut != null ? GemGeometry.Profile.of(cut.visualProfile()) : GemGeometry.Profile.ROUND;
        GemDamage damage = sim != null && i < sim.params().sockets() && sim.chipped(i) ? data.damage().worse() : data.damage();
        Polyhedron shape = GemGeometry.finished(profile, data.gem().hashCode() * 31L + Float.floatToIntBits(data.originalSize()),
                cut != null ? cut.facets() : 6, GemRenderer.damageMask(damage));
        GemDefinition gem = defs.gemOrGeneric(data.gem());
        float tilt = 0F;
        if (sim != null && i < sim.params().sockets()) {
            float seat = sim.seat(i);
            boolean held = !sim.untouched(i);
            if (!held && seat > 0F) tilt = (1F - seat) * 28F;
            else if (held) tilt = (1F - sim.alignment(i)) * 12F;
        }
        geo.pose().pushPose();
        geo.pose().translate(socket.x(), socket.y(), STONE_FRONT);
        geo.pose().mulPose(Axis.ZP.rotation(socket.turn()));
        geo.pose().mulPose(Axis.XP.rotationDegrees(90F + tilt));
        GemRenderer.draw(geo, shape, socket.radius() / 1.05F, JewelryColors.mineral(defs, data, data.cutQuality()), gem.opaque(),
                profile == GemGeometry.Profile.CABOCHON, data.cutQuality(), GemRenderer.damage(damage));
        geo.pose().popPose();
        Vector3f rear = new Vector3f(0, 0, -1).rotateX(-(90F + tilt) * Mth.DEG_TO_RAD);
        return STONE_FRONT - shape.pixels().support(rear) * socket.radius() / 1.05F;
    }

    // ------------------------------------------------------------------------------------------------ the bench's things

    private static void tray(Geo geo, State s, JewelryDefinitions defs, boolean highDetail) {
        for (int i = 0; i < s.tray().length; i++) {
            Vector3f at = tray(i);
            if (i == s.heldTray() && s.tool() == Tool.TWEEZERS) continue;
            GemData data = CutGemItem.data(s.tray()[i]).orElse(null);
            if (data == null) continue;
            if (highDetail) geo.shadow(at.x, 14.015625F, at.z, 0.52F, 0.20F);
            looseStone(geo, at, data, defs, 0.46F, 0F);
        }
        geo.plain();
    }

    public static Vector3f trayCenter(int i, ItemStack stack) {
        Vector3f at = tray(i);
        CutGemItem.data(stack).ifPresent(data -> at.y += support(data, JewelryDefinitions.client(), 0.46F));
        return at;
    }

    private static float support(GemData data, JewelryDefinitions defs, float size) {
        CutDefinition cut = defs.cut(data.cut());
        var profile = cut != null ? GemGeometry.Profile.of(cut.visualProfile()) : GemGeometry.Profile.ROUND;
        return size * GemGeometry.finished(profile, data.gem().hashCode()*31L + Float.floatToIntBits(data.originalSize()),
                cut != null ? cut.facets() : 6, GemRenderer.damageMask(data.damage())).pixels().support(new Vector3f(0,-1,0));
    }

    /** A loose cut stone standing crown up, with its lowest vertex on the given plane. */
    static void looseStone(Geo geo, Vector3f at, GemData data, JewelryDefinitions defs, float size, float turn) {
        CutDefinition cut = defs.cut(data.cut());
        GemGeometry.Profile profile = cut != null ? GemGeometry.Profile.of(cut.visualProfile()) : GemGeometry.Profile.ROUND;
        Polyhedron shape = GemGeometry.finished(profile, data.gem().hashCode() * 31L + Float.floatToIntBits(data.originalSize()),
                cut != null ? cut.facets() : 6, GemRenderer.damageMask(data.damage()));
        GemDefinition gem = defs.gemOrGeneric(data.gem());
        geo.pose().pushPose();
        geo.pose().translate(at.x, at.y + support(data, defs, size), at.z);
        geo.pose().mulPose(Axis.YP.rotation(turn + Mth.PI));
        GemRenderer.draw(geo, shape, size, JewelryColors.mineral(defs, data, data.cutQuality()), gem.opaque(), profile == GemGeometry.Profile.CABOCHON,
                data.cutQuality(), GemRenderer.damage(data.damage()));
        geo.pose().popPose();
    }

    private static void supplies(Geo geo, State s) {
        // Match the dark, brass-divided gem tray. Leave the real stacks and counts to BenchItems.
        geo.plain();
        for (int i = 0; i < s.supplies().length; i++) {
            float x = supply(i).x;
            geo.box(x - .625F, 14, 1.5F, x + .625F, 14.125F, 2.5F, JewelryPalette.FELT[0]);
            if (i > 0) geo.box(x - .875F, 14, 1.25F, x - .625F, 14.5F, 2.75F, JewelryPalette.BRASS[2]);
        }
        for (float z : new float[]{1F, 2.75F})
            geo.box(.25F, 14, z, 4.75F, 14.5F, z + .25F, JewelryPalette.WALNUT[0]);
        for (float x : new float[]{.25F, 4.5F})
            geo.box(x, 14, 1.25F, x + .25F, 14.5F, 2.75F, JewelryPalette.WALNUT[0]);
    }

    private static void drawer(Geo geo, float open) {
        geo.pose().pushPose();
        geo.pose().translate(0, 0, -open * DRAWER_TRAVEL);
        geo.tileBox(BOARD, 5,13,4,10,14,7);
        geo.box(6.7F,13.23F,3.77F,8.3F,13.74F,4,JewelryPalette.WROUGHT_IRON[1]);
        geo.box(6.92F,13.33F,3.5F,8.08F,13.64F,3.77F,JewelryPalette.BRASS[3]);
        geo.pose().popPose();
    }

    private static void dock(Geo geo, State s) {
        if (s.dock().isEmpty() || s.tool() == Tool.PLIERS) return;
        Tools.draw(geo, Tool.PLIERS, new Vector3f(2,14.5F,4.5F), new Vector3f(0,0,1), 0, false, isFine(s.dock()));
    }

    static boolean isFine(ItemStack pliers) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(pliers.getItem()).getPath().startsWith("fine");
    }

    private static void rack(Geo geo, State s) {
        for (Tool tool : new Tool[]{Tool.TWEEZERS, Tool.PUSHER, Tool.BURNISHER, Tool.BRUSH, Tool.CLOTH}) {
            if (tool == s.tool()) continue;
            Tools.resting(geo, tool, tool.rest());
        }
        geo.plain();
    }

    private static void pouch(Geo geo, State s) {
        if (s.work() != null && s.work().irreversible())
            geo.plain().box(1.5F,15,10.75F,2.5F,15.015625F,11.25F,JewelryPalette.BRASS[3]);
    }

    /** Small physical quality pips placed beside the tray on completion of a finished piece (Section 7.3). */
    private static void qualityPips(Geo geo, State s, boolean highDetail) {
        if (!highDetail || s.work() != null || s.clamp().isEmpty()) return;
        JewelryData finished = JewelryData.get(s.clamp()).orElse(null);
        if (finished == null) return;
        float q = finished.workmanship();
        int pips = q >= 0.9F ? 4 : q >= 0.7F ? 3 : q >= 0.45F ? 2 : 1;
        int color = switch (pips) {
            case 4 -> JewelryPalette.PIP_MASTERWORK;
            case 3 -> JewelryPalette.PIP_GOLD;
            case 2 -> JewelryPalette.PIP_SILVER;
            default -> JewelryPalette.PIP_BASE;
        };
        geo.plain();
        for (int i = 0; i < pips; i++) {
            float px = 10.6F + i * 0.45F;
            geo.box(px, 14F, 5.1F, px + 0.28F, 14.015625F, 5.38F, color);
        }
    }

    /** The tool in the worker's hand at its working pose, with contact shadow, hand and held stone. */
    private static void held(Geo geo, State s, JewelryDefinitions defs, boolean highDetail) {
        if (s.tool() == Tool.NONE || s.toolAt() == null) return;
        Vector3f at = s.toolAt();
        if (highDetail) {
            float heightAboveDeck = Math.max(0F, at.y - 14.05F);
            float shadowAlpha = Mth.clamp(0.25F - heightAboveDeck * 0.033F, 0.04F, 0.25F);
            geo.shadow(at.x, 14.02F, at.z, 0.72F + heightAboveDeck * 0.08F, shadowAlpha);
        }
        Vector3f back = Hands.toolBack(-1.4F, 1.1F, -1.6F);
        float opening = s.tool() == Tool.PLIERS ? 0.3F + 0.7F * (1F - s.travel()) * (s.contact() ? 0.6F : 1F)
                : s.heldTray() >= 0 ? 0.35F : 0.55F;
        Tools.draw(geo, s.tool(), at, back, opening, s.contact(), s.tool() == Tool.PLIERS && isFine(s.dock()));
        if (s.tool() == Tool.TWEEZERS && s.heldTray() >= 0 && s.heldTray() < s.tray().length) {
            GemData data = CutGemItem.data(s.tray()[s.heldTray()]).orElse(null);
            if (data != null) {
                geo.pose().pushPose();
                geo.pose().translate(at.x - back.x * 0.05F, at.y - 0.08F - back.y * 0.05F, at.z - back.z * 0.05F);
                geo.pose().mulPose(Axis.XP.rotationDegrees(-75F));
                looseStone(geo, new Vector3f(0, -support(data, defs, 0.48F), 0), data, defs, 0.48F, s.heldTurn());
                geo.pose().popPose();
            }
        }
        if (s.guide() != null) {
            geo.glass();
            Vector3f g = s.guide();
            int c = s.highContrast() ? JewelryPalette.GUIDE_BENCH_HC : JewelryPalette.GUIDE_BENCH;
            geo.pose().pushPose();
            geo.pose().translate(g.x, g.y, g.z);
            geo.pose().mulPose(Axis.XP.rotationDegrees(-90F));
            geo.ring(0F, 0F, 0.9F, 0.9F, -0.03F, 0.03F, 20, c, false);
            for (int tick = 0; tick < 4; tick++) {
                float a = tick * Mth.HALF_PI;
                float cx = Mth.cos(a), cz = Mth.sin(a);
                geo.rod(new Vector3f(cx * 0.78F, 0F, cz * 0.78F), new Vector3f(cx * 1.05F, 0F, cz * 1.05F), 0.06F, c);
            }
            geo.pose().popPose();
            geo.plain();
        }
    }

    // ------------------------------------------------------------------------------------------------ placement hint

    /**
     * Where a stack carried over the bench would go if let go now (a scene node that takes items under it): a light
     * outline round that tray cell, the dock or the vise, or a ring round that jar. Only the operator sees it.
     */
    public static void placeHint(Geo geo, String group, int index, int argb) {
        geo.glass();
        switch (group) {
            case BenchOperations.TRAY -> {
                Vector3f at = tray(index);
                outline(geo, at.x - 0.56F, at.z - 0.56F, at.x + 0.56F, at.z + 0.56F, 14.015625F, 0.08F, argb);
            }
            case BenchOperations.SUPPLY -> {
                Vector3f at = supply(index);
                geo.annulus(at.x, at.z, 0.6F, 0.67F, 15.57F, 16, argb);
            }
            case BenchOperations.DOCK -> outline(geo, DOCK.x - 1.3F, DOCK.z - 1.7F, DOCK.x + 1.3F, DOCK.z + 1.7F, 14.16F, 0.12F, argb);
            default -> outline(geo, 6.4F, 7.35F, 9.6F, 8.75F, 14.66F, 0.12F, argb);
        }
        geo.plain();
    }

    /** A flat rectangular outline of width {@code w} just above height {@code y}. */
    private static void outline(Geo geo, float x0, float z0, float x1, float z1, float y, float w, int argb) {
        float y1 = y + 0.04F;
        geo.box(x0, y, z0, x1, y1, z0 + w, argb);
        geo.box(x0, y, z1 - w, x1, y1, z1, argb);
        geo.box(x0, y, z0 + w, x0 + w, y1, z1 - w, argb);
        geo.box(x1 - w, y, z0 + w, x1, y1, z1 - w, argb);
    }

    private BenchPainter() {}
}
