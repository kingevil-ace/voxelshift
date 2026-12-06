package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ActiveRenderInfo.class)
public abstract class CameraDistanceMixin {
    @ModifyArg(
            method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ActiveRenderInfo;getMaxZoom(D)D"),
            index = 0
    )
    private double voxelshift$scaleCameraDistance(double original) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            MorphData data = MorphManager.getClient(mc.player.getUUID());
            if (!data.isDefaultHuman()) {
                float h = Math.max(0.25F, mc.player.getBbHeight());
                return MathHelper.clamp(original * Math.max(0.35, h / 1.8), 1.4, 28.0);
            }
        }
        return original;
    }
}
