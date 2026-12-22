package com.otectus.immersivejewelry.workstation;

import com.otectus.immersivejewelry.registry.ModDataComponents;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Item data that belongs to others: names, enchantments, other mods' components and anything outside
 * Immersive Jewelry's own Data Components. Every bench transition that turns one stack into another (a blank into a
 * finished piece, a piece back into a blank) carries it across, so nothing another mod or the player put on the item is
 * lost.
 */
public final class ForeignData {

    /** Copies every patched component of {@code from} except Immersive Jewelry's own into {@code to} (components {@code to} already has win). */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void carry(ItemStack from, ItemStack to) {
        if (from.isEmpty() || to.isEmpty()) return;
        DataComponentPatch patch = from.getComponentsPatch();
        if (patch.isEmpty()) return;
        Set<DataComponentType<?>> own = ModDataComponents.ownTypes();
        DataComponentPatch existing = to.getComponentsPatch();
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
            DataComponentType type = entry.getKey();
            if (own.contains(type) || existing.get(type) != null) continue;
            Optional<?> value = entry.getValue();
            if (value.isPresent()) {
                to.set(type, value.get());
            }
        }
    }

    private ForeignData() {}
}
