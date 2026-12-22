package com.otectus.immersivejewelry.client.guide;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.client.JewelryColors;
import com.otectus.immersivejewelry.client.presentation.JewelryPalette;
import com.otectus.immersivejewelry.client.screen.VanillaGui;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.cut.CutDefinition;
import com.otectus.immersivejewelry.data.finish.FinishDefinition;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.jewelry.JewelryFactory;
import com.otectus.immersivejewelry.util.Inventories;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.IVariable;

import java.util.List;
import java.util.function.UnaryOperator;

/**
 * One finish as this server defines it: true metallic finish swatch + live example piece, cost, and attribute tuning.
 */
public class FinishCard extends GuideCard {
    String finish;

    @Override
    protected void resolve(UnaryOperator<IVariable> lookup) {
        finish = variable(lookup, finish);
    }

    @Override
    protected void draw(GuiGraphics g, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        JewelryDefinitions defs = JewelryDefinitions.client();
        FinishDefinition def = defs.finish(id(finish));
        if (def == null) {
            line(g, context, Component.translatable("book.immersive_jewelry.card.finish_missing", String.valueOf(finish)), y);
            return;
        }
        int goldRgb = JewelryColors.metalColor(defs, JewelryFactory.metal(defs, ResourceLocation.withDefaultNamespace("gold")));
        if (goldRgb <= 0) goldRgb = JewelryPalette.rgb(JewelryPalette.BRASS[3]);
        VanillaGui.finishSwatch(g, x, y + 1, 10, goldRgb, def);

        GemDefinition ruby = defs.gem(ImmersiveJewelry.id("ruby"));
        CutDefinition cut = defs.cut(ImmersiveJewelry.id("round"));
        if (ruby != null && cut != null) {
            GemData stone = JewelryFactory.sampleCut(ruby, cut, 0.88F);
            ItemStack example = JewelryFactory.jewelry(ImmersiveJewelry.id("ring"),
                    JewelryFactory.metal(defs, ResourceLocation.withDefaultNamespace("gold")),
                    List.of(stone), ImmersiveJewelry.id("designs/solitaire_ring"), def.id(), 0.85F, 0.88F, null);
            VanillaGui.feltSlot(g, x + PAGE_WIDTH - 18, y - 2);
            context.renderItemStack(g, x + PAGE_WIDTH - 17, y - 1, mouseX, mouseY, example);
        }

        int top = text(g, context, def.name().copy().withStyle(ChatFormatting.BOLD), x + 13, y + 2, PAGE_WIDTH - 34, context.getHeaderColor()) + 5;
        List<ItemStack> cost = def.cost() == null ? List.of() : Inventories.items(def.cost());
        if (cost.isEmpty()) {
            top = fact(g, context, "cost", Component.translatable("book.immersive_jewelry.card.cost_none"), top);
        } else {
            top = fact(g, context, "cost", Component.literal(def.costCount() + " ×"), top);
            for (int i = 0; i < Math.min(6, cost.size()); i++) {
                VanillaGui.slot(g, x + i * 19, top - 1);
                context.renderItemStack(g, x + i * 19 + 1, top, mouseX, mouseY, cost.get(i));
            }
            top += 19;
        }
        top = fact(g, context, "stone_strength", times(def.gemPotency()), top);
        top = fact(g, context, "frame", times(def.integrity()), top);
        top = fact(g, context, "enchanting", times(def.enchantability()), top);
        top = fact(g, context, "steadiness", times(def.stability()), top);
        if (!def.description().getString().isEmpty()) {
            top = text(g, context, def.description().copy().withStyle(ChatFormatting.ITALIC), x, top + 2, PAGE_WIDTH, MUTED);
        }
        provenance(g, context, false, top + 2);
    }
}
