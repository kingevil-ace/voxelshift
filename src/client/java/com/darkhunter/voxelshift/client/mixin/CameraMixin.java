package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.ThirdPersonCameraController;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private Level level;
    @Shadow private Entity entity;
    @Shadow private Vec3 position;
    @Shadow @Final private Vector3f forwards;
    @Shadow private boolean detached;
    @Shadow private boolean isPanoramicMode;
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void voxelshift$adaptThirdPersonZoom(float maxZoom, CallbackInfoReturnable<Float> cir) {
        if (!(this.entity instanceof Player player) || this.level == null) return;
        float desired = ThirdPersonCameraController.resolveDesiredThirdPersonDistance(player, maxZoom);
        boolean ignoreHoles = VoxelShiftConfig.get().disableSwarmDoorCameraZoom
                && PixelHoleNavigator.canPhasePixelHoles(player);
        if (ignoreHoles || Math.abs(desired - maxZoom) > 0.005F) {
            float resolved = ThirdPersonCameraController.computeMaxZoom(
                    this.level, this.entity, this.position, this.forwards, desired, ignoreHoles
            );
            cir.setReturnValue(resolved);
        }
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void voxelshift$customThirdPersonFov(float partialTick, CallbackInfoReturnable<Float> cir) {
        if (!this.detached || this.isPanoramicMode) return;
        if (VoxelShiftConfig.get().thirdPersonFov <= 0.0F) return;
        float baseOpt = (this.minecraft != null && this.minecraft.options != null)
                ? this.minecraft.options.fov().get().floatValue()
                : 70.0F;
        float adjusted = ThirdPersonCameraController.resolveThirdPersonFov(
                this.detached, this.isPanoramicMode, cir.getReturnValueF(), baseOpt
        );
        cir.setReturnValue(adjusted);
    }
}
