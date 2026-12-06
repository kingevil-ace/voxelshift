package com.darkhunter.voxelshift.client.mixin;

import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityRenderDispatcher.class)
public interface EntityRenderDispatcherMixin {
    @Accessor("blockModelResolver")
    BlockModelResolver voxelshift$getBlockModelResolver();
}
