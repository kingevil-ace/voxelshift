package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.FirstPersonMorphHandRenderer;
import com.darkhunter.voxelshift.client.render.FirstPersonSwarmRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderSwarmHand(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LocalPlayer player,
            int packedLight,
            CallbackInfo ci
    ) {
        if (FirstPersonSwarmRenderer.handleFirstPersonHands(partialTick, poseStack, collector, player, packedLight)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderCreatureFirstPersonArm(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm,
            CallbackInfo ci
    ) {
        if (FirstPersonMorphHandRenderer.renderMorphFirstPersonArm(
                poseStack, collector, packedLight, equipProgress, swingProgress, arm)) {
            ci.cancel();
        }
    }
}
