package com.darkhunter.voxelshift.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityBoundsInvoker {
    @Invoker("setBounds")
    void voxelshift$setBounds(float width, float height);
}
