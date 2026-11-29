package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class UniversalMountManager {

    private static final Map<UUID, UUID> AUTHORIZED_VEHICLES = new ConcurrentHashMap<>();

    public static boolean isAuthorizedMount(UUID riderUuid, UUID vehicleUuid) {
        if (riderUuid == null || vehicleUuid == null) return false;
        return vehicleUuid.equals(AUTHORIZED_VEHICLES.get(riderUuid));
    }

    public static boolean isUniversalRidingPlayer(Player vehicle) {
        if (vehicle == null) return false;
        UUID vId = vehicle.getUUID();
        return AUTHORIZED_VEHICLES.containsValue(vId);
    }

    public static boolean isSteeringUniversalMob(Player rider) {
        if (rider == null || !rider.isPassenger()) return false;
        Entity veh = rider.getVehicle();
        return veh instanceof LivingEntity && !(veh instanceof Player)
                && isAuthorizedMount(rider.getUUID(), veh.getUUID());
    }

    public static void clearPlayer(UUID riderUuid) {
        if (riderUuid != null) AUTHORIZED_VEHICLES.remove(riderUuid);
    }

    public static boolean mountTarget(ServerPlayer rider, LivingEntity target) {
        if (rider == null || target == null || !target.isAlive() || target == rider) return false;
        if (target.isPassengerOfSameVehicle(rider) || rider.hasPassenger(target)) return false;

        AUTHORIZED_VEHICLES.put(rider.getUUID(), target.getUUID());
        boolean mounted = rider.startRiding(target, true, true);
        if (!mounted) {
            AUTHORIZED_VEHICLES.remove(rider.getUUID());
            rider.sendOverlayMessage(Component.literal("§c🐴 Could not mount §f" + target.getName().getString()));
            return false;
        }

        if (target instanceof Mob mob && mob.getTarget() == rider) {
            mob.setTarget(null);
        }
        if (target instanceof ServerPlayer otherPlayer) {
            MorphInteractionManager.broadcastPassengers(otherPlayer);
            rider.sendOverlayMessage(Component.literal("§b🐴 Riding §f" + otherPlayer.getName().getString()
                    + " §7(Passenger only — no steering control)"));
            otherPlayer.sendOverlayMessage(Component.literal("§b🐴 " + rider.getName().getString() + " hopped onto your shoulders!"));
        } else {
            rider.sendOverlayMessage(Component.literal("§a🐴 Riding & Steering §f" + target.getName().getString()
                    + " §7(WASD + Space • No mob skills)"));
        }

        rider.level().playSound(null, target.blockPosition(), SoundEvents.HORSE_SADDLE.value(), SoundSource.PLAYERS, 0.9F, 1.15F);
        rider.level().sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 10, 0.35, 0.2, 0.35, 0.04);
        return true;
    }

    public static void tickMountSteering(ServerPlayer rider) {
        if (rider == null) return;
        UUID authVehicleId = AUTHORIZED_VEHICLES.get(rider.getUUID());
        if (authVehicleId == null) return;

        Entity veh = rider.getVehicle();
        if (veh == null || !veh.isAlive() || !authVehicleId.equals(veh.getUUID())) {
            AUTHORIZED_VEHICLES.remove(rider.getUUID());
            return;
        }

        if (veh instanceof Player) return;
        if (!(veh instanceof LivingEntity mount)) return;

        if (mount instanceof Mob mob) {
            if (mob.getTarget() == rider) mob.setTarget(null);
            mob.getNavigation().stop();
        }
        if (mount instanceof net.minecraft.world.entity.boss.wither.WitherBoss wither) {
            for (int head = 0; head < 3; head++) {
                if (wither.getAlternativeTarget(head) == rider.getId()) {
                    wither.setAlternativeTarget(head, 0);
                }
            }
        }

        Input in = rider.getLastClientInput();
        float forward = (in.forward() ? 1.0F : 0.0F) - (in.backward() ? 1.0F : 0.0F);
        float strafe = (in.left() ? 1.0F : 0.0F) - (in.right() ? 1.0F : 0.0F);
        boolean jump = in.jump();
        boolean sprint = in.sprint();

        applySteeringVector(rider, mount, forward, strafe, jump, sprint);
    }

    public static void applySteeringVector(
            ServerPlayer rider, LivingEntity mount,
            float forward, float strafe, boolean jump, boolean sprint
    ) {
        if (rider == null || mount == null || mount instanceof Player) return;

        boolean isDragon = mount instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon;
        float yaw = rider.getYRot();
        float modelYaw = isDragon ? (yaw + 180.0F) : yaw;
        mount.setYRot(modelYaw);
        mount.setYHeadRot(modelYaw);
        mount.setYBodyRot(modelYaw);
        mount.setXRot(Mth.clamp(rider.getXRot() * 0.5F, -40.0F, 40.0F));

        MobProfile profile = MobProfileRegistry.get(mount.getType(), rider.level());
        boolean canFly = isDragon
                || mount instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                || (profile != null && profile.has(MobProfile.Trait.CAN_FLY));
        boolean inWater = mount.isInWater();

        double baseSpeed = isDragon ? 0.72 : (canFly ? 0.52 : (inWater ? 0.36 : 0.30));
        if (sprint) baseSpeed *= 1.38;

        double rad = Math.toRadians(yaw);
        double sin = Math.sin(rad);
        double cos = Math.cos(rad);
        double moveX = (-sin * forward + cos * strafe);
        double moveZ = (cos * forward + sin * strafe);
        double mag = Math.hypot(moveX, moveZ);
        if (mag > 0.001) {
            moveX = (moveX / mag) * baseSpeed;
            moveZ = (moveZ / mag) * baseSpeed;
        }

        Vec3 curVel = mount.getDeltaMovement();
        double vy = curVel.y;
        if (canFly) {
            if (jump) {
                vy = 0.36;
            } else if (Math.abs(forward) > 0.1F) {
                vy = Mth.clamp(-Math.sin(Math.toRadians(rider.getXRot())) * baseSpeed * 0.9, -0.38, 0.42);
            } else {
                vy = isDragon ? 0.0 : 0.02;
            }
            mount.fallDistance = 0.0F;
        } else if (inWater) {
            vy = jump ? 0.24 : Mth.clamp(-Math.sin(Math.toRadians(rider.getXRot())) * 0.25, -0.18, 0.22);
        } else if (jump && mount.onGround()) {
            vy = 0.50;
        }

        double nextX = mag > 0.001 ? Mth.lerp(0.55, curVel.x, moveX) : curVel.x * 0.72;
        double nextZ = mag > 0.001 ? Mth.lerp(0.55, curVel.z, moveZ) : curVel.z * 0.72;
        mount.setDeltaMovement(nextX, vy, nextZ);
        if (isDragon) {

            mount.setPos(mount.getX() + nextX, mount.getY() + vy, mount.getZ() + nextZ);
        }
        mount.hurtMarked = true;
    }
}
