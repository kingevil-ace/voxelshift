package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityTraitsMixin {
    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void voxelshift$fireImmune(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player) {
            MorphData data = MorphManager.get((Player) (Object) this);
            EntityType<?> t = data.resolveEntityType();
            if (t != null && MorphTraits.of(t).fireImmune) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void voxelshift$traitImmunity(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player && source != null) {
            MorphData data = MorphManager.get((Player) (Object) this);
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
