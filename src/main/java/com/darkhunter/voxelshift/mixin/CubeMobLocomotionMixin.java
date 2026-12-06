package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import net.minecraft.world.entity.monster.Slime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Slime.class)
public abstract class CubeMobLocomotionMixin {

    @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
    private void voxelshift$suppressDisguisedCubeHop(CallbackInfo ci) {
        Slime self = (Slime) (Object) this;
        if (EntityDisguiseManager.shouldSuppressNativeHop(self)) {
            ci.cancel();
        }
    }

    @Inject(method = "doPlayJumpSound", at = @At("HEAD"), cancellable = true)
    private void voxelshift$suppressDisguisedCubeJumpSound(CallbackInfoReturnable<Boolean> cir) {
        Slime self = (Slime) (Object) this;
        if (EntityDisguiseManager.shouldSuppressNativeHop(self)) {
            cir.setReturnValue(false);
        }
    }
}
