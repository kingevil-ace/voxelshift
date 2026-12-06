package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.MorphRenderStateAccess;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL")
    )
    private void voxelshift$extractMorphState(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (avatar != null && avatar.isPassenger()
                && avatar.getVehicle() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon) {
            float dragonYaw = dragon.flightHistory.get(7, partialTick).yRot();
            float forwardYaw = net.minecraft.util.Mth.wrapDegrees(dragonYaw + 180.0F);
            float headYaw = net.minecraft.util.Mth.rotLerp(partialTick, avatar.yHeadRotO, avatar.yHeadRot);
            state.bodyRot = forwardYaw;
            state.yRot = net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(headYaw - forwardYaw), -75.0F, 75.0F);
        }
        MorphEntityRenderHandler.extractMorphState(avatar, state, partialTick);
        if (MorphEntityRenderHandler.studioPreviewOverride != null
                || com.darkhunter.voxelshift.client.render.ChimeraPartRenderer.labPreviewOverride != null) {
            return;
        }

        MorphData data = MorphManager.getClient(avatar.getUUID());
        var localDisg = com.darkhunter.voxelshift.morph.EntityDisguiseManager.getClient(avatar.getUUID());
        if (localDisg != null && localDisg.kind() == com.darkhunter.voxelshift.morph.EntityDisguiseData.Kind.PLAYER) {
            PlayerSkin swappedSkin = PlayerDisguiseSkinCache.resolveSkin(localDisg.playerName());
            if (swappedSkin != null) {
                state.skin = swappedSkin;
            }
            if (state.nameTag != null) {
                state.nameTag = Component.literal(localDisg.playerName());
            }
        }
        if (data.isPlayerDisguise()) {
            PlayerSkin targetSkin = PlayerDisguiseSkinCache.resolveSkin(data.playerName());
            if (targetSkin != null) {
                state.skin = targetSkin;
            }
            if (state.nameTag != null) {
                state.nameTag = Component.literal(data.playerName());
            }
        }
        if (data.hasCustomScale()) {
            state.scale = data.morphScale();
            float[] smoothWalk = MorphEntityRenderHandler.computeSmoothAvatarWalk(avatar, data, partialTick);
            state.walkAnimationPos = smoothWalk[0];
            state.walkAnimationSpeed = smoothWalk[1];
        }
    }

    @Inject(
            method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/world/phys/Vec3;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void voxelshift$zeroDisguisedRenderOffset(AvatarRenderState state, CallbackInfoReturnable<Vec3> cir) {
        MorphData data = ((MorphRenderStateAccess) state).voxelshift$getMorphData();
        if (data != null && !data.isHuman() && !data.isPlayerDisguise()) {
            cir.setReturnValue(Vec3.ZERO);
        }
    }

    @ModifyVariable(method = "renderRightHand", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Identifier voxelshift$swapFirstPersonRightSkin(Identifier original) {
        return voxelshift$resolveDisguisedHandSkin(original);
    }

    @ModifyVariable(method = "renderLeftHand", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Identifier voxelshift$swapFirstPersonLeftSkin(Identifier original) {
        return voxelshift$resolveDisguisedHandSkin(original);
    }

    private static Identifier voxelshift$resolveDisguisedHandSkin(Identifier original) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null) {
            MorphData data = MorphManager.getClient(mc.player.getUUID());
            if (data.isPlayerDisguise()) {
                PlayerSkin sk = PlayerDisguiseSkinCache.resolveSkin(data.playerName());
                if (sk != null) {
                    return sk.body().texturePath();
                }
            }
        }
        return original;
    }

    @Inject(
            method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void voxelshift$hideDisguisedNametag(Avatar avatar, double distanceSq, CallbackInfoReturnable<Boolean> cir) {
        if (avatar != null) {
            MorphData data = MorphManager.getClient(avatar.getUUID());
            if (data.isBlock() || data.isMob()) {
                cir.setReturnValue(false);
            }
        }
    }
}
