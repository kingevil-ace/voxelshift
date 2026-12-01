package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphFactionEngine;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobStealthMixin {

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void voxelshift$suppressAiWhenSteered(CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        if (UniversalMountManager.isControlledMount(self)) {
            ci.cancel();
        }
    }

    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void voxelshift$filterDisguisedTarget(LivingEntity target, CallbackInfo ci) {
        if (!(target instanceof Player player)) return;
        Mob self = (Mob) (Object) this;
        if (MorphFactionEngine.shouldMobIgnorePlayer(self, player)) {
            ci.cancel();
        }
    }

    @Inject(method = "asValidTarget", at = @At("HEAD"), cancellable = true)
    private void voxelshift$blockNotValidMobTarget(LivingEntity target, CallbackInfoReturnable<LivingEntity> cir) {
        if (target instanceof Player player) {
            Mob self = (Mob) (Object) this;
            if (MorphFactionEngine.shouldMobIgnorePlayer(self, player)) {
                cir.setReturnValue(null);
            }
        }
    }

    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
    private void voxelshift$mobCannotAttackBlock(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof Player player) {
            Mob self = (Mob) (Object) this;
            if (MorphFactionEngine.shouldMobIgnorePlayer(self, player)) {
                cir.setReturnValue(false);
            }
        }
    }
}
