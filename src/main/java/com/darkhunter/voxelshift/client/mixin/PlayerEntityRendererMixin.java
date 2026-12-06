package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;DDDFF)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderMorphed(
            AbstractClientPlayerEntity entity, double x, double y, double z, float yaw, float tickDelta, CallbackInfo ci
    ) {
        if (VoxelShiftClient.renderMorphedPlayer(entity, x, y, z, yaw, tickDelta)) {
            ci.cancel();
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/network/AbstractClientPlayerEntity;F)V", at = @At("TAIL"))
    private void voxelshift$scaleHuman(AbstractClientPlayerEntity entity, float tickDelta, CallbackInfo ci) {
        MorphData d = MorphManager.getClient(entity.getUuid());
        if (d.isHuman() && d.hasCustomScale()) {
            float sc = d.scale();
            GlStateManager.scale(sc, sc, sc);
        }
    }
}
