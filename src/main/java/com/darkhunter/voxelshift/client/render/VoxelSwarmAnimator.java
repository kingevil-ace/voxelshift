package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import com.darkhunter.voxelshift.morph.SwarmForm;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoxelSwarmAnimator {
    private static final long TRANSITION_DURATION_MS = 1150L;
    private static final long SWARM_MORPH_MS = 520L;
    private static final long SHATTER_DURATION_MS = 1280L;
    private static final long ELYTRA_EQUIP_DISSOLVE_MS = 900L;
    private static final long ELYTRA_TAKEOFF_DISSOLVE_MS = 380L;
    private static final long ELYTRA_LAND_REFORM_MS = 620L;
    public static final int ELYTRA_WING_VOXEL_COUNT = 240;

    public static final class AnimState {
        public MorphData previousData = MorphData.HUMAN;
        public MorphData currentData = MorphData.HUMAN;
        public int lastEpoch = -1;
        public long transitionStartMs = 0L;
        public boolean initialized = false;

        public SwarmForm prevSwarmForm = SwarmForm.HUMANOID;
        public SwarmForm curSwarmForm = SwarmForm.HUMANOID;
        public long swarmShapeStartMs = 0L;
        public long shatterStartMs = 0L;
        public float shatterIntensity = 1.0F;
        public boolean wasOnGround = true;
        public double peakAirY = Double.NEGATIVE_INFINITY;
        public int lastSecondaryCd = 0;

        public boolean shatterPhysicsInit = false;
        public final float[] physX = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];
        public final float[] physY = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];
        public final float[] physZ = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];
        public final float[] physVx = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];
        public final float[] physVy = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];
        public final float[] physVz = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];
        public final float[] physBounce = new float[SkinVoxelSampler.TARGET_VOXEL_COUNT];

        public long lastFrameMs = 0L;
        public float leftOarPhase = 0.0F;
        public float rightOarPhase = 0.0F;
        public float leftOarActivity = 0.0F;
        public float rightOarActivity = 0.0F;
        public float wheelPhase = 0.0F;
        public float orbRollPhase = 0.0F;
        public float climberPhase = 0.0F;
        public float sledPushPhase = 0.0F;
        public float smoothRoll = 0.0F;
        public float smoothPitch = 0.0F;

        public final List<VoxelCubeBatchRenderer.RenderVoxel> scratchVoxels = new ArrayList<>(SkinVoxelSampler.TARGET_VOXEL_COUNT);

        public boolean wasWearingElytra = false;
        public long lastWearingElytraMs = 0L;
        public long elytraEquipStartMs = 0L;
        public boolean wasElytraFlying = false;
        public long lastElytraFrameMs = 0L;
        public long lastElytraFlyingMs = 0L;
        public float elytraScatterBlend = 0.0F;
        public float smoothFlightSpeed = 0.65F;
        public float stardustAge = 0.0F;
        public float lastGlideVelX = 0.0F;
        public float lastGlideVelY = 0.0F;
        public float lastGlideVelZ = 1.0F;
        public final List<VoxelCubeBatchRenderer.RenderVoxel> elytraFlightOut = new ArrayList<>(SkinVoxelSampler.TARGET_VOXEL_COUNT + ELYTRA_WING_VOXEL_COUNT);
        public final List<VoxelCubeBatchRenderer.RenderVoxel> elytraWingOverlayOut = new ArrayList<>(ELYTRA_WING_VOXEL_COUNT);

        public AnimState() {
            for (int i = 0; i < SkinVoxelSampler.TARGET_VOXEL_COUNT; i++) {
                VoxelCubeBatchRenderer.RenderVoxel rv = new VoxelCubeBatchRenderer.RenderVoxel();
                scratchVoxels.add(rv);
                elytraFlightOut.add(new VoxelCubeBatchRenderer.RenderVoxel());
            }
            for (int i = 0; i < ELYTRA_WING_VOXEL_COUNT; i++) {
                elytraFlightOut.add(new VoxelCubeBatchRenderer.RenderVoxel());
                elytraWingOverlayOut.add(new VoxelCubeBatchRenderer.RenderVoxel());
            }
        }

        public float transitionProgress(long nowMs) {
            if (transitionStartMs <= 0L) return 1.0F;
            return Mth.clamp((nowMs - transitionStartMs) / (float) TRANSITION_DURATION_MS, 0.0F, 1.0F);
        }

        public boolean isTransitioning(long nowMs) {
            return transitionStartMs > 0L && (nowMs - transitionStartMs) < TRANSITION_DURATION_MS;
        }

        public boolean isShattering(long nowMs) {
            return shatterStartMs > 0L && (nowMs - shatterStartMs) < SHATTER_DURATION_MS;
        }

        public void triggerClientShatter(long nowMs, float intensity) {
            if (nowMs - shatterStartMs < 400L) return;
            shatterStartMs = nowMs;
            shatterIntensity = Mth.clamp(intensity, 0.85F, 2.2F);
            shatterPhysicsInit = false;
        }
    }

    private static final Map<UUID, AnimState> STATES = new ConcurrentHashMap<>();

    public static void clearAll() {
        STATES.clear();
    }

    public static AnimState getOrUpdate(UUID uuid, MorphData latest) {
        AnimState st = STATES.computeIfAbsent(uuid, k -> new AnimState());
        long now = System.currentTimeMillis();
        if (!st.initialized) {
            st.initialized = true;
            st.previousData = latest;
            st.currentData = latest;
            st.lastEpoch = latest.transitionEpoch();
            st.transitionStartMs = 0L;
            st.curSwarmForm = SwarmForm.fromMorphData(latest);
            st.prevSwarmForm = st.curSwarmForm;
            st.lastSecondaryCd = latest.secondaryCooldownTicks();
            return st;
        }
        if (latest.transitionEpoch() != st.lastEpoch || !latest.sameFormAs(st.currentData)) {
            st.previousData = st.currentData;
            st.currentData = latest;
            st.lastEpoch = latest.transitionEpoch();
            st.transitionStartMs = now;
            st.curSwarmForm = SwarmForm.fromMorphData(latest);
            st.prevSwarmForm = st.curSwarmForm;
            st.swarmShapeStartMs = 0L;
        } else {
            st.currentData = latest;
            if (latest.mode() == MorphMode.SWARM) {
                SwarmForm nextSwarm = SwarmForm.fromMorphData(latest);
                if (nextSwarm != st.curSwarmForm) {
                    st.prevSwarmForm = st.curSwarmForm;
                    st.curSwarmForm = nextSwarm;
                    st.swarmShapeStartMs = now;
                }
                if (latest.secondaryCooldownTicks() == com.darkhunter.voxelshift.morph.SwarmAdaptationEngine.SHATTER_ANIM_TICKS
                        && st.lastSecondaryCd < 4) {
                    st.triggerClientShatter(now, 1.35F);
                }
            }
        }
        st.lastSecondaryCd = latest.secondaryCooldownTicks();
        return st;
    }

    public static boolean isTransitioning(UUID uuid) {
        AnimState st = STATES.get(uuid);
        return st != null && st.isTransitioning(System.currentTimeMillis());
    }

    public static float getTransitionProgress(UUID uuid) {
        AnimState st = STATES.get(uuid);
        return st == null ? 1.0F : st.transitionProgress(System.currentTimeMillis());
    }

    public static boolean shouldRenderSolidHuman(AnimState st, long nowMs) {
        float p = st.transitionProgress(nowMs);
        if (st.currentData.isHuman() || st.currentData.isPlayerDisguise()) {
            return !st.isTransitioning(nowMs) || p >= 0.80F;
        }
        if ((st.previousData.isHuman() || st.previousData.isPlayerDisguise()) && st.isTransitioning(nowMs)) {
            return p < 0.14F;
        }
        return false;
    }

    public static boolean isFluidBlock(MorphData data) {
        return data != null && data.isBlock() && !data.blockState().getFluidState().isEmpty();
    }

    public static float computeFluidAppearBlend(AnimState st, MorphData activeTarget, long nowMs) {
        if (!isFluidBlock(activeTarget)) return 1.0F;
        if (!st.isTransitioning(nowMs)) return 1.0F;
        float p = st.transitionProgress(nowMs);
        if (isFluidBlock(st.currentData) && activeTarget == st.currentData) {
            return smoothstep(Mth.clamp((p - 0.16F) / 0.78F, 0.0F, 1.0F));
        }
        if (isFluidBlock(st.previousData) && activeTarget == st.previousData) {
            return 1.0F - smoothstep(Mth.clamp((p - 0.04F) / 0.72F, 0.0F, 1.0F));
        }
        return 1.0F;
    }

    public static boolean shouldRenderSolidTarget(AnimState st, long nowMs) {
        float p = st.transitionProgress(nowMs);
        if (st.currentData.isBlock() || st.currentData.isMob()) {
            if (isFluidBlock(st.currentData)) {
                return !st.isTransitioning(nowMs) || p >= 0.16F;
            }
            return !st.isTransitioning(nowMs) || p >= 0.84F;
        }
        if ((st.previousData.isBlock() || st.previousData.isMob()) && st.isTransitioning(nowMs)) {
            if (isFluidBlock(st.previousData)) {
                return p < 0.76F;
            }
            return p < 0.12F;
        }
        return false;
    }

    public static boolean shouldRenderVoxels(AnimState st, long nowMs) {
        if (st.currentData.isParticleOnly()) return true;
        return st.isTransitioning(nowMs);
    }

    public static void updateElytraState(AnimState st, boolean wearingElytra, boolean elytraFlying, long nowMs) {
        updateElytraState(st, wearingElytra, elytraFlying, false, nowMs);
    }

    public static void updateElytraState(AnimState st, boolean wearingElytra, boolean elytraFlying, boolean onGround, long nowMs) {
        float dt = (st.lastElytraFrameMs > 0L && nowMs >= st.lastElytraFrameMs)
                ? Mth.clamp((nowMs - st.lastElytraFrameMs) * 0.001F, 0.0F, 0.05F)
                : 0.016F;
        st.lastElytraFrameMs = nowMs;

        if (wearingElytra) {
            if (!st.wasWearingElytra
                    && (st.lastWearingElytraMs <= 0L || (nowMs - st.lastWearingElytraMs) > 450L)
                    && st.elytraScatterBlend < 0.05F) {
                st.elytraEquipStartMs = nowMs;
            }
            st.lastWearingElytraMs = nowMs;
        } else if (st.lastWearingElytraMs <= 0L || (nowMs - st.lastWearingElytraMs) > 450L) {
            st.elytraEquipStartMs = 0L;
        }
        st.wasWearingElytra = wearingElytra || (st.lastWearingElytraMs > 0L && (nowMs - st.lastWearingElytraMs) <= 450L);

        if (elytraFlying) {
            st.lastElytraFlyingMs = nowMs;
        }
        boolean effectiveFlying = elytraFlying
                || (!onGround && st.lastElytraFlyingMs > 0L && (nowMs - st.lastElytraFlyingMs) < 400L);

        if (effectiveFlying) {
            st.elytraScatterBlend = Math.min(1.0F, st.elytraScatterBlend + dt / (ELYTRA_TAKEOFF_DISSOLVE_MS * 0.001F));
            st.stardustAge += dt * (0.46F + 0.34F * Mth.clamp(st.smoothFlightSpeed, 0.25F, 1.8F));
        } else {
            st.elytraScatterBlend = Math.max(0.0F, st.elytraScatterBlend - dt / (ELYTRA_LAND_REFORM_MS * 0.001F));
            if (st.elytraScatterBlend > 0.01F) {
                st.stardustAge += dt * 0.25F;
            }
        }
        st.wasElytraFlying = effectiveFlying;
    }

    public static boolean isElytraEquipDissolving(AnimState st, long nowMs) {
        return st.elytraEquipStartMs > 0L && (nowMs - st.elytraEquipStartMs) < ELYTRA_EQUIP_DISSOLVE_MS;
    }

    public static boolean isElytraFlightActive(AnimState st, boolean elytraFlying, long nowMs) {
        return elytraFlying || st.elytraScatterBlend > 0.01F;
    }

    public static boolean shouldHideSolidForElytra(AnimState st, boolean elytraFlying, long nowMs) {
        return st.elytraScatterBlend >= 0.22F;
    }

    public static List<VoxelCubeBatchRenderer.RenderVoxel> computeElytraWingOverlayVoxels(
            AnimState st,
            float bodyYawDeg,
            boolean onGround,
            float walkSpeed,
            float velY,
            boolean keepPersistentWings,
            long nowMs
    ) {
        float timeSec = (nowMs % 1_000_000L) * 0.001F;
        boolean dissolving = isElytraEquipDissolving(st, nowMs);
        float equipP = dissolving
                ? Mth.clamp((nowMs - st.elytraEquipStartMs) / (float) ELYTRA_EQUIP_DISSOLVE_MS, 0.0F, 1.0F)
                : 1.0F;

        float bodyRad = (float) Math.toRadians(bodyYawDeg);
        float cosY = Mth.cos(bodyRad);
        float sinY = Mth.sin(bodyRad);

        float flare = (!onGround ? 0.34F : 0.06F) + Math.min(0.24F, walkSpeed * 0.22F)
                + (velY < -0.15F ? Math.min(0.28F, -velY * 0.45F) : 0.0F);

        int half = ELYTRA_WING_VOXEL_COUNT / 2;
        for (int i = 0; i < ELYTRA_WING_VOXEL_COUNT; i++) {
            VoxelCubeBatchRenderer.RenderVoxel rv = st.elytraWingOverlayOut.get(i);
            boolean left = i < half;
            int idx = left ? i : (i - half);
            int row = idx / 10;
            int col = idx % 10;
            float u = (col + 0.5F) / 10.0F;
            float v = (row + 0.5F) / 12.0F;
            float side = left ? 1.0F : -1.0F;
            float seed = SkinVoxelSampler.hash01(i * 19.73F + (left ? 3.1F : 11.7F));
            float seed2 = SkinVoxelSampler.hash01(i * 47.11F + row * 13.3F);
            float seed3 = SkinVoxelSampler.hash01(i * 83.29F + col * 29.7F);

            float taper = 1.0F - v * 0.42F;
            float spreadX = (0.09F + u * 0.44F * taper + flare * (0.14F + u * 0.42F) * (0.35F + v * 0.65F)) * side;
            float wingY = 1.38F - v * 0.88F + flare * u * 0.14F;
            float wingZ = -0.17F - v * 0.14F - u * 0.07F - flare * 0.16F * u;

            float flutter = Mth.sin(timeSec * 4.5F + v * 5.0F + u * 3.0F + (left ? 0.0F : 1.1F)) * (0.008F + flare * 0.025F);
            wingZ -= flutter;

            int argb = elytraWingColor(u, v, seed);
            boolean emissive = false;
            int alpha = keepPersistentWings ? 248 : 0;
            float size = 0.056F;

            if (dissolving) {
                float pStagger = Mth.clamp(equipP * 1.35F - seed * 0.35F, 0.0F, 1.0F);
                float drift = 1.0F - smoothstep(pStagger);
                spreadX += ((seed2 - 0.5F) * 0.85F + side * 0.22F) * drift;
                wingY += ((seed3 - 0.5F) * 0.72F + 0.15F) * drift;
                wingZ -= (0.18F + seed * 0.48F) * drift;
                size = 0.048F * (0.75F + 0.55F * seed2);

                if (keepPersistentWings) {
                    alpha = (int) (248 * smoothstep(pStagger));
                    if (drift > 0.20F && seed3 > 0.65F) {
                        argb = VoxelPoint.lerpArgb(argb, 0xFFFFF6D6, drift * 0.65F);
                        emissive = true;
                    }
                } else {
                    float vis = Mth.sin(pStagger * Mth.PI);
                    alpha = (int) (235 * Mth.clamp(vis, 0.0F, 1.0F));
                    if (seed3 > 0.60F) {
                        argb = VoxelPoint.lerpArgb(argb, 0xFFFFF6D6, 0.70F);
                        emissive = true;
                    }
                }
            }

            rv.x = spreadX * cosY - wingZ * sinY;
            rv.y = wingY;
            rv.z = spreadX * sinY + wingZ * cosY;
            rv.halfSize = size * 0.5F;
            rv.emissive = emissive;
            unpackColor(rv, argb, alpha);
        }
        return st.elytraWingOverlayOut;
    }

    public static List<VoxelCubeBatchRenderer.RenderVoxel> computeElytraParticleFlightVoxels(
            AnimState st,
            Identifier skinTex,
            boolean slimSkin,
            int[] armorPalette,
            double velX, double velY, double velZ,
            float bodyYawDeg,
            float yawRateDeg,
            boolean elytraFlying,
            boolean firstPerson,
            long nowMs
    ) {
        List<VoxelPoint> skinPts = SkinVoxelSampler.getPlayerVoxels(skinTex, slimSkin, armorPalette);
        float timeSec = (nowMs % 1_000_000L) * 0.001F;

        float bodyRad = (float) Math.toRadians(bodyYawDeg);
        float cosY = Mth.cos(bodyRad);
        float sinY = Mth.sin(bodyRad);

        float vx = (float) velX;
        float vy = (float) velY;
        float vz = (float) velZ;
        float spd = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (spd > 0.06F) {
            float inv = 1.0F / spd;
            st.lastGlideVelX = Mth.lerp(0.14F, st.lastGlideVelX, vx * inv);
            st.lastGlideVelY = Mth.lerp(0.14F, st.lastGlideVelY, vy * inv);
            st.lastGlideVelZ = Mth.lerp(0.14F, st.lastGlideVelZ, vz * inv);
        } else {
            st.lastGlideVelX = Mth.lerp(0.10F, st.lastGlideVelX, -sinY);
            st.lastGlideVelY = Mth.lerp(0.10F, st.lastGlideVelY, -0.15F);
            st.lastGlideVelZ = Mth.lerp(0.10F, st.lastGlideVelZ, cosY);
        }
        st.smoothFlightSpeed = Mth.lerp(0.05F, st.smoothFlightSpeed, Mth.clamp(spd, 0.30F, 2.0F));

        float fLen = Math.max(0.001F, (float) Math.sqrt(
                st.lastGlideVelX * st.lastGlideVelX + st.lastGlideVelY * st.lastGlideVelY + st.lastGlideVelZ * st.lastGlideVelZ));
        float fx = st.lastGlideVelX / fLen;
        float fy = st.lastGlideVelY / fLen;
        float fz = st.lastGlideVelZ / fLen;

        float rx = -fz;
        float ry = 0.0F;
        float rz = fx;
        float rLen = (float) Math.sqrt(rx * rx + rz * rz);
        if (rLen < 0.001F) {
            rx = cosY;
            rz = sinY;
        } else {
            rx /= rLen;
            rz /= rLen;
        }
        float ux = ry * fz - rz * fy;
        float uy = rz * fx - rx * fz;
        float uz = rx * fy - ry * fx;

        float trailScale = 0.85F + 0.22F * Mth.clamp(st.smoothFlightSpeed, 0.30F, 1.80F);
        float scatterFactor = st.elytraScatterBlend;
        float fadeAlpha = (!st.wasElytraFlying && scatterFactor < 0.24F)
                ? Mth.clamp(scatterFactor / 0.24F, 0.0F, 1.0F)
                : 1.0F;
        float age = st.stardustAge;

        int skinCount = Math.min(SkinVoxelSampler.TARGET_VOXEL_COUNT, skinPts.size());
        for (int i = 0; i < skinCount; i++) {
            VoxelPoint sp = skinPts.get(i);
            VoxelCubeBatchRenderer.RenderVoxel rv = st.elytraFlightOut.get(i);

            float sx0 = sp.x * cosY - sp.z * sinY;
            float sy0 = sp.y;
            float sz0 = sp.x * sinY + sp.z * cosY;

            float h1 = sp.seed;
            float h2 = SkinVoxelSampler.hash01(i * 31.73F + sp.y * 19.3F);
            float h3 = SkinVoxelSampler.hash01(i * 67.19F + sp.x * 23.7F);
            float h4 = SkinVoxelSampler.hash01(i * 97.41F + sp.z * 41.1F);
            float h5 = SkinVoxelSampler.hash01(i * 53.87F + 7.13F);
            float h6 = SkinVoxelSampler.hash01(i * 113.23F + 19.9F);

            boolean coreCluster = (i % 5) == 0;
            float lat, vert, back;
            float lifeAlpha = 1.0F;
            float twinkle = 0.62F + 0.38F * Mth.sin(timeSec * (3.2F + h5 * 6.5F) + h6 * 47.0F);

            if (coreCluster) {
                float baseLat = ((h2 + h5) - 1.0F) * 1.15F;
                float baseVert = ((h3 + h6) - 1.0F) * 0.85F;
                float baseBack = ((h4 + h1) - 0.55F) * 1.45F;
                lat = baseLat + Mth.sin(timeSec * (1.2F + h1 * 1.9F) + h2 * 31.0F) * 0.34F;
                vert = baseVert + Mth.cos(timeSec * (1.1F + h3 * 1.8F) + h4 * 27.0F) * 0.28F;
                back = baseBack + Mth.sin(timeSec * (0.9F + h5 * 1.5F) + h6 * 23.0F) * 0.30F;
            } else {
                float speedMul = 0.36F + h5 * 0.68F;
                float life = (age * speedMul + h1 * 17.3F + h4 * 5.7F) % 1.0F;
                if (life < 0.0F) life += 1.0F;

                float birthLat = (h2 - 0.5F) * 0.85F;
                float birthVert = (h3 - 0.5F) * 0.78F;
                float birthBack = (h4 - 0.5F) * 0.55F;

                float driftLat = ((h1 + h6) - 1.0F) * (1.75F + h2 * 2.55F);
                float driftVert = ((h3 + h5) - 1.0F) * (1.35F + h4 * 2.05F);
                float driftBack = (0.45F + (h2 * 0.55F + h6 * 0.45F) * 5.4F) * trailScale;

                float wLat = Mth.sin(timeSec * (1.0F + h1 * 2.2F) + h2 * 41.0F) * 0.36F
                        + Mth.cos(timeSec * (0.6F + h3 * 1.4F) + h5 * 29.0F) * 0.24F;
                float wVert = Mth.cos(timeSec * (1.2F + h4 * 2.0F) + h6 * 37.0F) * 0.32F
                        + Mth.sin(timeSec * (0.7F + h2 * 1.3F) + h1 * 23.0F) * 0.20F;
                float wBack = Mth.sin(timeSec * (0.8F + h5 * 1.6F) + h3 * 31.0F) * 0.25F;

                lat = birthLat + driftLat * life + wLat * (0.20F + life * 0.90F);
                vert = birthVert + driftVert * life + wVert * (0.20F + life * 0.90F);
                back = birthBack + driftBack * life + wBack;

                float fadeIn = smoothstep(Mth.clamp(life / 0.10F, 0.0F, 1.0F));
                float fadeOut = 1.0F - smoothstep(Mth.clamp((life - 0.74F) / 0.26F, 0.0F, 1.0F));
                lifeAlpha = fadeIn * fadeOut;
            }

            float tx = -fx * back + rx * lat + ux * vert;
            float ty = 0.72F - fy * back + ry * lat + uy * vert;
            float tz = -fz * back + rz * lat + uz * vert;

            float ease = smoothstep(Mth.clamp(scatterFactor * 1.18F - h1 * 0.18F, 0.0F, 1.0F));
            float px = Mth.lerp(ease, sx0, tx);
            float py = Mth.lerp(ease, sy0, ty);
            float pz = Mth.lerp(ease, sz0, tz);

            if (firstPerson && ease > 0.35F) {
                float d2 = px * px + (py - 0.9F) * (py - 0.9F) + pz * pz;
                if (d2 < 1.6F) {
                    px -= fx * 1.7F;
                    py -= fy * 1.7F;
                    pz -= fz * 1.7F;
                }
            }

            float dustSize = (0.30F + h6 * 0.54F) * (0.76F + 0.34F * twinkle);
            float halfSz = sp.size * 0.5F * Mth.lerp(ease, 1.0F, dustSize);
            int argb = sp.argb;
            boolean em = false;
            if (ease > 0.30F && h5 > 0.68F) {
                int starTint = h6 > 0.66F ? 0xFFFFFFFF : (h6 > 0.33F ? 0xFFFFF4CC : 0xFFDCEFFF);
                argb = VoxelPoint.lerpArgb(argb, starTint, 0.65F * twinkle);
                em = twinkle > 0.72F;
            }
            float visAlpha = Mth.lerp(ease, 1.0F, lifeAlpha * (0.72F + 0.28F * twinkle));
            int alpha = (int) (255.0F * fadeAlpha * Mth.clamp(visAlpha, 0.0F, 1.0F));

            rv.x = px;
            rv.y = py;
            rv.z = pz;
            rv.halfSize = halfSz;
            rv.emissive = em;
            unpackColor(rv, argb, alpha);
        }

        int half = ELYTRA_WING_VOXEL_COUNT / 2;
        for (int i = 0; i < ELYTRA_WING_VOXEL_COUNT; i++) {
            VoxelCubeBatchRenderer.RenderVoxel rv = st.elytraFlightOut.get(SkinVoxelSampler.TARGET_VOXEL_COUNT + i);
            boolean left = i < half;
            int idx = left ? i : (i - half);
            int row = idx / 10;
            int col = idx % 10;
            float u = (col + 0.5F) / 10.0F;
            float v = (row + 0.5F) / 12.0F;
            float side = left ? 1.0F : -1.0F;

            float h1 = SkinVoxelSampler.hash01(i * 23.17F + (left ? 5.3F : 17.9F));
            float h2 = SkinVoxelSampler.hash01(i * 59.31F + row * 11.7F);
            float h3 = SkinVoxelSampler.hash01(i * 89.43F + col * 31.3F);
            float h4 = SkinVoxelSampler.hash01(i * 127.19F + 3.7F);

            float taper = 1.0F - v * 0.42F;
            float restX = (0.09F + u * 0.44F * taper) * side;
            float restY = 1.38F - v * 0.88F;
            float restZ = -0.17F - v * 0.14F - u * 0.07F;
            float sx0 = restX * cosY - restZ * sinY;
            float sz0 = restX * sinY + restZ * cosY;

            float life = (age * (0.42F + h4 * 0.62F) + h1 * 19.1F) % 1.0F;
            if (life < 0.0F) life += 1.0F;

            float driftLat = ((h2 + h3) - 1.0F) * 2.85F + side * (0.35F + u * 0.95F) * life;
            float driftVert = ((h1 + h4) - 1.0F) * 2.10F;
            float driftBack = (0.30F + (h3 * 0.5F + h4 * 0.5F) * 5.8F) * trailScale;

            float wLat = Mth.sin(timeSec * (1.3F + h2 * 2.1F) + h1 * 37.0F) * 0.42F;
            float wVert = Mth.cos(timeSec * (1.1F + h3 * 1.9F) + h4 * 29.0F) * 0.36F;

            float lat = restX * 0.6F + driftLat * life + wLat * (0.25F + life * 0.85F);
            float vert = (restY - 0.8F) * 0.5F + driftVert * life + wVert * (0.25F + life * 0.85F);
            float back = driftBack * life + 0.15F;

            float tx = -fx * back + rx * lat + ux * vert;
            float ty = 0.78F - fy * back + ry * lat + uy * vert;
            float tz = -fz * back + rz * lat + uz * vert;

            float ease = smoothstep(Mth.clamp(scatterFactor * 1.15F - h1 * 0.15F, 0.0F, 1.0F));
            float px = Mth.lerp(ease, sx0, tx);
            float py = Mth.lerp(ease, restY, ty);
            float pz = Mth.lerp(ease, sz0, tz);

            float twinkle = 0.55F + 0.45F * Mth.sin(timeSec * (4.0F + h3 * 7.0F) + h2 * 53.0F);
            float fadeIn = smoothstep(Mth.clamp(life / 0.10F, 0.0F, 1.0F));
            float fadeOut = 1.0F - smoothstep(Mth.clamp((life - 0.72F) / 0.28F, 0.0F, 1.0F));

            int argb = elytraWingColor(u, v, h1);
            boolean sparkle = h4 > 0.48F && ease > 0.25F;
            if (sparkle) {
                int tint = h2 > 0.5F ? 0xFFFFFFFF : 0xFFFFF5D0;
                argb = VoxelPoint.lerpArgb(argb, tint, 0.72F * twinkle);
            }
            float visAlpha = Mth.lerp(ease, 1.0F, fadeIn * fadeOut * (0.70F + 0.30F * twinkle));
            int alpha = (int) (245.0F * fadeAlpha * Mth.clamp(visAlpha, 0.0F, 1.0F));

            rv.x = px;
            rv.y = py;
            rv.z = pz;
            rv.halfSize = (0.014F + 0.018F * h2) * (0.76F + 0.34F * twinkle);
            rv.emissive = sparkle && twinkle > 0.68F;
            unpackColor(rv, argb, alpha);
        }

        return st.elytraFlightOut;
    }

    private static int elytraWingColor(float u, float v, float seed) {
        if (u > 0.82F || v > 0.85F) return 0xFFC5D2E4;
        if (seed > 0.68F) return 0xFFA2AEBE;
        if (seed > 0.34F) return 0xFF838E9F;
        return 0xFF667082;
    }

    public static List<VoxelCubeBatchRenderer.RenderVoxel> computeFrameVoxels(
            AnimState st,
            Identifier skinTex,
            boolean slimSkin,
            int[] armorPalette,
            ClientLevel level,
            BlockPos pos,
            Entity dummyMob,
            EntityRenderState mobState,
            double velX, double velY, double velZ,
            float bodyYawDeg,
            boolean onGround,
            float walkPos,
            float walkSpeed,
            long nowMs
    ) {
        return computeFrameVoxels(
                st, skinTex, slimSkin, armorPalette, level, pos, dummyMob, mobState,
                velX, velY, velZ, bodyYawDeg, onGround, walkPos, walkSpeed,
                0.0F, 0.0F, 0.0F, 0.0F, nowMs
        );
    }

    public static List<VoxelCubeBatchRenderer.RenderVoxel> computeFrameVoxels(
            AnimState st,
            Identifier skinTex,
            boolean slimSkin,
            int[] armorPalette,
            ClientLevel level,
            BlockPos pos,
            Entity dummyMob,
            EntityRenderState mobState,
            double velX, double velY, double velZ,
            float bodyYawDeg,
            boolean onGround,
            float walkPos,
            float walkSpeed,
            float yawRateDeg,
            float headYawRelDeg,
            float headPitchDeg,
            float attackAnim,
            long nowMs
    ) {
        double px = pos != null ? pos.getX() + 0.5 : 0.0;
        double py = pos != null ? pos.getY() : 0.0;
        double pz = pos != null ? pos.getZ() + 0.5 : 0.0;
        return computeFrameVoxels(
                st, skinTex, slimSkin, armorPalette, level, pos, px, py, pz, dummyMob, mobState,
                velX, velY, velZ, bodyYawDeg, onGround, walkPos, walkSpeed,
                yawRateDeg, headYawRelDeg, headPitchDeg, attackAnim, nowMs
        );
    }

    public static List<VoxelCubeBatchRenderer.RenderVoxel> computeFrameVoxels(
            AnimState st,
            Identifier skinTex,
            boolean slimSkin,
            int[] armorPalette,
            ClientLevel level,
            BlockPos pos,
            double playerX, double playerY, double playerZ,
            Entity dummyMob,
            EntityRenderState mobState,
            double velX, double velY, double velZ,
            float bodyYawDeg,
            boolean onGround,
            float walkPos,
            float walkSpeed,
            float yawRateDeg,
            float headYawRelDeg,
            float headPitchDeg,
            float attackAnim,
            long nowMs
    ) {
        List<VoxelPoint> skinPts = SkinVoxelSampler.getPlayerVoxels(skinTex, slimSkin, armorPalette);
        List<VoxelPoint> cubeSkinPts = SkinVoxelSampler.getSkinCubeVoxels(skinTex, slimSkin, armorPalette);

        float dt = (st.lastFrameMs > 0L && nowMs >= st.lastFrameMs)
                ? Mth.clamp((nowMs - st.lastFrameMs) * 0.001F, 0.0F, 0.08F)
                : 0.016F;
        st.lastFrameMs = nowMs;

        float timeSec = (nowMs % 1_000_000L) * 0.001F;
        float progress = st.transitionProgress(nowMs);
        boolean transitioning = st.isTransitioning(nowMs);

        if (st.currentData.mode() == MorphMode.SWARM) {
            if (!onGround) {
                if (playerY > st.peakAirY) st.peakAirY = playerY;
            } else if (!st.wasOnGround && st.peakAirY > -1e8 && (st.peakAirY - playerY) >= 3.8) {
                double drop = st.peakAirY - playerY;
                st.triggerClientShatter(nowMs, (float) Mth.clamp(drop / 4.2, 0.9, 2.2));
                st.peakAirY = Double.NEGATIVE_INFINITY;
            } else {
                st.peakAirY = Double.NEGATIVE_INFINITY;
            }
            st.wasOnGround = onGround;
        }

        if (!transitioning && st.currentData.isParticleOnly()) {
            if (st.currentData.mode() == MorphMode.CUBE) {
                return computeStandaloneCube(st, cubeSkinPts, velX, velY, velZ, timeSec);
            }
            return computeAdaptiveSwarm(st, skinPts, level, pos, playerX, playerY, playerZ,
                    velX, velY, velZ, bodyYawDeg, onGround,
                    walkPos, walkSpeed, yawRateDeg, headYawRelDeg, headPitchDeg, attackAnim, dt, timeSec, nowMs);
        }

        List<VoxelPoint> fromPts = resolveFormVoxels(st.previousData, skinPts, cubeSkinPts, level, pos, dummyMob, mobState);
        List<VoxelPoint> toPts = resolveFormVoxels(st.currentData, skinPts, cubeSkinPts, level, pos, dummyMob, mobState);

        boolean toFluid = isFluidBlock(st.currentData);
        boolean fromFluid = isFluidBlock(st.previousData);
        boolean toLava = toFluid && st.currentData.blockState().getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
        boolean fromLava = fromFluid && st.previousData.blockState().getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
        int toFluidColor = toLava ? 0xFFFF6818 : 0xFF3F76E4;
        int fromFluidColor = fromLava ? 0xFFFF6818 : 0xFF3F76E4;

        boolean humanToBlock = !toFluid && (st.previousData.isHuman() || st.previousData.mode() == MorphMode.SWARM) && st.currentData.isBlock();
        boolean blockToHuman = !fromFluid && st.previousData.isBlock() && st.currentData.isHuman();

        float bodyRad = (float) Math.toRadians(bodyYawDeg);
        float cosY = Mth.cos(bodyRad);
        float sinY = Mth.sin(bodyRad);

        int count = Math.min(st.scratchVoxels.size(), Math.min(fromPts.size(), toPts.size()));
        for (int i = 0; i < count; i++) {
            VoxelPoint a = fromPts.get(i);
            VoxelPoint b = toPts.get(i);
            VoxelCubeBatchRenderer.RenderVoxel rv = st.scratchVoxels.get(i);

            float ax = a.x, az = a.z;
            if (st.previousData.isHuman() || st.previousData.mode() == MorphMode.SWARM) {
                ax = a.x * cosY - a.z * sinY;
                az = a.x * sinY + a.z * cosY;
            }
            float bx = b.x, bz = b.z;
            if (st.currentData.isHuman() || st.currentData.mode() == MorphMode.SWARM) {
                bx = b.x * cosY - b.z * sinY;
                bz = b.x * sinY + b.z * cosY;
            }

            float stagger = (a.seed - 0.5F) * 0.14F;
            float tp = Mth.clamp((progress - 0.05F + stagger) / 0.90F, 0.0F, 1.0F);
            float ease = smoothstep(tp);

            float x, y, z;
            int color;
            float swirlStrength;
            boolean emissive = false;

            if (toFluid) {
                float meltT = smoothstep(Mth.clamp((progress + a.heightNorm * 0.14F - 0.04F) / 0.68F, 0.0F, 1.0F));
                float splashAng = a.seed * Mth.TWO_PI + (i * 0.618F);
                float splashRad = (0.28F + a.seed * 0.92F) * meltT;
                float px = ax + Mth.cos(splashAng) * splashRad;
                float pz = az + Mth.sin(splashAng) * splashRad;
                float puddleY = 0.08F + (1.0F - a.seed) * 0.42F + Mth.sin(meltT * Mth.PI) * 0.22F * a.seed;
                x = Mth.lerp(meltT, ax, px);
                y = Mth.lerp(meltT, a.y, puddleY);
                z = Mth.lerp(meltT, az, pz);
                float colT = smoothstep(Mth.clamp((progress - 0.10F) / 0.44F, 0.0F, 1.0F));
                color = VoxelPoint.lerpArgb(a.argb, toFluidColor, colT);
                swirlStrength = Mth.sin(meltT * Mth.PI) * 0.14F;
                emissive = toLava && colT > 0.35F;
            } else if (fromFluid) {
                float riseT = smoothstep(Mth.clamp((progress - 0.08F + stagger * 0.6F) / 0.74F, 0.0F, 1.0F));
                float splashAng = b.seed * Mth.TWO_PI + (i * 0.618F);
                float startRad = (0.35F + b.seed * 0.85F) * (1.0F - riseT);
                float sx = bx + Mth.cos(splashAng) * startRad;
                float sz = bz + Mth.sin(splashAng) * startRad;
                float startY = 0.12F + b.seed * 0.36F;
                x = Mth.lerp(riseT, sx, bx);
                y = Mth.lerp(riseT, startY, b.y);
                z = Mth.lerp(riseT, sz, bz);
                float colT = smoothstep(Mth.clamp((progress - 0.22F) / 0.50F, 0.0F, 1.0F));
                color = VoxelPoint.lerpArgb(fromFluidColor, b.argb, colT);
                swirlStrength = Mth.sin(riseT * Mth.PI) * 0.16F;
                emissive = fromLava && colT < 0.55F;
            } else if (humanToBlock) {
                float posT = smoothstep(Mth.clamp(tp / 0.68F, 0.0F, 1.0F));
                x = Mth.lerp(posT, ax, bx);
                y = Mth.lerp(posT, a.y, b.y);
                z = Mth.lerp(posT, az, bz);

                float colT = smoothstep(Mth.clamp((progress - 0.52F - b.heightNorm * 0.18F) / 0.28F, 0.0F, 1.0F));
                color = VoxelPoint.lerpArgb(a.argb, b.argb, colT);
                swirlStrength = Mth.sin(posT * Mth.PI) * 0.34F + (1.0F - colT) * 0.025F;
            } else if (blockToHuman) {
                float colT = smoothstep(Mth.clamp((progress - 0.04F - (1.0F - a.heightNorm) * 0.14F) / 0.26F, 0.0F, 1.0F));
                color = VoxelPoint.lerpArgb(a.argb, b.argb, colT);

                float posT = smoothstep(Mth.clamp((progress - 0.30F + stagger * 0.7F) / 0.62F, 0.0F, 1.0F));
                x = Mth.lerp(posT, ax, bx);
                y = Mth.lerp(posT, a.y, b.y);
                z = Mth.lerp(posT, az, bz);
                swirlStrength = Mth.sin(posT * Mth.PI) * 0.34F + Mth.sin(colT * Mth.PI) * 0.05F;
            } else {
                x = Mth.lerp(ease, ax, bx);
                y = Mth.lerp(ease, a.y, b.y);
                z = Mth.lerp(ease, az, bz);

                float colT = smoothstep(Mth.clamp((progress - 0.42F - b.heightNorm * 0.16F) / 0.34F, 0.0F, 1.0F));
                color = VoxelPoint.lerpArgb(a.argb, b.argb, colT);
                swirlStrength = Mth.sin(ease * Mth.PI) * 0.38F;
            }

            float angle = a.seed * 6.283185F + timeSec * 6.5F + progress * 5.2F;
            x += Mth.cos(angle) * swirlStrength;
            y += Mth.sin(angle * 1.4F) * swirlStrength * 0.55F;
            z += Mth.sin(angle) * swirlStrength;

            float sizeScale = 1.0F;
            int alpha = 255;
            if (toFluid && progress > 0.42F) {
                float fade = 1.0F - Mth.clamp((progress - 0.42F) / 0.40F, 0.0F, 1.0F);
                sizeScale = 0.15F + 0.85F * fade;
                alpha = (int) (255 * fade);
            } else if (!st.currentData.isParticleOnly() && progress > 0.84F) {
                float fade = 1.0F - Mth.clamp((progress - 0.84F) / 0.16F, 0.0F, 1.0F);
                sizeScale = 0.25F + 0.75F * fade;
                alpha = (int) (255 * fade);
            } else if (!st.previousData.isParticleOnly() && progress < 0.12F) {
                float appear = Mth.clamp(progress / 0.12F, 0.0F, 1.0F);
                sizeScale = 0.4F + 0.6F * appear;
                alpha = (int) (255 * appear);
            }

            float size = Mth.lerp(ease, a.size, b.size) * sizeScale;
            rv.x = x;
            rv.y = y;
            rv.z = z;
            rv.halfSize = size * 0.5F;
            rv.emissive = emissive;
            unpackColor(rv, color, alpha);
        }

        return st.scratchVoxels;
    }

    private static List<VoxelCubeBatchRenderer.RenderVoxel> computeStandaloneCube(
            AnimState st, List<VoxelPoint> cubeSkinPts,
            double velX, double velY, double velZ, float timeSec
    ) {
        int count = Math.min(st.scratchVoxels.size(), cubeSkinPts.size());
        for (int i = 0; i < count; i++) {
            VoxelPoint vp = cubeSkinPts.get(i);
            VoxelCubeBatchRenderer.RenderVoxel rv = st.scratchVoxels.get(i);
            float phase = vp.seed * 6.283185F + timeSec * 3.2F;
            rv.x = vp.x + Mth.cos(phase) * 0.014F - (float) (velX * 0.10);
            rv.y = vp.y + Mth.sin(phase * 1.3F + vp.heightNorm * 4.0F) * 0.012F - (float) (velY * 0.08);
            rv.z = vp.z + Mth.sin(phase * 0.9F) * 0.014F - (float) (velZ * 0.10);
            rv.halfSize = vp.size * 0.5F * (0.95F + 0.08F * Mth.sin(phase));
            unpackColor(rv, vp.argb, 255);
        }
        return st.scratchVoxels;
    }

    private record HoleBarrier(
            float[] holeWorldA,
            float[] holeWorldB,
            int holeCount,
            float playerStrength,
            boolean horizontalPlane,
            Direction.Axis normalAxis,
            float planeCoord,
            float minBandY,
            float maxBandY
    ) {}

    private static Direction.Axis resolveBarrierNormalAxis(
            BlockState state, double px, double pz, double velX, double velZ, BlockPos pos
    ) {
        if ((state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock
                || state.getBlock() instanceof FenceGateBlock) && state.hasProperty(DoorBlock.FACING)) {
            Direction f = state.getValue(DoorBlock.FACING);
            return (f == Direction.NORTH || f == Direction.SOUTH) ? Direction.Axis.Z : Direction.Axis.X;
        }
        if (state.getBlock() instanceof CrossCollisionBlock) {
            boolean ew = (state.hasProperty(CrossCollisionBlock.EAST) && state.getValue(CrossCollisionBlock.EAST))
                    || (state.hasProperty(CrossCollisionBlock.WEST) && state.getValue(CrossCollisionBlock.WEST));
            boolean ns = (state.hasProperty(CrossCollisionBlock.NORTH) && state.getValue(CrossCollisionBlock.NORTH))
                    || (state.hasProperty(CrossCollisionBlock.SOUTH) && state.getValue(CrossCollisionBlock.SOUTH));
            if (ew && !ns) return Direction.Axis.Z;
            if (ns && !ew) return Direction.Axis.X;
        }
        double speed = Math.abs(velX) + Math.abs(velZ);
        if (speed > 0.025) {
            return Math.abs(velX) > Math.abs(velZ) ? Direction.Axis.X : Direction.Axis.Z;
        }
        double dx = Math.abs(px - (pos.getX() + 0.5));
        double dz = Math.abs(pz - (pos.getZ() + 0.5));
        return dx >= dz ? Direction.Axis.X : Direction.Axis.Z;
    }

    private static HoleBarrier findNearbyHoleBarrier(
            ClientLevel level, double px, double py, double pz, double velX, double velY, double velZ
    ) {
        if (level == null) return null;
        BlockPos base = BlockPos.containing(px, py + 0.15, pz);
        BlockPos[] candidates = new BlockPos[]{
                base,
                base.above(),
                base.north(), base.south(), base.east(), base.west(),
                base.above().north(), base.above().south(), base.above().east(), base.above().west(),
                velY < -0.04 ? base.below() : null
        };

        BlockPos bestPos = null;
        BlockState bestState = null;
        BlockPixelHoleScanner.HoleInfo bestInfo = null;
        boolean bestHoriz = false;
        Direction.Axis bestAxis = Direction.Axis.Z;
        float bestPlane = 0.0F;
        float bestStrength = 0.0F;
        float bestMinY = 0.0F;
        float bestMaxY = 2.0F;

        for (BlockPos bp : candidates) {
            if (bp == null) continue;
            BlockState bs = level.getBlockState(bp);
            if (!PixelHoleNavigator.isPerforatedBarrier(bs, level, bp)) continue;

            boolean horizontalPlane = bs.getBlock() instanceof TrapDoorBlock
                    && bs.hasProperty(TrapDoorBlock.OPEN)
                    && !bs.getValue(TrapDoorBlock.OPEN);
            Direction.Axis normalAxis = horizontalPlane
                    ? Direction.Axis.Y
                    : resolveBarrierNormalAxis(bs, px, pz, velX, velZ, bp);

            BlockPos holePos = bp;
            BlockState holeState = bs;
            BlockPixelHoleScanner.HoleInfo info = BlockPixelHoleScanner.getHoleInfo(bs, level, bp, normalAxis);
            boolean isDoor = bs.getBlock() instanceof DoorBlock && bs.hasProperty(DoorBlock.HALF);
            if (!info.hasHoles && isDoor) {
                BlockPos partner = bs.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? bp.above() : bp.below();
                BlockState ps = level.getBlockState(partner);
                if (ps.getBlock() == bs.getBlock()) {
                    BlockPixelHoleScanner.HoleInfo pInfo = BlockPixelHoleScanner.getHoleInfo(ps, level, partner, normalAxis);
                    if (pInfo.hasHoles) {
                        holePos = partner;
                        holeState = ps;
                        info = pInfo;
                    }
                }
            }
            if (!info.hasHoles || info.count <= 0) continue;

            float planeCoord;
            float dist;
            if (horizontalPlane) {
                planeCoord = holePos.getY() + (holeState.hasProperty(TrapDoorBlock.HALF)
                        && holeState.getValue(TrapDoorBlock.HALF) == Half.TOP ? 0.90F : 0.10F);
                double hx = Math.max(0.0, Math.abs(px - (holePos.getX() + 0.5)) - 0.52);
                double hz = Math.max(0.0, Math.abs(pz - (holePos.getZ() + 0.5)) - 0.52);
                double dy = Math.abs((py + 0.55) - planeCoord);
                dist = (float) Math.sqrt(hx * hx + hz * hz + dy * dy);
            } else if ((holeState.getBlock() instanceof DoorBlock || holeState.getBlock() instanceof TrapDoorBlock)
                    && holeState.hasProperty(DoorBlock.FACING)) {
                Direction facing = holeState.getValue(DoorBlock.FACING);
                if (normalAxis == Direction.Axis.Z) {
                    planeCoord = holePos.getZ() + (facing == Direction.SOUTH ? 0.094F : 0.906F);
                    double lateral = Math.max(0.0, Math.abs(px - (holePos.getX() + 0.5)) - 0.55);
                    dist = (float) Math.hypot(Math.abs(pz - planeCoord), lateral);
                } else {
                    planeCoord = holePos.getX() + (facing == Direction.EAST ? 0.094F : 0.906F);
                    double lateral = Math.max(0.0, Math.abs(pz - (holePos.getZ() + 0.5)) - 0.55);
                    dist = (float) Math.hypot(Math.abs(px - planeCoord), lateral);
                }
            } else {
                if (normalAxis == Direction.Axis.Z) {
                    planeCoord = holePos.getZ() + 0.5F;
                    double lateral = Math.max(0.0, Math.abs(px - (holePos.getX() + 0.5)) - 0.55);
                    dist = (float) Math.hypot(Math.abs(pz - planeCoord), lateral);
                } else {
                    planeCoord = holePos.getX() + 0.5F;
                    double lateral = Math.max(0.0, Math.abs(pz - (holePos.getZ() + 0.5)) - 0.55);
                    dist = (float) Math.hypot(Math.abs(px - planeCoord), lateral);
                }
            }

            float strength = Mth.clamp(1.0F - dist / 0.72F, 0.0F, 1.0F);
            if (strength > 0.02F && strength > bestStrength) {
                bestStrength = strength;
                bestPos = holePos;
                bestState = holeState;
                bestInfo = info;
                bestHoriz = horizontalPlane;
                bestAxis = normalAxis;
                bestPlane = planeCoord;
                if (isDoor) {
                    int baseDoorY = bs.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? bp.getY() : bp.getY() - 1;
                    bestMinY = baseDoorY - 0.05F;
                    bestMaxY = baseDoorY + 2.05F;
                } else {
                    boolean blockedAbove = !level.getBlockState(holePos.above())
                            .getCollisionShape(level, holePos.above(), CollisionContext.empty()).isEmpty();
                    bestMinY = holePos.getY() - 0.05F;
                    bestMaxY = blockedAbove ? holePos.getY() + 2.05F : holePos.getY() + 1.05F;
                }
            }
        }

        if (bestPos == null || bestInfo == null) return null;

        List<Float> worldA = new ArrayList<>(128);
        List<Float> worldB = new ArrayList<>(128);
        appendBarrierHoles(worldA, worldB, bestPos, bestInfo, bestHoriz, bestAxis);

        if (!bestHoriz) {
            BlockPos[] sideOffsets = (bestAxis == Direction.Axis.Z)
                    ? new BlockPos[]{bestPos.west(), bestPos.east(), bestPos.above(), bestPos.below()}
                    : new BlockPos[]{bestPos.north(), bestPos.south(), bestPos.above(), bestPos.below()};
            for (BlockPos nb : sideOffsets) {
                BlockState ns = level.getBlockState(nb);
                if (ns.getBlock() == bestState.getBlock() && PixelHoleNavigator.isPerforatedBarrier(ns, level, nb)) {
                    BlockPixelHoleScanner.HoleInfo nInfo = BlockPixelHoleScanner.getHoleInfo(ns, level, nb, bestAxis);
                    if (nInfo.hasHoles && nInfo.count > 0) {
                        appendBarrierHoles(worldA, worldB, nb, nInfo, false, bestAxis);
                        bestMaxY = Math.max(bestMaxY, nb.getY() + 1.05F);
                        bestMinY = Math.min(bestMinY, nb.getY() - 0.05F);
                    }
                }
            }
        }

        int n = Math.min(160, worldA.size());
        if (n <= 0) return null;
        float[] arrA = new float[n];
        float[] arrB = new float[n];
        for (int i = 0; i < n; i++) {
            int src = (int) (((long) i * worldA.size()) / n);
            arrA[i] = worldA.get(src);
            arrB[i] = worldB.get(src);
        }
        return new HoleBarrier(arrA, arrB, n, bestStrength, bestHoriz, bestAxis, bestPlane, bestMinY, bestMaxY);
    }

    private static void appendBarrierHoles(
            List<Float> worldA, List<Float> worldB,
            BlockPos pos, BlockPixelHoleScanner.HoleInfo info,
            boolean horizontalPlane, Direction.Axis normalAxis
    ) {
        for (int i = 0; i < info.count; i++) {
            float u = info.holeU[i];
            float v = info.holeV[i];
            if (horizontalPlane) {
                worldA.add(pos.getX() + u);
                worldB.add(pos.getZ() + v);
            } else if (normalAxis == Direction.Axis.Z) {
                worldA.add(pos.getX() + u);
                worldB.add(pos.getY() + v);
            } else {
                worldA.add(pos.getZ() + u);
                worldB.add(pos.getY() + v);
            }
        }
    }

    private static List<VoxelCubeBatchRenderer.RenderVoxel> computeAdaptiveSwarm(
            AnimState st,
            List<VoxelPoint> skinPts,
            ClientLevel level,
            BlockPos worldPos,
            double playerX, double playerY, double playerZ,
            double velX, double velY, double velZ,
            float bodyYawDeg,
            boolean onGround,
            float walkPos, float walkSpeed,
            float yawRateDeg,
            float headYawRelDeg,
            float headPitchDeg,
            float attackAnim,
            float dt,
            float timeSec,
            long nowMs
    ) {
        SwarmForm curForm = st.curSwarmForm;
        SwarmForm prevForm = st.prevSwarmForm;
        float subMorphT = (st.swarmShapeStartMs > 0L)
                ? Mth.clamp((nowMs - st.swarmShapeStartMs) / (float) SWARM_MORPH_MS, 0.0F, 1.0F)
                : 1.0F;
        boolean subMorphing = subMorphT < 1.0F && prevForm != curForm;

        boolean shattering = st.isShattering(nowMs);
        float shatterT = shattering ? Mth.clamp((nowMs - st.shatterStartMs) / (float) SHATTER_DURATION_MS, 0.0F, 1.0F) : 0.0F;

        List<SwarmShapeTemplates.TemplatePoint> curTpl = SwarmShapeTemplates.getTemplate(curForm);
        List<SwarmShapeTemplates.TemplatePoint> prevTpl = subMorphing ? SwarmShapeTemplates.getTemplate(prevForm) : List.of();

        float bodyRad = (float) Math.toRadians(bodyYawDeg);
        float cosY = Mth.cos(bodyRad);
        float sinY = Mth.sin(bodyRad);

        float horizSpeed = (float) Math.hypot(velX, velZ);
        float fwdSpeed = (float) (velX * (-sinY) + velZ * cosY);
        float absMotion = Math.max(horizSpeed, walkSpeed * 0.22F);

        updateVehicleAnimPhases(st, curForm, fwdSpeed, horizSpeed, (float) velY, yawRateDeg, absMotion, dt);

        float[] tmpA = new float[4];
        float[] tmpB = new float[4];
        HoleBarrier holeBarrier = shattering ? null : findNearbyHoleBarrier(level, playerX, playerY, playerZ, velX, velY, velZ);

        int count = Math.min(st.scratchVoxels.size(), skinPts.size());
        for (int i = 0; i < count; i++) {
            VoxelPoint skin = skinPts.get(i);
            VoxelCubeBatchRenderer.RenderVoxel rv = st.scratchVoxels.get(i);

            evalSwarmPoint(curForm, curTpl, skin, i, st, timeSec, onGround, (float) velY,
                    walkPos, walkSpeed, horizSpeed, headYawRelDeg, headPitchDeg, attackAnim, tmpB);

            float lx = tmpB[0], ly = tmpB[1], lz = tmpB[2], lSize = tmpB[3];
            if (subMorphing) {
                evalSwarmPoint(prevForm, prevTpl, skin, i, st, timeSec, onGround, (float) velY,
                        walkPos, walkSpeed, horizSpeed, headYawRelDeg, headPitchDeg, attackAnim, tmpA);
                float stagger = (skin.seed - 0.5F) * 0.16F;
                float ease = smoothstep(Mth.clamp((subMorphT + stagger) / 0.92F, 0.0F, 1.0F));
                lx = Mth.lerp(ease, tmpA[0], tmpB[0]);
                ly = Mth.lerp(ease, tmpA[1], tmpB[1]);
                lz = Mth.lerp(ease, tmpA[2], tmpB[2]);
                lSize = Mth.lerp(ease, tmpA[3], tmpB[3]);

                float burst = Mth.sin(ease * Mth.PI) * 0.42F;
                float ang = skin.seed * 6.283185F + timeSec * 8.5F + ease * 5.0F;
                lx += Mth.cos(ang) * burst;
                ly += Mth.sin(ang * 1.4F) * burst * 0.65F + burst * 0.22F;
                lz += Mth.sin(ang) * burst;
            }

            float rx = lx * cosY - lz * sinY;
            float rz = lx * sinY + lz * cosY;

            float buzzAmp = (curForm == SwarmForm.HUMANOID) ? 0.008F : 0.006F;
            float phase = skin.seed * 6.283185F + timeSec * 4.4F;
            float fx = rx + Mth.cos(phase) * buzzAmp;
            float fy = ly + Mth.sin(phase * 1.25F + skin.heightNorm * 4.0F) * (buzzAmp * 0.8F);
            float fz = rz + Mth.sin(phase * 0.95F) * buzzAmp;

            if (!shattering && !subMorphing) {

                float lag = (curForm == SwarmForm.HUMANOID) ? (0.14F + skin.seed * 0.34F) : 0.06F;
                fx -= (float) (velX * lag);
                fy -= (float) (velY * lag * (onGround ? 0.25 : 0.65));
                fz -= (float) (velZ * lag);
            }

            if (shattering) {
                if (!st.shatterPhysicsInit) {
                    java.util.concurrent.ThreadLocalRandom rng = java.util.concurrent.ThreadLocalRandom.current();
                    float burst = 2.4F * st.shatterIntensity;
                    for (int j = 0; j < count; j++) {
                        VoxelPoint sp = skinPts.get(j);
                        float sx0 = sp.x * cosY - sp.z * sinY;
                        float sz0 = sp.x * sinY + sp.z * cosY;
                        st.physX[j] = sx0;
                        st.physY[j] = sp.y;
                        st.physZ[j] = sz0;
                        float angle = rng.nextFloat() * Mth.TWO_PI;
                        float horizSpd = (0.75F + rng.nextFloat() * 2.6F) * burst;
                        st.physVx[j] = Mth.cos(angle) * horizSpd + (rng.nextFloat() - 0.5F) * 1.4F;
                        st.physVz[j] = Mth.sin(angle) * horizSpd + (rng.nextFloat() - 0.5F) * 1.4F;
                        st.physVy[j] = (1.6F + rng.nextFloat() * 3.8F) * st.shatterIntensity;
                        st.physBounce[j] = 0.30F + rng.nextFloat() * 0.32F;
                    }
                    st.shatterPhysicsInit = true;
                }
                if (shatterT < 0.56F) {
                    float stepDt = Math.min(dt, 0.045F);
                    float nx = st.physX[i] + st.physVx[i] * stepDt;
                    float ny = st.physY[i] + st.physVy[i] * stepDt;
                    float nz = st.physZ[i] + st.physVz[i] * stepDt;
                    st.physVy[i] -= 19.5F * stepDt;

                    if (ny < 0.04F) {
                        ny = 0.04F;
                        if (st.physVy[i] < -0.25F) {
                            st.physVy[i] = -st.physVy[i] * st.physBounce[i];
                            st.physVx[i] *= 0.72F;
                            st.physVz[i] *= 0.72F;
                        } else {
                            st.physVy[i] = 0.0F;
                            st.physVx[i] *= 0.80F;
                            st.physVz[i] *= 0.80F;
                        }
                    }
                    if (level != null && worldPos != null && (i & 3) == 0) {
                        BlockPos bp = BlockPos.containing(worldPos.getX() + 0.5 + nx, worldPos.getY() + ny, worldPos.getZ() + 0.5 + nz);
                        if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                            st.physVx[i] = -st.physVx[i] * 0.55F;
                            st.physVz[i] = -st.physVz[i] * 0.55F;
                            nx = st.physX[i];
                            nz = st.physZ[i];
                        }
                    }
                    st.physX[i] = nx;
                    st.physY[i] = ny;
                    st.physZ[i] = nz;
                    fx = nx;
                    fy = ny;
                    fz = nz;
                } else {
                    float stagger = (skin.seed - 0.5F) * 0.14F;
                    float p3 = Mth.clamp((shatterT - 0.56F + stagger) / 0.40F, 0.0F, 1.0F);
                    float backEase = smoothstep(p3);
                    float swirl = Mth.sin(backEase * Mth.PI) * 0.28F;
                    float ang = skin.seed * Mth.TWO_PI + backEase * 4.5F;
                    fx = Mth.lerp(backEase, st.physX[i], fx) + Mth.cos(ang) * swirl;
                    fz = Mth.lerp(backEase, st.physZ[i], fz) + Mth.sin(ang) * swirl;
                    fy = Mth.lerp(backEase, st.physY[i], fy) + Mth.sin(backEase * Mth.PI) * 0.22F;
                }
            } else {
                st.shatterPhysicsInit = false;
            }

            if (holeBarrier != null && holeBarrier.playerStrength > 0.02F && !shattering) {
                double vxW = playerX + fx;
                double vyW = playerY + fy;
                double vzW = playerZ + fz;
                boolean inVertBand = holeBarrier.horizontalPlane
                        || (vyW >= holeBarrier.minBandY && vyW <= holeBarrier.maxBandY);
                if (inVertBand) {
                    double dPlane = holeBarrier.horizontalPlane
                            ? (vyW - holeBarrier.planeCoord)
                            : (holeBarrier.normalAxis == Direction.Axis.Z
                            ? (vzW - holeBarrier.planeCoord)
                            : (vxW - holeBarrier.planeCoord));
                    float voxelProx = Mth.clamp(1.0F - (float) (Math.abs(dPlane) / 0.56), 0.0F, 1.0F);
                    float pinch = smoothstep(voxelProx * Mth.clamp(holeBarrier.playerStrength * 1.35F, 0.0F, 1.0F));
                    if (pinch > 0.01F) {
                        float qA = (float) (holeBarrier.horizontalPlane
                                ? vxW
                                : (holeBarrier.normalAxis == Direction.Axis.Z ? vxW : vzW));
                        float qB = (float) (holeBarrier.horizontalPlane ? vzW : vyW);
                        qA += (skin.seed - 0.5F) * 0.16F;
                        qB += (Mth.sin(skin.seed * 19.3F) * 0.08F);

                        int bestIdx = 0;
                        float bestD2 = Float.MAX_VALUE;
                        for (int h = 0; h < holeBarrier.holeCount; h++) {
                            float da = holeBarrier.holeWorldA[h] - qA;
                            float db = holeBarrier.holeWorldB[h] - qB;
                            float d2 = da * da + db * db;
                            if (d2 < bestD2) {
                                bestD2 = d2;
                                bestIdx = h;
                            }
                        }

                        float targetA = holeBarrier.holeWorldA[bestIdx]
                                + Mth.cos(timeSec * 11.0F + skin.seed * Mth.TWO_PI) * 0.014F;
                        float targetB = holeBarrier.holeWorldB[bestIdx]
                                + Mth.sin(timeSec * 10.5F + skin.seed * Mth.TWO_PI) * 0.014F;
                        float flowWave = Mth.sin(timeSec * 5.5F + skin.seed * Mth.TWO_PI) * 0.09F * pinch;
                        float streamStretch = ((skin.seed - 0.5F) * 0.34F * pinch) + flowWave;

                        if (holeBarrier.horizontalPlane) {
                            fx = Mth.lerp(pinch, fx, (float) (targetA - playerX));
                            fz = Mth.lerp(pinch, fz, (float) (targetB - playerZ));
                            fy += streamStretch;
                        } else if (holeBarrier.normalAxis == Direction.Axis.Z) {
                            fx = Mth.lerp(pinch, fx, (float) (targetA - playerX));
                            fy = Mth.lerp(pinch, fy, (float) (targetB - playerY));
                            fz += streamStretch;
                        } else {
                            fz = Mth.lerp(pinch, fz, (float) (targetA - playerZ));
                            fy = Mth.lerp(pinch, fy, (float) (targetB - playerY));
                            fx += streamStretch;
                        }
                        lSize *= Mth.lerp(pinch, 1.0F, 0.58F);
                    }
                }
            }

            rv.x = fx;
            rv.y = fy;
            rv.z = fz;
            rv.halfSize = lSize * 0.5F * (0.96F + 0.05F * Mth.sin(phase));
            rv.emissive = false;
            unpackColor(rv, skin.argb, 255);
        }

        return st.scratchVoxels;
    }

    private static void updateVehicleAnimPhases(
            AnimState st, SwarmForm form,
            float fwdSpeed, float horizSpeed, float velY, float yawRateDeg, float absMotion, float dt
    ) {

        float turnSteer = Mth.clamp(yawRateDeg * 0.14F, -1.0F, 1.0F);
        float fwdSign = Math.abs(fwdSpeed) > 0.015F ? Math.signum(fwdSpeed) : (absMotion > 0.025F ? 1.0F : 0.0F);
        float baseRowSpeed = Math.max(Math.abs(fwdSpeed), absMotion) * 26.0F;

        float leftDrive = (fwdSign != 0.0F ? fwdSign * Math.max(4.5F, baseRowSpeed) : 0.0F)
                + (turnSteer > 0.08F ? turnSteer * 7.5F : 0.0F);
        float rightDrive = (fwdSign != 0.0F ? fwdSign * Math.max(4.5F, baseRowSpeed) : 0.0F)
                + (turnSteer < -0.08F ? (-turnSteer) * 7.5F : 0.0F);

        boolean leftRowing = Math.abs(leftDrive) > 0.35F;
        boolean rightRowing = Math.abs(rightDrive) > 0.35F;

        st.leftOarPhase += leftDrive * dt;
        st.rightOarPhase += rightDrive * dt;
        st.leftOarActivity = Mth.lerp(Mth.clamp(dt * 8.0F, 0.0F, 1.0F), st.leftOarActivity, leftRowing ? 1.0F : 0.0F);
        st.rightOarActivity = Mth.lerp(Mth.clamp(dt * 8.0F, 0.0F, 1.0F), st.rightOarActivity, rightRowing ? 1.0F : 0.0F);

        float travelDir = Math.abs(fwdSpeed) > 0.01F ? fwdSpeed : (absMotion > 0.025F ? absMotion : 0.0F);
        st.wheelPhase += travelDir * dt * 42.0F;
        st.orbRollPhase += travelDir * dt * 24.0F;

        float climbMotion = horizSpeed + Math.abs(velY);
        if (climbMotion > 0.02F) {
            st.climberPhase += (4.0F + climbMotion * 32.0F) * dt;
        }

        if (horizSpeed > 0.03F) {
            st.sledPushPhase += (5.0F + horizSpeed * 18.0F) * dt;
        }

        float targetRoll = switch (form) {
            case BOAT -> Mth.clamp(-yawRateDeg * 0.018F, -0.16F, 0.16F);
            case MINECART -> Mth.clamp(-yawRateDeg * 0.020F, -0.18F, 0.18F);
            case SLED -> Mth.clamp(-yawRateDeg * 0.032F, -0.26F, 0.26F);
            case LAVA_RAFT -> Mth.clamp(-yawRateDeg * 0.012F, -0.10F, 0.10F);
            default -> 0.0F;
        };
        float targetPitch = switch (form) {
            case BOAT -> Mth.clamp(fwdSpeed * 0.30F, -0.08F, 0.14F);
            case SLED -> Mth.clamp(-horizSpeed * 0.18F, -0.10F, 0.0F);
            default -> 0.0F;
        };
        float blend = Mth.clamp(dt * 9.0F, 0.0F, 1.0F);
        st.smoothRoll = Mth.lerp(blend, st.smoothRoll, targetRoll);
        st.smoothPitch = Mth.lerp(blend, st.smoothPitch, targetPitch);
    }

    private static void evalSwarmPoint(
            SwarmForm form,
            List<SwarmShapeTemplates.TemplatePoint> tpl,
            VoxelPoint skin,
            int idx,
            AnimState st,
            float timeSec,
            boolean onGround,
            float velY,
            float walkPos, float walkSpeed,
            float horizSpeed,
            float headYawRelDeg,
            float headPitchDeg,
            float attackAnim,
            float[] out
    ) {
        if (form == SwarmForm.HUMANOID || tpl == null || tpl.isEmpty()) {
            evalHumanoidPoint(skin, timeSec, onGround, velY, walkPos, walkSpeed, headYawRelDeg, headPitchDeg, attackAnim, out);
            return;
        }

        SwarmShapeTemplates.TemplatePoint tp = tpl.get(Math.min(idx, tpl.size() - 1));
        float x = tp.x();
        float y = tp.y();
        float z = tp.z();
        int tag = tp.partTag();

        switch (form) {
            case BOAT -> {

                if (tag == SwarmShapeTemplates.PART_LEFT || tag == SwarmShapeTemplates.PART_RIGHT) {
                    boolean isLeft = (tag == SwarmShapeTemplates.PART_LEFT);
                    float side = isLeft ? 1.0F : -1.0F;
                    float phase = isLeft ? st.leftOarPhase : st.rightOarPhase;
                    float active = isLeft ? st.leftOarActivity : st.rightOarActivity;

                    float pivotX = side * 0.56F;
                    float pivotY = 0.56F;
                    float pivotZ = 0.08F;

                    float sweepYaw = Mth.sin(phase) * (0.64F * active) * side;
                    float dipRoll = (-Mth.cos(phase) * 0.34F * active + (1.0F - active) * 0.16F) * side;

                    float dx = x - pivotX;
                    float dy = y - pivotY;
                    float dz = z - pivotZ;

                    float cd = Mth.cos(dipRoll), sd = Mth.sin(dipRoll);
                    float rx1 = dx * cd - dy * sd;
                    float ry1 = dx * sd + dy * cd;

                    float cs = Mth.cos(sweepYaw), sn = Mth.sin(sweepYaw);
                    float rx2 = rx1 * cs - dz * sn;
                    float rz2 = rx1 * sn + dz * cs;

                    x = pivotX + rx2;
                    y = pivotY + ry1;
                    z = pivotZ + rz2;
                }

                float waveBob = Mth.sin(timeSec * 3.0F) * 0.032F;
                float wavePitch = Mth.sin(timeSec * 2.4F) * 0.035F
                        + st.smoothPitch
                        + Mth.sin((st.leftOarPhase + st.rightOarPhase) * 0.5F) * 0.045F * Math.max(st.leftOarActivity, st.rightOarActivity);
                float waveRoll = Mth.cos(timeSec * 2.1F) * 0.032F + st.smoothRoll;

                float[] tilted = tiltAroundCenter(x, y, z, 0.32F, wavePitch, waveRoll);
                x = tilted[0];
                y = tilted[1] + waveBob;
                z = tilted[2];
            }
            case MINECART -> {
                float moveFactor = Mth.clamp(horizSpeed * 4.5F, 0.0F, 1.0F);
                float railJolt = Mth.abs(Mth.sin(st.wheelPhase * 1.4F)) * 0.022F * moveFactor;
                float swayRoll = st.smoothRoll + Mth.sin(st.wheelPhase * 0.7F) * 0.020F * moveFactor;
                float[] tilted = tiltAroundCenter(x, y, z, 0.28F, 0.0F, swayRoll);
                x = tilted[0];
                y = tilted[1] + railJolt;
                z = tilted[2];
            }
            case ORB -> {

                float cy = 0.44F;
                float dy = y - cy;
                float cs = Mth.cos(st.orbRollPhase), sn = Mth.sin(st.orbRollPhase);
                y = cy + dy * cs - z * sn;
                z = dy * sn + z * cs;
            }
            case CLIMBER -> {

                if (tag == SwarmShapeTemplates.PART_LEFT || tag == SwarmShapeTemplates.PART_RIGHT) {
                    int pairIdx = z > 0.28F ? 0 : (z > 0.04F ? 1 : (z > -0.22F ? 2 : 3));
                    float legGroup = ((tag == SwarmShapeTemplates.PART_LEFT) ? 0.0F : Mth.PI)
                            + ((pairIdx % 2 == 0) ? 0.0F : Mth.PI);
                    float stride = Mth.sin(st.climberPhase + legGroup);
                    float lift = Math.max(0.0F, Mth.cos(st.climberPhase + legGroup));
                    y += lift * 0.12F;
                    z += stride * 0.105F;
                }

                if (!onGround && velY > 0.05F) {
                    float[] tilted = tiltAroundCenter(x, y, z, 0.45F, 0.48F, 0.0F);
                    x = tilted[0];
                    y = tilted[1];
                    z = tilted[2];
                }
            }
            case LAVA_RAFT -> {

                if (tag == SwarmShapeTemplates.PART_LEFT || tag == SwarmShapeTemplates.PART_RIGHT) {
                    boolean isLeft = (tag == SwarmShapeTemplates.PART_LEFT);
                    float side = isLeft ? 1.0F : -1.0F;
                    float phase = (isLeft ? st.leftOarPhase : st.rightOarPhase) * 0.85F;
                    float active = isLeft ? st.leftOarActivity : st.rightOarActivity;
                    float pivotX = side * 0.56F;
                    float pivotY = 0.44F;
                    float pivotZ = 0.06F;
                    float sweepYaw = Mth.sin(phase) * (0.56F * active) * side;
                    float dipRoll = (-Mth.cos(phase) * 0.28F * active + (1.0F - active) * 0.14F) * side;

                    float dx = x - pivotX, dy = y - pivotY, dz = z - pivotZ;
                    float cd = Mth.cos(dipRoll), sd = Mth.sin(dipRoll);
                    float rx1 = dx * cd - dy * sd;
                    float ry1 = dx * sd + dy * cd;
                    float cs = Mth.cos(sweepYaw), sn = Mth.sin(sweepYaw);
                    x = pivotX + (rx1 * cs - dz * sn);
                    y = pivotY + ry1;
                    z = pivotZ + (rx1 * sn + dz * cs);
                }
                float magmaBob = Mth.sin(timeSec * 1.9F) * 0.042F;
                float magmaPitch = Mth.sin(timeSec * 1.6F) * 0.040F;
                float magmaRoll = Mth.cos(timeSec * 1.4F) * 0.036F + st.smoothRoll;
                float[] tilted = tiltAroundCenter(x, y, z, 0.25F, magmaPitch, magmaRoll);
                x = tilted[0];
                y = tilted[1] + magmaBob;
                z = tilted[2];
            }
            case SLED -> {

                if (tag == SwarmShapeTemplates.PART_LEFT || tag == SwarmShapeTemplates.PART_RIGHT) {
                    float move = Mth.clamp(horizSpeed * 4.5F, 0.0F, 1.0F);
                    float push = Mth.sin(st.sledPushPhase) * 0.45F * move;
                    float pivotY = 0.50F, pivotZ = 0.10F;
                    float dy = y - pivotY, dz = z - pivotZ;
                    float cs = Mth.cos(push), sn = Mth.sin(push);
                    y = pivotY + dy * cs - dz * sn;
                    z = pivotZ + dy * sn + dz * cs;
                }
                float glideBob = Mth.sin(timeSec * 6.5F) * (horizSpeed > 0.04F ? 0.016F : 0.004F);
                float[] tilted = tiltAroundCenter(x, y, z, 0.26F, st.smoothPitch, st.smoothRoll);
                x = tilted[0];
                y = tilted[1] + glideBob;
                z = tilted[2];
            }
            default -> {}
        }

        out[0] = x;
        out[1] = y;
        out[2] = z;
        out[3] = tp.size();
    }

    private static void evalHumanoidPoint(
            VoxelPoint skin,
            float timeSec,
            boolean onGround,
            float velY,
            float walkPos, float walkSpeed,
            float headYawRelDeg,
            float headPitchDeg,
            float attackAnim,
            float[] out
    ) {
        float x = skin.x;
        float y = skin.y;
        float z = skin.z;
        float swing = Mth.sin(walkPos * 0.6662F) * Math.min(1.0F, walkSpeed) * 0.65F;
        float idleSway = Mth.sin(timeSec * 2.2F) * 0.045F;
        float fallLift = (!onGround && velY < -0.18F) ? Mth.clamp(-velY * 1.4F, 0.0F, 1.05F) : 0.0F;

        switch (skin.partId) {
            case VoxelPoint.PART_HEAD -> {

                float dy = y - 1.38F;
                float pitchRad = (float) Math.toRadians(Mth.clamp(headPitchDeg, -70.0F, 70.0F));
                float cp = Mth.cos(pitchRad), sp = Mth.sin(pitchRad);
                float y1 = dy * cp - z * sp;
                float z1 = dy * sp + z * cp;

                float yawRad = (float) Math.toRadians(Mth.clamp(headYawRelDeg, -75.0F, 75.0F));
                float cy = Mth.cos(yawRad), sy = Mth.sin(yawRad);
                float nx = x * cy - z1 * sy;
                float nz = x * sy + z1 * cy;
                x = nx;
                z = nz;
                y = 1.38F + y1;
            }
            case VoxelPoint.PART_RIGHT_ARM -> {
                float armPitch = -swing * 0.90F + idleSway + fallLift * 1.15F;
                if (attackAnim > 0.01F) {
                    armPitch += Mth.sin(Mth.sqrt(attackAnim) * Mth.PI) * 1.35F;
                }
                float dy = y - 1.30F;
                float c = Mth.cos(armPitch), s = Mth.sin(armPitch);
                y = 1.30F + dy * c - z * s;
                z = dy * s + z * c;
                if (fallLift > 0.05F) {
                    x -= fallLift * 0.08F * (1.30F - Math.min(1.30F, y));
                }
            }
            case VoxelPoint.PART_LEFT_ARM -> {
                float armPitch = swing * 0.90F - idleSway + fallLift * 1.15F;
                float dy = y - 1.30F;
                float c = Mth.cos(armPitch), s = Mth.sin(armPitch);
                y = 1.30F + dy * c - z * s;
                z = dy * s + z * c;
                if (fallLift > 0.05F) {
                    x += fallLift * 0.08F * (1.30F - Math.min(1.30F, y));
                }
            }
            case VoxelPoint.PART_RIGHT_LEG -> {
                float legPitch = swing * 0.95F;
                float dy = y - 0.72F;
                float c = Mth.cos(legPitch), s = Mth.sin(legPitch);
                y = 0.72F + dy * c - z * s;
                z = dy * s + z * c;
            }
            case VoxelPoint.PART_LEFT_LEG -> {
                float legPitch = -swing * 0.95F;
                float dy = y - 0.72F;
                float c = Mth.cos(legPitch), s = Mth.sin(legPitch);
                y = 0.72F + dy * c - z * s;
                z = dy * s + z * c;
            }
            default -> {

                y += Mth.sin(timeSec * 2.4F) * 0.006F;
            }
        }
        out[0] = x;
        out[1] = y;
        out[2] = z;
        out[3] = skin.size;
    }

    private static float[] tiltAroundCenter(float x, float y, float z, float pivotY, float pitchRad, float rollRad) {
        float dy = y - pivotY;

        if (Math.abs(pitchRad) > 0.0005F) {
            float cp = Mth.cos(pitchRad), sp = Mth.sin(pitchRad);
            float ny = dy * cp + z * sp;
            float nz = -dy * sp + z * cp;
            dy = ny;
            z = nz;
        }

        if (Math.abs(rollRad) > 0.0005F) {
            float cr = Mth.cos(rollRad), sr = Mth.sin(rollRad);
            float nx = x * cr - dy * sr;
            float ny = x * sr + dy * cr;
            x = nx;
            dy = ny;
        }
        return new float[]{x, pivotY + dy, z};
    }

    private static List<VoxelPoint> resolveFormVoxels(
            MorphData data,
            List<VoxelPoint> skinPts,
            List<VoxelPoint> cubeSkinPts,
            ClientLevel level,
            BlockPos pos,
            Entity dummyMob,
            EntityRenderState mobState
    ) {
        if (data == null || data.isHuman() || data.mode() == MorphMode.SWARM) return skinPts;
        if (data.isPlayerDisguise()) {
            var targetSkin = PlayerDisguiseSkinCache.resolveSkin(data.playerName());
            if (targetSkin != null) {
                return SkinVoxelSampler.getPlayerVoxels(
                        targetSkin.body().texturePath(),
                        targetSkin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM);
            }
            return skinPts;
        }
        if (data.mode() == MorphMode.CUBE) return cubeSkinPts;
        if (data.isBlock()) return BlockVoxelSampler.getBlockVoxels(data.blockState(), level, pos);
        if (data.isMob()) return MobVoxelSampler.getMobVoxels(data.resolveEntityType(), dummyMob, mobState);
        return skinPts;
    }

    private static void unpackColor(VoxelCubeBatchRenderer.RenderVoxel rv, int argb, int alphaOverride) {
        rv.r = (argb >>> 16) & 0xFF;
        rv.g = (argb >>> 8) & 0xFF;
        rv.b = argb & 0xFF;
        rv.a = Math.max(0, Math.min(255, alphaOverride));
    }

    private static float smoothstep(float t) {
        return t * t * (3.0F - 2.0F * t);
    }
}
