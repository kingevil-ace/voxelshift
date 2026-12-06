package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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

    private static final class HandAnimState {
        int lastPrimaryCd = 0;
        int lastSecondaryCd = 0;
        long castRecoilStartMs = 0L;
        float smoothCharge = 0.0F;
        long lastFrameMs = 0L;
    }

    private static final Map<UUID, HandAnimState> HAND_STATES = new ConcurrentHashMap<>();

    public static void clearCache() {
        HAND_STATES.clear();
    }

    private static float updateAndGetCastRecoil(UUID uuid, MorphData data, float rawCharge) {
        HandAnimState st = HAND_STATES.computeIfAbsent(uuid, k -> new HandAnimState());
        long now = System.currentTimeMillis();
        float dt = (st.lastFrameMs > 0L && now >= st.lastFrameMs)
                ? Mth.clamp((now - st.lastFrameMs) * 0.001F, 0.001F, 0.05F)
                : 0.016F;
        st.lastFrameMs = now;

        int pCd = data.primaryCooldownTicks();
        int sCd = data.secondaryCooldownTicks();
        if (pCd > st.lastPrimaryCd + 2 || sCd > st.lastSecondaryCd + 2) {
            st.castRecoilStartMs = now;
        }
        st.lastPrimaryCd = pCd;
        st.lastSecondaryCd = sCd;
        st.smoothCharge = Mth.lerp(Math.min(1.0F, dt * 14.0F), st.smoothCharge, rawCharge);

        if (st.castRecoilStartMs <= 0L) return 0.0F;
        long elapsed = now - st.castRecoilStartMs;
        if (elapsed < 0L || elapsed > 380L) return 0.0F;
        float t = elapsed / 380.0F;
        return Mth.sin(t * Mth.PI) * (1.0F - t * 0.45F);
    }

    private static float getSmoothedCharge(UUID uuid) {
        HandAnimState st = HAND_STATES.get(uuid);
        return st != null ? st.smoothCharge : 0.0F;
    }

    public static float computeEffectiveBowDraw(AbstractClientPlayer player, InteractionHand hand, ItemStack stack, float partialTick) {
        if (player == null || stack == null || stack.isEmpty()) return 0.0F;
        float vanillaDraw = 0.0F;
        if (player.isUsingItem() && player.getUsedItemHand() == hand && player.getUseItemRemainingTicks() > 0) {
            float used = stack.getUseDuration(player) - (player.getUseItemRemainingTicks() - partialTick + 1.0F);
            float f = used / 20.0F;
            f = (f * f + f * 2.0F) / 3.0F;
            vanillaDraw = Mth.clamp(f, 0.0F, 1.0F);
        }
        float skillDraw = 0.0F;
        if (hand == InteractionHand.MAIN_HAND && VoxelShiftClient.isChargingSkill()) {
            float f = VoxelShiftClient.getChargeProgress();
            skillDraw = Mth.clamp((f * f + f * 2.0F) / 3.0F, 0.0F, 1.0F);
        }
        return Math.max(vanillaDraw, skillDraw);
    }

    public static boolean applySkillChargeItemTransform(
            AbstractClientPlayer player,
            InteractionHand hand,
            ItemStack stack,
            HumanoidArm arm,
            float partialTick,
            PoseStack poseStack
    ) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        if (hand != InteractionHand.MAIN_HAND || player.isUsingItem()) return false;
        if (!VoxelShiftClient.isChargingSkill()) return false;

        MorphData data = MorphManager.getClient(player.getUUID());
        if (!data.isMob() || data.isSilverfishBurrowed()) return false;

        float raw = VoxelShiftClient.getChargeProgress();
        float f = Mth.clamp((raw * raw + raw * 2.0F) / 3.0F, 0.0F, 1.0F);
        float side = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
        float ticks = VoxelShiftClient.getChargeTicks() + partialTick;

        if (stack.getItem() instanceof BowItem) {
            poseStack.translate(side * -0.2785682F, 0.18344387F, 0.15731531F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-13.935F));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 35.3F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * -9.785F));
            if (f > 0.1F) {
                float shake = Mth.sin((ticks - 0.1F) * 1.3F) * (f - 0.1F);
                poseStack.translate(0.0F, shake * 0.004F, 0.0F);
            }
            poseStack.translate(0.0F, 0.0F, f * 0.04F);
            poseStack.scale(1.0F, 1.0F, 1.0F + f * 0.2F);
            poseStack.mulPose(Axis.YN.rotationDegrees(side * 45.0F));
            return true;
        }
        if (stack.getItem() instanceof CrossbowItem) {
            poseStack.translate(side * -0.22F * f, -0.06F * f, 0.08F * f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-10.0F * f));
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 24.0F * f));
            if (f > 0.15F) {
                float shake = Mth.sin(ticks * 1.6F) * 0.004F * f;
                poseStack.translate(shake, shake * 0.8F, 0.0F);
            }
            return true;
        }
        if (stack.getItem() instanceof TridentItem) {
            poseStack.translate(side * -0.18F * f, 0.24F * f, 0.14F * f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-32.0F * f));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 16.0F * f));
            if (f > 0.2F) {
                float shake = Mth.sin(ticks * 1.8F) * 0.005F * f;
                poseStack.translate(shake, 0.0F, 0.0F);
            }
            return true;
        }

        poseStack.translate(0.0F, 0.08F * f, 0.06F * f);
        poseStack.mulPose(Axis.XP.rotationDegrees(-12.0F * f));
        if (f > 0.2F) {
            float shake = Mth.sin(ticks * 1.8F) * 0.004F * f;
            poseStack.translate(shake, shake, 0.0F);
        }
        return true;
    }

    public static void renderHeldItemMobArms(
            AbstractClientPlayer player,
            InteractionHand hand,
            ItemStack stack,
            HumanoidArm arm,
            float partialTick,
            float swingProgress,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc != null ? mc.level : null;
        if (player == null || level == null || stack == null || stack.isEmpty()) return;

        MorphData data = MorphManager.getClient(player.getUUID());
        if (!data.isMob() || data.isSilverfishBurrowed()) return;

        EntityType<?> type = data.resolveEntityType();
        if (data.isChimera() && data.resolveChimera() != null && data.resolveChimera().resolveArms() != null) {
            type = data.resolveChimera().resolveArms();
        }
        if (type == null) return;

        ChimeraPartRenderer.ResolvedModel rm = ChimeraPartRenderer.resolveModelAndTexture(type, level, player.getUUID());
        if (rm == null) return;

        boolean isBow = stack.getItem() instanceof BowItem;
        float drawCharge = isBow ? computeEffectiveBowDraw(player, hand, stack, partialTick) : 0.0F;
        float skillCharge = (hand == InteractionHand.MAIN_HAND && VoxelShiftClient.isChargingSkill())
                ? VoxelShiftClient.getChargeProgress() : 0.0F;
        float recoil = updateAndGetCastRecoil(player.getUUID(), data, Math.max(drawCharge, skillCharge));
        boolean isRight = arm != HumanoidArm.LEFT;
        float side = isRight ? 1.0F : -1.0F;
        float timeSec = (System.currentTimeMillis() % 1_000_000L) * 0.001F;
        float breath = Mth.sin(timeSec * 2.2F) * 0.008F;

        ModelPart mainLimb = findFirstPersonLimb(rm.model(), arm);
        if (mainLimb != null) {
            PartPose saved = mainLimb.storePose();
            try {
                mainLimb.resetPose();
                ChimeraPartRenderer.PartBounds bounds = ChimeraPartRenderer.computeCubeBounds(mainLimb);
                if (bounds.valid()) {
                    mainLimb.setPos(0.0F, 0.0F, 0.0F);
                    mainLimb.setRotation(0.0F, 0.0F, 0.0F);

                    float maxSpanPx = Math.max(4.0F, bounds.maxSpan());
                    float normScale = Mth.clamp(9.6F / maxSpanPx, 0.30F, 1.30F);
                    float scaleFeel = Mth.clamp((float) Math.pow(data.morphScale(), 0.12), 0.82F, 1.18F);
                    float finalScale = normScale * scaleFeel * 0.66F;

                    poseStack.pushPose();
                    if (isBow && drawCharge > 0.01F) {
                        poseStack.translate(side * 0.07F, -0.02F + breath, 0.05F + recoil * 0.06F);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F - recoil * 14.0F));
                        poseStack.mulPose(Axis.YP.rotationDegrees(side * -18.0F));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(side * -20.0F));
                    } else {
                        poseStack.translate(side * 0.11F, -0.07F + breath - recoil * 0.04F, 0.08F + recoil * 0.08F);
                        poseStack.mulPose(Axis.XP.rotationDegrees(-58.0F - recoil * 16.0F));
                        poseStack.mulPose(Axis.YP.rotationDegrees(side * -14.0F));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(side * -18.0F));
                    }
                    orientLimbAlongForearm(poseStack, bounds, side);
                    poseStack.scale(finalScale, finalScale, finalScale);
                    poseStack.translate(-bounds.centerX() / 16.0F, -bounds.centerY() / 16.0F, -bounds.centerZ() / 16.0F);

                    submitLimbWithGlow(mainLimb, type, rm, poseStack, collector, packedLight);
                    poseStack.popPose();
                }
            } catch (Throwable ignored) {
            } finally {
                mainLimb.loadPose(saved);
            }
        }

        if (isBow && drawCharge > 0.02F) {
            HumanoidArm drawArm = arm.getOpposite();
            ModelPart pullLimb = findFirstPersonLimb(rm.model(), drawArm);
            if (pullLimb != null) {
                PartPose saved = pullLimb.storePose();
                try {
                    pullLimb.resetPose();
                    ChimeraPartRenderer.PartBounds bounds = ChimeraPartRenderer.computeCubeBounds(pullLimb);
                    if (bounds.valid()) {
                        pullLimb.setPos(0.0F, 0.0F, 0.0F);
                        pullLimb.setRotation(0.0F, 0.0F, 0.0F);

                        float maxSpanPx = Math.max(4.0F, bounds.maxSpan());
                        float normScale = Mth.clamp(9.6F / maxSpanPx, 0.30F, 1.30F);
                        float finalScale = normScale * 0.60F;
                        float tremor = drawCharge > 0.65F ? Mth.sin(timeSec * 36.0F) * 0.004F * drawCharge : 0.0F;

                        poseStack.pushPose();
                        poseStack.translate(
                                side * (-0.20F + drawCharge * 0.06F) + tremor,
                                0.00F + drawCharge * 0.04F + tremor * 0.5F,
                                0.00F + drawCharge * 0.16F
                        );
                        poseStack.mulPose(Axis.XP.rotationDegrees(-68.0F - drawCharge * 10.0F));
                        poseStack.mulPose(Axis.YP.rotationDegrees(side * (38.0F - drawCharge * 12.0F)));
                        poseStack.mulPose(Axis.ZP.rotationDegrees(side * 24.0F));
                        orientLimbAlongForearm(poseStack, bounds, -side);
                        poseStack.scale(finalScale, finalScale, finalScale);
                        poseStack.translate(-bounds.centerX() / 16.0F, -bounds.centerY() / 16.0F, -bounds.centerZ() / 16.0F);

                        submitLimbWithGlow(pullLimb, type, rm, poseStack, collector, packedLight);
                        poseStack.popPose();
                    }
                } catch (Throwable ignored) {
                } finally {
                    pullLimb.loadPose(saved);
                }
            }
        }
    }

    private static void orientLimbAlongForearm(PoseStack poseStack, ChimeraPartRenderer.PartBounds bounds, float side) {
        if (bounds.sizeX() > bounds.sizeY() * 1.25F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 86.0F));
        } else if (bounds.sizeZ() > bounds.sizeY() * 1.25F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(82.0F));
        }
    }

    private static void submitLimbWithGlow(
            ModelPart limb,
            EntityType<?> type,
            ChimeraPartRenderer.ResolvedModel rm,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight
    ) {
        int light = ChimeraPartRenderer.isFullBrightCreature(type) ? ChimeraPartRenderer.FULL_BRIGHT_LIGHT : packedLight;
        RenderType rt = RenderTypes.entityCutout(rm.texture());
        collector.submitModelPart(limb, poseStack, rt, light, OverlayTexture.NO_OVERLAY, null);

        Identifier glow = ChimeraPartRenderer.resolveGlowOverlayTexture(type);
        if (glow != null) {
            collector.submitModelPart(limb, poseStack, RenderTypes.eyes(glow),
                    ChimeraPartRenderer.FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, null);
        }
    }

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

        float rawCharge = VoxelShiftClient.isChargingSkill() ? VoxelShiftClient.getChargeProgress() : 0.0F;
        float recoil = updateAndGetCastRecoil(player.getUUID(), data, rawCharge);
        float charge = getSmoothedCharge(player.getUUID());
        float timeSec = (System.currentTimeMillis() % 1_000_000L) * 0.001F;
        float idleSway = Mth.sin(timeSec * 2.1F) * 0.014F;
        float chargeShake = charge > 0.15F ? Mth.sin(timeSec * 34.0F) * 0.012F * charge : 0.0F;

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

            boolean isHeavyMob = type == EntityTypes.IRON_GOLEM || type == EntityTypes.WARDEN || type == EntityTypes.RAVAGER;
            float castThrustZ = -0.26F * recoil + 0.14F * charge;
            float castLiftY = 0.16F * recoil + 0.10F * charge + idleSway;

            poseStack.pushPose();

            poseStack.translate(
                    side * (swingX + 0.46F - charge * 0.10F - recoil * 0.14F) + chargeShake,
                    swingY - 0.34F + equipProgress * -0.6F + castLiftY + chargeShake * 0.6F,
                    swingZ - 0.72F + castThrustZ
            );
            poseStack.mulPose(Axis.YP.rotationDegrees(side * (42.0F + recoil * 18.0F - charge * 12.0F)));
            float sqSin = Mth.sin(swingProgress * swingProgress * Mth.PI);
            float rtSin = Mth.sin(sqrtSwing * Mth.PI);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * rtSin * 65.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * (sqSin * -20.0F + recoil * -16.0F)));
            poseStack.mulPose(Axis.XP.rotationDegrees(rtSin * -55.0F - recoil * (isHeavyMob ? 42.0F : 28.0F) + charge * 18.0F));

            float maxSpanPx = Math.max(4.0F, bounds.maxSpan());
            float normScale = Mth.clamp(11.5F / maxSpanPx, 0.34F, 1.65F);

            float scaleFeel = Mth.clamp((float) Math.pow(data.morphScale(), 0.14), 0.80F, 1.25F);
            float finalScale = normScale * scaleFeel * (1.0F + recoil * 0.08F);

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

            submitLimbWithGlow(limb, type, rm, poseStack, collector, packedLight);
            poseStack.popPose();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            limb.loadPose(saved);
        }
    }
}
