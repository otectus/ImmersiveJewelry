package com.otectus.immersivejewelry.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.otectus.immersivejewelry.api.jewelry.JewelryNbt;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.jewelry.JewelryNames;
import com.otectus.immersivejewelry.migration.LegacyJewelcraft;
import com.otectus.immersivejewelry.registry.ModDataComponents;
import com.otectus.immersivejewelry.registry.ModItems;
import com.otectus.immersivejewelry.workstation.order.BenchWork;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Unfinished jewelry: bench work packed up to carry. Stored in {@link ModDataComponents#UNFINISHED_CARRIER}.
 */
public class UnfinishedJewelryItem extends Item {

    public UnfinishedJewelryItem(Properties properties) {
        super(properties);
    }

    /** What a carrier holds: the frame, the stones by socket (empty where none) and the raw work data. */
    public static final class Contents {
        public static final Codec<Contents> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                ItemStack.CODEC.fieldOf("frame").forGetter(Contents::frame),
                ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("stones", List.of()).forGetter(Contents::stones),
                CompoundTag.CODEC.fieldOf("work").forGetter(Contents::work)
        ).apply(inst, Contents::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Contents> STREAM_CODEC = StreamCodec.of(
                (buf, c) -> {
                    ItemStack.STREAM_CODEC.encode(buf, c.frame);
                    buf.writeVarInt(c.stones.size());
                    for (ItemStack s : c.stones) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
                    buf.writeNbt(c.work);
                },
                buf -> {
                    ItemStack frame = ItemStack.STREAM_CODEC.decode(buf);
                    int n = buf.readVarInt();
                    List<ItemStack> stones = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) stones.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                    CompoundTag work = buf.readNbt();
                    return new Contents(frame, stones, work != null ? work : new CompoundTag());
                });

        private final ItemStack frame;
        private final List<ItemStack> stones;
        private final CompoundTag work;

        public Contents(ItemStack frame, List<ItemStack> stones, CompoundTag work) {
            this.frame = frame.copy();
            List<ItemStack> copy = new ArrayList<>(8);
            for (int i = 0; i < 8; i++) copy.add(i < stones.size() ? stones.get(i).copy() : ItemStack.EMPTY);
            this.stones = List.copyOf(copy);
            this.work = work == null ? new CompoundTag() : work.copy();
        }

        public ItemStack frame() {
            return frame.copy();
        }

        public List<ItemStack> stones() {
            List<ItemStack> out = new ArrayList<>(stones.size());
            for (ItemStack s : stones) out.add(s.copy());
            return out;
        }

        public CompoundTag work() {
            return work.copy();
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof Contents other)) return false;
            if (!ItemStack.isSameItemSameComponents(frame, other.frame) || frame.getCount() != other.frame.getCount()) return false;
            if (!ItemStack.listMatches(stones, other.stones)) return false;
            return Objects.equals(work, other.work);
        }

        @Override
        public int hashCode() {
            int h = ItemStack.hashItemAndComponents(frame);
            h = 31 * h + ItemStack.hashStackList(stones);
            h = 31 * h + Objects.hashCode(work);
            return h;
        }
    }

    public static ItemStack create(ItemStack frame, List<ItemStack> stones, CompoundTag work) {
        ItemStack stack = new ItemStack(ModItems.UNFINISHED_JEWELRY.get());
        stack.set(ModDataComponents.UNFINISHED_CARRIER.get(), new Contents(frame, stones, work));
        return stack;
    }

    public static Optional<Contents> contents(ItemStack stack) {
        if (!(stack.getItem() instanceof UnfinishedJewelryItem)) return Optional.empty();
        Contents direct = stack.get(ModDataComponents.UNFINISHED_CARRIER.get());
        if (direct != null) return Optional.of(direct);
        CompoundTag root = JewelryNbt.legacyRoot(stack);
        if (root == null || !root.contains("Carrier", Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag carrier = root.getCompound("Carrier");
        ItemStack frame = LegacyJewelcraft.parseLegacyStack(carrier.getCompound("Frame"));
        if (frame.isEmpty()) return Optional.empty();
        List<ItemStack> stones = new ArrayList<>();
        for (int i = 0; i < 8; i++) stones.add(ItemStack.EMPTY);
        for (Tag t : carrier.getList("Stones", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            int i = entry.getByte("Index");
            if (i >= 0 && i < stones.size()) stones.set(i, LegacyJewelcraft.parseLegacyStack(entry));
        }
        return Optional.of(new Contents(frame, stones, carrier.getCompound("Work")));
    }

    @Override
    public Component getName(ItemStack stack) {
        return contents(stack).<Component>map(c -> Component.translatable(getDescriptionId() + ".named", c.frame().getHoverName()))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished").withStyle(ChatFormatting.GRAY));
        contents(stack).ifPresent(c -> {
            BenchWork work = BenchWork.load(c.work()).orElse(null);
            if (work == null) {
                lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished.unreadable").withStyle(ChatFormatting.RED));
                return;
            }
            lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished.kind." + work.kind().id()).withStyle(ChatFormatting.GOLD));
            long stones = c.stones().stream().filter(s -> !s.isEmpty()).count();
            if (stones > 0) {
                var gem = c.stones().stream().filter(s -> !s.isEmpty()).findFirst().flatMap(CutGemItem::data).orElse(null);
                Component name = gem != null ? JewelryNames.gem(JewelryDefinitions.current(), gem.gem()) : Component.empty();
                lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished.stones", stones, name).withStyle(ChatFormatting.BLUE));
            }
            if (work.setting() != null && work.kind() != BenchWork.Kind.REMOVE) {
                int secured = 0;
                for (int s = 0; s < work.setting().params().sockets(); s++) if (work.setting().secured(s)) secured++;
                lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished.secured", secured, work.setting().params().sockets())
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            if (work.surface() != null) {
                lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished.surface",
                        Math.round(work.surface().progress() * 100)).withStyle(ChatFormatting.DARK_GRAY));
            }
        });
        lines.add(Component.translatable("tooltip.immersive_jewelry.unfinished.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }
}
