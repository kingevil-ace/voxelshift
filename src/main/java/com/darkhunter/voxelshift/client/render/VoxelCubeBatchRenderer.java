package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;

public final class VoxelCubeBatchRenderer {
    public static final ResourceLocation WHITE_TEXTURE = VoxelShiftMod.id("textures/misc/white.png");
    public static final ResourceLocation WATER_STILL_TEXTURE = new ResourceLocation("minecraft", "textures/block/water_still.png");
    public static final ResourceLocation LAVA_STILL_TEXTURE = new ResourceLocation("minecraft", "textures/block/lava_still.png");

    public static final class RenderVoxel {
        public float x, y, z;
        public float halfSize;
        public int r, g, b, a;
        public boolean emissive;
    }

    public static int abgrToArgb(int abgr) {
        return (abgr & 0xFF00FF00) | ((abgr & 0x000000FF) << 16) | ((abgr & 0x00FF0000) >>> 16);
    }

    public static int argbToAbgr(int argb) {
        return (argb & 0xFF00FF00) | ((argb & 0x000000FF) << 16) | ((argb & 0x00FF0000) >>> 16);
    }

    public static void submitFluidCube(
            PoseStack poseStack,
            MultiBufferSource buffer,
            boolean isLava,
            int packedLight,
            float ageInTicks
    ) {
        if (buffer == null) return;
        ResourceLocation tex = isLava ? LAVA_STILL_TEXTURE : WATER_STILL_TEXTURE;
        int frames = isLava ? 20 : 32;
        int frame = Math.floorMod((int) (ageInTicks * (isLava ? 0.5F : 0.65F)), frames);
        float v0 = frame / (float) frames;
        float v1 = (frame + 1) / (float) frames;
        int r = isLava ? 255 : 63;
        int g = isLava ? 255 : 118;
        int b = isLava ? 255 : 228;
        int a = isLava ? 248 : 205;
        int light = isLava ? 0x00F000F0 : packedLight;
        float wave = Mth.sin(ageInTicks * 0.22F) * 0.035F;
        float topY = 0.90F + wave;

        VertexConsumer vc = buffer.getBuffer(isLava ? RenderType.entitySolid(tex) : RenderType.entityTranslucent(tex));
        PoseStack.Pose pose = poseStack.last();
        float x0 = -0.498F, x1 = 0.498F;
        float y0 = 0.002F, y1 = topY;
        float z0 = -0.498F, z1 = 0.498F;

        uvQuad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0.0F, v0, 1.0F, v1, r, g, b, a, light, 0, 1, 0);
        uvQuad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0.0F, v0, 1.0F, v1, (int) (r * 0.72F), (int) (g * 0.72F), (int) (b * 0.72F), a, light, 0, -1, 0);
        int sr = (int) (r * 0.88F), sg = (int) (g * 0.88F), sb = (int) (b * 0.88F);
        uvQuad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0.0F, v0, 1.0F, v1, sr, sg, sb, a, light, 0, 0, -1);
        uvQuad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0.0F, v0, 1.0F, v1, sr, sg, sb, a, light, 0, 0, 1);
        int wr = (int) (r * 0.80F), wg = (int) (g * 0.80F), wb = (int) (b * 0.80F);
        uvQuad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, 0.0F, v0, 1.0F, v1, wr, wg, wb, a, light, -1, 0, 0);
        uvQuad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 0.0F, v0, 1.0F, v1, wr, wg, wb, a, light, 1, 0, 0);
    }

    private static void uvQuad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            int r, int g, int b, int a,
            int light,
            float nx, float ny, float nz
    ) {
        vc.vertex(pose.pose(), x0, y0, z0).color(r, g, b, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x1, y1, z1).color(r, g, b, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x2, y2, z2).color(r, g, b, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x3, y3, z3).color(r, g, b, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }

    public static void submitBatch(
            PoseStack poseStack,
            MultiBufferSource buffer,
            List<RenderVoxel> voxels,
            int packedLight
    ) {
        if (buffer == null || voxels == null || voxels.isEmpty()) return;

        boolean allOpaque = true;
        int visibleCount = 0;
        for (int i = 0; i < voxels.size(); i++) {
            RenderVoxel v = voxels.get(i);
            if (v.halfSize <= 0.001F || v.a <= 4) continue;
            if (v.a < 250) allOpaque = false;
            visibleCount++;
        }
        if (visibleCount == 0) return;

        VertexConsumer consumer = buffer.getBuffer(
                allOpaque ? RenderType.entitySolid(WHITE_TEXTURE) : RenderType.entityTranslucent(WHITE_TEXTURE)
        );
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < voxels.size(); i++) {
            RenderVoxel v = voxels.get(i);
            if (v.halfSize <= 0.001F || v.a <= 4) continue;
            int light = v.emissive ? 0x00F000F0 : packedLight;
            emitCube(pose, consumer, v.x, v.y, v.z, v.halfSize, v.r, v.g, v.b, v.a, light);
        }
    }

    private static void emitCube(
            PoseStack.Pose pose,
            VertexConsumer vc,
            float cx, float cy, float cz, float h,
            int r, int g, int b, int a,
            int light
    ) {
        float x0 = cx - h, x1 = cx + h;
        float y0 = cy - h, y1 = cy + h;
        float z0 = cz - h, z1 = cz + h;

        quad(pose, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a, light, 0, 1, 0);
        quad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, (int) (r * 0.62F), (int) (g * 0.62F), (int) (b * 0.62F), a, light, 0, -1, 0);

        int nr = (int) (r * 0.86F), ng = (int) (g * 0.86F), nb = (int) (b * 0.86F);
        quad(pose, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, nr, ng, nb, a, light, 0, 0, -1);
        quad(pose, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, nr, ng, nb, a, light, 0, 0, 1);

        int wr = (int) (r * 0.76F), wg = (int) (g * 0.76F), wb = (int) (b * 0.76F);
        quad(pose, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, wr, wg, wb, a, light, -1, 0, 0);
        quad(pose, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, wr, wg, wb, a, light, 1, 0, 0);
    }

    private static void quad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a,
            int light,
            float nx, float ny, float nz
    ) {
        vc.vertex(pose.pose(), x0, y0, z0).color(r, g, b, a).uv(0.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x1, y1, z1).color(r, g, b, a).uv(0.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x2, y2, z2).color(r, g, b, a).uv(1.0F, 1.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
        vc.vertex(pose.pose(), x3, y3, z3).color(r, g, b, a).uv(1.0F, 0.0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), nx, ny, nz).endVertex();
    }
}
