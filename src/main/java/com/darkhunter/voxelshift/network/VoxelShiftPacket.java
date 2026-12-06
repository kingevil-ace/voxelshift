package com.darkhunter.voxelshift.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public interface VoxelShiftPacket {
    ResourceLocation packetId();
    void write(FriendlyByteBuf buf);
}
