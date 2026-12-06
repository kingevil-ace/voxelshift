package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.BoundWeaponManager;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerBoundWeaponMixin {

    @Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true)
    private void voxelshift$infiniteBoundAmmo(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
        if (weapon == null || weapon.isEmpty()) return;
        Player self = (Player) (Object) this;
        boolean bound = BoundWeaponManager.isBoundWeapon(weapon);
        if (!bound) {
            MorphData cur = MorphManager.get(self);
            bound = cur.hasGameplayMob()
                    && (weapon.getItem() instanceof BowItem || weapon.getItem() instanceof CrossbowItem)
                    && MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.INFINITE_AMMO);
        }
        if (bound && (weapon.getItem() instanceof BowItem || weapon.getItem() instanceof CrossbowItem)) {
            cir.setReturnValue(new ItemStack(Items.ARROW));
        }
    }

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void voxelshift$blockDropBoundWeapon(ItemStack stack, boolean randomly, CallbackInfoReturnable<ItemEntity> cir) {
        if (BoundWeaponManager.isBoundWeapon(stack)) {
            Player self = (Player) (Object) this;
            if (!self.level().isClientSide()) {
                self.getInventory().add(stack.copy());
            }
            cir.setReturnValue(null);
        }
    }
}
