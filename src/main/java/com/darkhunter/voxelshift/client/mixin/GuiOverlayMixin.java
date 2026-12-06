package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.gui.MorphHudOverlay;
import com.darkhunter.voxelshift.client.vision.CreatureVisionOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public abstract class GuiOverlayMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void voxelshift$renderVisionOverlay(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        CreatureVisionOverlay.render(graphics, deltaTracker);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void voxelshift$renderMorphHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        MorphHudOverlay.render(graphics, deltaTracker);
    }
}
