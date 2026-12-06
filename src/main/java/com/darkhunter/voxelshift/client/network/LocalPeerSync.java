package com.darkhunter.voxelshift.client.network;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

public final class LocalPeerSync {
    private static final String MULTICAST_ADDR = "224.0.2.60";
    private static final int PORT = 4446;
    private static final int MAGIC = 0x56533239;

    private static volatile boolean running = false;
    private static volatile MulticastSocket socket = null;
    private static volatile Thread listenerThread = null;
    private static volatile String activeServerHash = "";
    private static volatile long lastBroadcastMs = 0L;

    public static void startForCurrentServer(Minecraft mc) {
        stop();
        if (!VoxelShiftConfig.get().enableLocalPeerSync) return;
        activeServerHash = computeServerHash(mc);
        if (activeServerHash.isEmpty()) return;

        try {
            InetAddress group = InetAddress.getByName(MULTICAST_ADDR);
            MulticastSocket ms = new MulticastSocket(PORT);
            ms.setReuseAddress(true);
            ms.setSoTimeout(1000);
            ms.joinGroup(group);
            socket = ms;
            running = true;

            Thread t = new Thread(() -> listenLoop(ms), "VoxelShift-PeerSync");
            t.setDaemon(true);
            listenerThread = t;
            t.start();
        } catch (Throwable ignored) {

            stop();
        }
    }

    public static void stop() {
        running = false;
        MulticastSocket ms = socket;
        socket = null;
        if (ms != null) {
            try {
                ms.close();
            } catch (Throwable ignored) {
            }
        }
        listenerThread = null;
        activeServerHash = "";
    }

    public static void broadcastLocalState(UUID playerUuid, MorphData data, boolean forceNow) {
        if (!running || socket == null || playerUuid == null || data == null) return;
        if (!VoxelShiftConfig.get().enableLocalPeerSync) return;
        long now = System.currentTimeMillis();
        if (!forceNow && now - lastBroadcastMs < 3500L) return;
        lastBroadcastMs = now;

        String hash = activeServerHash;
        if (hash.isEmpty()) return;

        try {
            byte[] bytes = encodePacket(hash, playerUuid, data);
            if (bytes.length > 960) return;
            InetAddress group = InetAddress.getByName(MULTICAST_ADDR);
            DatagramPacket pkt = new DatagramPacket(bytes, bytes.length, group, PORT);
            socket.send(pkt);
        } catch (Throwable ignored) {
        }
    }

    private static void listenLoop(MulticastSocket ms) {
        byte[] buf = new byte[1024];
        while (running && !ms.isClosed()) {
            try {
                DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                ms.receive(pkt);
                handleIncoming(pkt.getData(), pkt.getLength());
            } catch (SocketTimeoutException ignored) {

            } catch (Throwable ignored) {
                if (!running) break;
            }
        }
    }

    private static void handleIncoming(byte[] raw, int len) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw, 0, len))) {
            if (in.readInt() != MAGIC) return;
            String hash = in.readUTF();
            if (!hash.equals(activeServerHash)) return;

            UUID peerUuid = new UUID(in.readLong(), in.readLong());
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.player == null || peerUuid.equals(mc.player.getUUID())) return;

            MorphMode mode = MorphMode.byId(in.readUnsignedByte());
            BlockState blockState = Block.stateById(in.readInt());
            String entStr = in.readUTF();
            ResourceLocation entId = entStr.isEmpty() ? null : ResourceLocation.tryParse(entStr);
            boolean rotLocked = in.readBoolean();
            float yaw = in.readFloat();
            boolean snapped = in.readBoolean();
            double sx = in.readDouble();
            double sy = in.readDouble();
            double sz = in.readDouble();
            int variant = in.readInt();
            boolean special = in.readBoolean();
            int epoch = in.readInt();
            String packId = in.readUTF();
            String playerName = in.readUTF();
            float scale = in.readFloat();
            String chimera = in.readUTF();
            int emoteId = in.readInt();
            int emoteTicks = in.readInt();

            MorphData peerData = new MorphData(
                    mode, blockState, entId, rotLocked, yaw, snapped, sx, sy, sz,
                    variant, special, 0, 0, epoch, packId, playerName, scale, chimera, emoteId, emoteTicks, 0
            );
            mc.execute(() -> MorphManager.setClientState(peerUuid, peerData));
        } catch (Throwable ignored) {
        }
    }

    public static byte[] encodePacket(String serverHash, UUID uuid, MorphData data) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(256);
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeInt(MAGIC);
            out.writeUTF(serverHash);
            out.writeLong(uuid.getMostSignificantBits());
            out.writeLong(uuid.getLeastSignificantBits());
            out.writeByte(data.mode().id);
            out.writeInt(Block.getId(data.blockState() == null ? Blocks.AIR.defaultBlockState() : data.blockState()));
            out.writeUTF(data.entityTypeId() == null ? "" : data.entityTypeId().toString());
            out.writeBoolean(data.rotationLocked());
            out.writeFloat(data.lockedYaw());
            out.writeBoolean(data.gridSnapped());
            out.writeDouble(data.snapX());
            out.writeDouble(data.snapY());
            out.writeDouble(data.snapZ());
            out.writeInt(data.variantIndex());
            out.writeBoolean(data.specialToggle());
            out.writeInt(data.transitionEpoch());
            out.writeUTF(data.packId());
            out.writeUTF(data.playerName());
            out.writeFloat(data.morphScale());
            out.writeUTF(data.chimeraSpec());
            out.writeInt(data.emoteId());
            out.writeInt(data.emoteTicks());
        }
        return baos.toByteArray();
    }

    private static String computeServerHash(Minecraft mc) {
        String key = "singleplayer";
        if (mc != null) {
            ServerData sd = mc.getCurrentServer();
            if (sd != null && sd.ip != null && !sd.ip.isBlank()) {
                key = sd.ip.trim().toLowerCase();
            } else if (mc.getSingleplayerServer() != null) {
                key = "local-lan";
            }
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(key.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", dig[i]));
            }
            return sb.toString();
        } catch (Throwable t) {
            return Integer.toHexString(key.hashCode());
        }
    }
}
