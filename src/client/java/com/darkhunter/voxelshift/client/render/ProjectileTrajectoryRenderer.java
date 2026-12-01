package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.morph.BoundWeaponManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class ProjectileTrajectoryRenderer {
    private static final int MAX_STEPS = 44;
    private static final List<VoxelCubeBatchRenderer.RenderVoxel> ARC_VOXELS = new ArrayList<>(64);
    static {
        for (int i = 0; i < 64; i++) ARC_VOXELS.add(new VoxelCubeBatchRenderer.RenderVoxel());
    }

    private record BallisticProfile(float speed, float gravity, float drag, boolean hasAimAssist) {}

    private ProjectileTrajectoryRenderer() {}

    public static void renderTrajectoryIfRanged(
            PoseStack poseStack,
            CameraRenderState cameraState,
            SubmitNodeCollector collector
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || cameraState == null || cameraState.pos == null) return;
        Player player = mc.player;
        MorphData data = MorphManager.getClient(player.getUUID());
        BallisticProfile profile = resolveProfile(player, data);
        if (profile == null) return;

        ClientLevel level = mc.level;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 look = player.getViewVector(pt).normalize();
        Vec3 camPos = cameraState.pos;

        LivingEntity lockedTarget = profile.hasAimAssist() ? findClientAimTarget(player, level, eye, look, 36.0) : null;
        Vec3 launchDir = look;
        if (lockedTarget != null) {
            Vec3 center = new Vec3(lockedTarget.getX(), lockedTarget.getY() + lockedTarget.getBbHeight() * 0.55, lockedTarget.getZ());
            double dist = eye.distanceTo(center);
            double flightTicks = dist / Math.max(0.6, profile.speed());
            Vec3 leadPos = center.add(lockedTarget.getDeltaMovement().scale(Math.min(flightTicks, 18.0) * 0.85));
            double gravityDrop = 0.5 * profile.gravity() * flightTicks * flightTicks * 0.92;
            launchDir = leadPos.add(0.0, gravityDrop, 0.0).subtract(eye).normalize();
        }

        Vec3 pos = eye.add(look.scale(0.55)).add(0.0, -0.08, 0.0);
        Vec3 vel = launchDir.scale(profile.speed());

        int used = 0;
        boolean hitEntity = false;
        Vec3 impactPos = null;

        for (int step = 0; step < MAX_STEPS && used < 48; step++) {
            Vec3 next = pos.add(vel);
            BlockHitResult bHit = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 segEnd = bHit.getType() != HitResult.Type.MISS ? bHit.getLocation() : next;

            AABB segBox = new AABB(pos, segEnd).inflate(0.35);
            LivingEntity hitEnt = null;
            double bestD = Double.MAX_VALUE;
            for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, segBox,
                    e -> e != player && e.isAlive() && !e.isSpectator())) {
                var opt = cand.getBoundingBox().inflate(0.25).clip(pos, segEnd);
                if (opt.isPresent()) {
                    double d = pos.distanceToSqr(opt.get());
                    if (d < bestD) {
                        bestD = d;
                        hitEnt = cand;
                        segEnd = opt.get();
                    }
                }
            }

            if (step >= 1) {
                VoxelCubeBatchRenderer.RenderVoxel rv = ARC_VOXELS.get(used++);
                rv.x = (float) (pos.x - camPos.x);
                rv.y = (float) (pos.y - camPos.y);
                rv.z = (float) (pos.z - camPos.z);
                float tNorm = step / (float) MAX_STEPS;
                rv.halfSize = Mth.lerp(tNorm, 0.032F, 0.052F);
                if (lockedTarget != null) {
                    rv.r = 95;
                    rv.g = 255;
                    rv.b = 145;
                } else {
                    rv.r = 110;
                    rv.g = 215;
                    rv.b = 255;
                }
                rv.a = (int) Mth.lerp(tNorm, 210.0F, 95.0F);
            }

            if (hitEnt != null) {
                hitEntity = true;
                impactPos = segEnd;
                break;
            }
            if (bHit.getType() != HitResult.Type.MISS) {
                impactPos = segEnd;
                break;
            }
            pos = next;
            vel = vel.scale(profile.drag()).add(0.0, -profile.gravity(), 0.0);
        }

        if (impactPos != null && used + 8 <= ARC_VOXELS.size()) {
            float pulse = 0.24F + 0.04F * Mth.sin((System.currentTimeMillis() % 2000L) * 0.00628F);
            for (int k = 0; k < 8; k++) {
                float ang = k * (Mth.TWO_PI / 8.0F);
                VoxelCubeBatchRenderer.RenderVoxel rv = ARC_VOXELS.get(used++);
                rv.x = (float) (impactPos.x - camPos.x) + Mth.cos(ang) * pulse;
                rv.y = (float) (impactPos.y - camPos.y) + 0.04F;
                rv.z = (float) (impactPos.z - camPos.z) + Mth.sin(ang) * pulse;
                rv.halfSize = 0.042F;
                if (hitEntity || lockedTarget != null) {
                    rv.r = 255;
                    rv.g = 90;
                    rv.b = 75;
                } else {
                    rv.r = 255;
                    rv.g = 220;
                    rv.b = 95;
                }
                rv.a = 220;
            }
        }

        if (used > 0) {
            for (int i = used; i < ARC_VOXELS.size(); i++) {
                ARC_VOXELS.get(i).a = 0;
                ARC_VOXELS.get(i).halfSize = 0.0F;
            }
            poseStack.pushPose();
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, ARC_VOXELS.subList(0, used), 0x00F000F0);
            poseStack.popPose();
        }
    }

    private static BallisticProfile resolveProfile(Player player, MorphData data) {
        ItemStack held = player.getMainHandItem();
        boolean bound = BoundWeaponManager.isBoundWeapon(held);
        EntityType<?> src = BoundWeaponManager.resolveRangedSource(data);

        if (player.isUsingItem() && (held.getItem() instanceof BowItem || held.is(Items.TRIDENT))) {
            int useTicks = player.getTicksUsingItem();
            float power = BowItem.getPowerForTime(useTicks);
            if (held.is(Items.TRIDENT)) {
                return new BallisticProfile(2.5F, 0.05F, 0.99F, bound || src != null);
            }
            return new BallisticProfile(Math.max(0.8F, power * 3.0F), 0.05F, 0.99F, bound || src != null);
        }

        if (bound) {
            if (held.getItem() instanceof BowItem) return new BallisticProfile(2.85F, 0.05F, 0.99F, true);
            if (held.getItem() instanceof CrossbowItem) return new BallisticProfile(3.15F, 0.05F, 0.99F, true);
            if (held.is(Items.TRIDENT)) return new BallisticProfile(2.5F, 0.05F, 0.99F, true);
            if (held.is(Items.SNOWBALL) || held.is(Items.EGG)) return new BallisticProfile(1.65F, 0.03F, 0.99F, true);
            if (held.is(Items.SPLASH_POTION)) return new BallisticProfile(0.85F, 0.05F, 0.99F, true);
            if (held.is(Items.WIND_CHARGE)) return new BallisticProfile(1.65F, 0.0F, 1.0F, true);
        }

        if (src == null) return null;
        float chargeBoost = VoxelShiftClient.isChargingSkill() ? VoxelShiftClient.getChargeProgress() : 0.85F;
        if (src == EntityTypes.SKELETON || src == EntityTypes.STRAY
                || src == EntityTypes.BOGGED || src == EntityTypes.PARCHED
                || src == EntityTypes.ILLUSIONER) {
            return new BallisticProfile(1.25F + chargeBoost * 1.85F, 0.05F, 0.99F, true);
        }
        if (src == EntityTypes.PILLAGER || src == EntityTypes.PIGLIN) {
            return new BallisticProfile(1.85F + chargeBoost * 1.35F, 0.05F, 0.99F, true);
        }
        if (src == EntityTypes.DROWNED) {
            return new BallisticProfile(1.35F + chargeBoost * 1.45F, 0.05F, 0.99F, true);
        }
        if (src == EntityTypes.SNOW_GOLEM || src == EntityTypes.CHICKEN) {
            return new BallisticProfile(1.85F, 0.03F, 0.99F, true);
        }
        if (src == EntityTypes.WITCH) {
            return new BallisticProfile(0.95F, 0.05F, 0.99F, true);
        }
        if (src == EntityTypes.LLAMA || src == EntityTypes.TRADER_LLAMA) {
            return new BallisticProfile(1.6F, 0.06F, 0.99F, true);
        }
        if (src == EntityTypes.BLAZE || src == EntityTypes.GHAST
                || src == EntityTypes.WITHER || src == EntityTypes.ENDER_DRAGON
                || src == EntityTypes.BREEZE) {
            return new BallisticProfile(1.6F, 0.0F, 1.0F, true);
        }
        return null;
    }

    private static LivingEntity findClientAimTarget(Player player, ClientLevel level, Vec3 eye, Vec3 look, double range) {
        double minCos = Math.cos(Math.toRadians(18.0));
        AABB search = player.getBoundingBox().expandTowards(look.scale(range)).inflate(8.0);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, search,
                en -> en != player && en.isAlive() && !en.isSpectator())) {
            Vec3 toTarget = new Vec3(e.getX(), e.getY() + e.getBbHeight() * 0.55, e.getZ()).subtract(eye);
            double dist = toTarget.length();
            if (dist < 0.5 || dist > range) continue;
            double dot = toTarget.scale(1.0 / dist).dot(look);
            if (dot < minCos) continue;
            if (!player.hasLineOfSight(e)) continue;
            double score = (1.0 - dot) * 40.0 + dist * 0.05;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }
}
