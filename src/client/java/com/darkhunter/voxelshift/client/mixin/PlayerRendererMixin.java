package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.ChimeraPartRenderer;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderMorphedPlayer(
            AbstractClientPlayer entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (entity != null && entity.isPassenger()
                && entity.getVehicle() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
            float dragonYaw = (float) dragon.getLatencyPos(7, partialTick)[0];
            float forwardYaw = net.minecraft.util.Mth.wrapDegrees(dragonYaw + 180.0F);
            entity.yBodyRot = forwardYaw;
            entity.yBodyRotO = forwardYaw;
        }
        if (MorphEntityRenderHandler.handlePlayerRender(entity, entityYaw, partialTick, poseStack, buffer, packedLight)) {
            ci.cancel();
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("TAIL"))
    private void voxelshift$scaleHumanPlayer(AbstractClientPlayer entity, PoseStack poseStack, float partialTick, CallbackInfo ci) {
        if (entity == null || MorphEntityRenderHandler.studioPreviewOverride != null || ChimeraPartRenderer.labPreviewOverride != null) {
            return;
        }
        MorphData data = MorphManager.getClient(entity.getUUID());
        if (data != null && data.hasCustomScale() && (data.isHuman() || data.isPlayerDisguise())) {
            float sc = data.morphScale();
            poseStack.scale(sc, sc, sc);
        }
    }

    @Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;", at = @At("HEAD"), cancellable = true)
    private void voxelshift$swapDisguisedPlayerSkin(AbstractClientPlayer entity, CallbackInfoReturnable<ResourceLocation> cir) {
        if (entity == null || MorphEntityRenderHandler.studioPreviewOverride != null || ChimeraPartRenderer.labPreviewOverride != null) {
            return;
        }
        EntityDisguiseData localDisg = EntityDisguiseManager.getClient(entity.getUUID());
        if (localDisg != null && localDisg.kind() == EntityDisguiseData.Kind.PLAYER) {
            PlayerDisguiseSkinCache.SkinInfo sk = PlayerDisguiseSkinCache.resolveSkin(localDisg.playerName());
            if (sk != null && sk.texture() != null) {
                cir.setReturnValue(sk.texture());
                return;
            }
        }
        MorphData data = MorphManager.getClient(entity.getUUID());
        if (data.isPlayerDisguise()) {
            PlayerDisguiseSkinCache.SkinInfo sk = PlayerDisguiseSkinCache.resolveSkin(data.playerName());
            if (sk != null && sk.texture() != null) {
                cir.setReturnValue(sk.texture());
            }
        }
    }

    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("HEAD"), cancellable = true)
    private void voxelshift$zeroDisguisedRenderOffset(AbstractClientPlayer entity, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        if (entity != null) {
            MorphData data = MorphManager.getClient(entity.getUUID());
            if (data != null && !data.isHuman() && !data.isPlayerDisguise()) {
                cir.setReturnValue(Vec3.ZERO);
            }
        }
    }

    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$hideDisguisedNametag(
            AbstractClientPlayer entity,
            Component displayName,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (entity != null) {
            MorphData data = MorphManager.getClient(entity.getUUID());
            if (data.isBlock() || data.isMob()) {
                ci.cancel();
            }
        }
    }

    @ModifyVariable(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), argsOnly = true)
    private Component voxelshift$swapDisguisedNametag(Component original, AbstractClientPlayer entity) {
        if (entity != null) {
            EntityDisguiseData localDisg = EntityDisguiseManager.getClient(entity.getUUID());
            if (localDisg != null && localDisg.kind() == EntityDisguiseData.Kind.PLAYER) {
                return Component.literal(localDisg.playerName());
            }
            MorphData data = MorphManager.getClient(entity.getUUID());
            if (data.isPlayerDisguise()) {
                return Component.literal(data.playerName());
            }
        }
        return original;
    }
}
