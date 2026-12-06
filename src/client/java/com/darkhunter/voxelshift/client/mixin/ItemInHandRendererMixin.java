package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.render.FirstPersonMorphHandRenderer;
import com.darkhunter.voxelshift.client.render.FirstPersonSwarmRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Unique
    private ItemStack voxelshift$nockedArrow = null;

    @Shadow
    public abstract void renderItem(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext displayContext,
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    );

    @Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderSwarmHand(
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource.BufferSource buffer,
            LocalPlayer player,
            int packedLight,
            CallbackInfo ci
    ) {
        if (FirstPersonSwarmRenderer.handleFirstPersonHands(partialTick, poseStack, buffer, player, packedLight)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderCreatureFirstPersonArm(
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm,
            CallbackInfo ci
    ) {
        if (FirstPersonMorphHandRenderer.renderMorphFirstPersonArm(
                poseStack, buffer, packedLight, equipProgress, swingProgress, arm)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
            )
    )
    private void voxelshift$renderHeldItemMobArmsAndCharge(
            AbstractClientPlayer player,
            float partialTick,
            float pitch,
            InteractionHand hand,
            float swingProgress,
            ItemStack stack,
            float equipProgress,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            CallbackInfo ci
    ) {
        if (player == null || stack == null || stack.isEmpty()) return;
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();

        boolean appliedCharge = FirstPersonMorphHandRenderer.applySkillChargeItemTransform(
                player, hand, stack, arm, partialTick, poseStack);

        FirstPersonMorphHandRenderer.renderHeldItemMobArms(
                player, hand, stack, arm, partialTick, swingProgress, poseStack, buffer, packedLight);

        if (appliedCharge && stack.getItem() instanceof BowItem && VoxelShiftClient.isChargingSkill()) {
            float draw = FirstPersonMorphHandRenderer.computeEffectiveBowDraw(player, hand, stack, partialTick);
            if (draw > 0.05F) {
                float side = (arm == HumanoidArm.RIGHT) ? 1.0F : -1.0F;
                poseStack.pushPose();
                poseStack.translate(side * -0.03F, 0.02F, -0.05F + draw * 0.22F);
                poseStack.mulPose(Axis.XP.rotationDegrees(-54.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(side * -8.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * -38.0F));
                poseStack.scale(0.82F, 0.82F, 0.82F);
                boolean left = arm == HumanoidArm.LEFT;
                ItemDisplayContext ctx = left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
                if (this.voxelshift$nockedArrow == null) {
                    this.voxelshift$nockedArrow = new ItemStack(Items.ARROW);
                }
                this.renderItem(player, this.voxelshift$nockedArrow, ctx, left, poseStack, buffer, packedLight);
                poseStack.popPose();
            }
        }
    }
}
