package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Boat.class)
public abstract class BoatMixin {

    @Shadow
    private double waterLevel;

    @Inject(method = "checkInWater", at = @At("RETURN"), cancellable = true)
    private void voxelshift$floatOnWaterMorph(CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) return;
        Boat self = (Boat) (Object) this;
        double surfaceY = LivingBlockEngine.findWaterMorphSurfaceAt(self.level(), self.getBoundingBox());
        if (!Double.isNaN(surfaceY)) {
            this.waterLevel = Math.max(this.waterLevel, surfaceY);
            cir.setReturnValue(true);
        }
    }
}
