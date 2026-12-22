package com.otectus.immersivejewelry;

import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.migration.LegacyJewelcraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Jewelcraft Reforged conversion mapping (spec 50.2). */
class MigrationTest {

    @Test
    void legacyPiecesGetSensibleDefaults() {
        CompoundTag legacy = new CompoundTag();
        legacy.putString("metal", "gold");
        legacy.putString("gem", "diamond");
        JewelryData d = LegacyJewelcraft.convert(ResourceLocation.fromNamespaceAndPath("immersive_jewelry", "ring"), legacy);
        assertEquals(ResourceLocation.fromNamespaceAndPath("minecraft", "gold"), d.metal().id());
        assertEquals(ResourceLocation.fromNamespaceAndPath("immersive_jewelry", "diamond"), d.principal().gem());
        assertEquals(ResourceLocation.fromNamespaceAndPath("immersive_jewelry", "round"), d.principal().cut());
        assertEquals(LegacyJewelcraft.DEFAULT_QUALITY, d.smithingQuality(), 1e-6);
        assertEquals(LegacyJewelcraft.DEFAULT_QUALITY, d.settingQuality(), 1e-6);
        assertEquals(LegacyJewelcraft.DEFAULT_QUALITY, d.workmanship(), 1e-4);
        assertTrue(d.legacyConverted());
        assertEquals(1F, d.integrity());
    }

    @Test
    void legacyMetalsMapToSmithingFamilies() {
        assertEquals(ResourceLocation.fromNamespaceAndPath("minecraft", "netherite"), LegacyJewelcraft.metalId("netherite"));
        assertEquals(ResourceLocation.fromNamespaceAndPath("cataclysm", "ignitium"), LegacyJewelcraft.metalId("ignitium"));
        assertEquals(ResourceLocation.fromNamespaceAndPath("c", "manasteel"), LegacyJewelcraft.metalId("manasteel"));
        assertEquals(ResourceLocation.fromNamespaceAndPath("c", "rose_gold"), LegacyJewelcraft.metalId("rose_gold"));
    }

    @Test
    void unknownLegacyGemsKeepTheirName() {
        CompoundTag legacy = new CompoundTag();
        legacy.putString("metal", "iron");
        legacy.putString("gem", "void_crystal");
        assertEquals(ResourceLocation.fromNamespaceAndPath("c", "void_crystal"), LegacyJewelcraft.gemId(legacy));
    }
}
