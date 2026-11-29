package com.darkhunter.voxelshift.morph;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphInteractionManager {

    private record ThrownRecord(UUID throwerUuid, float scale, long startTick, int ticksAlive) {}

    private static final Map<UUID, Integer> ACTIVE_CARRIES = new ConcurrentHashMap<>();
    private static final Map<Integer, ThrownRecord> THROWN_ENTITIES = new ConcurrentHashMap<>();

    public static boolean isRideableMorph(MorphData data) {
        if (data == null || !data.isMob()) return false;
        if (data.morphScale() >= 1.8F) return true;
        EntityType<?> t = data.resolveEntityType();
        if (t == null) return false;
        return t == EntityTypes.ENDER_DRAGON
                || t == EntityTypes.HAPPY_GHAST
                || t == EntityTypes.GHAST
                || t == EntityTypes.CAMEL
                || t == EntityTypes.CAMEL_HUSK
                || t == EntityTypes.HORSE
                || t == EntityTypes.SKELETON_HORSE
                || t == EntityTypes.ZOMBIE_HORSE
                || t == EntityTypes.DONKEY
                || t == EntityTypes.MULE
                || t == EntityTypes.RAVAGER
                || t == EntityTypes.SNIFFER
                || t == EntityTypes.IRON_GOLEM
                || t == EntityTypes.WARDEN
                || t == EntityTypes.STRIDER
                || t == EntityTypes.NAUTILUS
                || t == EntityTypes.ZOMBIE_NAUTILUS
                || t == EntityTypes.HOGLIN
                || t == EntityTypes.ZOGLIN
                || t == EntityTypes.POLAR_BEAR
                || t == EntityTypes.LLAMA
                || t == EntityTypes.TRADER_LLAMA
                || t == EntityTypes.PANDA
                || t == EntityTypes.DOLPHIN
                || t == EntityTypes.WITHER
                || t == EntityTypes.GIANT;
    }

    public static int maxPassengerSeats(MorphData data) {
        if (!isRideableMorph(data)) return 0;
        EntityType<?> t = data.resolveEntityType();
        if (t == EntityTypes.ENDER_DRAGON || t == EntityTypes.HAPPY_GHAST || data.morphScale() >= 3.0F) {
            return 4;
        }
        if (t == EntityTypes.CAMEL || t == EntityTypes.CAMEL_HUSK || t == EntityTypes.RAVAGER
                || t == EntityTypes.SNIFFER || data.morphScale() >= 1.8F) {
            return 2;
        }
        return 1;
    }

    public static boolean canCarryEntities(MorphData data) {
        if (data == null) return false;
        if (data.morphScale() >= 1.75F && !data.isBlock() && !data.isParticleOnly()) return true;
        if (!data.isMob()) return false;
        if (isStrongCarryType(data.resolveEntityType())) return true;

        if (data.isChimera() && data.resolveChimera() != null) {
            return isStrongCarryType(data.resolveChimera().resolveArms());
        }
        return false;
    }

    private static boolean isStrongCarryType(EntityType<?> t) {
        if (t == null) return false;
        return t == EntityTypes.IRON_GOLEM
                || t == EntityTypes.ENDERMAN
                || t == EntityTypes.WARDEN
                || t == EntityTypes.RAVAGER
                || t == EntityTypes.POLAR_BEAR
                || t == EntityTypes.HOGLIN
                || t == EntityTypes.ZOGLIN
                || t == EntityTypes.GIANT
                || t == EntityTypes.ENDER_DRAGON
                || t == EntityTypes.WITHER
                || t == EntityTypes.SNIFFER;
    }

    public static Vec3 computePassengerSeatOffset(Player mount, MorphData data, EntityDimensions dims, Entity passenger) {
        int idx = Math.max(0, mount.getPassengers().indexOf(passenger));
        float h = dims != null ? dims.height() : mount.getBbHeight();
        float w = dims != null ? dims.width() : mount.getBbWidth();

        double localX = 0.0;
        double localY = h * 0.88;
        double localZ = 0.0;

        EntityType<?> t = data.resolveEntityType();
        if (t == EntityTypes.ENDER_DRAGON) {
            localY = h * 0.72;
            localZ = -0.35 * idx * Math.max(1.0, data.morphScale());
        } else if (t == EntityTypes.HAPPY_GHAST || t == EntityTypes.GHAST) {
            localY = h * 0.96;
            double spread = w * 0.28;
            if (idx == 0) { localX = 0.0; localZ = spread; }
            else if (idx == 1) { localX = 0.0; localZ = -spread; }
            else if (idx == 2) { localX = spread; localZ = 0.0; }
            else { localX = -spread; localZ = 0.0; }
        } else if (idx > 0) {

            double side = (idx % 2 == 1) ? 1.0 : -1.0;
            localX = idx >= 2 ? side * w * 0.36 : 0.0;
            localZ = -w * 0.42 * ((idx + 1) / 2);
        }

        float rad = -mount.yBodyRot * Mth.DEG_TO_RAD;
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double rx = localX * cos - localZ * sin;
        double rz = localX * sin + localZ * cos;
        return new Vec3(rx, localY, rz);
    }

    public static boolean tryMountMorphedPlayer(ServerPlayer rider, ServerPlayer mount) {
        if (rider == null || mount == null || rider == mount) return false;
        if (!mount.isAlive() || mount.isSpectator() || rider.isSpectator()) return false;
        if (rider.isPassenger() || mount.hasPassenger(rider)) return false;

        MorphData mountData = MorphManager.get(mount.getUUID(), false);
        if (!isRideableMorph(mountData)) return false;
        if (mount.getPassengers().size() >= maxPassengerSeats(mountData)) {
            rider.sendOverlayMessage(Component.literal("§e🐎 All seats on " + mount.getScoreboardName() + " are full!"));
            return false;
        }

        boolean ok = rider.startRiding(mount, true, true);
        if (ok) {
            broadcastPassengers(mount);
            mount.level().playSound(null, mount.blockPosition(), SoundEvents.HORSE_SADDLE.value(),
                    SoundSource.PLAYERS, 0.85F, MobSkillExecutor.scalePitch(mountData));
            rider.sendOverlayMessage(Component.literal("§a🐎 Mounted §f" + mount.getScoreboardName() + " §7[Shift to dismount]"));
            mount.sendOverlayMessage(Component.literal("§b🐎 §f" + rider.getScoreboardName() + " §7hopped on your back!"));
        }
        return ok;
    }

    public static void broadcastPassengers(Entity mount) {
        if (!(mount instanceof ServerPlayer sp)) return;
        ClientboundSetPassengersPacket pkt = new ClientboundSetPassengersPacket(sp);
        if (sp.connection != null) {
            sp.connection.send(pkt);
        }
        for (ServerPlayer watcher : PlayerLookup.tracking(sp)) {
            if (watcher != sp && watcher.connection != null) {
                watcher.connection.send(pkt);
            }
        }
        for (Entity p : sp.getPassengers()) {
            if (p instanceof ServerPlayer psp && psp != sp && psp.connection != null) {
                psp.connection.send(pkt);
            }
        }
    }

    public static void ejectRidersIfNotRideable(ServerPlayer player, MorphData next) {
        if (player == null) return;
        if (!player.getPassengers().isEmpty() && !isRideableMorph(next)) {
            player.ejectPassengers();
            broadcastPassengers(player);
        }
    }

    public static boolean isCarrying(UUID uuid) {
        return uuid != null && ACTIVE_CARRIES.containsKey(uuid);
    }

    public static boolean handleCarryOrThrow(ServerPlayer carrier, Entity explicitTarget) {
        if (carrier == null || !carrier.isAlive()) return false;
        MorphData cur = MorphManager.get(carrier.getUUID(), false);

        if (cur.isCarryingEntity() || ACTIVE_CARRIES.containsKey(carrier.getUUID())) {
            return throwCarriedEntity(carrier);
        }

        if (!canCarryEntities(cur)) {
            carrier.sendOverlayMessage(Component.literal(
                    "§7Morph into Iron Golem, Enderman, Warden, Giant, or scale §e>= 1.75x §7to pick up & throw entities!"));
            return false;
        }

        LivingEntity target = null;
        if (explicitTarget instanceof LivingEntity le && canPickUpTarget(carrier, le)) {
            target = le;
        } else {
            target = findPickupCandidate(carrier, cur);
        }

        if (target == null) {
            carrier.sendOverlayMessage(Component.literal("§7Look close to a creature or teammate to pick up!"));
            return false;
        }
        return tryPickupEntity(carrier, target);
    }

    public static boolean canPickUpTarget(ServerPlayer carrier, LivingEntity target) {
        if (target == null || target == carrier || !target.isAlive() || target.isSpectator()) return false;
        if (carrier.hasPassenger(target) || target.hasPassenger(carrier)) return false;
        if (ACTIVE_CARRIES.containsValue(target.getId())) return false;
        return true;
    }

    private static LivingEntity findPickupCandidate(ServerPlayer carrier, MorphData cur) {
        ServerLevel level = carrier.level();
        double reach = 3.8 * MobSkillExecutor.scaleRangeMult(cur);
        Vec3 eye = carrier.getEyePosition();
        Vec3 look = carrier.getLookAngle().normalize();
        AABB box = carrier.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.8);

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, le -> canPickUpTarget(carrier, le))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > reach + 1.0) continue;
            double dot = dist > 0.001 ? to.normalize().dot(look) : 1.0;
            if (dot < 0.45) continue;
            double score = dist * (1.5 - dot);
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    public static boolean tryPickupEntity(ServerPlayer carrier, LivingEntity target) {
        if (carrier == null || !canPickUpTarget(carrier, target)) return false;
        MorphData cur = MorphManager.get(carrier.getUUID(), false);
        if (!canCarryEntities(cur)) return false;

        if (target.isPassenger()) {
            target.stopRiding();
        }
        if (target instanceof Mob mob && mob.getTarget() == carrier) {
            mob.setTarget(null);
        }

        ACTIVE_CARRIES.put(carrier.getUUID(), target.getId());
        MorphData updated = cur.withCarriedEntity(target.getId());
        MorphManager.setRawServerState(carrier.getUUID(), updated);
        MorphManager.syncToTrackingAndSelf(carrier, updated);

        positionCarriedEntity(carrier, target, cur);

        ServerLevel level = carrier.level();
        level.playSound(null, carrier.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR,
                SoundSource.PLAYERS, 0.85F, MobSkillExecutor.scalePitch(cur) * 1.15F);
        level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.5, target.getZ(), 8, 0.3, 0.25, 0.3, 0.04);
        carrier.sendOverlayMessage(Component.literal("§e✋ Picked up §f" + target.getName().getString() + " §7— [Left/Right Click or Shift+X] Throw!"));
        if (target instanceof ServerPlayer tp) {
            tp.sendOverlayMessage(Component.literal("§e✋ §f" + carrier.getScoreboardName() + " §7picked you up!"));
        }
        return true;
    }

    public static boolean throwCarriedEntity(ServerPlayer carrier) {
        if (carrier == null) return false;
        MorphData cur = MorphManager.get(carrier.getUUID(), false);
        Integer entId = ACTIVE_CARRIES.remove(carrier.getUUID());
        if (entId == null) entId = cur.carriedEntityId();
        if (entId == null || entId <= 0) return false;

        MorphData cleared = cur.withCarriedEntity(0);
        MorphManager.setRawServerState(carrier.getUUID(), cleared);
        MorphManager.syncToTrackingAndSelf(carrier, cleared);

        ServerLevel level = carrier.level();
        Entity raw = level.getEntity(entId);
        if (!(raw instanceof LivingEntity target) || !target.isAlive()) {
            return false;
        }

        float sc = cur.morphScale();
        double speed = Mth.clamp(1.25 + (sc - 1.0) * 0.58, 0.95, 4.4);
        double up = 0.34 + Math.min(0.75, Math.max(0.0, sc - 1.0) * 0.16);
        Vec3 look = carrier.getLookAngle().normalize();

        double ahead = Math.max(0.95, carrier.getBbWidth() * 0.75 + target.getBbWidth() * 0.5);
        double relX = carrier.getX() + look.x * ahead;
        double relY = carrier.getEyeY() + 0.2;
        double relZ = carrier.getZ() + look.z * ahead;
        target.setPos(relX, relY, relZ);

        Vec3 launch = new Vec3(
                look.x * speed,
                Mth.clamp(look.y * speed + up, 0.28, 2.2),
                look.z * speed
        );
        target.setDeltaMovement(launch);
        target.fallDistance = 0.0F;
        target.hurtMarked = true;

        if (!(target instanceof Player)) {
            THROWN_ENTITIES.put(target.getId(), new ThrownRecord(carrier.getUUID(), sc, level.getGameTime(), 0));
        }

        float pitch = MobSkillExecutor.scalePitch(cur);
        level.playSound(null, carrier.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.15F, pitch * 0.95F);
        level.playSound(null, carrier.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.75F, pitch * 1.1F);
        level.sendParticles(ParticleTypes.CLOUD, relX, relY, relZ, 12, 0.35, 0.35, 0.35, 0.12);
        carrier.sendOverlayMessage(Component.literal(
                "§6💥 Threw §f" + target.getName().getString() + String.format(java.util.Locale.US, " §e(%.1fx Power!)", speed / 1.25)));
        return true;
    }

    public static void dropCarried(ServerPlayer carrier) {
        if (carrier == null) return;
        Integer removed = ACTIVE_CARRIES.remove(carrier.getUUID());
        MorphData cur = MorphManager.get(carrier.getUUID(), false);
        if (removed != null || cur.carriedEntityId() > 0) {
            MorphData cleared = cur.withCarriedEntity(0);
            MorphManager.setRawServerState(carrier.getUUID(), cleared);
            MorphManager.syncToTrackingAndSelf(carrier, cleared);
        }
    }

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) {
            ACTIVE_CARRIES.remove(uuid);
        }
    }

    private static void positionCarriedEntity(ServerPlayer carrier, LivingEntity target, MorphData cur) {
        float sc = MorphData.clampPhysicalScale(cur.morphScale());
        float rad = -carrier.yBodyRot * Mth.DEG_TO_RAD;
        double forward = 0.32 * sc;
        double fx = Math.sin(rad) * forward;
        double fz = Math.cos(rad) * forward;
        double tx = carrier.getX() + fx;
        double ty = carrier.getY() + carrier.getBbHeight() + 0.16 * sc;
        double tz = carrier.getZ() + fz;

        target.setPos(tx, ty, tz);
        target.setDeltaMovement(Vec3.ZERO);
        target.fallDistance = 0.0F;
        target.hurtMarked = true;
        if (target instanceof Mob mob && mob.getTarget() == carrier) {
            mob.setTarget(null);
        }
    }

    public static void tickServerPlayer(ServerPlayer carrier, MorphData cur) {
        Integer carriedId = ACTIVE_CARRIES.get(carrier.getUUID());
        if (carriedId != null) {
            if (!carrier.isAlive() || !canCarryEntities(cur)) {
                dropCarried(carrier);
            } else {
                Entity raw = carrier.level().getEntity(carriedId);
                if (!(raw instanceof LivingEntity target) || !target.isAlive() || target.level() != carrier.level()) {
                    dropCarried(carrier);
                } else {
                    positionCarriedEntity(carrier, target, cur);
                }
            }
        }
    }

    public static void tickThrownEntities(ServerLevel level) {
        if (THROWN_ENTITIES.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<Integer, ThrownRecord>> it = THROWN_ENTITIES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, ThrownRecord> entry = it.next();
            Entity raw = level.getEntity(entry.getKey());
            ThrownRecord rec = entry.getValue();
            if (!(raw instanceof LivingEntity target) || !target.isAlive() || now - rec.startTick() > 60L) {
                it.remove();
                continue;
            }
            if (now - rec.startTick() >= 4L && (target.onGround() || target.horizontalCollision || target.isInWater())) {
                float sc = rec.scale();
                float slamDmg = Mth.clamp(4.0F * (0.5F + 0.5F * sc), 3.0F, 26.0F);
                Player thrower = level.getPlayerByUUID(rec.throwerUuid());
                target.hurtServer(level, thrower != null ? level.damageSources().playerAttack(thrower) : level.damageSources().flyIntoWall(), slamDmg);

                if (sc >= 1.75F) {
                    double r = Math.min(8.0, 2.2 + sc * 0.9);
                    AABB aoe = target.getBoundingBox().inflate(r);
                    for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, aoe,
                            e -> e != target && e != thrower && e.isAlive())) {
                        Vec3 push = near.position().subtract(target.position());
                        if (push.lengthSqr() > 0.001) {
                            near.push(push.normalize().x * 0.65, 0.38, push.normalize().z * 0.65);
                            near.hurtMarked = true;
                        }
                        if (!(near instanceof Player)) {
                            near.hurtServer(level, thrower != null ? level.damageSources().playerAttack(thrower) : level.damageSources().generic(), slamDmg * 0.55F);
                        }
                    }
                }
                level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.3, target.getZ(),
                        sc >= 2.0F ? 3 : 1, 0.4, 0.2, 0.4, 0.05);
                level.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                        SoundSource.PLAYERS, 0.65F, Mth.clamp(1.25F - sc * 0.12F, 0.55F, 1.4F));
                it.remove();
            }
        }
    }
}
