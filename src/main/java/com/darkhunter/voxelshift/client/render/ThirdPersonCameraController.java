package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import com.darkhunter.voxelshift.morph.SwarmForm;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

public final class ThirdPersonCameraController {
    public static final float MIN_CAM_DIST = 0.35F;
    public static final float MAX_CAM_DIST = 64.0F;
    public static final float MIN_FOV = 30.0F;
    public static final float MAX_FOV = 120.0F;
    private static final float BASE_HUMAN_HEIGHT = 1.80F;
    private static final float BASE_HUMAN_CAM_DIST = 4.00F;

    private ThirdPersonCameraController() {}

    public static float computeDefaultCameraDistance(Player player, MorphData data) {
        if (player == null) return BASE_HUMAN_CAM_DIST;
        MorphData effective = data != null ? data : MorphManager.getClient(player.getUUID());
        float sc = effective != null ? MorphData.sanitizeScale(effective.morphScale()) : 1.0F;

        float baseW = 0.60F;
        float baseH = BASE_HUMAN_HEIGHT;
        if (effective != null && !effective.isHuman()) {
            EntityDimensions dims = MorphManager.computeDimensions(player, effective);
            if (dims != null) {
                baseW = dims.width();
                baseH = dims.height();
            }
        }

        float visualSpan = Math.max(baseH, baseW * 1.15F) * sc;
        float dist = (visualSpan / BASE_HUMAN_HEIGHT) * BASE_HUMAN_CAM_DIST;

        if (effective != null && effective.mode() == MorphMode.SWARM) {
            SwarmForm sf = SwarmForm.fromMorphData(effective);
            if (sf != SwarmForm.HUMANOID) {
                float swarmFloor = (sf == SwarmForm.BOAT || sf == SwarmForm.MINECART
                        || sf == SwarmForm.LAVA_RAFT || sf == SwarmForm.SLED) ? 2.80F : 2.35F;
                dist = Math.max(dist, swarmFloor * sc);
            }
        }

        if (player.isPassenger() && player.getVehicle() instanceof LivingEntity veh) {
            float vehSpan = Math.max(veh.getBbHeight(), veh.getBbWidth() * 1.15F);
            float vehDist = (vehSpan / BASE_HUMAN_HEIGHT) * BASE_HUMAN_CAM_DIST;
            dist = Math.max(dist, vehDist);
        }

        return Mth.clamp(dist, MIN_CAM_DIST, 96.0F);
    }

    public static float resolveDesiredThirdPersonDistance(Player player, float vanillaMaxZoom) {
        if (player == null) return vanillaMaxZoom;
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        if (cfg.thirdPersonCamDistance > 0.0F) {
            return Mth.clamp(cfg.thirdPersonCamDistance, MIN_CAM_DIST, MAX_CAM_DIST);
        }
        return computeDefaultCameraDistance(player, MorphManager.getClient(player.getUUID()));
    }

    public static float resolveThirdPersonFov(boolean detached, boolean panoramic, float vanillaResultFov, float optionBaseFov) {
        if (!detached || panoramic) return vanillaResultFov;
        float custom = VoxelShiftConfig.get().thirdPersonFov;
        if (custom <= 0.0F) return vanillaResultFov;
        float safeBase = Math.max(30.0F, optionBaseFov);
        float dynRatio = Mth.clamp(vanillaResultFov / safeBase, 0.50F, 1.50F);
        return Mth.clamp(custom * dynRatio, 20.0F, 145.0F);
    }

