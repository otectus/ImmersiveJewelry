package com.otectus.immersivejewelry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.List;
import java.util.Optional;

public final class JewelryDesignSerializer implements RecipeSerializer<JewelryDesignRecipe> {

    private record SettingSpec(String style, Optional<Integer> points, float tightness) {
        static final SettingSpec DEFAULT = new SettingSpec("prong", Optional.empty(), 1F);
        static final Codec<SettingSpec> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.optionalFieldOf("style", "prong").forGetter(SettingSpec::style),
                Codec.INT.optionalFieldOf("points").forGetter(SettingSpec::points),
                Codec.FLOAT.optionalFieldOf("tightness", 1F).forGetter(SettingSpec::tightness)
        ).apply(inst, SettingSpec::new));
    }

    public static final MapCodec<JewelryDesignRecipe> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            ResourceLocation.CODEC.fieldOf("form").forGetter(JewelryDesignRecipe::form),
            Codec.INT.optionalFieldOf("stones").forGetter(r -> Optional.of(r.stones())),
            Codec.INT.optionalFieldOf("gem_slots").forGetter(r -> Optional.empty()),
            SettingSpec.CODEC.optionalFieldOf("setting", SettingSpec.DEFAULT).forGetter(r ->
                    new SettingSpec(r.style().id(), Optional.of(r.pointsPerStone()), r.tightness())),
            Codec.FLOAT.optionalFieldOf("protection").forGetter(r -> Optional.of(r.protection())),
            ResourceLocation.CODEC.listOf().optionalFieldOf("allowed_cuts", List.of()).forGetter(JewelryDesignRecipe::allowedCuts),
            ResourceLocation.CODEC.listOf().optionalFieldOf("allowed_gems", List.of()).forGetter(JewelryDesignRecipe::allowedGems),
            ResourceLocation.CODEC.listOf().optionalFieldOf("allowed_finishes", List.of()).forGetter(JewelryDesignRecipe::allowedFinishes),
            Codec.BOOL.optionalFieldOf("sketch", false).forGetter(JewelryDesignRecipe::sketch),
            Codec.INT.optionalFieldOf("sort_order", 100).forGetter(JewelryDesignRecipe::sortOrder),
            Codec.STRING.optionalFieldOf("name").forGetter(r -> Optional.empty()),
            ResourceLocation.CODEC.optionalFieldOf("work_profile").forGetter(r -> Optional.ofNullable(r.workProfile()))
    ).apply(inst, (form, stonesOpt, gemSlotsOpt, setting, protectionOpt, cuts, gems, finishes, sketch, sortOrder, nameOpt, profileOpt) -> {
        SettingStyle style = SettingStyle.byId(setting.style());
        int stones = Mth.clamp(stonesOpt.or(() -> gemSlotsOpt).orElse(1), 1, 8);
        int points = Mth.clamp(setting.points().orElse(style == SettingStyle.BEZEL ? 6 : 4), 2, 12);
        float tightness = Mth.clamp(setting.tightness(), 0.25F, 4F);
        float protection = Mth.clamp(protectionOpt.orElse(style == SettingStyle.BEZEL ? 1.3F : 1F), 0.1F, 5F);
        int order = Mth.clamp(sortOrder, -1000, 1000);
        Component name = nameOpt.map(Component::translatable).orElse(Component.empty());
        return new JewelryDesignRecipe(JewelryDesignRecipe.UNASSIGNED_ID, form, stones, style, points, tightness, protection,
                List.copyOf(cuts), List.copyOf(gems), List.copyOf(finishes), sketch, order, name, profileOpt.orElse(null));
    }));

    public static final StreamCodec<RegistryFriendlyByteBuf, JewelryDesignRecipe> STREAM_CODEC = StreamCodec.of(
            JewelryDesignSerializer::toNetwork,
            JewelryDesignSerializer::fromNetwork);

    @Override
    public MapCodec<JewelryDesignRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, JewelryDesignRecipe> streamCodec() {
        return STREAM_CODEC;
    }

    private static JewelryDesignRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
        return new JewelryDesignRecipe(
                buf.readResourceLocation(),
                buf.readResourceLocation(),
                buf.readVarInt(),
                buf.readEnum(SettingStyle.class),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readList(FriendlyByteBuf::readResourceLocation),
                buf.readList(FriendlyByteBuf::readResourceLocation),
                buf.readList(FriendlyByteBuf::readResourceLocation),
                buf.readBoolean(),
                buf.readVarInt(),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf),
                buf.readNullable(FriendlyByteBuf::readResourceLocation));
    }

    private static void toNetwork(RegistryFriendlyByteBuf buf, JewelryDesignRecipe r) {
        buf.writeResourceLocation(r.id());
        buf.writeResourceLocation(r.form());
        buf.writeVarInt(r.stones());
        buf.writeEnum(r.style());
        buf.writeVarInt(r.pointsPerStone());
        buf.writeFloat(r.tightness());
        buf.writeFloat(r.protection());
        buf.writeCollection(r.allowedCuts(), FriendlyByteBuf::writeResourceLocation);
        buf.writeCollection(r.allowedGems(), FriendlyByteBuf::writeResourceLocation);
        buf.writeCollection(r.allowedFinishes(), FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(r.sketch());
        buf.writeVarInt(r.sortOrder());
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, r.name());
        buf.writeNullable(r.workProfile(), FriendlyByteBuf::writeResourceLocation);
    }
}
