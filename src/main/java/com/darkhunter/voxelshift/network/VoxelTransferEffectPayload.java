package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record VoxelTransferEffectPayload(
        UUID sourcePlayerUuid,
        double fromX, double fromY, double fromZ,
        double toX, double toY, double toZ,
        boolean bidirectional,
        int durationMs
) implements VoxelShiftPacket {

    public static final ResourceLocation TYPE = VoxelShiftMod.id("voxel_transfer_fx");

    @Override
    public ResourceLocation packetId() {
        return TYPE;
    }

    @Override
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
}
