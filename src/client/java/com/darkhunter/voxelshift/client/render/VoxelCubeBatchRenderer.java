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

    public static final class RenderVoxel {
        public float x, y, z;
        public float halfSize;
        public int r, g, b, a;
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

        for (int i = 0; i < count; i++) {
            RenderVoxel v = voxels.get(i);
            xs[i] = v.x;
            ys[i] = v.y;
            zs[i] = v.z;
            hs[i] = v.halfSize;
            rs[i] = v.r;
            gs[i] = v.g;
            bs[i] = v.b;
            as[i] = v.a;
        }

        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityTranslucent(WHITE_TEXTURE),
                (pose, consumer) -> {
                    for (int i = 0; i < count; i++) {
                        float h = hs[i];
                        int a = as[i];
                        if (h <= 0.001F || a <= 4) continue;
                        emitCube(pose, consumer, xs[i], ys[i], zs[i], h, rs[i], gs[i], bs[i], a, packedLight);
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
