package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityTraitsMixin {
    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void voxelshift$fireImmune(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof PlayerEntity) {
            MorphData data = MorphManager.get((PlayerEntity) (Object) this);
            EntityType<?> t = data.resolveEntityType();
            if (t != null && MorphTraits.of(t).fireImmune) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void voxelshift$traitImmunity(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof PlayerEntity && source != null) {
            MorphData data = MorphManager.get((PlayerEntity) (Object) this);
            EntityType<?> t = data.resolveEntityType();
            if (t != null) {
                MorphTraits.Profile p = MorphTraits.of(t);
                if (p.fireImmune && source.isFire()) {
                    cir.setReturnValue(true);
                } else if (p.noFallDamage && source == DamageSource.FALL) {
                    cir.setReturnValue(true);
                }
            }
        }
    }
}
