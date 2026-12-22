package com.otectus.immersivejewelry.smoketest;

import com.otectus.immersivejewelry.client.presentation.worn.WornJewelryRenderer;

import com.mojang.math.Axis;
import com.otectus.immersivejewelry.config.ClientConfig;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Dev-only contact sheet. Draw both baked skin types with the production fitted meshes. */
public final class WornSheet extends Screen {
    private final ItemStack[] examples;
    private RemotePlayer wearer;
    int page;

    // A Forge config write has an asynchronous file-watch round trip. Do not flip a
    // switch off and back on during one render, or the old notification can win.
    private static boolean previous;
    static boolean checkSwitches(int tick) {
        var places = WornJewelryRenderer.Place.values();
        int index = tick / 16;
        if (index >= places.length) return true;
        var place = places[index];
        var toggle = switch (place) {
            case HEAD -> ClientConfig.SHOW_WORN_CIRCLETS;
            case NECKLACE -> ClientConfig.SHOW_WORN_AMULETS;
            case BRACELET -> ClientConfig.SHOW_WORN_BRACELETS;
            default -> ClientConfig.SHOW_WORN_RINGS;
        };
        switch (tick % 16) {
            case 0 -> {
                previous = toggle.get();
                toggle.set(false);
            }
            case 7 -> {
                ClientSmokeTest.checks.put("worn_switch_" + place, !WornJewelryRenderer.visible(place));
                toggle.set(previous);
            }
            case 15 -> ClientSmokeTest.checks.put("worn_restored_" + place, toggle.get() == previous);
        }
        return false;
    }

    public WornSheet(ItemStack... examples) {
        super(Component.literal("Worn jewelry"));
        this.examples = examples;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (wearer == null) {
            wearer = new RemotePlayer(minecraft.level, new GameProfile(UUID.fromString("938ac003-1cee-43d4-b106-a9fbabdc6977"), "Fixture"));
        }
        g.fill(0, 0, width, height, 0xFF242428);
        float scale = Math.min(width / 5.8F, (height - 38) / 2F);
        for (int i = 0; i < 4; i++) {
            boolean slim = i >= 2;
            boolean turn = (i & 1) != 0;
            int center = (2*i+1)*width/8;
            String name = (slim ? "Slim" : "Classic") + (turn ? " / rear" : " / front");
            if (page == 1) name = new String[]{"Crouch", "Swing", "Swim", "Flight"}[i];
            if (page == 2) name = new String[]{"Right only", "Left only", "Armored", "Elytra"}[i];
            if (page == 3) name = "Invisible";
            if (page == 4) name = (slim ? "Slim" : "Classic") + (turn ? " / side" : " / base skin");
            g.drawCenteredString(font, name, center, 10, 0xFFECD7AC);
            var model = new PlayerModel<AbstractClientPlayer>(minecraft.getEntityModels().bakeLayer(
                    slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
            model.young = false;
            if (page == 4) model.hat.visible = model.jacket.visible = model.leftSleeve.visible = model.rightSleeve.visible = false;
            model.rightArm.xRot = -.38F;
            model.leftArm.zRot = -.16F;
            model.head.yRot = .18F;
            model.hat.copyFrom(model.head);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightSleeve.copyFrom(model.rightArm);
            if (page == 1 && i == 3) wearer.startFallFlying();
            else if (wearer.isFallFlying()) wearer.stopFallFlying();
            if (page == 1) {
                model.crouching = i == 0;
                model.attackTime = i == 1 ? .42F : 0;
                model.swimAmount = i == 2 ? 1F : 0;
                wearer.setPose(i == 3 ? net.minecraft.world.entity.Pose.FALL_FLYING : net.minecraft.world.entity.Pose.STANDING);
                model.setupAnim(wearer, 6, .6F, 20, 16, i == 3 ? -55 : 0);
            }
            wearer.setInvisible(page == 3);
            wearer.setItemSlot(EquipmentSlot.HEAD, page == 2 && i == 2 ? new ItemStack(Items.IRON_HELMET) : ItemStack.EMPTY);
            wearer.setItemSlot(EquipmentSlot.CHEST, page == 2 && i >= 2 ?
                    new ItemStack(i == 2 ? Items.IRON_CHESTPLATE : Items.ELYTRA) : ItemStack.EMPTY);
            var skin = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/player/" + (slim ? "slim/alex" : "wide/steve") + ".png");
            var pose = g.pose();
            pose.pushPose();
            pose.translate(center, 25 + scale/2, 150);
            // GUI projection flips winding. Match inventory entity depth so culled settings face the camera.
            pose.scale(scale, scale, -scale);
            // The reflected GUI depth axis must also be reflected in the preview's normals.
            pose.last().normal().identity().scale(1F,1F,-1F);
            pose.mulPose(Axis.YP.rotationDegrees(turn ? (page == 4 ? 75 : 148) : 12));
            com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
            var buffer = g.bufferSource();
            if (page != 3) model.renderToBuffer(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(skin)), LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            if (page == 2 && i == 2) {
                var armor = new net.minecraft.client.model.HumanoidModel<AbstractClientPlayer>(
                        minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR));
                model.copyPropertiesTo(armor);
                armor.hat.visible = armor.rightLeg.visible = armor.leftLeg.visible = false;
                var iron = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/models/armor/iron_layer_1.png");
                armor.renderToBuffer(pose, buffer.getBuffer(RenderType.armorCutoutNoCull(iron)),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            } else if (page == 2 && i == 3) {
                var wings = new net.minecraft.client.model.ElytraModel<AbstractClientPlayer>(
                        minecraft.getEntityModels().bakeLayer(ModelLayers.ELYTRA));
                pose.pushPose();
                pose.translate(0, 0, .125F);
                wings.setupAnim(wearer, 0, 0, 0, 0, 0);
                var elytra = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/entity/elytra.png");
                wings.renderToBuffer(pose, buffer.getBuffer(RenderType.armorCutoutNoCull(elytra)),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
                pose.popPose();
            }
            for (var place : WornJewelryRenderer.Place.values()) {
                boolean single = page == 2 && i < 2;
                boolean equipped = !single || place.ordinal() == i;
                boolean expected = equipped && page != 3 && !(page == 2 &&
                        (i == 2 && place == WornJewelryRenderer.Place.HEAD || i >= 2 && place == WornJewelryRenderer.Place.NECKLACE));
                boolean[] emitted = {false};
                WornJewelryRenderer.renderFitted(wearer, model, place, equipped ? examples[place.ordinal()] : ItemStack.EMPTY,
                        pose, type -> {
                            emitted[0] = true;
                            return buffer.getBuffer(type);
                        }, LightTexture.FULL_BRIGHT, slim);
                ClientSmokeTest.checks.merge("worn_visibility_" + page, emitted[0] == expected, (a,b) -> (boolean)a && (boolean)b);
            }
            g.flush();
            com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
            pose.popPose();
        }
    }
}
