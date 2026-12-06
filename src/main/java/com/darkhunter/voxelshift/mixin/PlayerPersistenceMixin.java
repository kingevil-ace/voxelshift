package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobTraitEngine;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerPersistenceMixin {

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void voxelshift$saveMorph(ValueOutput output, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) return;
        MorphData data = MorphManager.get(self.getUUID(), false);
        if (data.isDefaultHuman()) return;

        ValueOutput tag = output.child("VoxelShiftMorph");
        tag.putInt("Mode", data.mode().id);
        tag.putInt("BlockStateId", Block.getId(data.blockState()));
        if (data.entityTypeId() != null) {
            tag.putString("EntityType", data.entityTypeId().toString());
        }
        if (data.isPack()) {
            tag.putString("PackId", data.packId());
        }
        if (data.isPlayerDisguise()) {
            tag.putString("DisguisePlayer", data.playerName());
        }
        if (data.isChimera()) {
            tag.putString("ChimeraSpec", data.chimeraSpec());
        }
        tag.putFloat("MorphScale", data.morphScale());
        tag.putBoolean("RotLocked", data.rotationLocked());
        tag.putFloat("LockedYaw", data.lockedYaw());
        tag.putBoolean("GridSnapped", data.gridSnapped());
        tag.putDouble("SnapX", data.snapX());
        tag.putDouble("SnapY", data.snapY());
        tag.putDouble("SnapZ", data.snapZ());
        tag.putInt("Variant", data.variantIndex());
        tag.putBoolean("SpecialToggle", data.specialToggle());
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void voxelshift$loadMorph(ValueInput input, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) return;
        input.child("VoxelShiftMorph").ifPresent(tag -> {
            MorphMode mode = MorphMode.byId(tag.getIntOr("Mode", 0));
            BlockState state = Block.stateById(tag.getIntOr("BlockStateId", 0));
            String entStr = tag.getStringOr("EntityType", "");
            Identifier entId = entStr.isEmpty() ? null : Identifier.tryParse(entStr);
            String packId = tag.getStringOr("PackId", "");
            String playerName = tag.getStringOr("DisguisePlayer", "");
            String chimeraSpec = tag.getStringOr("ChimeraSpec", "");
            float scale = tag.getFloatOr("MorphScale", 1.0F);
            MorphData loaded = new MorphData(
                    mode, state, entId,
                    tag.getBooleanOr("RotLocked", false),
                    tag.getFloatOr("LockedYaw", 0.0F),
                    tag.getBooleanOr("GridSnapped", false),
                    tag.getDoubleOr("SnapX", 0.0),
                    tag.getDoubleOr("SnapY", 0.0),
                    tag.getDoubleOr("SnapZ", 0.0),
                    tag.getIntOr("Variant", 0),
                    tag.getBooleanOr("SpecialToggle", false),
                    0, 0, 1, packId, playerName, scale, chimeraSpec, 0, 0, 0
            );
            MorphManager.setRawServerState(self.getUUID(), loaded);
        });
    }

    @Inject(method = "getProjectile", at = @At("RETURN"), cancellable = true)
    private void voxelshift$infiniteMobAmmo(ItemStack weaponStack, CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty()) return;
        if (weaponStack == null || weaponStack.isEmpty()) return;
        if (!(weaponStack.getItem() instanceof BowItem) && !(weaponStack.getItem() instanceof CrossbowItem)) return;

        Player self = (Player) (Object) this;
        MorphData data = MorphManager.get(self);
        if (MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.INFINITE_AMMO)) {
            cir.setReturnValue(new ItemStack(Items.ARROW));
        }
    }

    @Inject(method = "isPushedByFluid", at = @At("HEAD"), cancellable = true)
    private void voxelshift$blockNotPushedByFluid(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        MorphData d = MorphManager.get(self);
        if (d.isBlock() && !d.hasPossessedHost()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "attack", at = @At("TAIL"))
    private void voxelshift$onAttack(Entity target, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer sp) {
            com.darkhunter.voxelshift.morph.MorphFactionEngine.markProvoked(sp, target);
            MobTraitEngine.onPlayerAttackTarget(sp, target);
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void voxelshift$cancelBlockedHit(ServerLevel level, DamageSource source, float amount,
                                             CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer sp && amount > 0.0F && !sp.isCreative() && !sp.isSpectator()) {
            if (MobTraitEngine.tryNegateIncomingHit(sp, source)) {
                cir.setReturnValue(false);
            }
        }
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, index = 3)
    private float voxelshift$modifyIncomingDamage(float amount, ServerLevel level, DamageSource source) {
        if ((Object) this instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()) {
            return MobTraitEngine.onPlayerDamaged(sp, source, amount);
        }
        return amount;
    }
}
