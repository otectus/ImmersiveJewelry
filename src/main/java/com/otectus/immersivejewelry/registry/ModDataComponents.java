package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.BlankData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.item.UnfinishedJewelryItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

/**
 * First-class Minecraft 1.21 Data Components replacing the 1.20.1 {@code immersive_jewelry} root NBT compound.
 */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ImmersiveJewelry.MOD_ID);

    /** Appraised rough stone or cut gemstone state. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GemData>> GEM_DATA =
            COMPONENTS.registerComponentType("gem_data", b -> b
                    .persistent(GemData.CODEC)
                    .networkSynchronized(GemData.STREAM_CODEC));

    /** Finished modular jewelry composition, quality, and wear. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<JewelryData>> JEWELRY_DATA =
            COMPONENTS.registerComponentType("jewelry_data", b -> b
                    .persistent(JewelryData.CODEC)
                    .networkSynchronized(JewelryData.STREAM_CODEC));

    /** Forged or fallback metal blank/frame state. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlankData>> BLANK_DATA =
            COMPONENTS.registerComponentType("blank_data", b -> b
                    .persistent(BlankData.CODEC)
                    .networkSynchronized(BlankData.STREAM_CODEC));

    /** Design recipe id carried by a Design Sketch. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> DESIGN =
            COMPONENTS.registerComponentType("design", b -> b
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    /** In-progress Lapidary Wheel cut work carried by a stone (versioned compound preserving forward-schema checks). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> CUT_WORK =
            COMPONENTS.registerComponentType("cut_work", b -> b
                    .persistent(CustomData.CODEC)
                    .networkSynchronized(CustomData.STREAM_CODEC));

    /** Bench work packed up to carry on an {@link UnfinishedJewelryItem}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UnfinishedJewelryItem.Contents>> UNFINISHED_CARRIER =
            COMPONENTS.registerComponentType("unfinished_carrier", b -> b
                    .persistent(UnfinishedJewelryItem.Contents.CODEC)
                    .networkSynchronized(UnfinishedJewelryItem.Contents.STREAM_CODEC));

    /** Original Jewelcraft Reforged compound preserved on converted pieces so stone removal can return the legacy inset. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> LEGACY_DATA =
            COMPONENTS.registerComponentType("legacy_data", b -> b
                    .persistent(CustomData.CODEC)
                    .networkSynchronized(CustomData.STREAM_CODEC));

    /** All component types owned by Immersive Jewelry (excluded when carrying foreign data across bench transitions). */
    public static Set<DataComponentType<?>> ownTypes() {
        return Set.of(GEM_DATA.get(), JEWELRY_DATA.get(), BLANK_DATA.get(), DESIGN.get(),
                CUT_WORK.get(), UNFINISHED_CARRIER.get(), LEGACY_DATA.get());
    }

    private ModDataComponents() {}
}
