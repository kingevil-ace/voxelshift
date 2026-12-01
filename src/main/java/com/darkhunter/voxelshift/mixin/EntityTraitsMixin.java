package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import com.darkhunter.voxelshift.morph.SwarmForm;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityTraitsMixin {

    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void voxelshift$fireImmune(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if ((data.isBlock() && !data.hasPossessedHost())
                    || (data.mode() == MorphMode.SWARM && SwarmForm.fromMorphData(data) == SwarmForm.LAVA_RAFT)
                    || MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.FIRE_IMMUNE)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "displayFireAnimation", at = @At("HEAD"), cancellable = true)
    private void voxelshift$noFireOverlay(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if ((data.isBlock() && !data.hasPossessedHost())
                    || (data.mode() == MorphMode.SWARM && SwarmForm.fromMorphData(data) == SwarmForm.LAVA_RAFT)
                    || MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.FIRE_IMMUNE)) {
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "setRemainingFireTicks", at = @At("HEAD"), cancellable = true)
    private void voxelshift$preventFireTicks(int ticks, CallbackInfo ci) {
        if (ticks > 0 && (Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if ((data.isBlock() && !data.hasPossessedHost())
                    || (data.mode() == MorphMode.SWARM && SwarmForm.fromMorphData(data) == SwarmForm.LAVA_RAFT)
                    || MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.FIRE_IMMUNE)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "isInvulnerableToBase", at = @At("HEAD"), cancellable = true)
    private void voxelshift$invulnerableBase(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (voxelshift$checkPassiveInvulnerability(source)) {
            cir.setReturnValue(true);
        }
    }

    private boolean voxelshift$checkPassiveInvulnerability(DamageSource source) {
        if (source == null || !((Object) this instanceof Player player)) return false;
        MorphData data = MorphManager.get(player);

        if (data.isBlock() && !data.hasPossessedHost()) {
            if (source.getEntity() instanceof Player) {
                return false;
            }
            if (source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL)) {
                return false;
            }
            return true;
        }

        if (data.mode() == MorphMode.SWARM) {
            if (SwarmForm.fromMorphData(data) == SwarmForm.LAVA_RAFT
                    && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.LAVA) || source.is(DamageTypes.HOT_FLOOR))) {
                return true;
            }
            return false;
        }

        if (!data.hasGameplayMob()) return false;
        if (data.isSilverfishBurrowed() && source.is(DamageTypes.IN_WALL)) {
            return true;
        }
        if (MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.FIRE_IMMUNE)
                && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.LAVA) || source.is(DamageTypes.HOT_FLOOR) || source.is(DamageTypes.CAMPFIRE))) {
            return true;
        }
        if (MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.FREEZE_IMMUNE) && source.is(DamageTypeTags.IS_FREEZING)) {
            return true;
        }
        if (MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.NO_FALL_DAMAGE) && source.is(DamageTypeTags.IS_FALL)) {
            return true;
        }
        return MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.BERRY_IMMUNE) && source.is(DamageTypes.SWEET_BERRY_BUSH);
    }

    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
    private void voxelshift$blockHumanRidingExoticMounts(Entity vehicle, boolean force, boolean sendEvents, CallbackInfoReturnable<Boolean> cir) {
        if (vehicle != null && (Object) this instanceof Player player) {
            if (UniversalMountManager.isAuthorizedMount(player.getUUID(), vehicle.getUUID())) {
                return;
            }
            MorphData data = MorphManager.get(player);
            if (data.isHuman() && MorphPackRegistry.isHumanForbiddenMount(vehicle)) {
                if (player instanceof ServerPlayer sp) {
                    sp.sendOverlayMessage(Component.literal("§c🚫 Normal humans cannot ride " + vehicle.getName().getString() + "!"));
                }
                cir.setReturnValue(false);
            }
        }
    }

    @Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
    private void voxelshift$preventBlockHideSuffocation(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player) {
            MorphData data = MorphManager.get(player);
            if (data.isSilverfishBurrowed()) {
                cir.setReturnValue(false);
                return;
            }
            if (PixelHoleNavigator.canPhasePixelHoles(player)) {
                var eyePos = net.minecraft.core.BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
                if (PixelHoleNavigator.hasPixelHoles(player.level().getBlockState(eyePos), player.level(), eyePos)) {
                    cir.setReturnValue(false);
                    return;
                }
            }
            if (data.isBlock() && data.gridSnapped()) {
                if (!player.level().getBlockState(player.blockPosition()).isSuffocating(player.level(), player.blockPosition())) {
                    cir.setReturnValue(false);
                }
            }
        }
    }

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void voxelshift$ignoreWebAndBerrySlow(BlockState state, Vec3 multiplier, CallbackInfo ci) {
        if ((Object) this instanceof Player player) {
            if (MorphManager.isClientPhysicsSuppressed(player)) return;
            MorphData data = MorphManager.get(player);
            if (data.mode() == MorphMode.SWARM
                    && (state.is(Blocks.COBWEB) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.POWDER_SNOW))) {
                ci.cancel();
                return;
            }
            if (!data.hasGameplayMob()) return;
            if (state.is(Blocks.COBWEB) && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.NO_WEB_SLOW)) {
                ci.cancel();
            } else if (state.is(Blocks.SWEET_BERRY_BUSH) && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.BERRY_IMMUNE)) {
                ci.cancel();
            } else if (state.is(Blocks.POWDER_SNOW) && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.POWDER_SNOW_WALK)) {
                ci.cancel();
            }
        }
    }

    @WrapOperation(
            method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;canSerialize()Z")
    )
    private boolean voxelshift$allowRidingMorphedPlayers(
            EntityType<?> vehicleType,
            Operation<Boolean> original,
            Entity vehicle,
            boolean force,
            boolean sendEvents
    ) {
        if (vehicle instanceof Player mount) {
            if (MorphInteractionManager.isRideableMorph(MorphManager.get(mount))) {
                return true;
            }
            if ((Object) this instanceof Player rider && UniversalMountManager.isAuthorizedMount(rider.getUUID(), mount.getUUID())) {
                return true;
            }
        }
        return original.call(vehicleType);
    }

    @Inject(method = "canAddPassenger", at = @At("HEAD"), cancellable = true)
    private void voxelshift$allowMorphedPlayerPassengers(Entity passenger, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (passenger != null && passenger != self && passenger instanceof Player rider
                && UniversalMountManager.isAuthorizedMount(rider.getUUID(), self.getUUID())) {
            cir.setReturnValue(self.getPassengers().isEmpty());
            return;
        }
        if (self instanceof Player mount && passenger != mount) {
            MorphData data = MorphManager.get(mount);
            int maxSeats = MorphInteractionManager.maxPassengerSeats(data);
            if (maxSeats > 0) {
                cir.setReturnValue(mount.getPassengers().size() < maxSeats);
            }
        }
    }

    @Inject(method = "getPassengerAttachmentPoint", at = @At("HEAD"), cancellable = true)
    private void voxelshift$morphedPassengerSeat(
            Entity passenger,
            EntityDimensions dimensions,
            float scaleFactor,
            CallbackInfoReturnable<Vec3> cir
    ) {
        if ((Object) this instanceof Player mount) {
            MorphData data = MorphManager.get(mount);
            if (MorphInteractionManager.isRideableMorph(data)) {
                cir.setReturnValue(MorphInteractionManager.computePassengerSeatOffset(mount, data, dimensions, passenger));
                return;
            }
            if (passenger instanceof Player rider && UniversalMountManager.isAuthorizedMount(rider.getUUID(), mount.getUUID())) {
                cir.setReturnValue(new Vec3(0.0, dimensions.height() * 0.94, 0.0));
            }
        }
    }

    @Inject(method = "removePassenger", at = @At("TAIL"))
    private void voxelshift$syncDismountPacket(Entity passenger, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer mount) {
            MorphInteractionManager.broadcastPassengers(mount);
        }
    }
}
