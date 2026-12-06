package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record EntityDisguiseSyncPayload(
        UUID entityUuid,
        EntityDisguiseData disguise
) implements CustomPacketPayload {

    public static final Type<EntityDisguiseSyncPayload> TYPE = new Type<>(VoxelShiftMod.id("entity_disguise_sync"));
    public static final StreamCodec<FriendlyByteBuf, EntityDisguiseSyncPayload> CODEC = StreamCodec.ofMember(
            EntityDisguiseSyncPayload::write,
            EntityDisguiseSyncPayload::read
    );

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(entityUuid);
        (disguise == null ? EntityDisguiseData.NONE : disguise).write(buf);
    }

    public static EntityDisguiseSyncPayload read(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        EntityDisguiseData d = EntityDisguiseData.read(buf);
        return new EntityDisguiseSyncPayload(id, d);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
