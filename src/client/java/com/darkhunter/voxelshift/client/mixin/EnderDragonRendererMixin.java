package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragonRenderer.class)
public abstract class EnderDragonRendererMixin {
    private static final ResourceLocation VANILLA_DRAGON_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/enderdragon/dragon.png");

    @Shadow @Final private EnderDragonRenderer.DragonModel model;

    @Inject(method = "render(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$interceptDragonDisguiseOrSkinImprint(
            EnderDragon entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (entity == null) return;
        if (EntityDisguiseRenderHandler.handleEnderDragonRender(entity, entityYaw, partialTick, poseStack, buffer, packedLight)) {
            ci.cancel();
            return;
        }
        EntityDisguiseData disguise = EntityDisguiseManager.getClient(entity.getUUID());
        if (disguise != null && disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT && entity.dragonDeathTime <= 0) {
            PlayerSkin sk = PlayerDisguiseSkinCache.resolveSkin(disguise.playerName());
            ResourceLocation rawSkin = sk != null ? sk.texture() : null;
            if (rawSkin != null) {
                ResourceLocation wrapped = SkinImprintTextureBuilder.getOrBuildWrappedTexture(
                        rawSkin, VANILLA_DRAGON_TEX, EntityType.ENDER_DRAGON);
                ResourceLocation useTex = wrapped != null ? wrapped : rawSkin;
                poseStack.pushPose();
                float yaw = (float) entity.getLatencyPos(7, partialTick)[0];
                float pitch = (float) (entity.getLatencyPos(5, partialTick)[1] - entity.getLatencyPos(10, partialTick)[1]);
                poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
                poseStack.mulPose(Axis.XP.rotationDegrees(pitch * 10.0F));
                poseStack.translate(0.0F, 0.0F, 1.0F);
                poseStack.scale(-1.0F, -1.0F, 1.0F);
                poseStack.translate(0.0F, -1.501F, 0.0F);
                this.model.prepareMobModel(entity, 0.0F, 0.0F, partialTick);
                int overlay = OverlayTexture.pack(0.0F, entity.hurtTime > 0);
                VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(useTex));
                this.model.renderToBuffer(poseStack, vc, packedLight, overlay);
                poseStack.popPose();
                ci.cancel();
            }
        }
    }
}
