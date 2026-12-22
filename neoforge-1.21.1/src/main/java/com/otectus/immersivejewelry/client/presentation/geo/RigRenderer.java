package com.otectus.immersivejewelry.client.presentation.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

import java.util.function.Consumer;

/**
 * Draws one GeckoLib rig inside a painter's frame (scene pixels, north-facing station space, or a tool's own frame).
 */
public final class RigRenderer extends GeoObjectRenderer<GeoAnimatable> {
    private final Model rig;
    private boolean failed;
    @Nullable
    private String tintBone;
    private int tint = JewelryPalette.RGB_MASK;

    public RigRenderer(String name, ResourceLocation texture) {
        this(new Model(name, texture));
    }

    private RigRenderer(Model model) {
        super(model);
        this.rig = model;
    }

    public ResourceLocation animations() {
        return rig.animations;
    }

    public boolean draw(PoseStack stack, MultiBufferSource buffers, int light, GeoAnimatable owner, @Nullable ResourceLocation texture,
                        @Nullable String tintBone, int tint, Consumer<BakedGeoModel> pose) {
        if (failed) return false;
        if (GeckoLibCache.getBakedModels().get(rig.model) == null) {
            failed = true;
            ImmersiveJewelry.LOGGER.error("The GeckoLib rig {} is missing; its parts are drawn the plain way, the work is unaffected", rig.model);
            return false;
        }
        rig.textureOverride = texture;
        rig.pose = pose;
        this.tintBone = tintBone;
        this.tint = tint;
        stack.pushPose();
        stack.scale(16F, 16F, 16F);
        try {
            float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
            defaultRender(stack, owner, buffers, null, null, 0F, partialTick, light);
            return true;
        } catch (RuntimeException e) {
            failed = true;
            ImmersiveJewelry.LOGGER.error("The GeckoLib rig {} could not be drawn and is replaced by plain parts", rig.model, e);
            return false;
        } finally {
            stack.popPose();
            rig.pose = null;
            this.tintBone = null;
            rig.textureOverride = null;
        }
    }

    @Override
    public void preRender(PoseStack poseStack, GeoAnimatable animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        this.objectRenderTranslations = new org.joml.Matrix4f(poseStack.last().pose());
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
        if (tintBone != null && tintBone.equals(bone.getName())) {
            int a = (colour >>> 24) & 0xFF;
            int r = (((colour >> 16) & 0xFF) * ((tint >> 16) & 0xFF)) / 255;
            int g = (((colour >> 8) & 0xFF) * ((tint >> 8) & 0xFF)) / 255;
            int b = ((colour & 0xFF) * (tint & 0xFF)) / 255;
            colour = (a << 24) | (r << 16) | (g << 8) | b;
        }
        super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
    }

    public boolean working() {
        return !failed;
    }

    public void reset() {
        failed = false;
    }

    private static final class Model extends GeoModel<GeoAnimatable> {
        final ResourceLocation model;
        final ResourceLocation texture;
        final ResourceLocation animations;
        @Nullable
        ResourceLocation textureOverride;
        @Nullable
        Consumer<BakedGeoModel> pose;

        Model(String name, ResourceLocation texture) {
            this.model = ImmersiveJewelry.id("geo/" + name + ".geo.json");
            this.texture = texture;
            this.animations = ImmersiveJewelry.id("animations/" + name + ".animation.json");
        }

        @Override
        public ResourceLocation getModelResource(GeoAnimatable animatable) {
            return model;
        }

        @Override
        public ResourceLocation getTextureResource(GeoAnimatable animatable) {
            return textureOverride != null ? textureOverride : texture;
        }

        @Override
        public ResourceLocation getAnimationResource(GeoAnimatable animatable) {
            return animations;
        }

        @Override
        public void setCustomAnimations(GeoAnimatable animatable, long instanceId, AnimationState<GeoAnimatable> state) {
            Consumer<BakedGeoModel> current = pose;
            if (current != null) current.accept(getBakedModel(model));
        }
    }
}
