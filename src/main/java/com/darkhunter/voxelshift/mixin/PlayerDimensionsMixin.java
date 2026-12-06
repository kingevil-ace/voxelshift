package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerDimensionsMixin {
    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void voxelshift$adaptDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Player player = (Player) (Object) this;
        MorphData data = MorphManager.get(player);
        if (!data.isDefaultHuman()) {
            EntityDimensions d = MorphManager.computeDimensions(player, data);
            if (d != null) cir.setReturnValue(d);
        }
    }

    @Inject(method = "getStandingEyeHeight", at = @At("HEAD"), cancellable = true)
    private void voxelshift$adaptEyeHeight(Pose pose, EntityDimensions size, CallbackInfoReturnable<Float> cir) {
        Player player = (Player) (Object) this;
        MorphData data = MorphManager.get(player);
        if (!data.isDefaultHuman()) {
            float eye = MorphManager.computeEyeHeight(data, size);
            if (eye > 0.0F) cir.setReturnValue(eye);
        }
    }
}
