package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.workstation.WorkCommand;
import com.otectus.immersivejewelry.workstation.WorkInputService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One discrete action at a station the player operates: pick a plan, move a real stack, seat a stone, finish, pack.
 */
public record WorkCommandPacket(BlockPos pos, int token, int seq, long workId, WorkCommand command, CompoundTag args) implements CustomPacketPayload {
    public static final Type<WorkCommandPacket> TYPE = new Type<>(ImmersiveJewelry.id("work_command"));
    public static final int MAX_ARGS_BYTES = 1024;
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkCommandPacket> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.encode(buf), WorkCommandPacket::decode);

    @Override
    public Type<WorkCommandPacket> type() {
        return TYPE;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(token);
        buf.writeVarInt(seq);
        buf.writeLong(workId);
        buf.writeEnum(command);
        buf.writeNbt(args);
    }

    public static WorkCommandPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int token = buf.readInt();
        int seq = buf.readVarInt();
        long work = buf.readLong();
        WorkCommand command = buf.readEnum(WorkCommand.class);
        CompoundTag args = (CompoundTag) buf.readNbt(NbtAccounter.create(MAX_ARGS_BYTES * 4L));
        return new WorkCommandPacket(pos, token, seq, work, command, args == null ? new CompoundTag() : args);
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) WorkInputService.command(player, this);
        });
    }
}
