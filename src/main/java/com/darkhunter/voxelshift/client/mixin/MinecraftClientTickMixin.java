package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientTickMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void voxelshift$clientTick(CallbackInfo ci) {
        VoxelShiftClient.onClientTick((MinecraftClient) (Object) this);
    }
}
