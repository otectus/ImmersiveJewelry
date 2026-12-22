package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.equipment.builtin.BuiltinSlots;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * NeoForge Data Attachments replacing 1.20.1 player capabilities.
 */
public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ImmersiveJewelry.MOD_ID);

    /** Built-in jewelry equipment slots when Curios is absent. Death drops are handled explicitly by BuiltinSlotEvents. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<BuiltinSlots>> JEWELRY_SLOTS =
            ATTACHMENTS.register("jewelry_slots", () -> AttachmentType.builder(holder ->
                            new BuiltinSlots(holder instanceof Player p ? p : null))
                    .serialize(new IAttachmentSerializer<CompoundTag, BuiltinSlots>() {
                        @Override
                        public BuiltinSlots read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                            BuiltinSlots slots = new BuiltinSlots(holder instanceof Player p ? p : null);
                            slots.loadFrom(provider, tag);
                            return slots;
                        }

                        @Override
                        @Nullable
                        public CompoundTag write(BuiltinSlots attachment, HolderLookup.Provider provider) {
                            return attachment.serializeNBT(provider);
                        }
                    })
                    .build());

    private ModAttachments() {}
}
