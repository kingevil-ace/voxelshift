package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.UUID;

public interface MorphRenderStateAccess {
    UUID voxelshift$getPlayerUuid();
    void voxelshift$setPlayerUuid(UUID uuid);

    MorphData voxelshift$getMorphData();
    void voxelshift$setMorphData(MorphData data);

    Identifier voxelshift$getSkinTexture();
    void voxelshift$setSkinTexture(Identifier skinTexture);

    boolean voxelshift$isSlimSkin();
    void voxelshift$setSlimSkin(boolean slim);

    BlockPos voxelshift$getBlockPos();
    void voxelshift$setBlockPos(BlockPos pos);

    float voxelshift$getPlayerBodyYaw();
    void voxelshift$setPlayerBodyYaw(float yaw);

    float voxelshift$getPartialTick();
    void voxelshift$setPartialTick(float partialTick);

    boolean voxelshift$isLocalFirstPerson();
    void voxelshift$setLocalFirstPerson(boolean firstPerson);

    double voxelshift$getSnapOffsetX();
    double voxelshift$getSnapOffsetY();
    double voxelshift$getSnapOffsetZ();
    void voxelshift$setSnapOffset(double dx, double dy, double dz);

    double voxelshift$getVelX();
    double voxelshift$getVelY();
    double voxelshift$getVelZ();
    void voxelshift$setVelocity(double vx, double vy, double vz);

    MovingBlockRenderState voxelshift$getMovingBlockState();
    void voxelshift$setMovingBlockState(MovingBlockRenderState state);

    BlockModelRenderState voxelshift$getSpecialBlockState();
    void voxelshift$setSpecialBlockState(BlockModelRenderState state);

    EntityRenderState voxelshift$getMobRenderState();
    void voxelshift$setMobRenderState(EntityRenderState state);

    EntityRenderState voxelshift$getRiderRenderState();
    void voxelshift$setRiderRenderState(EntityRenderState state);

    double voxelshift$getRiderOffsetY();
    void voxelshift$setRiderOffsetY(double y);

    int[] voxelshift$getArmorPalette();
    void voxelshift$setArmorPalette(int[] palette);

    boolean voxelshift$isOnGround();
    void voxelshift$setOnGround(boolean onGround);

    float voxelshift$getWalkPos();
    float voxelshift$getWalkSpeed();
    void voxelshift$setWalkAnim(float walkPos, float walkSpeed);

    float voxelshift$getYawRate();
    float voxelshift$getHeadYawRel();
    float voxelshift$getHeadPitch();
    float voxelshift$getAttackAnim();
    void voxelshift$setExtraSwarmMotion(float yawRate, float headYawRel, float headPitch, float attackAnim);

    boolean voxelshift$isWearingElytra();
    void voxelshift$setWearingElytra(boolean wearing);

    boolean voxelshift$isElytraFlying();
    void voxelshift$setElytraFlying(boolean flying);
}
