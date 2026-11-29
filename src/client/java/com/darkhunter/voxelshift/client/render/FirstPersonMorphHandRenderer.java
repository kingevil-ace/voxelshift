package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;

import java.util.LinkedHashMap;
import java.util.Map;

public final class FirstPersonMorphHandRenderer {

    private static final String[] RIGHT_LIMB_PRIORITY = {
            "right_arm", "right_hand", "arms",
            "right_front_leg", "right_leg", "right_hind_leg",
            "right_wing", "right_wing_base",
            "tentacle0", "tentacle1", "part0", "upperbodyparts0",
            "right_fin", "tail_fin", "body", "head"
    };

    private static final String[] LEFT_LIMB_PRIORITY = {
            "left_arm", "left_hand", "arms",
            "left_front_leg", "left_leg", "left_hind_leg",
            "left_wing", "left_wing_base",
            "tentacle1", "tentacle0", "part1", "upperbodyparts1",
            "left_fin", "tail_fin", "body", "head"
    };

    public static ModelPart findFirstPersonLimb(EntityModel<?> model, HumanoidArm arm) {
        if (model == null) return null;
        Map<String, ModelPart> all = new LinkedHashMap<>();
        ChimeraPartRenderer.collectAllParts(model.root(), all);

        String[] keys = (arm == HumanoidArm.LEFT) ? LEFT_LIMB_PRIORITY : RIGHT_LIMB_PRIORITY;
        for (String k : keys) {
            ModelPart p = all.get(k);
            if (p != null && ChimeraPartRenderer.computeCubeBounds(p).valid()) {
                return p;
            }
        }

        for (var e : all.entrySet()) {
            String k = e.getKey();
            if ((k.contains("arm") || k.contains("leg") || k.contains("wing") || k.contains("tentacle") || k.contains("fin"))
                    && ChimeraPartRenderer.computeCubeBounds(e.getValue()).valid()) {
                return e.getValue();
            }
        }
        for (ModelPart p : all.values()) {
            if (ChimeraPartRenderer.computeCubeBounds(p).valid()) {
                return p;
            }
        }
        return null;
    }

    public static boolean renderMorphFirstPersonArm(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm
    ) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc != null ? mc.player : null;
        ClientLevel level = mc != null ? mc.level : null;
        if (player == null || level == null) return false;

        MorphData data = MorphManager.getClient(player.getUUID());
        if (!data.isMob() || data.isSilverfishBurrowed()) {
            return false;
        }

        EntityType<?> type = data.resolveEntityType();
        if (data.isChimera() && data.resolveChimera() != null && data.resolveChimera().resolveArms() != null) {
            type = data.resolveChimera().resolveArms();
        }
        if (type == null) return false;

        ChimeraPartRenderer.ResolvedModel rm = ChimeraPartRenderer.resolveModelAndTexture(type, level, player.getUUID());
        if (rm == null) return false;

        ModelPart limb = findFirstPersonLimb(rm.model(), arm);
        if (limb == null) return false;

        PartPose saved = limb.storePose();
        try {
            limb.resetPose();
            ChimeraPartRenderer.PartBounds bounds = ChimeraPartRenderer.computeCubeBounds(limb);
            if (!bounds.valid()) return false;

            limb.setPos(0.0F, 0.0F, 0.0F);
            limb.setRotation(0.0F, 0.0F, 0.0F);

            boolean isRight = arm != HumanoidArm.LEFT;
            float side = isRight ? 1.0F : -1.0F;
            float sqrtSwing = Mth.sqrt(Mth.clamp(swingProgress, 0.0F, 1.0F));
            float swingX = -0.3F * Mth.sin(sqrtSwing * Mth.PI);
            float swingY = 0.4F * Mth.sin(sqrtSwing * Mth.TWO_PI);
            float swingZ = -0.4F * Mth.sin(swingProgress * Mth.PI);

            poseStack.pushPose();

            poseStack.translate(
                    side * (swingX + 0.58F),
                    swingY - 0.56F + equipProgress * -0.6F,
                    swingZ - 0.74F
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 42.0F));
            float sqSin = Mth.sin(swingProgress * swingProgress * Mth.PI);
            float rtSin = Mth.sin(sqrtSwing * Mth.PI);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * rtSin * 65.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * sqSin * -20.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(rtSin * -55.0F));

            float maxSpanPx = Math.max(4.0F, bounds.maxSpan());
            float normScale = Mth.clamp(11.5F / maxSpanPx, 0.34F, 1.65F);

            float scaleFeel = Mth.clamp((float) Math.pow(data.morphScale(), 0.14), 0.80F, 1.25F);
            float finalScale = normScale * scaleFeel;

            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 116.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(198.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * -130.0F));
            if (bounds.sizeX() > bounds.sizeY() * 1.25F) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * 80.0F));
            } else if (bounds.sizeZ() > bounds.sizeY() * 1.25F) {
                poseStack.mulPose(Axis.XP.rotationDegrees(78.0F));
            }
            poseStack.scale(finalScale, finalScale, finalScale);
            poseStack.translate(-bounds.centerX() / 16.0F, -bounds.centerY() / 16.0F, -bounds.centerZ() / 16.0F);

            int light = ChimeraPartRenderer.isFullBrightCreature(type) ? ChimeraPartRenderer.FULL_BRIGHT_LIGHT : packedLight;
            RenderType rt = RenderTypes.entityCutout(rm.texture());
            collector.submitModelPart(limb, poseStack, rt, light, OverlayTexture.NO_OVERLAY, null);

            Identifier glow = ChimeraPartRenderer.resolveGlowOverlayTexture(type);
            if (glow != null) {
                collector.submitModelPart(limb, poseStack, RenderTypes.eyes(glow),
                        ChimeraPartRenderer.FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, null);
            }
            poseStack.popPose();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            limb.loadPose(saved);
        }
    }
}
