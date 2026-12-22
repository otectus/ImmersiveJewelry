package com.otectus.immersivejewelry.test;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.migration.LegacyJewelcraft;
import com.otectus.immersivejewelry.registry.ModBlocks;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.registry.ModVillagers;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Jewelcraft Reforged worlds (spec 50): old ids resolve, old pieces convert on load, nothing is deleted. */
@GameTestHolder(ImmersiveJewelry.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MigrationGameTests {

    private static CompoundTag legacyStack(HolderLookup.Provider registries, String id, String metal, String gem, boolean inset) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "jewelcraft:" + id);
        stack.putInt("count", 1);
        CompoundTag components = new CompoundTag();
        CompoundTag customData = new CompoundTag();
        CompoundTag data = new CompoundTag();
        data.putString("metal", metal);
        data.putString("gem", gem);
        if (inset) data.put("inset", new ItemStack(net.minecraft.world.item.Items.EMERALD).save(registries));
        customData.put(LegacyJewelcraft.LEGACY_TAG, data);
        components.put("minecraft:custom_data", customData);
        components.putString("minecraft:custom_name", "{\"text\":\"Grandmother's Ring\"}");
        stack.put("components", components);
        return stack;
    }

    @GameTest(template = "empty")
    public static void oldIdsResolveToTheNewEntries(GameTestHelper h) {
        h.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("jewelcraft", "material_ring")) == ModItems.RING.get(), "material_ring is a ring");
        h.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("jewelcraft", "material_circlet")) == ModItems.CIRCLET.get(), "material_circlet is a circlet");
        h.assertTrue(BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("jewelcraft", "jeweler_bench")) == ModBlocks.JEWELERS_BENCH.get(), "the old bench is the new bench");
        h.assertTrue(BuiltInRegistries.VILLAGER_PROFESSION.get(ResourceLocation.fromNamespaceAndPath("jewelcraft", "jeweler")) == ModVillagers.JEWELER.get(), "the old Jeweler is the new Jeweler");
        h.assertTrue(BuiltInRegistries.POINT_OF_INTEREST_TYPE.get(ResourceLocation.fromNamespaceAndPath("jewelcraft", "jeweler_bench")) == ModVillagers.JEWELERS_BENCH.get(), "and so is its workstation");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aLegacyPieceConvertsOnLoad(GameTestHelper h) {
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        ItemStack stack = ItemStack.parseOptional(reg, legacyStack(reg, "material_ring", "gold", "diamond", false));
        h.assertTrue(stack.is(ModItems.RING.get()), "The stack loads as a ring");
        JewelryData data = JewelryData.get(stack).orElse(null);
        h.assertTrue(data != null && data.legacyConverted(), "and is converted");
        h.assertTrue(data.metal().id().equals(ResourceLocation.fromNamespaceAndPath("minecraft", "gold")) && data.principal().gem().equals(ImmersiveJewelry.id("diamond")),
                "keeping its gold and diamond");
        h.assertTrue(stack.getHoverName().getString().equals("Grandmother's Ring"), "and its custom name");
        h.assertTrue(!stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(LegacyJewelcraft.LEGACY_TAG), "The legacy compound is moved aside");
        // Loading the converted stack again changes nothing.
        ItemStack again = ItemStack.parseOptional(reg, (CompoundTag) stack.save(reg));
        h.assertTrue(JewelryData.get(again).orElseThrow().equals(data), "Conversion is idempotent");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theInsetDecidesTheGemAndIsKept(GameTestHelper h) {
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        ItemStack stack = ItemStack.parseOptional(reg, legacyStack(reg, "material_amulet", "iron", "unknown_gem", true));
        JewelryData data = JewelryData.get(stack).orElseThrow();
        h.assertTrue(stack.is(ModItems.AMULET.get()), "An amulet");
        h.assertTrue(data.principal().gem().equals(ImmersiveJewelry.id("emerald")), "whose emerald inset makes it an emerald piece");
        h.assertTrue(LegacyJewelcraft.legacyInset(stack).is(net.minecraft.world.item.Items.EMERALD), "and the inset is remembered");
        h.succeed();
    }
}
