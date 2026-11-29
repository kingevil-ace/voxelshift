package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler;
import com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess;
import com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnderDragonRenderer.class)
public abstract class EnderDragonRendererMixin {
    private static final Identifier VANILLA_DRAGON_TEX =
            Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon.png");

    @Shadow @Final private EnderDragonModel model;

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;F)V",
            at = @At("TAIL")
    )
    private void voxelshift$extractDragonDisguise(
            EnderDragon entity,
            EnderDragonRenderState state,
            float partialTick,
            CallbackInfo ci
    ) {
        EntityDisguiseRenderHandler.extractForEnderDragon(entity, state, partialTick);
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void voxelshift$interceptDragonDisguiseOrSkinImprint(
            EnderDragonRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState,
            CallbackInfo ci
    ) {
        if (state == null) return;

        if (EntityDisguiseRenderHandler.handleEnderDragonSubmit(state, poseStack, collector, cameraState)) {
            ci.cancel();
            return;
        }

        EntityDisguiseStateAccess acc = (EntityDisguiseStateAccess) state;
        Identifier rawSkin = acc.voxelshift$getSkinImprintTexture();
        if (rawSkin != null && state.deathTime <= 0.0F) {
            Identifier wrapped = SkinImprintTextureBuilder.getOrBuildWrappedTexture(
                    rawSkin, VANILLA_DRAGON_TEX, EntityTypes.ENDER_DRAGON);
            Identifier useTex = wrapped != null ? wrapped : rawSkin;
            poseStack.pushPose();
            float yaw = state.getHistoricalPos(7).yRot();
            float pitch = (float) (state.getHistoricalPos(5).y() - state.getHistoricalPos(10).y());
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch * 10.0F));
            poseStack.translate(0.0F, 0.0F, 1.0F);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            int overlay = OverlayTexture.pack(0.0F, state.hasRedOverlay);
            collector.submitModel(
                    this.model, state, poseStack,
                    RenderTypes.entityCutout(useTex),
                    state.lightCoords, overlay, -1, null, state.outlineColor, null
            );
            poseStack.popPose();
            ci.cancel();
        }
    }
}
