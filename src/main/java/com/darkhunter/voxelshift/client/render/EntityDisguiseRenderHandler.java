package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

public final class EntityDisguiseRenderHandler {
    private static boolean guardReentrant = false;
    private static PlayerModel<LivingEntity> cachedWidePlayerModel;
    private static PlayerModel<LivingEntity> cachedSlimPlayerModel;

    public static void clearCache() {
        cachedWidePlayerModel = null;
        cachedSlimPlayerModel = null;
    }

    public static boolean handleLivingRender(
            LivingEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        if (guardReentrant || entity == null || buffer == null) return false;
        EntityDisguiseData disguise = EntityDisguiseManager.getClient(entity.getUUID());
        if (disguise == null || !disguise.isActive() || disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            return false;
        }
        return renderDisguiseForEntity(entity, disguise, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    public static boolean handleEnderDragonRender(
            EnderDragon entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        if (guardReentrant || entity == null || buffer == null) return false;
        EntityDisguiseData disguise = EntityDisguiseManager.getClient(entity.getUUID());
        if (disguise == null || !disguise.isActive() || disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            return false;
        }
        return renderDisguiseForEntity(entity, disguise, entityYaw + 180.0F, partialTick, poseStack, buffer, packedLight);
    }

    private static boolean renderDisguiseForEntity(
            LivingEntity entity,
            EntityDisguiseData disguise,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc != null ? mc.level : null;
        if (level == null) return false;

        if (disguise.altersHitbox()) {
            var expected = disguise.computeDimensions(entity.getPose());
            if (expected != null && (Math.abs(entity.getBbWidth() - expected.width()) > 0.03F
                    || Math.abs(entity.getBbHeight() - expected.height()) > 0.03F)) {
                entity.refreshDimensions();
            }
        }

        float scale = disguise.scale() > 0.001F ? disguise.scale() : 1.0F;
        float bodyYaw = entity instanceof EnderDragon
                ? Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()) + 180.0F
                : Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = entity instanceof EnderDragon
                ? bodyYaw
                : Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float ageInTicks = entity.tickCount + partialTick;
        boolean hurt = entity.hurtTime > 0 || entity.deathTime > 0;

        if (disguise.kind() == EntityDisguiseData.Kind.BLOCK) {
            BlockState state = disguise.blockState();
            if (state == null || state.isAir()) return false;
            if (!state.getFluidState().isEmpty()
                    && (state.getFluidState().is(FluidTags.WATER) || state.getFluidState().is(FluidTags.LAVA))) {
                boolean isLava = state.getFluidState().is(FluidTags.LAVA);
                double ex = Mth.lerp(partialTick, entity.xOld, entity.getX());
                double ey = Mth.lerp(partialTick, entity.yOld, entity.getY());
                double ez = Mth.lerp(partialTick, entity.zOld, entity.getZ());
                poseStack.pushPose();
                FlowingFluidMorphRenderer.submitFlowingFluid(
                        entity.getUUID(),
                        ex, ey, ez,
                        entity.getDeltaMovement().x, entity.getDeltaMovement().z,
                        scale,
                        isLava,
                        mc.level,
                        poseStack,
                        buffer,
                        packedLight,
                        ageInTicks
                );
                poseStack.popPose();
                return true;
            }
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
            if (Math.abs(scale - 1.0F) > 0.001F) poseStack.scale(scale, scale, scale);
            if (state.getFluidState().is(FluidTags.WATER)) {
                VoxelCubeBatchRenderer.submitFluidCube(poseStack, buffer, false, packedLight, ageInTicks);
            } else if (state.getFluidState().is(FluidTags.LAVA)) {
                VoxelCubeBatchRenderer.submitFluidCube(poseStack, buffer, true, packedLight, ageInTicks);
            } else if (state.getRenderShape() != RenderShape.INVISIBLE) {
                poseStack.translate(-0.5F, 0.0F, -0.5F);
                mc.getBlockRenderer().renderSingleBlock(state, poseStack, buffer, packedLight, OverlayTexture.pack(0.0F, hurt));
            }
            poseStack.popPose();
            return true;
        }

        if (disguise.kind() == EntityDisguiseData.Kind.PLAYER) {
            PlayerSkin sk = PlayerDisguiseSkinCache.resolveSkin(disguise.playerName());
            ResourceLocation tex = sk != null && sk.texture() != null
                    ? sk.texture()
                    : ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
            boolean slim = sk != null && sk.model() == PlayerSkin.Model.SLIM;
            PlayerModel<LivingEntity> model = getPlayerModel(mc, slim);
            if (model == null) return false;

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
            poseStack.scale(-0.9375F * scale, -0.9375F * scale, 0.9375F * scale);
            poseStack.translate(0.0F, -1.501F, 0.0F);

            float walkPos = entity.walkAnimation.position(partialTick);
            float walkSpeed = entity.walkAnimation.speed(partialTick);
            model.attackTime = entity.getAttackAnim(partialTick);
            model.riding = entity.isPassenger();
            model.young = entity.isBaby();
            model.crouching = entity.isCrouching();
            model.setupAnim(entity, walkPos, walkSpeed, ageInTicks, Mth.wrapDegrees(headYaw - bodyYaw), headPitch);

            VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(tex));
            model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.pack(0.0F, hurt));
            poseStack.popPose();
            return true;
        }

