package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.network.VoxelTransferEffectPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoxelTransferEffectRenderer {

    public static final class ActiveTransfer {
        public final double fromX, fromY, fromZ;
        public final double toX, toY, toZ;
        public final boolean bidirectional;
        public final long startMs;
        public final int durationMs;

        public ActiveTransfer(double fromX, double fromY, double fromZ,
                              double toX, double toY, double toZ,
                              boolean bidirectional, long startMs, int durationMs) {
            this.fromX = fromX;
            this.fromY = fromY;
            this.fromZ = fromZ;
            this.toX = toX;
            this.toY = toY;
            this.toZ = toZ;
            this.bidirectional = bidirectional;
            this.startMs = startMs;
            this.durationMs = Math.max(200, durationMs);
        }

        public float progress(long nowMs) {
            return Mth.clamp((nowMs - startMs) / (float) durationMs, 0.0F, 1.0F);
        }

        public boolean isAlive(long nowMs) {
            return (nowMs - startMs) < durationMs;
        }
    }

    private static final Map<UUID, ActiveTransfer> ACTIVE = new ConcurrentHashMap<>();
    private static final int STREAM_VOXELS = 180;
    private static final List<VoxelCubeBatchRenderer.RenderVoxel> SCRATCH = new ArrayList<>(STREAM_VOXELS);

    static {
        for (int i = 0; i < STREAM_VOXELS; i++) {
            SCRATCH.add(new VoxelCubeBatchRenderer.RenderVoxel());
        }
    }

    public static void clearAll() {
        ACTIVE.clear();
    }

    public static void onPayload(VoxelTransferEffectPayload payload) {
        if (payload == null || payload.sourcePlayerUuid() == null) return;
        startLocalTransfer(payload.sourcePlayerUuid(),
                payload.fromX(), payload.fromY(), payload.fromZ(),
                payload.toX(), payload.toY(), payload.toZ(),
                payload.bidirectional(), payload.durationMs());
    }

    public static void startLocalTransfer(
            UUID playerUuid,
            double fromX, double fromY, double fromZ,
            double toX, double toY, double toZ,
            boolean bidirectional, int durationMs
    ) {
        if (playerUuid == null) return;
        ACTIVE.put(playerUuid, new ActiveTransfer(
                fromX, fromY, fromZ, toX, toY, toZ, bidirectional, System.currentTimeMillis(), durationMs));
    }

    public static boolean hasActiveTransfer(UUID playerUuid) {
        if (playerUuid == null) return false;
        ActiveTransfer tr = ACTIVE.get(playerUuid);
        return tr != null && tr.isAlive(System.currentTimeMillis());
    }

    public static void submitIfActive(
            UUID playerUuid,
            double anchorWorldX, double anchorWorldY, double anchorWorldZ,
            ResourceLocation skinTex, boolean slim, int[] armorPalette,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight
    ) {
        if (playerUuid == null) return;
        ActiveTransfer tr = ACTIVE.get(playerUuid);
        if (tr == null) return;
        long now = System.currentTimeMillis();
        if (!tr.isAlive(now)) {
            ACTIVE.remove(playerUuid);
            return;
        }

        List<VoxelPoint> skinPts = SkinVoxelSampler.getPlayerVoxels(skinTex, slim, armorPalette);
        if (skinPts.isEmpty()) return;

        float baseP = tr.progress(now);
        float timeSec = (now % 1_000_000L) * 0.001F;
        double dx0 = tr.fromX - anchorWorldX;
        double dy0 = tr.fromY - anchorWorldY;
        double dz0 = tr.fromZ - anchorWorldZ;
        double dx1 = tr.toX - anchorWorldX;
        double dy1 = tr.toY - anchorWorldY;
        double dz1 = tr.toZ - anchorWorldZ;

        double spanLen = Math.sqrt((dx1 - dx0) * (dx1 - dx0) + (dy1 - dy0) * (dy1 - dy0) + (dz1 - dz0) * (dz1 - dz0));
        double arcH = Math.min(2.4, 0.55 + spanLen * 0.22);

        for (int i = 0; i < STREAM_VOXELS; i++) {
            VoxelPoint sp = skinPts.get((i * skinPts.size()) / STREAM_VOXELS);
            VoxelCubeBatchRenderer.RenderVoxel rv = SCRATCH.get(i);

            boolean reverse = tr.bidirectional && (i % 2 == 1);
            float stagger = (sp.seed - 0.5F) * 0.26F;
            float t = Mth.clamp((baseP * 1.24F - 0.10F + stagger), 0.0F, 1.0F);
            float ease = t * t * (3.0F - 2.0F * t);
            float u = reverse ? (1.0F - ease) : ease;

            double bx = Mth.lerp(u, dx0 + sp.x * 0.7, dx1 + sp.x * 0.35);
            double by = Mth.lerp(u, dy0 + (sp.y - 0.9) * 0.75, dy1 + (sp.y - 0.9) * 0.35)
                    + Math.sin(u * Math.PI) * arcH;
            double bz = Mth.lerp(u, dz0 + sp.z * 0.7, dz1 + sp.z * 0.35);

            float swirlR = (float) Math.sin(u * Math.PI) * (0.28F + sp.seed * 0.42F);
            float ang = sp.seed * 6.283185F + timeSec * 11.0F + u * 8.0F;
            rv.x = (float) bx + Mth.cos(ang) * swirlR;
            rv.y = (float) by + Mth.sin(ang * 1.3F) * swirlR * 0.6F;
            rv.z = (float) bz + Mth.sin(ang) * swirlR;

            float env = Mth.sin(Math.min(1.0F, t) * Mth.PI);
            rv.halfSize = (0.042F + sp.seed * 0.022F) * (0.45F + 0.75F * env);

            int argb = reverse ? VoxelPoint.lerpArgb(sp.argb, 0xFF58A6FF, 0.45F) : sp.argb;
            rv.r = (argb >>> 16) & 0xFF;
            rv.g = (argb >>> 8) & 0xFF;
            rv.b = argb & 0xFF;
            rv.a = (int) (245 * Mth.clamp(env * 1.6F, 0.0F, 1.0F));
        }

        VoxelCubeBatchRenderer.submitBatch(poseStack, buffer, SCRATCH, packedLight);
    }
}
