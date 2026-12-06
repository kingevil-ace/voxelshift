package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.ProjectileTrajectoryRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void voxelshift$renderBallisticSight(
            PoseStack poseStack,
            LevelRenderState levelRenderState,
            SubmitNodeCollector collector,
            CallbackInfo ci
    ) {
        if (levelRenderState != null) {
            ProjectileTrajectoryRenderer.renderTrajectoryIfRanged(poseStack, levelRenderState.cameraRenderState, collector);
        }
    }
}
