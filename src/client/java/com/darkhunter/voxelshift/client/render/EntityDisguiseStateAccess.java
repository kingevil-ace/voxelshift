package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public interface EntityDisguiseStateAccess {
    UUID voxelshift$getEntityUuid();
    void voxelshift$setEntityUuid(UUID uuid);

    EntityDisguiseData voxelshift$getEntityDisguise();
    void voxelshift$setEntityDisguise(EntityDisguiseData data);

    Identifier voxelshift$getSkinImprintTexture();
    void voxelshift$setSkinImprintTexture(Identifier texture);

    BlockPos voxelshift$getEntityBlockPos();
    void voxelshift$setEntityBlockPos(BlockPos pos);

    float voxelshift$getMobAttackAnim();
    boolean voxelshift$isMobAggressive();
    boolean voxelshift$isMobAirborne();
    boolean voxelshift$isMobBaby();
    void voxelshift$setMobAnimFlags(float attackAnim, boolean aggressive, boolean airborne, boolean baby);

    float voxelshift$getLiveYaw();
    void voxelshift$setLiveYaw(float yaw);
}
