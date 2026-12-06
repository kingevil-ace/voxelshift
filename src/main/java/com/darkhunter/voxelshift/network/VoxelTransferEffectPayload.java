package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record VoxelTransferEffectPayload(
        UUID sourcePlayerUuid,
        double fromX, double fromY, double fromZ,
        double toX, double toY, double toZ,
        boolean bidirectional,
        int durationMs
) implements CustomPacketPayload {

    public static final Type<VoxelTransferEffectPayload> TYPE = new Type<>(VoxelShiftMod.id("voxel_transfer_fx"));
    public static final StreamCodec<FriendlyByteBuf, VoxelTransferEffectPayload> CODEC = StreamCodec.ofMember(
            VoxelTransferEffectPayload::write,
            VoxelTransferEffectPayload::read
    );

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(sourcePlayerUuid);
        buf.writeDouble(fromX);
        buf.writeDouble(fromY);
        buf.writeDouble(fromZ);
        buf.writeDouble(toX);
        buf.writeDouble(toY);
        buf.writeDouble(toZ);
        buf.writeBoolean(bidirectional);
        buf.writeVarInt(durationMs);
    }

    public static VoxelTransferEffectPayload read(FriendlyByteBuf buf) {
        return new VoxelTransferEffectPayload(
                buf.readUUID(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readBoolean(),
                buf.readVarInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
