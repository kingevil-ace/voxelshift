package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.ThirdPersonCameraController;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererInvoker {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private boolean panoramicMode;

    @Invoker("loadEffect")
    public abstract void voxelshift$loadEffect(ResourceLocation postEffectId);

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void voxelshift$customThirdPersonFov(Camera camera, float partialTick, boolean useFOVSetting, CallbackInfoReturnable<Double> cir) {
        if (!useFOVSetting || camera == null || !camera.isDetached() || this.panoramicMode) return;
        if (VoxelShiftConfig.get().thirdPersonFov <= 0.0F) return;
        float baseOpt = (this.minecraft != null && this.minecraft.options != null)
                ? this.minecraft.options.fov().get().floatValue()
                : 70.0F;
        float adjusted = ThirdPersonCameraController.resolveThirdPersonFov(
                camera.isDetached(), this.panoramicMode, (float) cir.getReturnValueD(), baseOpt
        );
        cir.setReturnValue((double) adjusted);
    }
}
