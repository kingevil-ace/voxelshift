package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.SwarmForm;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoxelSwarmAnimator {
    private static final long TRANSITION_DURATION_MS = 1150L;
    private static final long SWARM_MORPH_MS = 520L;
    private static final long SHATTER_DURATION_MS = 1280L;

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
        public double minAirVelY = 0.0;
        public int lastSecondaryCd = 0;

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

        public AnimState() {
            for (int i = 0; i < SkinVoxelSampler.TARGET_VOXEL_COUNT; i++) {
                scratchVoxels.add(new VoxelCubeBatchRenderer.RenderVoxel());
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
            if (nowMs - shatterStartMs < 350L) return;
            shatterStartMs = nowMs;
            shatterIntensity = Mth.clamp(intensity, 0.7F, 1.8F);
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
                if (latest.secondaryCooldownTicks() > st.lastSecondaryCd + 4) {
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

    public static boolean shouldRenderSolidTarget(AnimState st, long nowMs) {
        float p = st.transitionProgress(nowMs);
        if (st.currentData.isBlock() || st.currentData.isMob()) {
            return !st.isTransitioning(nowMs) || p >= 0.84F;
        }
        if ((st.previousData.isBlock() || st.previousData.isMob()) && st.isTransitioning(nowMs)) {
            return p < 0.12F;
        }
        return false;
    }

    public static boolean shouldRenderVoxels(AnimState st, long nowMs) {
        if (st.currentData.isParticleOnly()) return true;
        return st.isTransitioning(nowMs);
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
                if (velY < st.minAirVelY) st.minAirVelY = velY;
            } else if (!st.wasOnGround && st.minAirVelY < -0.38) {
                st.triggerClientShatter(nowMs, (float) Mth.clamp(-st.minAirVelY * 1.65, 0.85, 1.75));
                st.minAirVelY = 0.0;
            } else {
                st.minAirVelY = 0.0;
            }
            st.wasOnGround = onGround;
        }

        if (!transitioning && st.currentData.isParticleOnly()) {
            if (st.currentData.mode() == MorphMode.CUBE) {
                return computeStandaloneCube(st, cubeSkinPts, velX, velY, velZ, timeSec);
            }
            return computeAdaptiveSwarm(st, skinPts, velX, velY, velZ, bodyYawDeg, onGround,
                    walkPos, walkSpeed, yawRateDeg, headYawRelDeg, headPitchDeg, attackAnim, dt, timeSec, nowMs);
        }

        List<VoxelPoint> fromPts = resolveFormVoxels(st.previousData, skinPts, cubeSkinPts, level, pos, dummyMob, mobState);
        List<VoxelPoint> toPts = resolveFormVoxels(st.currentData, skinPts, cubeSkinPts, level, pos, dummyMob, mobState);

        boolean humanToBlock = (st.previousData.isHuman() || st.previousData.mode() == MorphMode.SWARM) && st.currentData.isBlock();
        boolean blockToHuman = st.previousData.isBlock() && st.currentData.isHuman();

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

            if (humanToBlock) {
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
            if (!st.currentData.isParticleOnly() && progress > 0.84F) {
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

    private static List<VoxelCubeBatchRenderer.RenderVoxel> computeAdaptiveSwarm(
            AnimState st,
            List<VoxelPoint> skinPts,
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
                boolean isHead = (skin.partId == VoxelPoint.PART_HEAD)
                        || (skin.partId == VoxelPoint.PART_GENERIC && skin.heightNorm >= 0.72F);
                float dirAngle = skin.seed * 6.283185F + (i * 0.618034F) * 6.283185F;
                float radialDist = isHead
                        ? (0.04F + skin.seed * 0.08F)
                        : (0.75F + skin.seed * 2.35F) * st.shatterIntensity;
                float sxTarget = isHead ? (rx * 0.92F) : (Mth.cos(dirAngle) * radialDist);
                float szTarget = isHead ? (rz * 0.92F) : (Mth.sin(dirAngle) * radialDist);
                float syGround = isHead ? (0.04F + (skin.y - 1.38F) * 0.95F) : (0.045F + skin.seed * 0.045F);

                if (shatterT < 0.44F) {
                    float p1 = shatterT / 0.44F;
                    float outEase = 1.0F - (1.0F - p1) * (1.0F - p1);
                    float hop = isHead
                            ? (Mth.sin(p1 * Mth.PI) * 0.10F)
                            : (Mth.abs(Mth.sin(p1 * Mth.PI * 1.65F)) * (1.0F - p1 * 0.75F) * (0.55F + skin.seed * 0.65F));
                    fx = Mth.lerp(outEase, fx, sxTarget);
                    fz = Mth.lerp(outEase, fz, szTarget);
                    fy = Math.max(0.04F, Mth.lerp(outEase, fy, syGround) + hop);
                } else if (shatterT < 0.58F) {
                    float tremble = Mth.sin(timeSec * 28.0F + skin.seed * 12.0F) * 0.012F;
                    fx = sxTarget + tremble;
                    fy = syGround;
                    fz = szTarget - tremble;
                } else {
                    float stagger = (skin.seed - 0.5F) * 0.12F;
                    float p3 = Mth.clamp((shatterT - 0.58F + stagger) / 0.38F, 0.0F, 1.0F);
                    float backEase = smoothstep(p3);
                    float swirl = Mth.sin(backEase * Mth.PI) * 0.36F;
                    float ang = dirAngle + backEase * 4.2F;
                    fx = Mth.lerp(backEase, sxTarget, fx) + Mth.cos(ang) * swirl;
                    fz = Mth.lerp(backEase, szTarget, fz) + Mth.sin(ang) * swirl;
                    fy = Mth.lerp(backEase, syGround, fy) + Mth.sin(backEase * Mth.PI) * 0.28F;
                }
            }

            rv.x = fx;
            rv.y = fy;
            rv.z = fz;
            rv.halfSize = lSize * 0.5F * (0.96F + 0.06F * Mth.sin(phase));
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

                if (tag >= SwarmShapeTemplates.PART_WHEEL_FL && tag <= SwarmShapeTemplates.PART_WHEEL_BR) {
                    float wcy = 0.14F;
                    float wcz = (tag == SwarmShapeTemplates.PART_WHEEL_FL || tag == SwarmShapeTemplates.PART_WHEEL_FR) ? 0.34F : -0.34F;
                    float dy = y - wcy;
                    float dz = z - wcz;
                    float cs = Mth.cos(st.wheelPhase), sn = Mth.sin(st.wheelPhase);
                    y = wcy + dy * cs - dz * sn;
                    z = wcz + dy * sn + dz * cs;
                } else {

                    float moveFactor = Mth.clamp(horizSpeed * 4.5F, 0.0F, 1.0F);
                    float railJolt = Mth.abs(Mth.sin(st.wheelPhase * 1.4F)) * 0.028F * moveFactor;
                    float swayRoll = st.smoothRoll + Mth.sin(st.wheelPhase * 0.7F) * 0.025F * moveFactor;
                    float[] tilted = tiltAroundCenter(x, y, z, 0.30F, 0.0F, swayRoll);
                    x = tilted[0];
                    y = tilted[1] + railJolt;
                    z = tilted[2];
                }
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
