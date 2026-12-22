package com.otectus.immersivejewelry.client.workstation.render;

import com.otectus.immersivejewelry.client.workstation.StationVisualLayout;
import com.mojang.math.Axis;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.presentation.geo.JewelryRigs;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.cut.CutDefinition;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.workstation.WheelOperations;
import com.otectus.immersivejewelry.workstation.order.CutWork;
import com.otectus.immersivejewelry.workstation.sim.FacetSim;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * The Lapidary Wheel's moving parts in scene pixels (north-facing block space; the worker stands at -z and sees +x on
 * the left): the flat lap spinning in its pan, the quill arm swinging from the mast, the dop with its index collar and
 * handle, the stone itself, the specimen dish, the cooling cup, the loupe and the release lever.
 */
public final class WheelPainter {
    public static final Vector3f LAP = StationVisualLayout.LAP.point();
    public static final float LAP_RADIUS = 5.0F;
    public static final Vector3f PIVOT = StationVisualLayout.PIVOT.point();
    /** Where the stone meets the lap with the handle centred. */
    public static final Vector3f CONTACT = StationVisualLayout.CONTACT.point();
    public static final float LIFT = 3.0F;
    public static final float SWEEP_DEGREES = 20F;
    public static final Vector3f CUP = StationVisualLayout.CUP.point();
    public static final Vector3f RACK = StationVisualLayout.RACK.point();
    public static final Vector3f LOUPE = StationVisualLayout.LOUPE.point();
    public static final Vector3f LEVER = StationVisualLayout.LEVER.point();

    private static final Vector3f CAMERA = new Vector3f(7.0F, 26.5F, -7.5F);

    /** What to draw: the stone and its work, the handle state, the moment's extras, and the synchronized folding loupe. */
    public record State(@Nullable GemData stone, @Nullable CutWork work, int lapColor, float lapAngle, float sweep, float height, float dip,
                        int region, float trim, @Nullable ResourceLocation ghostCut, List<ResourceLocation> specimens, int hoveredSpecimen,
                        float[] glints, boolean showGuide, float lever, boolean hands, long stoneSeed,
                        @Nullable GemProgress.Snapshot presentation, float stoneSize,
                        float loupe, Vector3f loupeEye, Vector3f loupeTarget) {}

    public static float stoneSize(@Nullable GemData data) {
        return data == null ? 1F : 0.95F + Mth.clamp(data.size(), 0.2F, 2.5F) * 0.42F;
    }

    // ------------------------------------------------------------------------------------------------ kinematics

    /** Where the stone's working face is, for a handle at {@code sweep} (-1..1), {@code height} (0..1) and a dip (0..1). */
    public static Vector3f stoneAt(float sweep, float height, float dip) {
        float yaw = sweep * SWEEP_DEGREES * Mth.DEG_TO_RAD;
        Vector3f arm = new Vector3f(CONTACT).sub(PIVOT);
        float c = Mth.cos(yaw), s = Mth.sin(yaw);
        Vector3f swung = new Vector3f(arm.x * c - arm.z * s, arm.y, arm.x * s + arm.z * c).add(PIVOT);
        float lift = Mth.clamp((height - FacetSim.CONTACT_HEIGHT) / (1F - FacetSim.CONTACT_HEIGHT), 0F, 1F) * LIFT;
        swung.add(0F, lift, 0F);
        if (dip > 0F) {
            Vector3f cup = new Vector3f(CUP);
            float t = Mth.clamp(dip, 0F, 1F);
            swung.lerp(cup, t * t * (3F - 2F * t));
        }
        return swung;
    }

    /** How far the handle sinks below contact as the spring takes the force (visual only). */
    public static float springTravel(float height) {
        return Math.max(0F, (FacetSim.CONTACT_HEIGHT - height) / FacetSim.CONTACT_HEIGHT) * 0.9F;
    }

