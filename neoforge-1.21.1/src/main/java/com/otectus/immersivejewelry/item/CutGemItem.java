package com.otectus.immersivejewelry.item;

import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryNbt;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.cut.CutDefinition;
import com.otectus.immersivejewelry.jewelry.JewelryNames;
import com.otectus.immersivejewelry.jewelry.JewelryTooltips;
import com.otectus.immersivejewelry.registry.ModDataComponents;
import com.otectus.immersivejewelry.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Optional;

/** A cut stone, ready to set (or to recut at the wheel). */
public class CutGemItem extends Item {

    public CutGemItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(GemData data) {
        ItemStack stack = new ItemStack(ModItems.CUT_GEM.get());
        stack.set(ModDataComponents.GEM_DATA.get(), data);
        return stack;
    }

    public static Optional<GemData> data(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        GemData direct = stack.get(ModDataComponents.GEM_DATA.get());
        if (direct != null) return direct.isCut() ? Optional.of(direct) : Optional.empty();
        return GemData.load(JewelryNbt.legacyRoot(stack)).filter(GemData::isCut);
    }

    @Override
    public Component getName(ItemStack stack) {
        GemData data = data(stack).orElse(null);
        if (data == null) return super.getName(stack);
        JewelryDefinitions defs = JewelryDefinitions.current();
        CutDefinition cut = defs.cut(data.cut());
        Component adjective = cut != null ? cut.adjective() : JewelryNames.cut(defs, data.cut());
        return Component.translatable(getDescriptionId() + ".named", adjective, JewelryNames.gem(defs, data.gem()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        data(stack).ifPresent(d -> JewelryTooltips.gem(d, JewelryDefinitions.client(), lines));
    }
}
