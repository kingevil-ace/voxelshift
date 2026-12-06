package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.MorphRenderStateAccess;
import com.darkhunter.voxelshift.morph.MorphData;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements MorphRenderStateAccess {
    @Unique private UUID voxelshift$uuid;
    @Unique private MorphData voxelshift$morphData = MorphData.HUMAN;
    @Unique private Identifier voxelshift$skinTexture;
    @Unique private boolean voxelshift$slimSkin;
    @Unique private BlockPos voxelshift$blockPos = BlockPos.ZERO;
    @Unique private float voxelshift$bodyYaw;
    @Unique private float voxelshift$partialTick;
    @Unique private boolean voxelshift$localFirstPerson;
    @Unique private double voxelshift$snapDx, voxelshift$snapDy, voxelshift$snapDz;
    @Unique private double voxelshift$velX, voxelshift$velY, voxelshift$velZ;
    @Unique private MovingBlockRenderState voxelshift$movingBlock;
    @Unique private BlockModelRenderState voxelshift$specialBlock;
    @Unique private EntityRenderState voxelshift$mobRenderState;
    @Unique private EntityRenderState voxelshift$riderRenderState;
    @Unique private double voxelshift$riderOffsetY;
    @Unique private int[] voxelshift$armorPalette = com.darkhunter.voxelshift.client.render.SkinVoxelSampler.NO_ARMOR;
    @Unique private boolean voxelshift$onGround = true;
    @Unique private float voxelshift$walkPos;
    @Unique private float voxelshift$walkSpeed;
    @Unique private float voxelshift$yawRate;
    @Unique private float voxelshift$headYawRel;
    @Unique private float voxelshift$headPitch;
    @Unique private float voxelshift$attackAnim;
    @Unique private boolean voxelshift$wearingElytra;
    @Unique private boolean voxelshift$elytraFlying;

    @Override public UUID voxelshift$getPlayerUuid() { return voxelshift$uuid; }
    @Override public void voxelshift$setPlayerUuid(UUID uuid) { this.voxelshift$uuid = uuid; }

    @Override public MorphData voxelshift$getMorphData() { return voxelshift$morphData; }
    @Override public void voxelshift$setMorphData(MorphData data) { this.voxelshift$morphData = data == null ? MorphData.HUMAN : data; }

    @Override public Identifier voxelshift$getSkinTexture() { return voxelshift$skinTexture; }
    @Override public void voxelshift$setSkinTexture(Identifier skinTexture) { this.voxelshift$skinTexture = skinTexture; }

    @Override public boolean voxelshift$isSlimSkin() { return voxelshift$slimSkin; }
    @Override public void voxelshift$setSlimSkin(boolean slim) { this.voxelshift$slimSkin = slim; }

    @Override public BlockPos voxelshift$getBlockPos() { return voxelshift$blockPos; }
    @Override public void voxelshift$setBlockPos(BlockPos pos) { this.voxelshift$blockPos = pos == null ? BlockPos.ZERO : pos; }

    @Override public float voxelshift$getPlayerBodyYaw() { return voxelshift$bodyYaw; }
    @Override public void voxelshift$setPlayerBodyYaw(float yaw) { this.voxelshift$bodyYaw = yaw; }

    @Override public float voxelshift$getPartialTick() { return voxelshift$partialTick; }
    @Override public void voxelshift$setPartialTick(float partialTick) { this.voxelshift$partialTick = partialTick; }

    @Override public boolean voxelshift$isLocalFirstPerson() { return voxelshift$localFirstPerson; }
    @Override public void voxelshift$setLocalFirstPerson(boolean firstPerson) { this.voxelshift$localFirstPerson = firstPerson; }

    @Override public double voxelshift$getSnapOffsetX() { return voxelshift$snapDx; }
    @Override public double voxelshift$getSnapOffsetY() { return voxelshift$snapDy; }
    @Override public double voxelshift$getSnapOffsetZ() { return voxelshift$snapDz; }
    @Override public void voxelshift$setSnapOffset(double dx, double dy, double dz) {
        this.voxelshift$snapDx = dx;
        this.voxelshift$snapDy = dy;
        this.voxelshift$snapDz = dz;
    }

    @Override public double voxelshift$getVelX() { return voxelshift$velX; }
    @Override public double voxelshift$getVelY() { return voxelshift$velY; }
    @Override public double voxelshift$getVelZ() { return voxelshift$velZ; }
    @Override public void voxelshift$setVelocity(double vx, double vy, double vz) {
        this.voxelshift$velX = vx;
        this.voxelshift$velY = vy;
        this.voxelshift$velZ = vz;
    }

    @Override public MovingBlockRenderState voxelshift$getMovingBlockState() { return voxelshift$movingBlock; }
    @Override public void voxelshift$setMovingBlockState(MovingBlockRenderState state) { this.voxelshift$movingBlock = state; }

    @Override public BlockModelRenderState voxelshift$getSpecialBlockState() { return voxelshift$specialBlock; }
    @Override public void voxelshift$setSpecialBlockState(BlockModelRenderState state) { this.voxelshift$specialBlock = state; }

    @Override public EntityRenderState voxelshift$getMobRenderState() { return voxelshift$mobRenderState; }
    @Override public void voxelshift$setMobRenderState(EntityRenderState state) { this.voxelshift$mobRenderState = state; }

    @Override public EntityRenderState voxelshift$getRiderRenderState() { return voxelshift$riderRenderState; }
    @Override public void voxelshift$setRiderRenderState(EntityRenderState state) { this.voxelshift$riderRenderState = state; }

    @Override public double voxelshift$getRiderOffsetY() { return voxelshift$riderOffsetY; }
    @Override public void voxelshift$setRiderOffsetY(double y) { this.voxelshift$riderOffsetY = y; }

    @Override public int[] voxelshift$getArmorPalette() { return voxelshift$armorPalette; }
    @Override public void voxelshift$setArmorPalette(int[] palette) { this.voxelshift$armorPalette = palette == null ? com.darkhunter.voxelshift.client.render.SkinVoxelSampler.NO_ARMOR : palette; }

    @Override public boolean voxelshift$isOnGround() { return voxelshift$onGround; }
    @Override public void voxelshift$setOnGround(boolean onGround) { this.voxelshift$onGround = onGround; }

    @Override public float voxelshift$getWalkPos() { return voxelshift$walkPos; }
    @Override public float voxelshift$getWalkSpeed() { return voxelshift$walkSpeed; }
    @Override public void voxelshift$setWalkAnim(float walkPos, float walkSpeed) {
        this.voxelshift$walkPos = walkPos;
        this.voxelshift$walkSpeed = walkSpeed;
    }

    @Override public float voxelshift$getYawRate() { return voxelshift$yawRate; }
    @Override public float voxelshift$getHeadYawRel() { return voxelshift$headYawRel; }
    @Override public float voxelshift$getHeadPitch() { return voxelshift$headPitch; }
    @Override public float voxelshift$getAttackAnim() { return voxelshift$attackAnim; }
    @Override public void voxelshift$setExtraSwarmMotion(float yawRate, float headYawRel, float headPitch, float attackAnim) {
        this.voxelshift$yawRate = yawRate;
        this.voxelshift$headYawRel = headYawRel;
        this.voxelshift$headPitch = headPitch;
        this.voxelshift$attackAnim = attackAnim;
    }

    @Override public boolean voxelshift$isWearingElytra() { return voxelshift$wearingElytra; }
    @Override public void voxelshift$setWearingElytra(boolean wearing) { this.voxelshift$wearingElytra = wearing; }

    @Override public boolean voxelshift$isElytraFlying() { return voxelshift$elytraFlying; }
    @Override public void voxelshift$setElytraFlying(boolean flying) { this.voxelshift$elytraFlying = flying; }
}
