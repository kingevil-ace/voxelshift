package com.darkhunter.voxelshift.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public abstract class PlayerEyeHeightMixin {
    @Inject(method = "getEyeHeight", at = @At("HEAD"), cancellable = true)
    private void voxelshift$adaptEyeHeight(CallbackInfoReturnable<Float> cir) {
        PlayerEntity p = (PlayerEntity) (Object) this;
        MorphData d = MorphManager.get(p);
        if (!d.isDefaultHuman()) {
            float fh = Math.max(0.15F, p.height);
            cir.setReturnValue(MathHelper.clamp(fh * 0.85F, 0.08F, Math.max(0.08F, fh - 0.06F)));
        }
    }
}
