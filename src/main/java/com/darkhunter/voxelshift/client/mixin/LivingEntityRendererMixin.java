package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler;
import com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {

    @Shadow
    public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @Shadow
    public abstract net.minecraft.client.model.EntityModel<?> getModel();

    @Inject(method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F", at = @At("HEAD"), cancellable = true)
    private void voxelshift$hideFluidAndLockedBlockShadow(LivingEntityRenderState state, CallbackInfoReturnable<Float> cir) {
        if (state instanceof AvatarRenderState avatarState) {
            var data = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) avatarState).voxelshift$getMorphData();
            if (data != null && data.isBlock()) {
                if (!data.blockState().getFluidState().isEmpty() || data.gridSnapped() || data.rotationLocked()) {
                    cir.setReturnValue(0.0F);
                }
            }
        }
    }

    @Inject(method = "getModelTint", at = @At("HEAD"), cancellable = true)
    private void voxelshift$redHurtTintOnDisguisedMob(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
        if (EntityDisguiseRenderHandler.isSubmittingDisguisedHurt() && state != null && state.hasRedOverlay) {
            cir.setReturnValue(0xFFFF6666);
        }
    }

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void voxelshift$extractEntityDisguise(
            LivingEntity entity,
            LivingEntityRenderState state,
            float partialTick,
            CallbackInfo ci
    ) {
        if (entity != null && entity.isPassenger()
                && entity.getVehicle() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
            float dragonYaw = dragon.flightHistory.get(7, partialTick).yRot();
            float forwardYaw = net.minecraft.util.Mth.wrapDegrees(dragonYaw + 180.0F);
            float headYaw = net.minecraft.util.Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
            state.bodyRot = forwardYaw;
            state.yRot = net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(headYaw - forwardYaw), -75.0F, 75.0F);
        }
        if (!(entity instanceof Avatar)) {
            EntityDisguiseRenderHandler.extractForMob(entity, state, partialTick);
        }
    }

    @Inject(
            method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void voxelshift$applySkinImprintRenderType(
            LivingEntityRenderState state,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            CallbackInfoReturnable<RenderType> cir
    ) {
        if (state != null && !(state instanceof AvatarRenderState)) {
            Identifier rawSkin = ((EntityDisguiseStateAccess) state).voxelshift$getSkinImprintTexture();
            if (rawSkin != null) {
                Identifier mobBaseTex = null;
                try {
                    mobBaseTex = this.getTextureLocation(state);
                } catch (Throwable ignored) {
                }
                Identifier wrapped = SkinImprintTextureBuilder.getOrBuildWrappedTexture(
                        rawSkin, mobBaseTex, state.entityType, this.getModel());
                Identifier useTex = wrapped != null ? wrapped : rawSkin;
                if (glowing && !bodyVisible && !translucent) {
                    cir.setReturnValue(RenderTypes.outline(useTex));
                } else {
                    cir.setReturnValue(RenderTypes.entityCutout(useTex));
                }
            }
        }
    }

    @Inject(method = "shouldRenderLayers", at = @At("HEAD"), cancellable = true)
    private void voxelshift$skipCosmeticCoatLayersOnSkinImprint(
            LivingEntityRenderState state,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (state != null
                && !(state instanceof AvatarRenderState)
                && !(state instanceof HumanoidRenderState)
                && !(state instanceof net.minecraft.client.renderer.entity.state.VillagerDataHolderRenderState)
                && !(state instanceof net.minecraft.client.renderer.entity.state.TropicalFishRenderState)) {
            if (((EntityDisguiseStateAccess) state).voxelshift$getSkinImprintTexture() != null) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void voxelshift$interceptAvatarAndDisguisedMobSubmit(
            LivingEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState,
            CallbackInfo ci
    ) {
        if (state instanceof AvatarRenderState avatarState) {
            if (MorphEntityRenderHandler.handleAvatarSubmit(avatarState, poseStack, collector, cameraState)) {
                ci.cancel();
            }
            return;
        }
        if (EntityDisguiseRenderHandler.handleLivingSubmit(state, poseStack, collector, cameraState)) {
            ci.cancel();
        }
    }
}
