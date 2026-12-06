package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphFactionEngine;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(IronGolem.class)
public abstract class IronGolemFactionMixin {

    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true)
    private void voxelshift$ironGolemAttacksMonsterMorphs(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof Player player) {
            IronGolem self = (IronGolem) (Object) this;
            if (MorphFactionEngine.shouldMobProactivelyHuntPlayer(self, player)) {
                cir.setReturnValue(true);
            }
        }
    }
}
