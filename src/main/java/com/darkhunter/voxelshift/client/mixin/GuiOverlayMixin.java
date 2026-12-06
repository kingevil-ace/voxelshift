package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.gui.MorphHudOverlay;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.IngameGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IngameGui.class)
public abstract class GuiOverlayMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void voxelshift$renderHud(MatrixStack poseStack, float partialTick, CallbackInfo ci) {
        MorphHudOverlay.render(poseStack, partialTick);
    }
}
