package com.otectus.immersivejewelry.integration.smithing;

import com.mojang.serialization.DataResult;
import com.otectus.immersivejewelry.api.jewelry.BlankData;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.config.CommonConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.form.FormDefinition;
import com.otectus.immersivejewelry.item.JewelryBlankItem;
import com.otectus.immersivejewelry.item.JewelryItem;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.api.event.ItemSmithedEvent;
import com.otectus.immersivesmithing.material.RecyclingValue;
import com.otectus.immersivesmithing.quality.QualityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Optional;

/**
 * Immersive Smithing makes the metal (spec 5). Reads forged blank metalwork grades from Immersive Smithing's 1.21
 * {@link QualityData} component (via {@link ItemSmithedEvent}) and mirrors them into {@link BlankData}.
 */
public final class SmithingIntegration {
    public static final float FAULTY_CAP = 0.15F;

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, ItemSmithedEvent.class, SmithingIntegration::onSmithed);
    }

    public static void commonSetup() {
        ImmersiveSmithingAPI.registerRecipeProvider(new SmithingBlankRecipes());
        ImmersiveSmithingAPI.registerExclusion(stack -> stack.getItem() instanceof JewelryItem);
        ImmersiveSmithingAPI.registerRecyclingProvider(SmithingIntegration::recycling);
    }

    private static void onSmithed(ItemSmithedEvent event) {
        ItemStack result = event.getItem();
        if (!(result.getItem() instanceof JewelryBlankItem)) return;
        QualityData quality = event.getQuality();
        float score = quality.overallScore() / 100F;
        if (quality.faulty()) score = Math.min(score, FAULTY_CAP);
        DataResult<Tag> encoded = QualityData.CODEC.encodeStart(NbtOps.INSTANCE, quality);
        CompoundTag smithing = encoded.result().filter(CompoundTag.class::isInstance).map(CompoundTag.class::cast).orElse(null);
        MetalRef previous = BlankData.get(result).map(BlankData::metal).orElse(MetalRef.of(event.getFamily()));
        MetalRef metal = new MetalRef(event.getFamily(), previous.nameJson(), previous.color());
        BlankData.of(metal, score).withSmithing(metal, score, smithing).apply(result);
    }

    private static Optional<RecyclingValue> recycling(ItemStack stack) {
        if (!(stack.getItem() instanceof JewelryBlankItem blank)) return Optional.empty();
        BlankData data = BlankData.get(stack).orElse(null);
        if (data == null) return Optional.empty();
        FormDefinition form = JewelryDefinitions.server().form(blank.form());
        int units = form != null ? form.metalUnits() : 9;
        return Optional.of(new RecyclingValue(data.metal().id(), Math.max(1, Math.round(units * data.integrity())), "immersive_jewelry blank"));
    }

    static boolean blacklisted(String family) {
        return CommonConfig.list(CommonConfig.SMITHING_METAL_BLACKLIST).contains(family);
    }

    private SmithingIntegration() {}
}
