package com.otectus.immersivejewelry.api.jewelry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.registry.ModDataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The full composition of a finished piece: form, metal, set stones, design, finish and craftsmanship. Immutable and
 * clamped. Workmanship is stored as computed when the piece was made, so later config changes never rewrite history.
 */
public record JewelryData(ResourceLocation form, MetalRef metal, List<GemData> gems, @Nullable ResourceLocation design,
                          @Nullable ResourceLocation finish, float smithingQuality, float settingQuality, float workmanship,
                          float integrity, int reworks, Set<SettingDefect> defects, @Nullable String maker,
                          boolean legacyConverted, @Nullable CompoundTag smithing) {
    public static final int MAX_GEMS = 8;

    private static final Codec<Set<SettingDefect>> DEFECTS_CODEC = Codec.STRING.listOf().xmap(
            list -> {
                EnumSet<SettingDefect> set = EnumSet.noneOf(SettingDefect.class);
                for (String s : list) {
                    SettingDefect d = SettingDefect.byId(s);
                    if (d != null) set.add(d);
                }
                return set.isEmpty() ? Set.of() : Collections.unmodifiableSet(set);
            },
            set -> set.stream().map(SettingDefect::id).toList());

    public static final Codec<JewelryData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            ResourceLocation.CODEC.fieldOf("form").forGetter(JewelryData::form),
            MetalRef.CODEC.fieldOf("metal").forGetter(JewelryData::metal),
            GemData.CODEC.listOf().optionalFieldOf("gems", List.of()).forGetter(JewelryData::gems),
            ResourceLocation.CODEC.optionalFieldOf("design").forGetter(d -> Optional.ofNullable(d.design)),
            ResourceLocation.CODEC.optionalFieldOf("finish").forGetter(d -> Optional.ofNullable(d.finish)),
            Codec.FLOAT.optionalFieldOf("smithing_quality", 0.5F).forGetter(JewelryData::smithingQuality),
            Codec.FLOAT.optionalFieldOf("setting_quality", 0.5F).forGetter(JewelryData::settingQuality),
            Codec.FLOAT.optionalFieldOf("workmanship", 0.5F).forGetter(JewelryData::workmanship),
            Codec.FLOAT.optionalFieldOf("integrity", 1F).forGetter(JewelryData::integrity),
            Codec.INT.optionalFieldOf("reworks", 0).forGetter(JewelryData::reworks),
            DEFECTS_CODEC.optionalFieldOf("defects", Set.of()).forGetter(JewelryData::defects),
            Codec.STRING.optionalFieldOf("maker").forGetter(d -> Optional.ofNullable(d.maker)),
            Codec.BOOL.optionalFieldOf("legacy_converted", false).forGetter(JewelryData::legacyConverted),
            CompoundTag.CODEC.optionalFieldOf("smithing").forGetter(d -> Optional.ofNullable(d.smithing))
    ).apply(inst, (form, metal, gems, design, finish, sq, setQ, work, integ, reworks, defects, maker, legacy, smithing) ->
            new JewelryData(form, metal, gems, design.orElse(null), finish.orElse(null), sq, setQ, work, integ, reworks,
                    defects, maker.orElse(null), legacy, smithing.map(CompoundTag::copy).orElse(null))));

    public static final StreamCodec<RegistryFriendlyByteBuf, JewelryData> STREAM_CODEC = StreamCodec.of(
            (buf, d) -> {
                buf.writeResourceLocation(d.form);
                d.metal.write(buf);
                buf.writeVarInt(d.gems.size());
                for (GemData g : d.gems) g.write(buf);
                buf.writeNullable(d.design, FriendlyByteBuf::writeResourceLocation);
                buf.writeNullable(d.finish, FriendlyByteBuf::writeResourceLocation);
                buf.writeFloat(d.smithingQuality);
                buf.writeFloat(d.settingQuality);
                buf.writeFloat(d.workmanship);
                buf.writeFloat(d.integrity);
                buf.writeVarInt(d.reworks);
                buf.writeVarInt(d.defects.size());
                for (SettingDefect def : d.defects) buf.writeEnum(def);
                buf.writeNullable(d.maker, (b, s) -> b.writeUtf(s, 64));
                buf.writeBoolean(d.legacyConverted);
                buf.writeNullable(d.smithing, (b, t) -> b.writeNbt(t));
            },
            buf -> {
                ResourceLocation form = buf.readResourceLocation();
                MetalRef metal = MetalRef.read(buf);
                int gc = buf.readVarInt();
                List<GemData> gems = new ArrayList<>(gc);
                for (int i = 0; i < gc; i++) gems.add(GemData.read(buf));
                ResourceLocation design = buf.readNullable(FriendlyByteBuf::readResourceLocation);
                ResourceLocation finish = buf.readNullable(FriendlyByteBuf::readResourceLocation);
                float sq = buf.readFloat();
                float setQ = buf.readFloat();
                float work = buf.readFloat();
                float integ = buf.readFloat();
                int reworks = buf.readVarInt();
                int dc = buf.readVarInt();
                EnumSet<SettingDefect> defects = EnumSet.noneOf(SettingDefect.class);
                for (int i = 0; i < dc; i++) defects.add(buf.readEnum(SettingDefect.class));
                String maker = buf.readNullable(b -> b.readUtf(64));
                boolean legacy = buf.readBoolean();
                CompoundTag smithing = buf.readNullable(b -> b.readNbt());
                return new JewelryData(form, metal, gems, design, finish, sq, setQ, work, integ, reworks, defects, maker, legacy, smithing);
            });

    public JewelryData {
        if (metal == null) metal = MetalRef.UNKNOWN;
        gems = gems == null ? List.of() : List.copyOf(gems.size() > MAX_GEMS ? gems.subList(0, MAX_GEMS) : gems);
        smithingQuality = clamp01(smithingQuality);
        settingQuality = clamp01(settingQuality);
        workmanship = clamp01(workmanship);
        integrity = clamp01(integrity);
        reworks = Mth.clamp(reworks, 0, 1000);
        defects = defects == null || defects.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(defects));
        if (maker != null && maker.length() > 64) maker = maker.substring(0, 64);
        if (smithing != null) smithing = smithing.copy();
    }

    public boolean hasGem() {
        return !gems.isEmpty();
    }

    @Nullable
    public GemData principal() {
        return gems.isEmpty() ? null : gems.get(0);
    }

    /** Mean cut quality of the set stones (0 without stones). */
    public float cutQuality() {
        if (gems.isEmpty()) return 0F;
        float sum = 0F;
        for (GemData g : gems) sum += g.cutQuality();
        return sum / gems.size();
    }

    public boolean isBroken() {
        return integrity <= 0F;
    }

    public JewelryData withIntegrity(float value) {
        return new JewelryData(form, metal, gems, design, finish, smithingQuality, settingQuality, workmanship, value, reworks,
                defects, maker, legacyConverted, smithing);
    }

    public JewelryData withFinish(@Nullable ResourceLocation value) {
        return new JewelryData(form, metal, gems, design, value, smithingQuality, settingQuality, workmanship, integrity, reworks,
                defects, maker, legacyConverted, smithing);
    }

    public JewelryData withGems(List<GemData> value) {
        return new JewelryData(form, metal, value, design, finish, smithingQuality, settingQuality, workmanship, integrity, reworks,
                defects, maker, legacyConverted, smithing);
    }

    public JewelryData withSetting(float setting, float newWorkmanship, Set<SettingDefect> newDefects) {
        return new JewelryData(form, metal, gems, design, finish, smithingQuality, setting, newWorkmanship, integrity, reworks,
                newDefects, maker, legacyConverted, smithing);
    }

    /** The frame left behind when every stone is removed. */
    public BlankData toBlank(float integrityCost) {
        return new BlankData(metal, smithingQuality, integrity - integrityCost, reworks + 1, false, smithing);
    }

    public static Optional<JewelryData> get(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        JewelryData direct = stack.get(ModDataComponents.JEWELRY_DATA.get());
        if (direct != null) return Optional.of(direct);
        CompoundTag root = JewelryNbt.legacyRoot(stack);
        if (root == null || !root.contains("Form", Tag.TAG_STRING)) return Optional.empty();
        return load(root);
    }

    public static Optional<JewelryData> load(CompoundTag root) {
        ResourceLocation form = ResourceLocation.tryParse(root.getString("Form"));
        if (form == null) return Optional.empty();
        List<GemData> gems = new ArrayList<>();
        for (Tag t : root.getList("Gems", Tag.TAG_COMPOUND)) {
            GemData.load((CompoundTag) t).ifPresent(gems::add);
        }
        EnumSet<SettingDefect> defects = EnumSet.noneOf(SettingDefect.class);
        for (Tag t : root.getList("Defects", Tag.TAG_STRING)) {
            SettingDefect d = SettingDefect.byId(t.getAsString());
            if (d != null) defects.add(d);
        }
        return Optional.of(new JewelryData(form, MetalRef.load(root), gems, optionalId(root, "Design"), optionalId(root, "Finish"),
                root.getFloat("SmithingQuality"), root.getFloat("SettingQuality"), root.getFloat("Workmanship"),
                root.contains("Integrity") ? root.getFloat("Integrity") : 1F, root.getInt("Reworks"), defects,
                root.contains("Maker", Tag.TAG_STRING) ? root.getString("Maker") : null, root.getBoolean("LegacyConverted"),
                root.contains("Smithing", Tag.TAG_COMPOUND) ? root.getCompound("Smithing").copy() : null));
    }

    public CompoundTag save() {
        CompoundTag root = new CompoundTag();
        root.putString("Form", form.toString());
        metal.save(root);
        ListTag list = new ListTag();
        for (GemData g : gems) list.add(g.save());
        root.put("Gems", list);
        if (design != null) root.putString("Design", design.toString());
        if (finish != null) root.putString("Finish", finish.toString());
        root.putFloat("SmithingQuality", smithingQuality);
        root.putFloat("CutQuality", cutQuality());
        root.putFloat("SettingQuality", settingQuality);
        root.putFloat("Workmanship", workmanship);
        root.putFloat("Integrity", integrity);
        if (reworks > 0) root.putInt("Reworks", reworks);
        if (!defects.isEmpty()) {
            ListTag d = new ListTag();
            for (SettingDefect defect : defects) d.add(StringTag.valueOf(defect.id()));
            root.put("Defects", d);
        }
        if (maker != null) root.putString("Maker", maker);
        if (legacyConverted) root.putBoolean("LegacyConverted", true);
        if (smithing != null) root.put("Smithing", smithing.copy());
        return root;
    }

    public void apply(ItemStack stack) {
        stack.set(ModDataComponents.JEWELRY_DATA.get(), this);
        JewelryNbt.clearLegacyRoot(stack);
    }

    @Nullable
    private static ResourceLocation optionalId(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString(key)) : null;
    }

    private static float clamp01(float value) {
        return Float.isFinite(value) ? Mth.clamp(value, 0F, 1F) : 0F;
    }
}
