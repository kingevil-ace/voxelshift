package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.render.FirstPersonMorphHandRenderer;
import com.darkhunter.voxelshift.client.render.FirstPersonSwarmRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
    private void voxelshift$renderSwarmHand(
            float partialTick,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerRenderState playerState,
            FirstPersonHandsAndItemsRenderState handState,
            CallbackInfo ci
    ) {
        LocalPlayer player = Minecraft.getInstance().player;
        int packedLight = player != null
                ? Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(player, partialTick)
                : 0x00F000F0;
        if (player != null && FirstPersonSwarmRenderer.handleFirstPersonHands(partialTick, poseStack, collector, player, packedLight)) {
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
            PlayerRenderState playerState,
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
                    target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"
            )
    )
    private void voxelshift$renderHeldItemMobArmsAndCharge(
            PlayerRenderState playerState,
            FirstPersonHandsAndItemsRenderState handState,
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
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || stack == null || stack.isEmpty()) return;
        boolean mainHand = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();

        FirstPersonMorphHandRenderer.applySkillChargeItemTransform(
                player, hand, stack, arm, partialTick, poseStack);
        FirstPersonMorphHandRenderer.renderHeldItemMobArms(
                player, hand, stack, arm, partialTick, swingProgress, poseStack, collector, packedLight);
    }
}
