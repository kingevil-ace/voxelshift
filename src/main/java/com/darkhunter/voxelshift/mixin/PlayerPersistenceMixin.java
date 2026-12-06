package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobTraitEngine;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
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
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerPersistenceMixin {

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void voxelshift$saveMorph(CompoundTag output, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) return;
        MorphData data = MorphManager.get(self.getUUID(), false);
        if (data.isDefaultHuman()) return;

        CompoundTag tag = new CompoundTag();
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
        output.put("VoxelShiftMorph", tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void voxelshift$loadMorph(CompoundTag input, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().isClientSide()) return;
        if (input.contains("VoxelShiftMorph", Tag.TAG_COMPOUND)) {
            CompoundTag tag = input.getCompound("VoxelShiftMorph");
            MorphMode mode = MorphMode.byId(tag.getInt("Mode"));
            BlockState state = Block.stateById(tag.getInt("BlockStateId"));
            String entStr = tag.getString("EntityType");
            ResourceLocation entId = entStr.isEmpty() ? null : ResourceLocation.tryParse(entStr);
            String packId = tag.getString("PackId");
            String playerName = tag.getString("DisguisePlayer");
            String chimeraSpec = tag.getString("ChimeraSpec");
            float scale = tag.contains("MorphScale") ? tag.getFloat("MorphScale") : 1.0F;
            MorphData loaded = new MorphData(
                    mode, state, entId,
                    tag.getBoolean("RotLocked"),
                    tag.getFloat("LockedYaw"),
                    tag.getBoolean("GridSnapped"),
                    tag.getDouble("SnapX"),
                    tag.getDouble("SnapY"),
                    tag.getDouble("SnapZ"),
                    tag.getInt("Variant"),
                    tag.getBoolean("SpecialToggle"),
                    0, 0, 1, packId, playerName, scale, chimeraSpec, 0, 0, 0
            );
            MorphManager.setRawServerState(self.getUUID(), loaded);
        }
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

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void voxelshift$cancelBlockedHit(DamageSource source, float amount,
                                             CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer sp && amount > 0.0F && !sp.isCreative() && !sp.isSpectator()) {
            if (MobTraitEngine.tryNegateIncomingHit(sp, source)) {
                cir.setReturnValue(false);
            }
        }
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, index = 2)
    private float voxelshift$modifyIncomingDamage(float amount, DamageSource source) {
        if ((Object) this instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()) {
            return MobTraitEngine.onPlayerDamaged(sp, source, amount);
        }
        return amount;
    }
}
