package com.darkhunter.voxelshift;

import com.darkhunter.voxelshift.morph.MorphManager;
import net.fabricmc.api.ModInitializer;
import net.legacyfabric.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.legacyfabric.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.legacyfabric.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.ServerPlayerEntity;

public class VoxelShiftMod implements ModInitializer {
    public static final String MOD_ID = "voxelshift";
    public static final String CH_ACTION = "voxelshift|act";
    public static final String CH_SYNC = "voxelshift|syn";

    @Override
    public void onInitialize() {
        ServerPlayNetworking.registerGlobalReceiver(CH_ACTION, (server, player, handler, buf, responseSender) -> {
            final int actionId = buf.readVarInt();
            final String str = buf.readString(128);
            final float fl = buf.readFloat();
            final boolean bl = buf.readBoolean();
            server.submit(() -> MorphManager.handleAction(player, actionId, str, fl, bl));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity sp : server.getPlayerManager().getPlayers()) {
                MorphManager.tickServerPlayer(sp);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            final ServerPlayerEntity sp = handler.player;
            server.submit(() -> MorphManager.syncAllToJoining(sp));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            MorphManager.clearServerPlayer(handler.player.getUuid());
        });
    }
}
