package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.MorphData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

public record MorphSyncPayload(UUID playerUuid, MorphData data) implements CustomPacketPayload {
    public static final Type<MorphSyncPayload> TYPE = new Type<>(VoxelShiftMod.id("morph_sync"));
    public static final StreamCodec<FriendlyByteBuf, MorphSyncPayload> CODEC = StreamCodec.ofMember(
            MorphSyncPayload::write,
            MorphSyncPayload::read
    );

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(playerUuid);
        data.write(buf);
    }

    public static MorphSyncPayload read(FriendlyByteBuf buf) {
        UUID uuid = buf.readUUID();
        MorphData data = MorphData.read(buf);
        return new MorphSyncPayload(uuid, data);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
