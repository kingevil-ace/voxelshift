package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Shadow
    public abstract M getModel();

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$interceptDisguisedMobRender(
            T entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (entity != null && !(entity instanceof AbstractClientPlayer)) {
            if (EntityDisguiseRenderHandler.handleLivingRender(entity, entityYaw, partialTick, poseStack, buffer, packedLight)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "getRenderType(Lnet/minecraft/world/entity/LivingEntity;ZZZ)Lnet/minecraft/client/renderer/RenderType;", at = @At("HEAD"), cancellable = true)
    private void voxelshift$applySkinImprintRenderType(
            T entity,
            boolean bodyVisible,
            boolean translucent,
            boolean glowing,
            CallbackInfoReturnable<RenderType> cir
    ) {
        if (entity == null || entity instanceof AbstractClientPlayer) return;
        EntityDisguiseData disguise = EntityDisguiseManager.getClient(entity.getUUID());
        if (disguise != null && disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            PlayerSkin sk = PlayerDisguiseSkinCache.resolveSkin(disguise.playerName());
            ResourceLocation rawSkin = sk != null ? sk.texture() : null;
            if (rawSkin != null) {
                ResourceLocation mobBaseTex = null;
                try {
                    mobBaseTex = ((LivingEntityRenderer<T, M>) (Object) this).getTextureLocation(entity);
                } catch (Throwable ignored) {
                }
                ResourceLocation wrapped = SkinImprintTextureBuilder.getOrBuildWrappedTexture(
                        rawSkin, mobBaseTex, entity.getType(), this.getModel());
                ResourceLocation useTex = wrapped != null ? wrapped : rawSkin;
                if (glowing && !bodyVisible && !translucent) {
                    cir.setReturnValue(RenderType.outline(useTex));
                } else {
                    cir.setReturnValue(RenderType.entityCutoutNoCull(useTex));
                }
            }
        }
    }
}
