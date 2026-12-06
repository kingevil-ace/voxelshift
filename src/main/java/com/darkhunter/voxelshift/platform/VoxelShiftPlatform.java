package com.darkhunter.voxelshift.platform;

import com.darkhunter.voxelshift.morph.MorphData;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;

import java.util.UUID;

public final class VoxelShiftPlatform {
    public interface ServerSender {
        void sendSync(ServerPlayerEntity target, UUID morphedUuid, MorphData data);
    }

    public interface ClientSender {
        void sendAction(int actionId, String strParam, float floatParam, boolean boolParam);
    }

    private static ServerSender serverSender = (t, u, d) -> {};
    private static ClientSender clientSender = (a, s, f, b) -> {};

    public static void initServer(ServerSender sender) {
        if (sender != null) serverSender = sender;
    }

    public static void initClient(ClientSender sender) {
        if (sender != null) clientSender = sender;
    }

    public static void sendSync(ServerPlayerEntity target, UUID morphedUuid, MorphData data) {
        if (target != null && morphedUuid != null && data != null) {
            serverSender.sendSync(target, morphedUuid, data);
        }
    }

    public static void broadcastSync(ServerPlayerEntity subject, MorphData data) {
        if (subject == null || !(subject.level instanceof ServerWorld)) return;
        ServerWorld sl = (ServerWorld) subject.level;
        for (ServerPlayerEntity sp : sl.getServer().getPlayerList().getPlayers()) {
            sendSync(sp, subject.getUUID(), data);
        }
    }

    public static void sendActionToServer(int actionId, String strParam, float floatParam, boolean boolParam) {
        clientSender.sendAction(actionId, strParam == null ? "" : strParam, floatParam, boolParam);
    }
}
