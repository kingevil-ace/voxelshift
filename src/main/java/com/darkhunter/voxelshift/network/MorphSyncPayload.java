package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.MorphData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record MorphSyncPayload(UUID playerUuid, MorphData data) implements VoxelShiftPacket {
    public static final ResourceLocation TYPE = VoxelShiftMod.id("morph_sync");

    @Override
    public ResourceLocation packetId() {
        return TYPE;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(playerUuid);
        data.write(buf);
    }

    public static MorphSyncPayload read(FriendlyByteBuf buf) {
        UUID uuid = buf.readUUID();
        MorphData data = MorphData.read(buf);
        return new MorphSyncPayload(uuid, data);
    }
}