    private static Quaternionf stoneRotation(float regionAngle, float tilt, float show, Vector3f at) {
        Quaternionf cut = new Quaternionf().rotateY((float) Math.atan2(PIVOT.x - at.x, PIVOT.z - at.z) - Mth.HALF_PI)
                .rotateZ(tilt - Mth.PI).rotateY(-regionAngle);
        Vector3f view = new Vector3f(CAMERA);
        if (ClientConfig.get(ClientConfig.WORKING_SIDE) == ClientConfig.WorkingSide.LEFT) view.x = 16 - view.x;
        view.sub(at).normalize();
        Quaternionf face = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), view).rotateY(-regionAngle - Mth.PI);
        return cut.slerp(face, Mth.clamp(show, 0F, 1F));
    }

    // ------------------------------------------------------------------------------------------------ drawing

    /** The exact rendered hardware locations, also used by the moving interaction targets. */
    public record Rig(Vector3f stone, Vector3f collar, Vector3f grip) {}

    public static Rig draw(Geo geo, State s, float time) {
        return draw(geo, s, time, true);
    }

    public static Rig draw(Geo geo, State s, float time, boolean highDetail) {
        return draw(geo, s, time, highDetail, false);
    }

    public static Rig draw(Geo geo, State s, float time, boolean highDetail, boolean focused) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        float angle = ClientConfig.get(ClientConfig.WORKSTATION_ANIMATIONS) && !ClientConfig.get(ClientConfig.REDUCED_MOTION)
                ? s.lapAngle() : 0F;
        boolean touching = s.stone() != null && s.height() <= FacetSim.CONTACT_HEIGHT;
        if (!JewelryRigs.wheel(geo, angle, s.lapColor(), s.lever(), touching)) {
            geo.plain();
            geo.pose().pushPose();
            geo.pose().translate(9, 12, 9);
            geo.pose().mulPose(Axis.YP.rotation(angle));
            int body = Geo.opaque(s.lapColor());
            geo.box(-5, 0, -2, 5, 1, 2, body);
            for (int i = 0; i < 3; i++) {
                float half = i == 0 ? 5F : i == 1 ? 4F : 2F;
                geo.box(-half, 0, 2+i, half, 1, 3+i, body);
                geo.box(-half, 0, -3-i, half, 1, -2-i, body);
            }
            geo.pose().popPose();
            geo.pose().pushPose();
            geo.pose().translate(LEVER.x, LEVER.y, LEVER.z);
            geo.pose().mulPose(Axis.XP.rotationDegrees(-45F * s.lever()));
            geo.box(-0.5F, 0, -1, 0.5F, 2, 0, JewelryPalette.WROUGHT_IRON[2]);
            geo.pose().popPose();
        }
        transmission(geo, angle);
        FoldingLoupe.draw(geo, FoldingLoupe.compute(true, s.loupe(), s.loupeEye(), s.loupeTarget()));
        if (s.stone() == null && !focused) {
            int[] iron = JewelryPalette.WROUGHT_IRON, brass = JewelryPalette.BRASS;
            geo.box(2, 15, 8, 9, 15.75F, 9, iron[2]);
            geo.box(3, 15.75F, 8.25F, 8, 16, 8.75F, JewelryPalette.TOOL_STEEL[2]);
            geo.box(2, 15, 9, 3, 16, 10, iron[1]);
            geo.box(8, 13, 8, 9, 14.5F, 9, JewelryPalette.TOOL_STEEL[1]);
            geo.box(7.75F, 14.5F, 7.75F, 9.25F, 15, 9.25F, brass[2]);
            geo.box(8, 15.75F, 8, 9, 16, 9, brass[3]);
            geo.box(9, 15, 8, 10, 16, 9, brass[1]);
            geo.box(10, 15, 8, 12, 16, 9, JewelryPalette.WALNUT[3]);
            return new Rig(new Vector3f(8.5F,13,8.5F), new Vector3f(8.5F,14,8.5F), new Vector3f(11,15.5F,8.5F));
        }
        rack(geo, s, defs);
        return quill(geo, s, defs, highDetail);
    }

    /** One shaft phase for the crank, side gear and lap, including the reduced-motion stop. */
    private static void transmission(Geo geo, float angle) {
        var stack = geo.pose();
        int[] steel = JewelryPalette.TOOL_STEEL, brass = JewelryPalette.BRASS;
        geo.plain();
        stack.pushPose();
        stack.translate(8, 5, 1.5F);
        stack.mulPose(Axis.ZP.rotation(-angle));
        geo.box(-.5F, -2.5F, -.5F, .5F, .5F, 0, steel[2]);
        geo.centred(0, 0, -.625F, .375F, .375F, .125F, brass[3]);
        geo.centred(0, -2, -.625F, .5F, .5F, .125F, brass[1]);
        geo.box(-.5F, -2.5F, -1.5F, .5F, -1.5F, -.75F, JewelryPalette.WALNUT[3]);
        stack.popPose();

        stack.pushPose();
        stack.translate(2, 5, 8);
        stack.mulPose(Axis.XP.rotation(angle));
        geo.box(-1, -2, -2, 0, 2, 2, JewelryPalette.WROUGHT_IRON[2]);
        for (int i = 0; i < 4; ++i) {
            stack.mulPose(Axis.XP.rotationDegrees(90));
            geo.box(-1, 2, -1, 0, 2.75F, 1, steel[1]);
            geo.box(-1.25F, 1, -.5F, -1, 2.25F, .5F, brass[1]);
        }
        geo.box(-1.5F, -1, -1, -1, 1, 1, brass[2]);
        geo.box(-1.75F, -.5F, -.5F, -1.5F, .5F, .5F, steel[0]);
        stack.popPose();
    }

    private static void rack(Geo geo, State s, JewelryDefinitions defs) {
        if (s.stone() == null) return;
        int[] color = JewelryColors.mineral(defs, s.stone(), .75F);
        GemDefinition gem = defs.gemOrGeneric(s.stone().gem());
        for (int i = 0; i < Math.min(SPECIMENS, s.specimens().size()); i++) {
            CutDefinition cut = defs.cut(s.specimens().get(i));
            if (cut == null) continue;
            boolean planned = s.work() != null && s.work().cut().equals(cut.id());
            boolean hovered = i == s.hoveredSpecimen();
            GemGeometry.Profile profile = GemGeometry.Profile.of(cut.visualProfile());
            Polyhedron shape = GemGeometry.finished(profile, cut.id().hashCode(), cut.facets());
            Vector3f at = specimenCenter(i, cut);
            geo.pose().pushPose();
            geo.pose().translate(at.x, at.y, at.z);
            geo.pose().mulPose(Axis.XP.rotationDegrees(-22.5F));
            geo.pose().mulPose(Axis.YP.rotationDegrees(180F));
            GemRenderer.draw(geo, shape, 0.42F, color, gem.opaque(), profile == GemGeometry.Profile.CABOCHON, planned || hovered ? 0.9F : 0.5F,
                    GemRenderer.Regions.NONE);
            geo.pose().popPose();
            if (planned) {
                geo.plain();
                geo.box(at.x - 0.45F, 12F, 0.25F, at.x + 0.45F, 12.015625F, 0.45F, JewelryPalette.BRASS[3]);
            }
        }
        geo.plain();
    }

    /** The rack's specimen positions (fixed, so the scene's pick zones line up): at most {@value #SPECIMENS}. */
    public static final int SPECIMENS = 6;

    public static Vector3f specimen(int i, int n) {
        return new Vector3f(15.5F - i, 12, 1);
    }

    public static Vector3f specimenCenter(int i, CutDefinition cut) {
        Polyhedron shape = GemGeometry.finished(GemGeometry.Profile.of(cut.visualProfile()), cut.id().hashCode(), cut.facets());
        float support = shape.pixels().support(new Vector3f(0,-1,0).rotateX(Mth.PI / 8).rotateY(-Mth.PI));
        return specimen(i, SPECIMENS).add(0, 0.42F * support, 0);
    }

    private static Rig quill(Geo geo, State s, JewelryDefinitions defs, boolean highDetail) {
        Vector3f contact = stoneAt(s.sweep(), s.height(), s.dip());
        float show = Math.max(s.dip(), Mth.clamp((s.height() - FacetSim.CONTACT_HEIGHT) / (1F - FacetSim.CONTACT_HEIGHT) * 1.6F, 0F, 1F));
        show = show * show * (3F - 2F * show);

        GemData data = s.stone();
        CutWork work = s.work();
        float size = s.stoneSize();
        Polyhedron shape = null;
        GemGeometry.Profile profile = GemGeometry.Profile.ROUGH;
        float tilt = 48F * Mth.DEG_TO_RAD;
        float regionAngle = 0F;
        int regions = work != null ? work.params().regions() : 0;
        if (data != null) {
            if (s.presentation() != null) {
                var shown = s.presentation();
                CutDefinition cut = defs.cut(work != null ? work.cut() : data.cut());
                profile = cut != null ? GemGeometry.Profile.of(cut.visualProfile()) : GemGeometry.Profile.ROUND;
                float[] targets = new float[shown.ratios().length];
                java.util.Arrays.fill(targets, 1F);
                shape = GemGeometry.shape(profile, s.stoneSeed(), shown.ratios(), targets, shown.chips(), shown.progress());
                regionAngle = shown.indexAngle();
                regions = shown.ratios().length;
                if (profile == GemGeometry.Profile.BRILLIANT) tilt = 42F * Mth.DEG_TO_RAD;
            } else if (work != null) {
                CutDefinition cut = defs.cut(work.cut());
                profile = cut != null ? GemGeometry.Profile.of(cut.visualProfile()) : GemGeometry.Profile.ROUND;
                FacetSim sim = work.sim();
                float[] depth = new float[regions];
                float[] target = new float[regions];
                int chips = 0;
                for (int i = 0; i < regions; i++) {
                    depth[i] = sim.depth(i);
                    target[i] = work.params().target()[i];
                    if (sim.chip(i) > 0F) chips |= 1 << i;
                }
                shape = GemGeometry.shape(profile, s.stoneSeed(), depth, target, chips, sim.overallProgress());
                regionAngle = Mth.TWO_PI * s.region() / Math.max(1, regions);
                if (profile == GemGeometry.Profile.BRILLIANT) tilt = 42F * Mth.DEG_TO_RAD;
            } else if (data.isCut()) {
                CutDefinition cut = defs.cut(data.cut());
                profile = cut != null ? GemGeometry.Profile.of(cut.visualProfile()) : GemGeometry.Profile.ROUND;
                shape = GemGeometry.finished(profile, s.stoneSeed(), cut != null ? cut.facets() : 6, GemRenderer.damageMask(data.damage()));
            } else {
                shape = GemGeometry.rough(s.stoneSeed());
            }
        }
        Quaternionf rotation = stoneRotation(regionAngle, tilt, show, contact);
        float reach = shape == null ? 0.8F : shape.pixels().support(new Vector3f(0F, -1F, 0F).rotate(new Quaternionf(rotation).conjugate())) * size;
        Vector3f centre = new Vector3f(contact).add(0F, reach, 0F);

        Vector3f dopDir = new Vector3f(0F, -1F, 0F).rotate(rotation).normalize();
        float backReach = shape == null ? size * 0.7F : shape.pixels().bond * size;
        Vector3f dopBase = new Vector3f(centre).add(new Vector3f(dopDir).mul(backReach - 0.05F));
        Vector3f dopTop = new Vector3f(dopBase).add(new Vector3f(dopDir).mul(2.55F));
        float spring = springTravel(s.height());
        Vector3f handleBase = new Vector3f(dopTop).add(0F, -spring * 0.5F, 0F);
        Vector3f handleEnd = new Vector3f(handleBase).add(-3.6F, 0.80F - spring, -0.65F);

        // Contact shadow beneath mounted stone (or quill tip over lap)
        if (highDetail && s.dip() < 0.25F) {
            float heightAboveLap = Math.max(0F, contact.y - LAP.y);
            float shadowAlpha = 0.32F * (1F - Mth.clamp(heightAboveLap / (LIFT + 0.5F), 0F, 0.78F));
            if (data != null) geo.shadow(contact.x, LAP.y, contact.z, 0.95F * size, shadowAlpha);
        }

        geo.plain();
        geo.rod(PIVOT, dopTop, 0.82F, JewelryPalette.WROUGHT_IRON[2]);
        Vector3f inset = new Vector3f(PIVOT).lerp(dopTop, 0.13F);
        geo.rod(PIVOT, inset, 1.12F, JewelryPalette.BRASS[2]);
        geo.rod(new Vector3f(PIVOT).lerp(dopTop, 0.87F), dopTop, 1.02F, JewelryPalette.BRASS[2]);
        geo.centred(PIVOT.x, PIVOT.y + 0.22F, PIVOT.z, .46F, .25F, .46F, JewelryPalette.BRASS[3]);
        geo.centred(PIVOT.x, PIVOT.y + .55F, PIVOT.z, .25F, .125F, .25F, JewelryPalette.TOOL_STEEL[1]);
        geo.rod(dopBase, dopTop, 0.46F, JewelryPalette.TOOL_STEEL[3]);
        geo.rod(dopBase, new Vector3f(dopBase).fma(0.16F, dopDir), 0.56F, JewelryPalette.WAX_SEAT);
        Vector3f collar = new Vector3f(dopBase).lerp(dopTop, 0.6F);
        geo.pose().pushPose();
        geo.pose().translate(collar.x, collar.y, collar.z);
        geo.pose().mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), dopDir));
        geo.centred(0, 0, 0, 0.42F, 0.20F, 0.42F, JewelryPalette.BRASS[1]);
        if (regions > 0) {
            float a = Mth.TWO_PI * s.region() / regions + s.trim() * 0.02F;
            float dx = Mth.cos(a), dz = Mth.sin(a);
            float r = 0.44F / Math.max(Math.abs(dx), Math.abs(dz));
            geo.centred(dx * r, 0, dz * r, 0.08F, 0.24F, 0.08F, JewelryPalette.BRASS[3]);
        }
        geo.pose().popPose();
        geo.rod(handleBase, handleEnd, 0.70F, JewelryPalette.WALNUT[2]);
        geo.rod(handleBase, new Vector3f(handleBase).lerp(handleEnd, 0.20F), 0.82F, JewelryPalette.BRASS[2]);
        geo.rod(new Vector3f(handleBase).lerp(handleEnd, 0.84F), handleEnd, 0.78F, JewelryPalette.WALNUT[0]);

        Rig rig = new Rig(centre, collar, handleEnd);
        if (data == null || shape == null) {
            geo.plain();
            return rig;
        }
        int[] color = JewelryColors.mineral(defs, data, data.isCut() ? data.cutQuality() : .3F);
        GemDefinition gem = defs.gemOrGeneric(data.gem());
        geo.pose().pushPose();
        geo.pose().translate(centre.x, centre.y, centre.z);
        geo.pose().mulPose(rotation);
        GemRenderer.draw(geo, shape, size, color, gem.opaque(), profile == GemGeometry.Profile.CABOCHON,
                data.isCut() ? data.cutQuality() : 0.3F, work != null ? new Glints(s, work) : GemRenderer.damage(data.damage()));
        if (s.showGuide()) {
            ResourceLocation ghost = s.ghostCut() != null ? s.ghostCut() : work != null ? work.cut() : null;
            CutDefinition cut = defs.cut(ghost);
            if (cut != null) {
                GemGeometry.Profile p = GemGeometry.Profile.of(cut.visualProfile());
                GemRenderer.guide(geo, shape, p, size, JewelryPalette.GUIDE_GOLD);
            }
        }
        geo.pose().popPose();
        geo.plain();
        return rig;
    }

    /** Initial pick position before the first rendered pose. Roughly where the index collar sits on the dop. */
    public static Vector3f collarAt(float sweep, float height) {
        Vector3f contact = stoneAt(sweep, height, 0F);
        Vector3f toPivot = new Vector3f(PIVOT).sub(contact);
        Vector3f horizontal = new Vector3f(toPivot.x, 0F, toPivot.z).normalize();
        Vector3f dopDir = new Vector3f(horizontal).mul(0.64F).add(0F, 0.77F, 0F).normalize();
        return new Vector3f(contact).add(0F, 1F, 0F).add(new Vector3f(dopDir).mul(2.0F));
    }

    /** Nominal handle path for initial target placement and drag calibration; live targets use the rendered Rig. */
    public static Vector3f handleGrip(float sweep, float height, float dip) {
        Vector3f contact = stoneAt(sweep, height, dip);
        Vector3f toPivot = new Vector3f(PIVOT).sub(contact);
        Vector3f horizontal = new Vector3f(toPivot.x, 0F, toPivot.z).normalize();
        Vector3f dopDir = new Vector3f(horizontal).mul(0.64F).add(0F, 0.77F, 0F).normalize();
        Vector3f dopTop = new Vector3f(contact).add(0F, 1F, 0F).add(new Vector3f(dopDir).mul(2.95F));
        float spring = springTravel(height);
        return new Vector3f(dopTop).add(-3.6F, 0.80F - spring * 1.5F, -0.65F);
    }

    /** Region looks from the work: glints after a face is done, scratches, the window, the chosen region. */
    private record Glints(State s, @Nullable CutWork work) implements GemRenderer.Regions {
        @Override
        public float glint(int region) {
            return region < s.glints().length ? s.glints()[region] : 0F;
        }

        @Override
        public float scratch(int region) {
            return work != null && region < work.params().regions() ? work.sim().scratch(region) + work.sim().rock(region) * 0.5F : 0F;
        }

        @Override
        public boolean inWindow(int region) {
            if (work == null || region >= work.params().regions()) return false;
            float depth = displayedDepth(region);
            return Math.abs(depth - work.params().target()[region]) <= work.params().window();
        }

        @Override
        public boolean over(int region) {
            return work != null && region < work.params().regions()
                    && displayedDepth(region) > work.params().target()[region] + work.params().window();
        }

        private float displayedDepth(int region) {
            return s.presentation() != null && region < s.presentation().ratios().length
                    ? s.presentation().ratios()[region] * work.params().target()[region] : work.sim().depth(region);
        }

        @Override
        public boolean highlighted(int region) {
            return region == s.region() && s.height() > 0.6F;
        }
    }

    // ------------------------------------------------------------------------------------------------ placement hint

    /**
     * Where a stack carried over the wheel would go if let go now: a light band round the empty quill's tip for a
     * stone, round the lap's rim for a lap. Only the operator sees it.
     */
    public static void placeHint(Geo geo, WheelOperations.Placement place, Rig rig, int argb) {
        if (place == WheelOperations.Placement.NONE) return;
        geo.glass();
        if (place == WheelOperations.Placement.QUILL) {
            Vector3f at = rig.stone();
            geo.ring(at.x, at.z, 1.05F, 1.05F, at.y - 0.6F, at.y + 0.6F, 16, argb, false);
        } else {
            geo.ring(LAP.x, LAP.z, LAP_RADIUS + 0.12F, LAP_RADIUS + 0.12F, LAP.y - 0.55F, LAP.y + 0.08F, 40, argb, false);
        }
        geo.plain();
    }

    private WheelPainter() {}
}
