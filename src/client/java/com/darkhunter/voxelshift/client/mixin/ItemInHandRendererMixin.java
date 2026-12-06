package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.render.FirstPersonMorphHandRenderer;
import com.darkhunter.voxelshift.client.render.FirstPersonSwarmRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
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
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight
    );

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderSwarmHand(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            LocalPlayer player,
            int packedLight,
            CallbackInfo ci
    ) {
        if (FirstPersonSwarmRenderer.handleFirstPersonHands(partialTick, poseStack, collector, player, packedLight)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderPlayerArm", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderCreatureFirstPersonArm(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float equipProgress,
            float swingProgress,
            HumanoidArm arm,
            CallbackInfo ci
    ) {
        if (FirstPersonMorphHandRenderer.renderMorphFirstPersonArm(
                poseStack, collector, packedLight, equipProgress, swingProgress, arm)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "submitArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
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
            SubmitNodeCollector collector,
            int packedLight,
            CallbackInfo ci
    ) {
        if (player == null || stack == null || stack.isEmpty()) return;
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();

        boolean appliedCharge = FirstPersonMorphHandRenderer.applySkillChargeItemTransform(
                player, hand, stack, arm, partialTick, poseStack);

        FirstPersonMorphHandRenderer.renderHeldItemMobArms(
                player, hand, stack, arm, partialTick, swingProgress, poseStack, collector, packedLight);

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
                ItemDisplayContext ctx = arm == HumanoidArm.RIGHT
                        ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                        : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
                if (this.voxelshift$nockedArrow == null) {
                    this.voxelshift$nockedArrow = new ItemStack(Items.ARROW);
                }
                this.renderItem(player, this.voxelshift$nockedArrow, ctx, poseStack, collector, packedLight);
                poseStack.popPose();
            }
        }
    }
}
