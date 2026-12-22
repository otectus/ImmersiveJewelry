package com.otectus.immersivejewelry.client.presentation.worn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.workstation.render.GemGeometry.Profile;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.item.JewelryItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.EquipmentSlot;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

/**
 * The one way a worn piece is drawn on a player, for both bridges (the built-in slots' layer and Curios' renderer): the
 * piece's own posed, tinted mesh, small and attached to the already posed model part (so vanilla and playerAnimator
 * poses carry it): rings on the fingers, an amulet on the chest, a bracelet at the wrist, a circlet on the head. Drawing
 * never touches effects or equipment. Circlets give way to a helmet and amulets to a chestplate, as hair and collars do.
 */
public final class WornJewelryRenderer {
    private static final ResourceLocation MATERIAL = ResourceLocation.fromNamespaceAndPath("immersive_jewelry", "textures/entity/jewelry/worn.png");
    public enum Place { RING_RIGHT, RING_LEFT, NECKLACE, BRACELET, HEAD }

    public static boolean visible(Place place) {
        if (!ClientConfig.get(ClientConfig.SHOW_WORN_JEWELRY)) return false;
        return switch (place) {
            case RING_RIGHT, RING_LEFT -> ClientConfig.get(ClientConfig.SHOW_WORN_RINGS);
            case NECKLACE -> ClientConfig.get(ClientConfig.SHOW_WORN_AMULETS);
            case BRACELET -> ClientConfig.get(ClientConfig.SHOW_WORN_BRACELETS);
            case HEAD -> ClientConfig.get(ClientConfig.SHOW_WORN_CIRCLETS);
        };
    }

    /** The place for a form's slot id ("ring", "necklace", "bracelet", "head"); the second ring goes on the left hand. */
    public static Place place(String slot, int ringIndex) {
        return switch (slot) {
            case "necklace", "charm" -> Place.NECKLACE;
            case "bracelet" -> Place.BRACELET;
            case "head" -> Place.HEAD;
            default -> ringIndex % 2 == 0 ? Place.RING_RIGHT : Place.RING_LEFT;
        };
    }

    public static void render(LivingEntity wearer, HumanoidModel<?> model, Place place, ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                              int light) {
        boolean slim = wearer instanceof net.minecraft.client.player.AbstractClientPlayer player && player.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        renderFitted(wearer, model, place, stack, pose, buffers, light, slim);
    }

    public static void renderFitted(LivingEntity wearer, HumanoidModel<?> model, Place place, ItemStack stack,
                             PoseStack pose, MultiBufferSource buffers, int light, boolean slim) {
        if (wearer.isInvisible() || stack.isEmpty() || !(stack.getItem() instanceof JewelryItem) || !visible(place)) return;
        if (place == Place.HEAD && !wearer.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return;
        if (place == Place.NECKLACE && !wearer.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) return;
        ModelPart part = switch (place) {
            case RING_RIGHT -> model.rightArm;
            case RING_LEFT, BRACELET -> model.leftArm;
            case NECKLACE -> model.body;
            case HEAD -> model.head;
        };
        if (!part.visible || part.skipDraw) return;
        ModelPart shell = switch (place) {
            case RING_RIGHT -> model instanceof PlayerModel<?> player ? player.rightSleeve : null;
            case RING_LEFT, BRACELET -> model instanceof PlayerModel<?> player ? player.leftSleeve : null;
            case NECKLACE -> model instanceof PlayerModel<?> player ? player.jacket : null;
            case HEAD -> model.hat;
        };
        boolean outer = shell != null && shell.visible && !shell.skipDraw;
        pose.pushPose();
        try {
            // Item transforms add an unrelated slim hand offset. Use the posed limb's own origin.
            part.translateAndRotate(pose);
            pose.scale(1F / 16F, 1F / 16F, 1F / 16F);
            int[] colors = JewelryColors.wornColors(stack);
            JewelryData data = JewelryData.get(stack).orElse(null);
            if (data != null && data.gems().size() > 1) {
                int sides = Math.min(2, data.gems().size() - 1);
                colors = java.util.Arrays.copyOf(colors, 10 + sides);
                for (int i = 0; i < sides; i++)
                    colors[10+i] = JewelryColors.gemBody(JewelryDefinitions.client(), data.gems().get(1+i));
            }
            var vertices = ItemRenderer.getFoilBufferDirect(buffers, RenderType.entityCutout(MATERIAL), false, stack.hasFoil());
            var cut = data == null || data.gems().isEmpty() || data.principal().cut() == null ? null
                    : JewelryDefinitions.client().cut(data.principal().cut());
            WornJewelryMesh.render(place, slim, outer, vertices, pose.last(), light, colors,
                    cut == null ? Profile.ROUND : Profile.of(cut.visualProfile()));
        } finally {
            pose.popPose();
        }
    }

    private WornJewelryRenderer() {}
}
