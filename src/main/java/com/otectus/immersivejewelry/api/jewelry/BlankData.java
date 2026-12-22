package com.otectus.immersivejewelry.api.jewelry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivejewelry.registry.ModDataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * A metal blank or frame (the form is the item). Holds what the metalwork contributes to a finished piece.
 */
public record BlankData(MetalRef metal, float smithingQuality, float integrity, int reworks, boolean fallback,
                        @Nullable CompoundTag smithing) {

    public static final Codec<BlankData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            MetalRef.CODEC.fieldOf("metal").forGetter(BlankData::metal),
            Codec.FLOAT.optionalFieldOf("smithing_quality", 0.5F).forGetter(BlankData::smithingQuality),
            Codec.FLOAT.optionalFieldOf("integrity", 1F).forGetter(BlankData::integrity),
            Codec.INT.optionalFieldOf("reworks", 0).forGetter(BlankData::reworks),
            Codec.BOOL.optionalFieldOf("fallback", false).forGetter(BlankData::fallback),
            CompoundTag.CODEC.optionalFieldOf("smithing").forGetter(d -> Optional.ofNullable(d.smithing))
    ).apply(inst, (metal, sq, integrity, reworks, fallback, smithing) ->
            new BlankData(metal, sq, integrity, reworks, fallback, smithing.map(CompoundTag::copy).orElse(null))));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlankData> STREAM_CODEC = StreamCodec.of(
            (buf, d) -> {
                d.metal.write(buf);
                buf.writeFloat(d.smithingQuality);
                buf.writeFloat(d.integrity);
                buf.writeVarInt(d.reworks);
                buf.writeBoolean(d.fallback);
                buf.writeNullable(d.smithing, (b, t) -> b.writeNbt(t));
            },
            buf -> new BlankData(
                    MetalRef.read(buf),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readNullable(b -> b.readNbt())));

    public BlankData {
        if (metal == null) metal = MetalRef.UNKNOWN;
        smithingQuality = Float.isFinite(smithingQuality) ? Mth.clamp(smithingQuality, 0F, 1F) : 0.5F;
        integrity = Float.isFinite(integrity) ? Mth.clamp(integrity, 0F, 1F) : 1F;
        reworks = Mth.clamp(reworks, 0, 1000);
        if (smithing != null) smithing = smithing.copy();
    }

    public static BlankData of(MetalRef metal, float smithingQuality) {
        return new BlankData(metal, smithingQuality, 1F, 0, false, null);
    }

    public static Optional<BlankData> get(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        BlankData direct = stack.get(ModDataComponents.BLANK_DATA.get());
        if (direct != null) return Optional.of(direct);
        CompoundTag root = JewelryNbt.legacyRoot(stack);
        if (root == null || !root.contains("Metal", Tag.TAG_STRING)) return Optional.empty();
        return Optional.of(load(root));
    }

    public static BlankData load(CompoundTag root) {
        return new BlankData(MetalRef.load(root), root.contains("SmithingQuality") ? root.getFloat("SmithingQuality") : 0.5F,
                root.contains("Integrity") ? root.getFloat("Integrity") : 1F, root.getInt("Reworks"), root.getBoolean("Fallback"),
                root.contains("Smithing", Tag.TAG_COMPOUND) ? root.getCompound("Smithing").copy() : null);
    }

    public CompoundTag save() {
        CompoundTag root = new CompoundTag();
        metal.save(root);
        root.putFloat("SmithingQuality", smithingQuality);
        if (integrity < 1F) root.putFloat("Integrity", integrity);
        if (reworks > 0) root.putInt("Reworks", reworks);
        if (fallback) root.putBoolean("Fallback", true);
        if (smithing != null) root.put("Smithing", smithing.copy());
        return root;
    }

    public void apply(ItemStack stack) {
        stack.set(ModDataComponents.BLANK_DATA.get(), this);
        JewelryNbt.clearLegacyRoot(stack);
    }

    public BlankData withSmithing(MetalRef newMetal, float quality, @Nullable CompoundTag smithingTag) {
        return new BlankData(newMetal, quality, integrity, reworks, false, smithingTag);
    }
}
