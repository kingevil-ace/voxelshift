package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.gui.MorphHudOverlay;
import com.darkhunter.voxelshift.client.vision.CreatureVisionOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiOverlayMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void voxelshift$renderVisionOverlay(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        CreatureVisionOverlay.render(graphics, deltaTracker);
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void voxelshift$renderMorphHud(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        MorphHudOverlay.render(graphics, deltaTracker);
    }
}
