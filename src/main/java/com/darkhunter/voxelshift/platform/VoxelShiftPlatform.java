package com.darkhunter.voxelshift.platform;

import com.darkhunter.voxelshift.network.VoxelShiftPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class VoxelShiftPlatform {
    private static Supplier<Path> configDirSupplier = () -> Path.of("config");
    private static BiConsumer<ServerPlayer, VoxelShiftPacket> clientSender = (p, pkt) -> {};
    private static Function<Entity, Collection<ServerPlayer>> trackingLookup = VoxelShiftPlatform::defaultTracking;
    private static Consumer<VoxelShiftPacket> serverSender = pkt -> {};
    private static Predicate<ResourceLocation> serverCanSend = id -> false;

    public static void initCommon(
            Supplier<Path> configDir,
            BiConsumer<ServerPlayer, VoxelShiftPacket> sendToClient,
            Function<Entity, Collection<ServerPlayer>> tracking
    ) {
        if (configDir != null) configDirSupplier = configDir;
        if (sendToClient != null) clientSender = sendToClient;
        if (tracking != null) trackingLookup = tracking;
    }

    public static void initClient(
            Consumer<VoxelShiftPacket> sendToServer,
            Predicate<ResourceLocation> canSendToServer
    ) {
        if (sendToServer != null) serverSender = sendToServer;
        if (canSendToServer != null) serverCanSend = canSendToServer;
    }

    public static Path getConfigDir() {
        return configDirSupplier.get();
    }

    public static void sendToClient(ServerPlayer player, VoxelShiftPacket payload) {
        if (player != null && payload != null && player.connection != null) {
            clientSender.accept(player, payload);
        }
    }

    public static Collection<ServerPlayer> tracking(Entity entity) {
        if (entity == null) return Collections.emptyList();
        return trackingLookup.apply(entity);
    }

    public static void sendToServer(VoxelShiftPacket payload) {
        if (payload != null) {
            serverSender.accept(payload);
        }
    }

    public static boolean canSendToServer(ResourceLocation id) {
        if (id == null) return false;
        try {
            return serverCanSend.test(id);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Collection<ServerPlayer> defaultTracking(Entity entity) {
        if (!(entity.level() instanceof ServerLevel sl)) return Collections.emptyList();
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer sp : sl.players()) {
            if (sp.distanceToSqr(entity) <= 192.0 * 192.0) {
                out.add(sp);
            }
        }
        return out;
    }
}
