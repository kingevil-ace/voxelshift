package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.MorphEntityRenderer;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderMorphed(
            AbstractClientPlayer player, float entityYaw, float partialTick,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci
    ) {
        if (MorphEntityRenderer.renderMorphedPlayer(player, entityYaw, partialTick, poseStack, buffer, packedLight)) {
            ci.cancel();
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("TAIL"))
    private void voxelshift$scaleHuman(AbstractClientPlayer player, PoseStack poseStack, float partialTick, CallbackInfo ci) {
        MorphData data = MorphManager.getClient(player.getUUID());
        if (data.isHuman() && data.hasCustomScale()) {
            float sc = data.scale();
            poseStack.scale(sc, sc, sc);
        }
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$hideNametag(AbstractClientPlayer player, Component name, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (!MorphManager.getClient(player.getUUID()).isHuman()) {
            ci.cancel();
        }
    }
}
