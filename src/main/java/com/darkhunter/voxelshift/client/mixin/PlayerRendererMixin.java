package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.MorphEntityRenderer;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.PlayerRenderer;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/entity/player/AbstractClientPlayerEntity;FFLcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderMorphed(
            AbstractClientPlayerEntity player, float entityYaw, float partialTick,
            MatrixStack poseStack, IRenderTypeBuffer buffer, int packedLight, CallbackInfo ci
    ) {
        if (MorphEntityRenderer.renderMorphedPlayer(player, entityYaw, partialTick, poseStack, buffer, packedLight)) {
            ci.cancel();
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/entity/player/AbstractClientPlayerEntity;Lcom/mojang/blaze3d/matrix/MatrixStack;F)V", at = @At("TAIL"))
    private void voxelshift$scaleHuman(AbstractClientPlayerEntity player, MatrixStack poseStack, float partialTick, CallbackInfo ci) {
        MorphData data = MorphManager.getClient(player.getUUID());
        if (data.isHuman() && data.hasCustomScale()) {
            float sc = data.scale();
            poseStack.scale(sc, sc, sc);
        }
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/client/entity/player/AbstractClientPlayerEntity;Lnet/minecraft/util/text/ITextComponent;Lcom/mojang/blaze3d/matrix/MatrixStack;Lnet/minecraft/client/renderer/IRenderTypeBuffer;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$hideNametag(AbstractClientPlayerEntity player, ITextComponent name, MatrixStack poseStack, IRenderTypeBuffer buffer, int packedLight, CallbackInfo ci) {
        if (!MorphManager.getClient(player.getUUID()).isHuman()) {
            ci.cancel();
        }
    }
}
