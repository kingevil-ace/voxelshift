package com.darkhunter.voxelshift.client;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

public class VoxelShiftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        VoxelShiftPlatform.initClient((actionId, str, fl, bl) -> {
            if (ClientPlayNetworking.canSend(VoxelShiftMod.PKT_ACTION)) {
                FriendlyByteBuf buf = PacketByteBufs.create();
                buf.writeVarInt(actionId);
                buf.writeUtf(str, 128);
                buf.writeFloat(fl);
                buf.writeBoolean(bl);
                ClientPlayNetworking.send(VoxelShiftMod.PKT_ACTION, buf);
            }
        });

        for (KeyMapping km : VoxelShiftClientCommon.createKeys()) {
            KeyBindingHelper.registerKeyBinding(km);
        }

        ClientPlayNetworking.registerGlobalReceiver(VoxelShiftMod.PKT_SYNC, (client, handler, buf, responseSender) -> {
            UUID u = buf.readUUID();
            MorphData d = MorphData.read(buf);
            client.execute(() -> VoxelShiftClientCommon.onSyncReceived(u, d));
        });

        ClientTickEvents.END_CLIENT_TICK.register(VoxelShiftClientCommon::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> VoxelShiftClientCommon.onDisconnect());
    }
}
