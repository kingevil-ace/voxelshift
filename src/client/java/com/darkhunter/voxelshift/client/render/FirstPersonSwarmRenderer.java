package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.PlayerModelType;

import java.util.ArrayList;
import java.util.List;

public final class FirstPersonSwarmRenderer {
    private static final List<VoxelCubeBatchRenderer.RenderVoxel> HAND_VOXELS = new ArrayList<>(128);
    static {
        for (int i = 0; i < 128; i++) HAND_VOXELS.add(new VoxelCubeBatchRenderer.RenderVoxel());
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
            Identifier skinTex = player.getSkin() != null ? player.getSkin().body().texturePath() : null;
            boolean slim = player.getSkin() != null && player.getSkin().model() == PlayerModelType.SLIM;
            List<VoxelPoint> skinPts = SkinVoxelSampler.getPlayerVoxels(skinTex, slim);
            List<VoxelPoint> rightArmPts = skinPts.stream().filter(p -> p.partId == VoxelPoint.PART_RIGHT_ARM).toList();
            if (rightArmPts.isEmpty()) rightArmPts = skinPts;
            List<VoxelPoint> targetPts = null;
            if (data.isBlock() && Minecraft.getInstance().level != null) {
                targetPts = BlockVoxelSampler.getBlockVoxels(data.blockState(), Minecraft.getInstance().level, player.blockPosition());
            } else if (data.isMob()) {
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

            int count = HAND_VOXELS.size();
            for (int i = 0; i < count; i++) {
                VoxelCubeBatchRenderer.RenderVoxel rv = HAND_VOXELS.get(i);
                VoxelPoint sp = (i < 64 && !transitioning)
                        ? rightArmPts.get(i % rightArmPts.size())
                        : skinPts.get((i * 3) % skinPts.size());
                int argb = sp.argb;
                if (targetPts != null && colMix > 0.0F) {
                    VoxelPoint tp = targetPts.get((i * 3) % targetPts.size());
                    argb = VoxelPoint.lerpArgb(sp.argb, tp.argb, colMix);
                }

                float seed = sp.seed;
                float phase = seed * 6.283185F + timeSec * 4.5F;

                if (i < 64 && !transitioning) {

                    float frac = i / 64.0F;
                    rv.x = 0.46F + (seed - 0.5F) * 0.16F + Mth.cos(phase) * 0.045F;
                    rv.y = -0.34F - frac * 0.22F + Mth.sin(phase * 1.2F) * 0.045F;
                    rv.z = -0.68F - frac * 0.25F + Mth.sin(phase) * 0.035F;
                } else {

                    float spanX = ((i % 32) / 31.0F - 0.5F) * 1.35F;
                    float waveY = -0.44F + (transitioning ? Mth.sin(progress * Mth.PI) * 0.16F : 0.02F);
                    rv.x = spanX + Mth.cos(phase) * 0.06F;
                    rv.y = waveY + (seed - 0.5F) * 0.14F + Mth.sin(phase * 1.4F) * 0.04F;
                    rv.z = -0.65F - (seed * 0.22F);
                }

                rv.halfSize = (0.026F + seed * 0.012F) * fade;
                rv.r = (argb >>> 16) & 0xFF;
                rv.g = (argb >>> 8) & 0xFF;
                rv.b = argb & 0xFF;
                rv.a = (int) (235 * fade);
            }

            poseStack.pushPose();
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, HAND_VOXELS, packedLight);
            poseStack.popPose();

            return player.getMainHandItem().isEmpty();
        }

        return false;
    }
}
