package com.otectus.immersivejewelry.client;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import com.otectus.immersivejewelry.config.ClientConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.effect.ClientProfile;
import com.otectus.immersivejewelry.equipment.JewelryEquipment;
import com.otectus.immersivejewelry.network.ModNetwork;
import com.otectus.immersivejewelry.network.packet.OpenJewelrySlotsPacket;
import com.otectus.immersivejewelry.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Client-only Forge-bus handlers: stone hints, workshop tooltip framing, jewelry-slots button & key, and logout cleanup. */
public final class ClientEvents {

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!ClientConfig.get(ClientConfig.SHOW_GEM_SOURCE_HINTS)) return;
        ItemStack stack = event.getItemStack();
        if (stack.is(ModItems.ROUGH_GEM.get()) || stack.is(ModItems.CUT_GEM.get())) return;
        GemDefinition gem = JewelryDefinitions.client().gemForSource(stack);
        if (gem != null) event.getToolTip().add(Component.translatable("tooltip.immersive_jewelry.gem_source", gem.name()).withStyle(ChatFormatting.DARK_AQUA));
    }

    @SubscribeEvent
    public static void onTooltipColor(RenderTooltipEvent.Color event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key != null && ImmersiveJewelry.MOD_ID.equals(key.getNamespace())) {
            event.setBackground(JewelryPalette.UI_TOOLTIP_BG);
            event.setBorderStart(JewelryPalette.UI_TOOLTIP_BORDER_TOP);
            event.setBorderEnd(JewelryPalette.UI_TOOLTIP_BORDER_BOTTOM);
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen screen) || !JewelryEquipment.builtinActive()) return;
        if (!ClientConfig.get(ClientConfig.SHOW_INVENTORY_BUTTON)) return;
        event.addListener(new SlotsButton(screen));
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !JewelryEquipment.builtinActive()) return;
        while (ClientSetup.OPEN_SLOTS.consumeClick()) ModNetwork.CHANNEL.sendToServer(new OpenJewelrySlotsPacket());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        JewelryDefinitions.setClient(JewelryDefinitions.EMPTY);
        ClientProfile.clear();
        JewelryColors.clearSamples();
    }

    /** Crisp pixel-art workshop ring button beside the player preview, following the recipe book's shift. */
    private static final class SlotsButton extends Button {
        private final InventoryScreen screen;

        SlotsButton(InventoryScreen screen) {
            super(screen.getGuiLeft() + 64, screen.getGuiTop() + 8, 10, 10, Component.translatable("key.immersive_jewelry.jewelry_slots"),
                    b -> ModNetwork.CHANNEL.sendToServer(new OpenJewelrySlotsPacket()), DEFAULT_NARRATION);
            this.screen = screen;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            setX(screen.getGuiLeft() + 64);
            setY(screen.getGuiTop() + 8);
            boolean hot = isHoveredOrFocused();
            VanillaGui.control(g, getX(), getY(), getWidth(), getHeight(), active, hot, false, false);
            VanillaGui.ringIcon(g, getX() + 1, getY() + 1);
        }
    }

    private ClientEvents() {}
}
