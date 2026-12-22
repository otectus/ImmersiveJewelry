package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.item.JewelryItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What a player wears in the built-in jewelry slots, as others need to draw it: one sanitized stack per slot.
 */
public record WornAppearancePacket(int entity, List<ItemStack> slots) implements CustomPacketPayload {
    public static final Type<WornAppearancePacket> TYPE = new Type<>(ImmersiveJewelry.id("worn_appearance"));
    public static final int MAX_SLOTS = 8;
    public static final StreamCodec<RegistryFriendlyByteBuf, WornAppearancePacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), WornAppearancePacket::decode);

    /** The look of a worn piece and nothing else. */
    public static ItemStack sanitize(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof JewelryItem)) return ItemStack.EMPTY;
        ItemStack out = new ItemStack(stack.getItem());
        JewelryData.get(stack).ifPresent(d -> new JewelryData(d.form(), d.metal(), d.gems(), d.design(), d.finish(), 0F, 0F, d.workmanship(),
                d.integrity(), 0, Set.of(), null, false, null).apply(out));
        return out;
    }

    @Override
    public Type<WornAppearancePacket> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(entity);
        int n = Math.min(MAX_SLOTS, slots.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, slots.get(i));
    }

    public static WornAppearancePacket decode(RegistryFriendlyByteBuf buf) {
        int entity = buf.readVarInt();
        int n = buf.readVarInt();
        if (n < 0 || n > MAX_SLOTS) throw new IllegalArgumentException("Too many worn slots: " + n);
        List<ItemStack> slots = new ArrayList<>(n);
        for (int i = 0; i < n; i++) slots.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
        return new WornAppearancePacket(entity, slots);
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist.isClient()) ClientDispatch.handle(entity, slots);
        });
    }

    private static final class ClientDispatch {
        static void handle(int entity, List<ItemStack> slots) {
            com.otectus.immersivejewelry.client.presentation.worn.WornAppearance.receive(entity, slots);
        }
    }
}
