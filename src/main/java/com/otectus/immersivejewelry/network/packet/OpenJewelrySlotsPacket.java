package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.equipment.JewelryEquipment;
import com.otectus.immersivejewelry.equipment.builtin.JewelrySlotsMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the built-in jewelry slots (inventory button or key). */
public record OpenJewelrySlotsPacket() implements CustomPacketPayload {
    public static final Type<OpenJewelrySlotsPacket> TYPE = new Type<>(ImmersiveJewelry.id("open_jewelry_slots"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenJewelrySlotsPacket> STREAM_CODEC =
            StreamCodec.unit(new OpenJewelrySlotsPacket());

    @Override
    public Type<OpenJewelrySlotsPacket> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !JewelryEquipment.builtinActive()) return;
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new JewelrySlotsMenu(id, inventory),
                    Component.translatable("container.immersive_jewelry.jewelry_slots")));
        });
    }
}
