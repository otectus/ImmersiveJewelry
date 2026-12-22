package com.otectus.immersivejewelry.api.jewelry;

import com.otectus.immersivejewelry.registry.ModDataComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Legacy NBT bridge for items carried forward in {@link DataComponents#CUSTOM_DATA} under the {@code immersive_jewelry}
 * compound. New items write directly to typed {@link ModDataComponents}.
 */
public final class JewelryNbt {
    public static final String ROOT = "immersive_jewelry";
    public static final int VERSION = 1;

    @Nullable
    public static CompoundTag legacyRoot(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return null;
        CompoundTag tag = custom.copyTag();
        return tag.contains(ROOT, Tag.TAG_COMPOUND) ? tag.getCompound(ROOT) : null;
    }

    /** Removes any legacy {@code immersive_jewelry} compound from {@link DataComponents#CUSTOM_DATA}. */
    public static void clearLegacyRoot(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null || !custom.contains(ROOT)) return;
        CompoundTag tag = custom.copyTag();
        tag.remove(ROOT);
        if (tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void clear(ItemStack stack) {
        for (var type : ModDataComponents.ownTypes()) stack.remove(type);
        clearLegacyRoot(stack);
    }

    private JewelryNbt() {}
}
