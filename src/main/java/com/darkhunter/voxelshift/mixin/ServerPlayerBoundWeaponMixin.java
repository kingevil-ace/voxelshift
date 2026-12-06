package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.BoundWeaponManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerBoundWeaponMixin {

    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void voxelshift$cancelKeyDropBound(boolean all, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (BoundWeaponManager.isBoundWeapon(self.getMainHandItem())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void voxelshift$cancelDropBoundStack(ItemStack stack, boolean randomly, boolean setThrower, CallbackInfoReturnable<ItemEntity> cir) {
        if (BoundWeaponManager.isBoundWeapon(stack)) {
            ServerPlayer self = (ServerPlayer) (Object) this;
            self.getInventory().add(stack.copy());
            cir.setReturnValue(null);
        }
    }
}