        if (disguise.kind() == EntityDisguiseData.Kind.CHIMERA) {
            ChimeraSpec spec = ChimeraSpec.decode(disguise.chimeraSpec());
            if (spec == null) return false;
            return ChimeraPartRenderer.submitAssembledChimera(
                    spec, entity.getUUID(), level,
                    bodyYaw, Mth.wrapDegrees(headYaw - bodyYaw), headPitch,
                    entity.walkAnimation.position(partialTick), entity.walkAnimation.speed(partialTick),
                    ageInTicks, scale, hurt, poseStack, buffer, packedLight
            );
        }

        if (disguise.kind() == EntityDisguiseData.Kind.MOB) {
            EntityType<?> mobType = disguise.resolveEntityType();
            if (mobType == null) return false;
            Entity dummy = MorphEntityRenderHandler.getOrCreateDummy(entity.getUUID(), mobType, level);
            if (dummy == null) return false;

            dummy.setPos(entity.getX(), entity.getY(), entity.getZ());
            dummy.xo = entity.xo;
            dummy.yo = entity.yo;
            dummy.zo = entity.zo;
            dummy.xOld = entity.xOld;
            dummy.yOld = entity.yOld;
            dummy.zOld = entity.zOld;
            dummy.tickCount = entity.tickCount;
            boolean dummyDragon = dummy instanceof EnderDragon;
            float adjYaw = dummyDragon ? bodyYaw + 180.0F : bodyYaw;
            dummy.setYRot(adjYaw);
            dummy.yRotO = adjYaw;
            dummy.setXRot(headPitch);
            dummy.xRotO = headPitch;
            dummy.setOnGround(entity.onGround());
            dummy.setDeltaMovement(entity.getDeltaMovement());

            if (dummy instanceof LivingEntity lv) {
                lv.yBodyRot = adjYaw;
                lv.yBodyRotO = adjYaw;
                lv.yHeadRot = dummyDragon ? headYaw + 180.0F : headYaw;
                lv.yHeadRotO = lv.yHeadRot;
                lv.hurtTime = entity.hurtTime;
                lv.deathTime = entity.deathTime;
                lv.swinging = entity.swinging;
                lv.swingTime = entity.swingTime;
                lv.attackAnim = entity.attackAnim;
                lv.oAttackAnim = entity.oAttackAnim;
                lv.walkAnimation.update(entity.walkAnimation.speed(partialTick), 1.0F);
                MorphEntityRenderHandler.applyVariantToDummy(lv, 0, false, level);
            }

            guardReentrant = true;
            poseStack.pushPose();
            if (Math.abs(scale - 1.0F) > 0.001F) poseStack.scale(scale, scale, scale);
            try {
                EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
                dispatcher.render(dummy, 0.0, 0.0, 0.0, adjYaw, partialTick, poseStack, buffer, packedLight);
            } catch (Throwable ignored) {
                poseStack.popPose();
                guardReentrant = false;
                return false;
            }
            poseStack.popPose();
            guardReentrant = false;
            return true;
        }

        return false;
    }

    private static PlayerModel<LivingEntity> getPlayerModel(Minecraft mc, boolean slim) {
        if (mc == null || mc.getEntityModels() == null) return null;
        if (slim) {
            if (cachedSlimPlayerModel == null) {
                cachedSlimPlayerModel = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
            }
            return cachedSlimPlayerModel;
        } else {
            if (cachedWidePlayerModel == null) {
                cachedWidePlayerModel = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            }
            return cachedWidePlayerModel;
        }
    }
}
