package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.util.List;

public final class VoxelCubeBatchRenderer {
    public static final Identifier WHITE_TEXTURE = VoxelShiftMod.id("textures/misc/white.png");
    public static final Identifier WATER_STILL_TEXTURE = Identifier.withDefaultNamespace("textures/block/water_still.png");
    public static final Identifier LAVA_STILL_TEXTURE = Identifier.withDefaultNamespace("textures/block/lava_still.png");

    public static final class RenderVoxel {
        public float x, y, z;
        public float halfSize;
        public int r, g, b, a;
        public boolean emissive;
    }

    public static void submitFluidCube(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean isLava,
            int packedLight,
            float ageInTicks
    ) {
        Identifier tex = isLava ? LAVA_STILL_TEXTURE : WATER_STILL_TEXTURE;
        int frames = isLava ? 20 : 32;
        int frame = Math.floorMod((int) (ageInTicks * (isLava ? 0.5F : 0.65F)), frames);
        float v0 = frame / (float) frames;
        float v1 = (frame + 1) / (float) frames;
        int r = isLava ? 255 : 63;
        int g = isLava ? 255 : 118;
        int b = isLava ? 255 : 228;
        int a = isLava ? 248 : 205;
        int light = isLava ? 0x00F000F0 : packedLight;
        float wave = net.minecraft.util.Mth.sin(ageInTicks * 0.22F) * 0.035F;
        float topY = 0.90F + wave;

        collector.submitCustomGeometry(
                poseStack,
                isLava ? RenderTypes.entitySolid(tex) : RenderTypes.entityTranslucent(tex),
                (pose, vc) -> {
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
        );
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
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    public static void submitBatch(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            List<RenderVoxel> voxels,
            int packedLight
    ) {
        if (voxels == null || voxels.isEmpty()) return;

        final int count = voxels.size();
        final float[] xs = new float[count];
        final float[] ys = new float[count];
        final float[] zs = new float[count];
        final float[] hs = new float[count];
        final int[] rs = new int[count];
        final int[] gs = new int[count];
        final int[] bs = new int[count];
        final int[] as = new int[count];
        final boolean[] ems = new boolean[count];

        boolean allOpaque = true;
        int visibleCount = 0;
        for (int i = 0; i < count; i++) {
            RenderVoxel v = voxels.get(i);
            float h = v.halfSize;
            int a = v.a;
            if (h <= 0.001F || a <= 4) continue;
            if (a < 250) allOpaque = false;
            xs[visibleCount] = v.x;
            ys[visibleCount] = v.y;
            zs[visibleCount] = v.z;
            hs[visibleCount] = h;
            rs[visibleCount] = v.r;
            gs[visibleCount] = v.g;
            bs[visibleCount] = v.b;
            as[visibleCount] = a;
            ems[visibleCount] = v.emissive;
            visibleCount++;
        }
        if (visibleCount == 0) return;

        final int drawCount = visibleCount;
        collector.submitCustomGeometry(
                poseStack,
                allOpaque ? RenderTypes.entitySolid(WHITE_TEXTURE) : RenderTypes.entityTranslucent(WHITE_TEXTURE),
                (pose, consumer) -> {
                    for (int i = 0; i < drawCount; i++) {
                        int light = ems[i] ? 0x00F000F0 : packedLight;
                        emitCube(pose, consumer, xs[i], ys[i], zs[i], hs[i], rs[i], gs[i], bs[i], as[i], light);
                    }
                }
        );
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
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
