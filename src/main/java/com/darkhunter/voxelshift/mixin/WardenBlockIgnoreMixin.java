package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Warden.class)
public abstract class WardenBlockIgnoreMixin {

    private boolean voxelshift$shouldWardenIgnore(Entity entity) {
        if (!(entity instanceof Player player)) return false;
        if (player.isCreative() || player.isSpectator()) return true;
        MorphData data = MorphManager.get(player);
        if (data.isBlock() || data.isSilverfishBurrowed()) return true;

        if (data.isMob() && data.resolveEntityType() == net.minecraft.world.entity.EntityTypes.WARDEN) {
            Warden self = (Warden) (Object) this;
            return !com.darkhunter.voxelshift.morph.MorphFactionEngine.hasProvoked(player, self);
        }
        return false;
    }

    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void voxelshift$wardenIgnoresBlock(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (voxelshift$shouldWardenIgnore(entity)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "increaseAngerAt(Lnet/minecraft/world/entity/Entity;IZ)V", at = @At("HEAD"), cancellable = true)
    private void voxelshift$wardenNoAngerAtBlock(Entity entity, int amount, boolean playListeningSound, CallbackInfo ci) {
        if (voxelshift$shouldWardenIgnore(entity)) {
            ci.cancel();
        }
    }

    @Inject(method = "setAttackTarget", at = @At("HEAD"), cancellable = true)
    private void voxelshift$wardenNoAttackTarget(LivingEntity target, CallbackInfo ci) {
        if (voxelshift$shouldWardenIgnore(target)) {
            ci.cancel();
        }
    }
}
