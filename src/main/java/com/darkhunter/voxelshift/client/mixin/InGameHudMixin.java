package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void voxelshift$renderHud(float tickDelta, CallbackInfo ci) {
        VoxelShiftClient.renderHud();
    }
}
