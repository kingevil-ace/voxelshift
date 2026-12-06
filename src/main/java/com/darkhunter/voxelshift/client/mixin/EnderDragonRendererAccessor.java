package com.darkhunter.voxelshift.client.mixin;

import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EnderDragonRenderer.class)
public interface EnderDragonRendererAccessor {
    @Accessor("model")
    EnderDragonModel voxelshift$getDragonModel();
}
