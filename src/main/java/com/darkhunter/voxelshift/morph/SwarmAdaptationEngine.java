package com.darkhunter.voxelshift.morph;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SwarmAdaptationEngine {
    public static final int SHATTER_ANIM_TICKS = 26;

    private static final class FallTracker {
        boolean wasOnGround = true;
        double peakFallDistance = 0.0;
        double minAirVelY = 0.0;
        long lastShatterTick = -100L;
        int leaveSurfaceGraceTicks = 0;
    }

    private static final Map<UUID, FallTracker> FALL_TRACKERS = new ConcurrentHashMap<>();

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) FALL_TRACKERS.remove(uuid);
    }

    public static SwarmForm resolveEffectiveForm(Player player, MorphData cur) {
        if (player == null || cur == null || cur.mode() != MorphMode.SWARM) return SwarmForm.HUMANOID;
        SwarmForm synced = SwarmForm.fromMorphData(cur);
        if (cur.specialToggle()) return synced;
        if (player.level() != null && player.level().isClientSide()) {
            SwarmForm detected = detectEnvironmentForm(player);
            if (detected != SwarmForm.HUMANOID) return detected;
        }
        return synced;
    }

    public static boolean isTouchingClimbableWall(Player player) {
        if (player == null || player.level() == null) return false;
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        if (level.getBlockState(feet).is(BlockTags.CLIMBABLE)
                || level.getBlockState(feet.above()).is(BlockTags.CLIMBABLE)) {
            return true;
        }
        if (player.horizontalCollision) {
            return true;
        }

        AABB box = player.getBoundingBox();
        double eps = 0.10;
        double yLow = box.minY + 0.25;
        double yHigh = Math.max(yLow + 0.35, box.maxY - 0.15);
        double midX = (box.minX + box.maxX) * 0.5;
        double midZ = (box.minZ + box.maxZ) * 0.5;

        boolean eastLow  = hasSolidWallAt(level, box.maxX + eps, yLow, midZ);
        boolean eastHigh = hasSolidWallAt(level, box.maxX + eps, yHigh, midZ);
        boolean westLow  = hasSolidWallAt(level, box.minX - eps, yLow, midZ);
        boolean westHigh = hasSolidWallAt(level, box.minX - eps, yHigh, midZ);
        boolean southLow  = hasSolidWallAt(level, midX, yLow, box.maxZ + eps);
        boolean southHigh = hasSolidWallAt(level, midX, yHigh, box.maxZ + eps);
        boolean northLow  = hasSolidWallAt(level, midX, yLow, box.minZ - eps);
        boolean northHigh = hasSolidWallAt(level, midX, yHigh, box.minZ - eps);

        boolean hitEast  = eastLow && eastHigh;
        boolean hitWest  = westLow && westHigh;
        boolean hitSouth = southLow && southHigh;
        boolean hitNorth = northLow && northHigh;

        if (!player.onGround()) {

            if (eastLow || eastHigh || westLow || westHigh || southLow || southHigh || northLow || northHigh) {
                return true;
            }
            return false;
        }

        if (!(hitEast || hitWest || hitSouth || hitNorth)) {
            return false;
        }

        Vec3 look = player.getLookAngle();
        Vec3 vel = player.getDeltaMovement();
        double moveX = Math.abs(player.getX() - player.xOld) > Math.abs(vel.x) ? (player.getX() - player.xOld) : vel.x;
        double moveZ = Math.abs(player.getZ() - player.zOld) > Math.abs(vel.z) ? (player.getZ() - player.zOld) : vel.z;

        if (hitEast  && (look.x > 0.25 || moveX > 0.006)) return true;
        if (hitWest  && (look.x < -0.25 || moveX < -0.006)) return true;
        if (hitSouth && (look.z > 0.25 || moveZ > 0.006)) return true;
        if (hitNorth && (look.z < -0.25 || moveZ < -0.006)) return true;
        return false;
    }

    private static boolean hasSolidWallAt(Level level, double x, double y, double z) {
        BlockPos bp = BlockPos.containing(x, y, z);
        BlockState st = level.getBlockState(bp);
        if (st.isAir() || BaseRailBlock.isRail(st) || PixelHoleNavigator.hasPixelHoles(st, level, bp)) return false;
        VoxelShape shape = st.getCollisionShape(level, bp);
        if (shape.isEmpty()) return false;
        AABB b = shape.bounds().move(bp);
        return x >= b.minX - 0.03 && x <= b.maxX + 0.03
                && y >= b.minY - 0.03 && y <= b.maxY + 0.03
                && z >= b.minZ - 0.03 && z <= b.maxZ + 0.03;
    }

    public static double findFluidSurfaceY(Level level, Player player, TagKey<Fluid> tag) {
        if (level == null || player == null) return Double.NaN;
        BlockPos feet = player.blockPosition();
        FluidState aboveFs = level.getFluidState(feet.above());
        if (aboveFs.is(tag)) {
            return feet.above().getY() + aboveFs.getHeight(level, feet.above());
        }
        FluidState atFs = level.getFluidState(feet);
        if (atFs.is(tag)) {
            return feet.getY() + atFs.getHeight(level, feet);
        }
        FluidState belowFs = level.getFluidState(feet.below());
        if (belowFs.is(tag)) {
            double surf = feet.below().getY() + belowFs.getHeight(level, feet.below());
            if (player.getY() - surf <= 0.68) {
                return surf;
            }
        }
        return Double.NaN;
    }

    private static BlockPos findRailPos(Level level, Player player) {
        BlockPos feet = player.blockPosition();
        if (BaseRailBlock.isRail(level.getBlockState(feet))) return feet;
        BlockPos below = feet.below();
        if (BaseRailBlock.isRail(level.getBlockState(below)) && (player.getY() - below.getY()) <= 1.25) {
            return below;
        }
        return null;
    }

    public static SwarmForm detectEnvironmentForm(Player player) {
        if (player == null || player.level() == null) return SwarmForm.HUMANOID;
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        BlockState atFeet = level.getBlockState(feet);
        BlockState below = level.getBlockState(feet.below());

        if (player.isInLava() || !Double.isNaN(findFluidSurfaceY(level, player, FluidTags.LAVA))) {
            return SwarmForm.LAVA_RAFT;
        }

        if (player.isInWater() || !Double.isNaN(findFluidSurfaceY(level, player, FluidTags.WATER))) {
            return SwarmForm.BOAT;
        }

        if (findRailPos(level, player) != null) {
            return SwarmForm.MINECART;
        }

        if (isTouchingClimbableWall(player)) {
            return SwarmForm.CLIMBER;
        }

        BlockState aboveState = level.getBlockState(feet.above());
        boolean lowCeiling = !aboveState.getCollisionShape(level, feet.above()).isEmpty()
                && !PixelHoleNavigator.hasPixelHoles(aboveState, level, feet.above());
        if (lowCeiling) {
            return SwarmForm.BLOCK_SQUEEZE;
        }
        if (player.onGround() && player.isShiftKeyDown()) {
            return SwarmForm.ORB;
        }

        if (player.onGround() && isIceOrSnow(atFeet, below)) {
            Vec3 v = player.getDeltaMovement();
            double horiz = Math.hypot(v.x, v.z);
            double dx = player.getX() - player.xOld;
            double dz = player.getZ() - player.zOld;
            if (horiz > 0.025 || Math.hypot(dx, dz) > 0.025) {
                return SwarmForm.SLED;
            }
        }

        return SwarmForm.HUMANOID;
    }

    private static boolean isStillNearSurfaceForGrace(Player player, SwarmForm currentForm) {
        if (player == null || player.level() == null) return false;
        if (!player.onGround() && player.getDeltaMovement().y < -0.30) return false;
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        return switch (currentForm) {
            case BOAT -> level.getFluidState(feet.below()).is(FluidTags.WATER)
                    || level.getFluidState(feet.below(2)).is(FluidTags.WATER);
            case LAVA_RAFT -> level.getFluidState(feet.below()).is(FluidTags.LAVA)
                    || level.getFluidState(feet.below(2)).is(FluidTags.LAVA);
            case MINECART -> BaseRailBlock.isRail(level.getBlockState(feet.below()))
                    || BaseRailBlock.isRail(level.getBlockState(feet.north()))
                    || BaseRailBlock.isRail(level.getBlockState(feet.south()))
                    || BaseRailBlock.isRail(level.getBlockState(feet.east()))
                    || BaseRailBlock.isRail(level.getBlockState(feet.west()));
            case SLED -> player.onGround() && isIceOrSnow(level.getBlockState(feet), level.getBlockState(feet.below()));
            default -> false;
        };
    }

    public static MorphData tickServer(ServerPlayer player, MorphData cur) {
        if (player == null || cur == null || cur.mode() != MorphMode.SWARM) return cur;

        FallTracker ft = FALL_TRACKERS.computeIfAbsent(player.getUUID(), k -> new FallTracker());
        boolean manualLocked = cur.specialToggle();
        SwarmForm currentForm = SwarmForm.fromMorphData(cur);
        SwarmForm detected = manualLocked ? currentForm : detectEnvironmentForm(player);
        SwarmForm targetForm = detected;

        if (!manualLocked && currentForm != SwarmForm.HUMANOID && detected == SwarmForm.HUMANOID
                && isStillNearSurfaceForGrace(player, currentForm)) {
            if (ft.leaveSurfaceGraceTicks < 4) {
                ft.leaveSurfaceGraceTicks++;
                targetForm = currentForm;
            } else {
                ft.leaveSurfaceGraceTicks = 0;
            }
        } else {
            ft.leaveSurfaceGraceTicks = 0;
        }

        if (targetForm != currentForm) {
            MorphData updated = cur.withVariant(targetForm.id);
            MorphManager.setRawServerState(player.getUUID(), updated);
            player.refreshDimensions();
            MorphManager.syncToTrackingAndSelf(player, updated);
            player.level().playSound(null, player.blockPosition(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.45F, 1.25F);
            player.sendOverlayMessage(Component.literal("§e" + targetForm.icon + " Swarm Adapted: §b" + targetForm.displayName
                    + " §7(" + (manualLocked ? "Manual" : "Auto") + ")"));
            cur = updated;
            currentForm = targetForm;
        }

        boolean onGround = player.onGround();
        boolean safeSurface = currentForm == SwarmForm.CLIMBER || currentForm == SwarmForm.BOAT || currentForm == SwarmForm.LAVA_RAFT;
        if (!onGround && !safeSurface && !player.isInWater() && !player.isInLava() && !player.getAbilities().flying) {
            if (player.fallDistance > ft.peakFallDistance) ft.peakFallDistance = player.fallDistance;
            double vy = player.getDeltaMovement().y;
            if (vy < ft.minAirVelY) ft.minAirVelY = vy;
        } else if (onGround && !ft.wasOnGround) {
            if (ft.peakFallDistance >= 4.0) {
                float intensity = Mth.clamp((float) (ft.peakFallDistance / 4.5), 0.85F, 2.0F);
                cur = triggerShatterInternal(player, cur, intensity, false);
            }
            ft.peakFallDistance = 0.0;
            ft.minAirVelY = 0.0;
        } else if (onGround || safeSurface) {
            ft.peakFallDistance = 0.0;
            ft.minAirVelY = 0.0;
        }
        ft.wasOnGround = onGround;

        applySwarmPhysics(player, currentForm, true);
        if (currentForm == SwarmForm.LAVA_RAFT && player.isOnFire()) {
            player.clearFire();
        }
        if (currentForm == SwarmForm.BOAT && player.getAirSupply() < player.getMaxAirSupply()) {
            player.setAirSupply(player.getMaxAirSupply());
        }
        return cur;
    }

    public static void tickClientPhysics(Player player, MorphData cur) {
        if (player == null || cur == null || cur.mode() != MorphMode.SWARM) return;
        SwarmForm form = resolveEffectiveForm(player, cur);
        applySwarmPhysics(player, form, false);
    }

    public static void applySwarmPhysics(Player player, SwarmForm form, boolean isServer) {
        if (player == null || form == null || player.getAbilities().flying) return;
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        Vec3 vel = player.getDeltaMovement();

        switch (form) {
            case BOAT -> {
                double surfY = findFluidSurfaceY(level, player, FluidTags.WATER);
                if (!Double.isNaN(surfY) || player.isInWater()) {
                    double targetVy = vel.y;
                    boolean jumpingOut = vel.y > 0.28;
                    if (!jumpingOut) {
                        if (!Double.isNaN(surfY)) {
                            double rideY = surfY + 0.04;
                            double err = rideY - player.getY();
                            if (err > 0.03) {
                                targetVy = Mth.clamp(err * 0.45, 0.04, 0.24);
                            } else if (err < -0.06) {
                                targetVy = Math.max(vel.y, -0.05);
                            } else if (vel.y < 0.0) {
                                targetVy = 0.0;
                            }
                        } else if (player.isInWater()) {
                            targetVy = Math.max(vel.y, 0.16);
                        }
                    }

                    double vx = vel.x;
                    double vz = vel.z;
                    double horiz = Math.hypot(vx, vz);
                    if (player.isShiftKeyDown()) {
                        vx *= 0.72;
                        vz *= 0.72;
                    } else if (horiz > 0.015 && !player.horizontalCollision) {
                        double desired = Math.min(0.40, Math.max(horiz * 1.14, 0.25));
                        double smooth = Mth.lerp(0.32, horiz, desired);
                        vx = (vx / horiz) * smooth;
                        vz = (vz / horiz) * smooth;
                    } else if (player.horizontalCollision && horiz > 0.01) {
                        targetVy = Math.max(targetVy, 0.28);
                    }
                    player.setDeltaMovement(vx, targetVy, vz);
                    player.fallDistance = 0.0F;
                    if (isServer && player instanceof ServerPlayer sp && horiz > 0.04 && player.tickCount % 3 == 0) {
                        sp.level().sendParticles(ParticleTypes.SPLASH,
                                player.getX(), player.getY() + 0.12, player.getZ(), 4, 0.45, 0.05, 0.45, 0.05);
                    }
                }
            }
            case MINECART -> {
                BlockPos railPos = findRailPos(level, player);
                if (railPos != null) {
                    BlockState rail = level.getBlockState(railPos);
                    boolean isPoweredBlock = rail.getBlock() instanceof PoweredRailBlock;
                    boolean powered = isPoweredBlock
                            && rail.hasProperty(PoweredRailBlock.POWERED)
                            && rail.getValue(PoweredRailBlock.POWERED);
                    boolean brakeRail = isPoweredBlock && !powered;

                    double vx = vel.x;
                    double vz = vel.z;
                    double horiz = Math.hypot(vx, vz);
                    Vec3 lookH = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z);
                    Vec3 intent = horiz > 0.015 ? new Vec3(vx / horiz, 0, vz / horiz)
                            : (lookH.lengthSqr() > 0.01 ? lookH.normalize() : new Vec3(1, 0, 0));

                    RailShape shape = rail.getBlock() instanceof BaseRailBlock brb ? rail.getValue(brb.getShapeProperty()) : null;
                    Vec3 railDir = computeRailDirection(shape, intent);
                    double vy = vel.y;

                    if (brakeRail) {
                        player.setDeltaMovement(vx * 0.50, vy, vz * 0.50);
                        player.fallDistance = 0.0F;
                        return;
                    }

                    if (horiz > 0.015 || powered) {
                        double maxSpd = powered ? 0.58 : 0.40;
                        double minSpd = powered ? 0.45 : 0.24;
                        double nextSpd = Math.min(maxSpd, Math.max(horiz * 1.15, minSpd));

                        if (shape != null && shape.isSlope()) {
                            Vec3 uphill = slopeUphillVector(shape);
                            double slopeDot = railDir.x * uphill.x + railDir.z * uphill.z;
                            if (slopeDot > 0.25) {
                                vy = Math.max(vy, Math.min(0.32, nextSpd * 0.85 + 0.06));
                            } else if (slopeDot < -0.25) {
                                vy = Math.min(vy, -0.06);
                            }
                        }

                        double cx = railPos.getX() + 0.5 - player.getX();
                        double cz = railPos.getZ() + 0.5 - player.getZ();
                        double dotAlong = cx * railDir.x + cz * railDir.z;
                        double perpX = Mth.clamp((cx - railDir.x * dotAlong) * 0.22, -0.09, 0.09);
                        double perpZ = Mth.clamp((cz - railDir.z * dotAlong) * 0.22, -0.09, 0.09);

                        player.setDeltaMovement(railDir.x * nextSpd + perpX, vy, railDir.z * nextSpd + perpZ);
                        player.fallDistance = 0.0F;
                        if (isServer && player instanceof ServerPlayer sp && player.tickCount % 4 == 0) {
                            sp.level().sendParticles(powered ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CLOUD,
                                    player.getX(), player.getY() + 0.1, player.getZ(), 2, 0.25, 0.04, 0.25, 0.02);
                        }
                    }
                }
            }
            case CLIMBER -> {
                if (isTouchingClimbableWall(player)) {
                    double horiz = Math.hypot(vel.x, vel.z);
                    double targetVy;
                    if (player.isShiftKeyDown()) {

                        targetVy = 0.0;
                    } else if (player.horizontalCollision || horiz > 0.012 || vel.y > 0.06) {

                        targetVy = Math.max(vel.y, 0.22);
                    } else {

                        targetVy = Math.max(vel.y, -0.08);
                    }
                    player.setDeltaMovement(vel.x, targetVy, vel.z);
                    player.fallDistance = 0.0F;
                }
            }
            case LAVA_RAFT -> {
                double surfY = findFluidSurfaceY(level, player, FluidTags.LAVA);
                if (!Double.isNaN(surfY) || player.isInLava()) {
                    double targetVy = vel.y;
                    boolean jumpingOut = vel.y > 0.28;
                    if (!jumpingOut) {
                        if (!Double.isNaN(surfY)) {
                            double rideY = surfY + 0.05;
                            double err = rideY - player.getY();
                            if (err > 0.03) {
                                targetVy = Mth.clamp(err * 0.45, 0.04, 0.24);
                            } else if (err < -0.06) {
                                targetVy = Math.max(vel.y, -0.05);
                            } else if (vel.y < 0.0) {
                                targetVy = 0.0;
                            }
                        } else if (player.isInLava()) {
                            targetVy = Math.max(vel.y, 0.16);
                        }
                    }
                    double horiz = Math.hypot(vel.x, vel.z);
                    double vx = vel.x, vz = vel.z;
                    if (player.isShiftKeyDown()) {
                        vx *= 0.72;
                        vz *= 0.72;
                    } else if (horiz > 0.015 && !player.horizontalCollision) {
                        double desired = Math.min(0.34, Math.max(horiz * 1.12, 0.22));
                        double smooth = Mth.lerp(0.30, horiz, desired);
                        vx = (vx / horiz) * smooth;
                        vz = (vz / horiz) * smooth;
                    } else if (player.horizontalCollision && horiz > 0.01) {
                        targetVy = Math.max(targetVy, 0.28);
                    }
                    player.setDeltaMovement(vx, targetVy, vz);
                    player.fallDistance = 0.0F;
                    if (isServer && player instanceof ServerPlayer sp && player.tickCount % 5 == 0) {
                        sp.level().sendParticles(ParticleTypes.FLAME,
                                player.getX(), player.getY() + 0.15, player.getZ(), 3, 0.4, 0.05, 0.4, 0.02);
                    }
                }
            }
            case SLED -> {
                if (player.onGround() && isIceOrSnow(level.getBlockState(feet), level.getBlockState(feet.below()))) {
                    double horiz = Math.hypot(vel.x, vel.z);
                    if (horiz > 0.02 && !player.horizontalCollision) {
                        double desired = Math.min(0.42, Math.max(horiz * 1.08, 0.24));
                        double smooth = Mth.lerp(0.28, horiz, desired);
                        player.setDeltaMovement((vel.x / horiz) * smooth, vel.y, (vel.z / horiz) * smooth);
                        if (isServer && player instanceof ServerPlayer sp && player.tickCount % 4 == 0) {
                            sp.level().sendParticles(ParticleTypes.SNOWFLAKE,
                                    player.getX(), player.getY() + 0.1, player.getZ(), 3, 0.35, 0.05, 0.35, 0.02);
                        }
                    }
                }
            }
            case ORB, BLOCK_SQUEEZE -> {
                if (player.onGround()) {
                    double horiz = Math.hypot(vel.x, vel.z);
                    if (horiz > 0.015 && !player.horizontalCollision) {
                        double desired = Math.min(0.30, Math.max(horiz * 1.10, 0.18));
                        double smooth = Mth.lerp(0.28, horiz, desired);
                        player.setDeltaMovement((vel.x / horiz) * smooth, vel.y, (vel.z / horiz) * smooth);
                    }
                }
            }
            default -> {}
        }
    }

    private static Vec3 computeRailDirection(RailShape shape, Vec3 intent) {
        if (shape == null) return intent;
        Vec3 axis = switch (shape) {
            case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> new Vec3(0, 0, 1);
            case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Vec3(1, 0, 0);
            case SOUTH_EAST, NORTH_WEST -> new Vec3(0.70710678, 0, -0.70710678);
            case SOUTH_WEST, NORTH_EAST -> new Vec3(0.70710678, 0, 0.70710678);
        };
        double dot = intent.x * axis.x + intent.z * axis.z;
        return dot >= 0.0 ? axis : axis.scale(-1.0);
    }

    private static Vec3 slopeUphillVector(RailShape shape) {
        return switch (shape) {
            case ASCENDING_EAST -> new Vec3(1, 0, 0);
            case ASCENDING_WEST -> new Vec3(-1, 0, 0);
            case ASCENDING_NORTH -> new Vec3(0, 0, -1);
            case ASCENDING_SOUTH -> new Vec3(0, 0, 1);
            default -> Vec3.ZERO;
        };
    }

    public static boolean fireVoxelAccelerator(ServerPlayer player) {
        if (player == null) return false;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.mode() != MorphMode.SWARM) return false;
        if (cur.secondaryCooldownTicks() > 0) {
            float sec = cur.secondaryCooldownTicks() / 20.0F;
            player.sendOverlayMessage(Component.translatable("voxelshift.msg.accelerator_cd",
                    String.format(java.util.Locale.US, "%.1f", sec)));
            return false;
        }
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        double maxRange = 42.0 * MobSkillExecutor.scaleRangeMult(cur);
        Vec3 end = eye.add(look.scale(maxRange));
        net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(
                eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, player));
        Vec3 impact = hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getLocation() : end;

        Vec3 delta = impact.subtract(eye);
        double dist = delta.length();
        int steps = Math.max(8, Math.min(72, (int) (dist * 2.2)));
        for (int i = 1; i <= steps; i++) {
            double f = i / (double) steps;
            Vec3 p = eye.add(delta.scale(f));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.08, 0.08, 0.08, 0.02);
            if (i % 2 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.01);
            }
        }

        int carved = 0;
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            BlockPos center = hit.getBlockPos();
            double radius = Mth.clamp(1.65 * MobSkillExecutor.scaleRangeMult(cur), 1.35, 3.6);
            int rCeil = (int) Math.ceil(radius);
            for (BlockPos bp : BlockPos.betweenClosed(
                    center.offset(-rCeil, -rCeil, -rCeil),
                    center.offset(rCeil, rCeil, rCeil))) {
                double d = Math.sqrt(bp.distSqr(center));
                if (d > radius + 0.15) continue;
                BlockState st = level.getBlockState(bp);
                if (st.isAir() || !st.getFluidState().isEmpty()) continue;
                float hard = st.getDestroySpeed(level, bp);
                if (hard < 0.0F || hard >= 45.0F) continue;
                if (d > radius * 0.68 && level.getRandom().nextFloat() < 0.40F) continue;
                level.destroyBlock(bp, true, player);
                carved++;
            }
            level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 2, 0.4, 0.4, 0.4, 0.04);
        }

        float dmg = 9.0F * MobSkillExecutor.scaleDamageMult(cur);
        AABB dmgBox = new AABB(impact, impact).inflate(2.6 * MobSkillExecutor.scaleRangeMult(cur));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, dmgBox,
                en -> en != player && en.isAlive() && !CompanionManager.isOwnedBy(en, player.getUUID()))) {
            e.hurtServer(level, level.damageSources().playerAttack(player), dmg);
            Vec3 away = e.position().subtract(impact);
            Vec3 push = (away.lengthSqr() > 0.01 ? away.normalize() : look).scale(0.95);
            e.setDeltaMovement(push.x, 0.42, push.z);
            e.hurtMarked = true;
        }

        EntityDisguiseManager.broadcastPixelTransfer(level, player.getUUID(), eye, impact, false, 480);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.75F, 1.55F);
        level.playSound(null, BlockPos.containing(impact), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.1F, 1.25F);
        MorphManager.updateCooldowns(player, cur.primaryCooldownTicks(), 28);
        player.sendOverlayMessage(Component.translatable("voxelshift.msg.accelerator_fired", carved));
        return true;
    }

    public static boolean triggerManualShatter(ServerPlayer player) {
        if (player == null) return false;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.mode() != MorphMode.SWARM) return false;
        triggerShatterInternal(player, cur, 1.35F, true);
        return true;
    }

    private static MorphData triggerShatterInternal(ServerPlayer player, MorphData cur, float intensity, boolean manualKnockback) {
        ServerLevel level = player.level();
        FallTracker ft = FALL_TRACKERS.computeIfAbsent(player.getUUID(), k -> new FallTracker());
        long now = level.getGameTime();
        if (!manualKnockback && (now - ft.lastShatterTick) < 16L) {
            return cur;
        }
        ft.lastShatterTick = now;

        MorphData updated = cur.withCooldowns(cur.primaryCooldownTicks(), SHATTER_ANIM_TICKS);
        MorphManager.setRawServerState(player.getUUID(), updated);
        MorphManager.syncToTrackingAndSelf(player, updated);

        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.95F, 1.15F);
        level.playSound(null, player.blockPosition(), SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 0.75F, 1.25F);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.15, player.getZ(), 14, 0.9, 0.1, 0.9, 0.06);

        if (manualKnockback) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 1, true, false, false));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.8),
                    ent -> ent != player && ent.isAlive() && !CompanionManager.isOwnedBy(ent, player.getUUID()))) {
                Vec3 away = e.position().subtract(player.position());
                Vec3 push = (away.lengthSqr() > 0.01 ? away.normalize() : new Vec3(0, 1, 0)).scale(0.85);
                e.setDeltaMovement(push.x, 0.35, push.z);
                e.hurtMarked = true;
            }
            player.sendOverlayMessage(Component.literal("§e✦ Voxel Shatter Burst!"));
        } else {
            player.sendOverlayMessage(Component.literal("§b✦ Voxel Shatter — Fall Absorbed!"));
        }
        return updated;
    }

    public static SwarmForm cycleManualForm(ServerPlayer player) {
        if (player == null) return SwarmForm.HUMANOID;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.mode() != MorphMode.SWARM) return SwarmForm.HUMANOID;

        if (!cur.specialToggle()) {

            return setSwarmForm(player, SwarmForm.BOAT, true);
        }
        SwarmForm curForm = SwarmForm.fromMorphData(cur);
        int nextOrd = curForm.id + 1;
        if (nextOrd >= SwarmForm.values().length) {

            SwarmForm auto = detectEnvironmentForm(player);
            return setSwarmForm(player, auto, false);
        }
        return setSwarmForm(player, SwarmForm.byId(nextOrd), true);
    }

    public static SwarmForm setSwarmForm(ServerPlayer player, SwarmForm form, boolean manualLocked) {
        if (player == null) return SwarmForm.HUMANOID;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.mode() != MorphMode.SWARM) {
            MorphManager.morphIntoSwarm(player);
            cur = MorphManager.get(player.getUUID(), false);
        }
        SwarmForm chosen = form != null ? form : detectEnvironmentForm(player);
        MorphData next = cur.withVariantAndToggle(chosen.id, manualLocked);
        MorphManager.setRawServerState(player.getUUID(), next);
        player.refreshDimensions();
        MorphManager.syncToTrackingAndSelf(player, next);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.3F);
        player.sendOverlayMessage(Component.literal(manualLocked
                ? ("§e" + chosen.icon + " Swarm Manual Form: §f" + chosen.displayName + " §7([C] next)")
                : ("§a✨ Swarm Auto-Adapt: §fON §7(" + chosen.icon + " " + chosen.displayName + ")")));
        return chosen;
    }

    public static boolean isIceOrSnow(BlockState atFeet, BlockState below) {
        Block a = atFeet.getBlock();
        Block b = below.getBlock();
        return a == Blocks.SNOW || a == Blocks.POWDER_SNOW
                || b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE
                || b == Blocks.FROSTED_ICE || b == Blocks.SNOW_BLOCK || b == Blocks.SNOW || b == Blocks.POWDER_SNOW;
    }
}