    public static float computeMaxZoom(
            Level level,
            Entity entity,
            Vec3 origin,
            Vector3fc forwards,
            float maxZoom,
            boolean ignorePixelHoleBlocks
    ) {
        if (level == null || origin == null || forwards == null) return maxZoom;
        float result = maxZoom;
        Vec3 backDir = new Vec3(-forwards.x(), -forwards.y(), -forwards.z());
        double len = backDir.length();
        if (len < 1.0E-5) return result;
        Vec3 backUnit = backDir.scale(1.0 / len);

        for (int i = 0; i < 8; i++) {
            float ox = (float) ((i & 1) * 2 - 1) * 0.1F;
            float oy = (float) (((i >> 1) & 1) * 2 - 1) * 0.1F;
            float oz = (float) (((i >> 2) & 1) * 2 - 1) * 0.1F;
            Vec3 cornerStart = origin.add(ox, oy, oz);
            Vec3 rayEnd = cornerStart.add(backUnit.scale(result));

            float hitDist = castCameraRay(level, entity, origin, cornerStart, rayEnd, backUnit, result, ignorePixelHoleBlocks);
            if (hitDist < result) {
                result = hitDist;
            }
        }
        return result;
    }

    private static float castCameraRay(
            Level level,
            Entity entity,
            Vec3 origin,
            Vec3 rayStart,
            Vec3 rayEnd,
            Vec3 backUnit,
            float currentMax,
            boolean ignorePixelHoleBlocks
    ) {
        Vec3 curStart = rayStart;
        int maxSkips = ignorePixelHoleBlocks ? 6 : 0;
        for (int hop = 0; hop <= maxSkips; hop++) {
            if (curStart.distanceToSqr(rayEnd) < 1.0E-4) {
                return currentMax;
            }
            BlockHitResult hit = level.clip(new ClipContext(
                    curStart, rayEnd, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity
            ));
            if (hit.getType() == HitResult.Type.MISS) {
                return currentMax;
            }
            if (ignorePixelHoleBlocks) {
                BlockPos hitPos = hit.getBlockPos();
                BlockState state = level.getBlockState(hitPos);
                if (PixelHoleNavigator.hasPixelHoles(state, level, hitPos)) {
                    Vec3 advanced = hit.getLocation().add(backUnit.scale(0.08));
                    if (advanced.subtract(rayStart).dot(backUnit) >= currentMax) {
                        return currentMax;
                    }
                    curStart = advanced;
                    continue;
                }
            }
            float dSq = (float) hit.getLocation().distanceToSqr(origin);
            if (dSq < Mth.square(currentMax)) {
                return Mth.sqrt(dSq);
            }
            return currentMax;
        }
        return currentMax;
    }

    public static float camDistToNorm(float dist) {
        float clamped = Mth.clamp(dist, MIN_CAM_DIST, MAX_CAM_DIST);
        double lo = Math.log(MIN_CAM_DIST);
        double hi = Math.log(MAX_CAM_DIST);
        return Mth.clamp((float) ((Math.log(clamped) - lo) / (hi - lo)), 0.0F, 1.0F);
    }

    public static float normToCamDist(float norm) {
        float t = Mth.clamp(norm, 0.0F, 1.0F);
        double raw = MIN_CAM_DIST * Math.pow(MAX_CAM_DIST / MIN_CAM_DIST, t);
        if (raw >= 10.0) raw = Math.round(raw * 2.0) / 2.0;
        else raw = Math.round(raw * 10.0) / 10.0;
        return Mth.clamp((float) raw, MIN_CAM_DIST, MAX_CAM_DIST);
    }

    public static float fovToNorm(float fov) {
        return Mth.clamp((fov - MIN_FOV) / (MAX_FOV - MIN_FOV), 0.0F, 1.0F);
    }

    public static float normToFov(float norm) {
        return Mth.clamp(Math.round(MIN_FOV + Mth.clamp(norm, 0.0F, 1.0F) * (MAX_FOV - MIN_FOV)), MIN_FOV, MAX_FOV);
    }

    public static void resetCameraDistanceToDefault() {
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        cfg.thirdPersonCamDistance = -1.0F;
        VoxelShiftConfig.save();
    }

    public static void resetThirdPersonFovToDefault() {
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        cfg.thirdPersonFov = -1.0F;
        VoxelShiftConfig.save();
    }
}
