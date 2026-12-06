package com.darkhunter.voxelshift;

import com.darkhunter.voxelshift.command.VoxelShiftCommands;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class VoxelShiftMod implements ModInitializer {
    public static final String MOD_ID = "voxelshift";
    public static final ResourceLocation PKT_ACTION = new ResourceLocation(MOD_ID, "action");
    public static final ResourceLocation PKT_SYNC = new ResourceLocation(MOD_ID, "sync");

    @Override
    public void onInitialize() {
        VoxelShiftPlatform.initServer((target, morphedUuid, data) -> {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeUUID(morphedUuid);
            data.write(buf);
            ServerPlayNetworking.send(target, PKT_SYNC, buf);
        });

        ServerPlayNetworking.registerGlobalReceiver(PKT_ACTION, (server, player, handler, buf, responseSender) -> {
            int actionId = buf.readVarInt();
            String str = buf.readUtf(128);
            float fl = buf.readFloat();
            boolean bl = buf.readBoolean();
            server.execute(() -> MorphManager.handleAction(player, actionId, str, fl, bl));
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> VoxelShiftCommands.register(dispatcher));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                MorphManager.tickServerPlayer(sp);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer sp = handler.player;
            server.execute(() -> MorphManager.syncAllToJoining(sp));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            MorphManager.clearServerPlayer(handler.player.getUUID());
        });
    }
}
