package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.VoxelShiftClientCommon;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.UUID;

public final class VoxelShiftForgeNetwork {
    private static final String PROTO = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(VoxelShiftMod.MOD_ID, "main"),
            () -> PROTO,
            s -> true,
            s -> true
    );

    public static final class ActionPacket {
        public final int actionId;
        public final String str;
        public final float fl;
        public final boolean bl;

        public ActionPacket(int actionId, String str, float fl, boolean bl) {
            this.actionId = actionId;
            this.str = str == null ? "" : str;
            this.fl = fl;
            this.bl = bl;
        }

        public void write(PacketBuffer buf) {
            buf.writeVarInt(actionId);
            buf.writeUtf(str, 128);
            buf.writeFloat(fl);
            buf.writeBoolean(bl);
        }

        public static ActionPacket read(PacketBuffer buf) {
            return new ActionPacket(buf.readVarInt(), buf.readUtf(128), buf.readFloat(), buf.readBoolean());
        }
    }

    public static final class SyncPacket {
        public final UUID uuid;
        public final MorphData data;

        public SyncPacket(UUID uuid, MorphData data) {
            this.uuid = uuid;
            this.data = data;
        }

        public void write(PacketBuffer buf) {
            buf.writeUUID(uuid);
            data.write(buf);
        }

        public static SyncPacket read(PacketBuffer buf) {
            return new SyncPacket(buf.readUUID(), MorphData.read(buf));
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, ActionPacket.class, ActionPacket::write, ActionPacket::read,
                (pkt, ctxSup) -> {
                    ctxSup.get().enqueueWork(() -> {
                        ServerPlayerEntity sp = ctxSup.get().getSender();
                        if (sp != null) MorphManager.handleAction(sp, pkt.actionId, pkt.str, pkt.fl, pkt.bl);
                    });
                    ctxSup.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));

        CHANNEL.registerMessage(1, SyncPacket.class, SyncPacket::write, SyncPacket::read,
                (pkt, ctxSup) -> {
                    ctxSup.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> VoxelShiftClientCommon.onSyncReceived(pkt.uuid, pkt.data)));
                    ctxSup.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendSync(ServerPlayerEntity target, UUID morphedUuid, MorphData data) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> target), new SyncPacket(morphedUuid, data));
    }

    public static void sendAction(int actionId, String str, float fl, boolean bl) {
        CHANNEL.sendToServer(new ActionPacket(actionId, str, fl, bl));
    }
}
