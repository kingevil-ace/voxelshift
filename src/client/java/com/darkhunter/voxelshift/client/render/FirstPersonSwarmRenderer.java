package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;

import java.util.ArrayList;
import java.util.List;

public final class FirstPersonSwarmRenderer {
    private static final int HAND_VOXEL_CAP = 128;
    private static final List<VoxelCubeBatchRenderer.RenderVoxel> HAND_VOXELS = new ArrayList<>(HAND_VOXEL_CAP);
    static {
        for (int i = 0; i < HAND_VOXEL_CAP; i++) HAND_VOXELS.add(new VoxelCubeBatchRenderer.RenderVoxel());
    }

    public static boolean handleFirstPersonHands(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LocalPlayer player,
            int packedLight
    ) {
        if (player == null) return false;
        MorphData data = MorphManager.getClient(player.getUUID());
        VoxelSwarmAnimator.AnimState anim = VoxelSwarmAnimator.getOrUpdate(player.getUUID(), data);
        long now = System.currentTimeMillis();

        if (data.isHuman() && !anim.isTransitioning(now)) {
            return false;
        }

        boolean transitioning = anim.isTransitioning(now);
        float progress = anim.transitionProgress(now);

        if (!transitioning && data.isBlock()) {
            return player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
        }

        if (data.isParticleOnly() || transitioning) {
            if (!transitioning && !player.getMainHandItem().isEmpty()) {
                return false;
            }
            Identifier skinTex = player.getSkin() != null ? player.getSkin().body().texturePath() : null;
            boolean slim = player.getSkin() != null && player.getSkin().model() == PlayerModelType.SLIM;
            List<VoxelPoint> skinPts = SkinVoxelSampler.getPlayerVoxels(skinTex, slim);
            List<VoxelPoint> rightArmPts = new ArrayList<>(128);
            for (VoxelPoint p : skinPts) {
                if (p.partId == VoxelPoint.PART_RIGHT_ARM) rightArmPts.add(p);
            }
            if (rightArmPts.isEmpty()) rightArmPts = skinPts;

            List<VoxelPoint> targetPts = null;
            if (transitioning && data.isBlock() && Minecraft.getInstance().level != null) {
                targetPts = BlockVoxelSampler.getBlockVoxels(data.blockState(), Minecraft.getInstance().level, player.blockPosition());
            } else if (transitioning && data.isMob()) {
                var dummy = Minecraft.getInstance().level != null
                        ? MorphEntityRenderHandler.getOrCreateDummy(player.getUUID(), data.resolveEntityType(), Minecraft.getInstance().level)
                        : null;
                targetPts = MobVoxelSampler.getMobVoxels(data.resolveEntityType(), dummy, null);
            }

            float timeSec = (now % 1_000_000L) * 0.001F;
            float colMix = transitioning && targetPts != null
                    ? Mth.clamp((progress - 0.45F) / 0.45F, 0.0F, 1.0F)
                    : 0.0F;
            float fade = transitioning && !data.isParticleOnly() && progress > 0.80F
                    ? 1.0F - Mth.clamp((progress - 0.80F) / 0.20F, 0.0F, 1.0F)
                    : 1.0F;

            float swing = player.getAttackAnim(partialTick);
            float sqrtSwing = Mth.sqrt(swing);
            float swingSin = Mth.sin(sqrtSwing * Mth.PI);
            float swingSin2 = Mth.sin(swing * swing * Mth.PI);

            int srcSize = rightArmPts.size();
            int count = Math.min(HAND_VOXEL_CAP, srcSize);
            float armCenterX = slim ? -0.34F : -0.375F;
            float shoulderY = 1.38F;

            for (int i = 0; i < count; i++) {
                VoxelCubeBatchRenderer.RenderVoxel rv = HAND_VOXELS.get(i);
                VoxelPoint sp = rightArmPts.get((int) (((long) i * srcSize) / count));
                int argb = sp.argb;
                if (targetPts != null && colMix > 0.0F) {
                    VoxelPoint tp = targetPts.get((i * 5) % targetPts.size());
                    argb = VoxelPoint.lerpArgb(sp.argb, tp.argb, colMix);
                }

                float lx = (sp.x - armCenterX) * 0.92F;
                float ly = (sp.y - shoulderY) * 0.92F;
                float lz = sp.z * 0.92F;

                float phase = sp.seed * Mth.TWO_PI + timeSec * 4.2F;
                float jx = Mth.cos(phase) * 0.004F;
                float jy = Mth.sin(phase * 1.15F) * 0.004F;
                float jz = Mth.sin(phase * 0.9F) * 0.004F;

                rv.x = lx + jx;
                rv.y = ly + jy;
                rv.z = lz + jz;
                rv.halfSize = sp.size * 0.48F * fade;
                rv.r = (argb >>> 16) & 0xFF;
                rv.g = (argb >>> 8) & 0xFF;
                rv.b = argb & 0xFF;
                rv.a = (int) (255 * fade);
            }

            poseStack.pushPose();
            poseStack.translate(
                    0.62F - 0.28F * swingSin,
                    -0.56F + 0.16F * Mth.sin(sqrtSwing * Mth.TWO_PI) + Mth.sin(timeSec * 2.0F) * 0.010F,
                    -0.46F - 0.26F * Mth.sin(swing * Mth.PI)
            );
            poseStack.scale(0.80F, 0.80F, 0.80F);
            poseStack.mulPose(Axis.YP.rotationDegrees(45.0F - 20.0F * swingSin2 - 20.0F * swingSin));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-20.0F * swingSin));
            poseStack.mulPose(Axis.XP.rotationDegrees(-75.0F * swingSin));
            poseStack.mulPose(Axis.YP.rotationDegrees(-45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(18.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(108.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-14.0F));
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, HAND_VOXELS.subList(0, count), packedLight);
            poseStack.popPose();

            return player.getMainHandItem().isEmpty();
        }

        return false;
    }
}
