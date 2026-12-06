package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityTraitsMixin {
    @Inject(method = "handleFallDamage", at = @At("HEAD"), cancellable = true)
    private void voxelshift$noFallDamage(float fallDistance, float damageMultiplier, CallbackInfo ci) {
        if ((Object) this instanceof PlayerEntity) {
            PlayerEntity p = (PlayerEntity) (Object) this;
            MorphData d = MorphManager.get(p);
            if (!d.isHuman() && MorphTraits.of(d.entityKey(), p.world).noFallDamage) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "damage", at = @At("HEAD"), cancellable = true)
    private void voxelshift$fireImmune(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof PlayerEntity && source != null && source.isFire()) {
            PlayerEntity p = (PlayerEntity) (Object) this;
            MorphData d = MorphManager.get(p);
            if (!d.isHuman() && MorphTraits.of(d.entityKey(), p.world).fireImmune) {
                cir.setReturnValue(false);
            }
        }
    }
}
