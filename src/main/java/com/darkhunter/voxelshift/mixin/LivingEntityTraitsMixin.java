package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseHolder;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.SwarmForm;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityTraitsMixin implements EntityDisguiseHolder {

    @Unique
    private EntityDisguiseData voxelshift$savedDisguise = EntityDisguiseData.NONE;

    @Override
    public EntityDisguiseData voxelshift$getSavedDisguise() {
        return voxelshift$savedDisguise;
    }

    @Override
    public void voxelshift$setSavedDisguise(EntityDisguiseData data) {
        this.voxelshift$savedDisguise = (data == null) ? EntityDisguiseData.NONE : data;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void voxelshift$saveEntityDisguise(CompoundTag output, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player || self.level().isClientSide()) return;
        EntityDisguiseData d = EntityDisguiseManager.getServer(self.getUUID());
        if (d == null || !d.isActive()) {
            d = this.voxelshift$savedDisguise;
        }
        if (d != null && d.isActive()) {
            String wire = d.encodeWire();
            if (!wire.isEmpty()) {
                output.putString("VoxelShiftDisguise", wire);
            }
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void voxelshift$loadEntityDisguise(CompoundTag input, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player) return;
        String wire = input.contains("VoxelShiftDisguise") ? input.getString("VoxelShiftDisguise") : "";
        if (!wire.isEmpty()) {
            EntityDisguiseData restored = EntityDisguiseData.decodeWire(wire);
            if (restored.isActive()) {
                this.voxelshift$savedDisguise = restored;
                if (self.level() != null && !self.level().isClientSide()) {
                    EntityDisguiseManager.restoreFromNbt(self, restored);
                }
            }
        }
    }

    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void voxelshift$spiderAndBlockWallClimb(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (com.darkhunter.voxelshift.morph.LivingBlockEngine.isInsideOtherWaterMorph(self)) {
            cir.setReturnValue(true);
            return;
        }
        if (self instanceof Player player) {
            if (MorphManager.isClientPhysicsSuppressed(player)) return;
            MorphData data = MorphManager.get(player);
            boolean canClimbWalls = data.isBlock()
                    || data.mode() == MorphMode.SWARM
                    || MorphPackRegistry.hasLocomotionTrait(data, MobProfile.Trait.WALL_CLIMB);
            if (canClimbWalls && com.darkhunter.voxelshift.morph.SwarmAdaptationEngine.isTouchingClimbableWall(player)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void voxelshift$striderWalkOnLava(FluidState fluidState, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            if (MorphManager.isClientPhysicsSuppressed(player)) return;
            MorphData data = MorphManager.get(player);
            if (fluidState.is(FluidTags.WATER)) {
                if (data.mode() == MorphMode.SWARM
                        && com.darkhunter.voxelshift.morph.SwarmAdaptationEngine.resolveEffectiveForm(player, data) == SwarmForm.BOAT) {
                    cir.setReturnValue(true);
                    return;
                }
            }
            if (fluidState.is(FluidTags.LAVA)) {
                if (data.mode() == MorphMode.SWARM
                        && com.darkhunter.voxelshift.morph.SwarmAdaptationEngine.resolveEffectiveForm(player, data) == SwarmForm.LAVA_RAFT) {
                    cir.setReturnValue(true);
                    return;
                }
                if (MorphPackRegistry.hasLocomotionTrait(data, MobProfile.Trait.WALK_ON_LAVA)) {
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "canBreatheUnderwater", at = @At("HEAD"), cancellable = true)
    private void voxelshift$waterBreathing(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if ((data.isBlock() && !data.hasPossessedHost()) || data.mode() == MorphMode.SWARM) {
                cir.setReturnValue(true);
                return;
            }
            if (data.hasGameplayMob()) {
                MobProfile p = MobProfileRegistry.get(data.resolveGameplayEntityType());
                if (p.respiration.canBreatheUnderwater()) {
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "isInvertedHealAndHarm", at = @At("HEAD"), cancellable = true)
    private void voxelshift$undeadInvertHealHarm(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if (MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.UNDEAD_HEAL_INVERT)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
    private void voxelshift$freezeImmunity(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if ((data.isBlock() && !data.hasPossessedHost()) || MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.FREEZE_IMMUNE)) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void voxelshift$effectImmunities(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && effect != null) {
            MorphData data = MorphManager.get(player);
            if (data.isBlock() && !data.hasPossessedHost()) {
                if (effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                    cir.setReturnValue(false);
                }
                return;
            }
            if (!data.hasGameplayMob()) return;
            MobProfile p = MobProfileRegistry.get(data.resolveGameplayEntityType());
            if (p.has(MobProfile.Trait.EFFECT_IMMUNE_BOSS) && effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                cir.setReturnValue(false);
                return;
            }
            if (effect.getEffect() == MobEffects.POISON && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.POISON_IMMUNE)) {
                cir.setReturnValue(false);
            } else if (effect.getEffect() == MobEffects.WITHER && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.WITHER_IMMUNE)) {
                cir.setReturnValue(false);
            } else if (effect.getEffect() == MobEffects.DARKNESS && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.DARKNESS_IMMUNE)) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void voxelshift$mobsNeverAttackDisguisedBlocks(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof Player) && target instanceof Player player) {
            if ((Object) this instanceof net.minecraft.world.entity.Mob mob) {
                if (com.darkhunter.voxelshift.morph.MorphFactionEngine.shouldMobIgnorePlayer(mob, player)) {
                    cir.setReturnValue(false);
                } else if (mob instanceof net.minecraft.world.entity.animal.IronGolem
                        && com.darkhunter.voxelshift.morph.MorphFactionEngine.shouldMobProactivelyHuntPlayer(mob, player)) {
                    cir.setReturnValue(true);
                }
                return;
            }
            if (player.isCreative() || player.isSpectator()) {
                cir.setReturnValue(false);
                return;
            }
            MorphData data = MorphManager.get(player);
            if (data.isBlock() || data.isSilverfishBurrowed()) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "getDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;", at = @At("HEAD"), cancellable = true)
    private void voxelshift$disguisedMobDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player)) {
            EntityDisguiseData disguise = EntityDisguiseManager.get(self);
            if (disguise != null && disguise.altersHitbox()) {
                EntityDimensions dims = disguise.computeDimensions(pose);
                if (dims != null) {
                    cir.setReturnValue(dims);
                }
            }
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void voxelshift$suppressDisguisedHopperJump(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player) && EntityDisguiseManager.shouldSuppressNativeHop(self)) {
            ci.cancel();
        }
    }

    @Inject(method = "setLastHurtByMob", at = @At("HEAD"), cancellable = true)
    private void voxelshift$noMobRetaliationOnCreativeOrBlock(LivingEntity attacker, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!((Object) this instanceof Player) && attacker instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) {
                ci.cancel();
                return;
            }
            MorphData data = MorphManager.get(player);
            if (data.isBlock() || data.isSilverfishBurrowed()) {
                ci.cancel();
            }
        }
    }
}
