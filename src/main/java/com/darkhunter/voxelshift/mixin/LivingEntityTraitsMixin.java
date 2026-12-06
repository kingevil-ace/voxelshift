package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityTraitsMixin {
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void voxelshift$spiderClimb(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) (Object) this;
            if (player.horizontalCollision) {
                EntityType<?> t = MorphManager.get(player).resolveEntityType();
                if (t != null && MorphTraits.of(t).wallClimb) {
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "canBreatheUnderwater", at = @At("HEAD"), cancellable = true)
    private void voxelshift$waterBreath(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof PlayerEntity) {
            EntityType<?> t = MorphManager.get((PlayerEntity) (Object) this).resolveEntityType();
            if (t != null && MorphTraits.of(t).waterBreathing) {
                cir.setReturnValue(true);
            }
        }
    }
}
