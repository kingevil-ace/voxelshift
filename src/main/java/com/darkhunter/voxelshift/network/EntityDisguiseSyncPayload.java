package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

public record EntityDisguiseSyncPayload(
        UUID entityUuid,
        EntityDisguiseData disguise
) implements VoxelShiftPacket {

    public static final ResourceLocation TYPE = VoxelShiftMod.id("entity_disguise_sync");

    @Override
    public ResourceLocation packetId() {
        return TYPE;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(entityUuid);
        (disguise == null ? EntityDisguiseData.NONE : disguise).write(buf);
    }

    public static EntityDisguiseSyncPayload read(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        EntityDisguiseData d = EntityDisguiseData.read(buf);
        return new EntityDisguiseSyncPayload(id, d);
    }
}
