package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.vision.CreatureVisionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftVisionMixin {

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void voxelshift$creatureSonarOutline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (CreatureVisionManager.shouldHighlightEntityForVision(entity)) {
            cir.setReturnValue(true);
        }
    }
}
