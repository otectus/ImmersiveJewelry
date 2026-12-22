package com.otectus.immersivejewelry.migration;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemDamage;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.config.CommonConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.item.JewelryItem;
import com.otectus.immersivejewelry.quality.Workmanship;
import com.otectus.immersivejewelry.registry.ModDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Jewelcraft Reforged migration (spec 50). Registers NeoForge registry aliases so legacy {@code jewelcraft:*} ids
 * resolve transparently to Immersive Jewelry ids, and converts legacy {@code JewelcraftMaterials} custom data
 * into first-class 1.21 {@link ModDataComponents#JEWELRY_DATA} on load.
 */
public final class LegacyJewelcraft {
    public static final String NAMESPACE = "jewelcraft";
    public static final String LEGACY_TAG = "JewelcraftMaterials";
    public static final float DEFAULT_QUALITY = 0.65F;

    private static final Map<String, String> ITEMS = Map.of(
            "material_ring", "immersive_jewelry:ring",
            "material_amulet", "immersive_jewelry:amulet",
            "material_bracelet", "immersive_jewelry:bracelet",
            "material_circlet", "immersive_jewelry:circlet",
            "jeweler_bench", "immersive_jewelry:jewelers_bench",
            "jewelry_box", "minecraft:chest");
    private static final Map<String, String> BLOCKS = Map.of("jeweler_bench", "immersive_jewelry:jewelers_bench");
    private static final Map<String, String> POIS = Map.of("jeweler_bench", "immersive_jewelry:jewelers_bench");
    private static final Map<String, String> PROFESSIONS = Map.of("jeweler", "immersive_jewelry:jeweler");

    private static final Map<String, String> METALS = Map.of(
            "iron", "minecraft:iron", "gold", "minecraft:gold", "copper", "minecraft:copper", "netherite", "minecraft:netherite",
            "ancient_metal", "cataclysm:ancient_metal", "black_steel", "cataclysm:black_steel", "witherite", "cataclysm:witherite",
            "ignitium", "cataclysm:ignitium", "cursium", "cataclysm:cursium");
    private static final Map<String, String> GEMS = Map.of(
            "amethyst", "immersive_jewelry:amethyst", "diamond", "immersive_jewelry:diamond", "emerald", "immersive_jewelry:emerald",
            "lapis", "immersive_jewelry:lapis", "quartz", "immersive_jewelry:quartz", "nether_quartz", "immersive_jewelry:quartz",
            "onyx", "immersive_jewelry:onyx", "true_onyx", "immersive_jewelry:onyx");

    private static final HolderLookup.Provider FALLBACK_REGISTRIES =
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    // ------------------------------------------------------------------------------------------------ registries

    public static void registerAliases() {
        addAliases(BuiltInRegistries.ITEM, ITEMS);
        addAliases(BuiltInRegistries.BLOCK, BLOCKS);
        addAliases(BuiltInRegistries.POINT_OF_INTEREST_TYPE, POIS);
        addAliases(BuiltInRegistries.VILLAGER_PROFESSION, PROFESSIONS);
    }

    private static void addAliases(Registry<?> registry, Map<String, String> ids) {
        ids.forEach((from, to) -> registry.addAlias(ResourceLocation.fromNamespaceAndPath(NAMESPACE, from), ResourceLocation.parse(to)));
    }

    // ------------------------------------------------------------------------------------------------ item data

    /** Converts a legacy piece's custom data in place into typed Data Components. Idempotent. */
    public static void convertInPlace(JewelryItem item, ItemStack stack) {
        if (stack.has(ModDataComponents.JEWELRY_DATA.get())) return;
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null || !custom.contains(LEGACY_TAG)) return;
        if (!CommonConfig.get(CommonConfig.ENABLE_LEGACY_CONVERSION)) return;
        CompoundTag tag = custom.copyTag();
        if (!tag.contains(LEGACY_TAG, Tag.TAG_COMPOUND)) return;
        CompoundTag legacy = tag.getCompound(LEGACY_TAG);
        JewelryData data = convert(item.form(), legacy);
        stack.set(ModDataComponents.JEWELRY_DATA.get(), data);
        stack.set(ModDataComponents.LEGACY_DATA.get(), CustomData.of(legacy.copy()));
        tag.remove(LEGACY_TAG);
        if (tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (CommonConfig.get(CommonConfig.DEBUG_LOGGING)) {
            ImmersiveJewelry.LOGGER.info("Converted legacy Jewelcraft {} ({} / {})", item.form(), legacy.getString("metal"), legacy.getString("gem"));
        }
    }

    public static JewelryData convert(ResourceLocation form, CompoundTag legacy) {
        MetalRef metal = MetalRef.of(metalId(legacy.getString("metal")));
        ResourceLocation gemId = gemId(legacy);
        float q = DEFAULT_QUALITY;
        GemData stone = new GemData(gemId, 1F, 1F, q, 0.2F, ImmersiveJewelry.id("round"), q, GemDamage.NONE, 1F);
        return new JewelryData(form, metal, List.of(stone), null, ImmersiveJewelry.id("polished"), q, q,
                Workmanship.compute(q, q, q), 1F, 0, Set.of(), null, true, null);
    }

    public static ResourceLocation metalId(String legacy) {
        String mapped = METALS.get(legacy);
        ResourceLocation id = ResourceLocation.tryParse(mapped != null ? mapped : "c:" + legacy);
        return id != null ? id : ResourceLocation.fromNamespaceAndPath("minecraft", "iron");
    }

    /** The gem the legacy inset item is a source of, else the legacy gem name mapped, else {@code c:<name>}. */
    public static ResourceLocation gemId(CompoundTag legacy) {
        if (legacy.contains("inset", Tag.TAG_COMPOUND)) {
            ItemStack inset = parseLegacyStack(legacy.getCompound("inset"));
            GemDefinition gem = JewelryDefinitions.server().gemForSource(inset);
            if (gem != null) return gem.id();
        }
        String name = legacy.getString("gem");
        String mapped = GEMS.get(name);
        ResourceLocation id = ResourceLocation.tryParse(mapped != null ? mapped : "c:" + name);
        return id != null ? id : ImmersiveJewelry.id("diamond");
    }

    /** The original inset item of a converted piece, if one was recorded. */
    public static ItemStack legacyInset(ItemStack piece) {
        CustomData saved = piece.get(ModDataComponents.LEGACY_DATA.get());
        if (saved == null) return ItemStack.EMPTY;
        CompoundTag legacy = saved.copyTag();
        if (!legacy.contains("inset", Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        ItemStack inset = parseLegacyStack(legacy.getCompound("inset"));
        if (!inset.isEmpty()) inset.setCount(1);
        return inset;
    }

    public static HolderLookup.Provider registries() {
        var server = ServerLifecycleHooks.getCurrentServer();
        return server != null ? server.registryAccess() : FALLBACK_REGISTRIES;
    }

    /** Parses a 1.21 ItemStack compound, also accepting legacy 1.20.1 {@code Count} tags. */
    public static ItemStack parseLegacyStack(CompoundTag raw) {
        if (raw == null || raw.isEmpty()) return ItemStack.EMPTY;
        CompoundTag normalized = raw.copy();
        if (!normalized.contains("count") && normalized.contains("Count")) {
            normalized.putInt("count", Math.max(1, normalized.getByte("Count")));
            normalized.remove("Count");
        }
        if (!normalized.contains("count")) normalized.putInt("count", 1);
        return ItemStack.parseOptional(registries(), normalized);
    }

    private LegacyJewelcraft() {}
}
