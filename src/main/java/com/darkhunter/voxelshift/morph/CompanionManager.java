package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.TraderLlama;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CompanionManager {
    public static final String TAG_COMPANION = "voxelshift_companion";
    public static final String TAG_OWNER_PREFIX = "voxelshift_owner:";

    private static final Map<UUID, List<UUID>> OWNER_COMPANIONS = new ConcurrentHashMap<>();

    public static boolean isCompanion(Entity entity) {
        return entity != null && entity.entityTags().contains(TAG_COMPANION);
    }

    public static boolean isOwnedBy(Entity entity, UUID ownerUuid) {
        if (entity == null || ownerUuid == null) return false;
        return entity.entityTags().contains(TAG_OWNER_PREFIX + ownerUuid);
    }

    public static List<Entity> getActiveCompanions(ServerPlayer owner) {
        List<Entity> out = new ArrayList<>();
        if (owner == null) return out;
        List<UUID> ids = OWNER_COMPANIONS.get(owner.getUUID());
        if (ids == null || ids.isEmpty()) return out;
        ServerLevel level = owner.level();
        for (UUID id : ids) {
            Entity e = level.getEntity(id);
            if (e != null && e.isAlive()) {
                out.add(e);
            }
        }
        return out;
    }

    public static void syncCompanionsForMorph(ServerPlayer player, MorphData next) {
        if (player == null || player.level().getServer() == null) return;
        despawnCompanions(player.getUUID(), player.level().getServer());

        MorphPackRegistry.MorphPack pack = next != null ? next.resolvePack() : null;
        if (pack == null || !pack.hasEscorts()) return;

        ServerLevel level = player.level();
        List<UUID> spawned = new ArrayList<>();
        for (int i = 0; i < pack.escortCount(); i++) {
            Entity created = pack.escortEntity().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (created == null) continue;

            double angle = (Math.PI * 2.0 * i) / Math.max(1, pack.escortCount()) + Math.toRadians(player.getYRot() + 90.0);
            double sx = player.getX() + Math.cos(angle) * 2.1;
            double sz = player.getZ() + Math.sin(angle) * 2.1;
            created.setPos(sx, player.getY(), sz);
            created.setYRot(player.getYRot());
            created.addTag(TAG_COMPANION);
            created.addTag(TAG_OWNER_PREFIX + player.getUUID());

            if (created instanceof Mob mob) {
                mob.setPersistenceRequired();
            }
            if (created instanceof TraderLlama llama) {
                llama.setDespawnDelay(Integer.MAX_VALUE);
                llama.setCustomName(Component.literal("§eCaravan Llama"));
                llama.setCustomNameVisible(false);
            } else if (created instanceof TamableAnimal pet) {
                pet.tame(player);
                pet.setOrderedToSit(false);
                pet.setCustomName(Component.literal("§dWitch's Familiar"));
                pet.setCustomNameVisible(false);
            }

            level.addFreshEntity(created);

            if (pack.leashEscorts() && created instanceof Leashable leashable) {
                leashable.setLeashedTo(player, true);
            }
            spawned.add(created.getUUID());
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, sx, player.getY() + 0.8, sz, 10, 0.35, 0.4, 0.35, 0.04);
        }

        if (!spawned.isEmpty()) {
            OWNER_COMPANIONS.put(player.getUUID(), spawned);
        }
    }

    public static void despawnCompanions(UUID ownerUuid, MinecraftServer server) {
        if (ownerUuid == null) return;
        List<UUID> ids = OWNER_COMPANIONS.remove(ownerUuid);
        if (ids == null || ids.isEmpty() || server == null) return;

        for (ServerLevel level : server.getAllLevels()) {
            for (UUID id : ids) {
                Entity e = level.getEntity(id);
                if (e != null) {
                    if (e instanceof Leashable leashable) {

                        leashable.setLeashData(null);
                    }
                    level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.6, e.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
                    e.discard();
                }
            }
        }
    }

    public static void tickCompanions(ServerPlayer player, MorphData data) {
        if (player == null || data == null || !data.isPack()) return;
        MorphPackRegistry.MorphPack pack = data.resolvePack();
        if (pack == null || !pack.hasEscorts()) return;
        if (player.tickCount % 10 != 0) return;

        List<UUID> ids = OWNER_COMPANIONS.get(player.getUUID());
        if (ids == null || ids.isEmpty()) return;

        ServerLevel level = player.level();
        LivingEntity threat = player.getLastHurtByMob();
        if (threat == null || !threat.isAlive() || threat == player || isOwnedBy(threat, player.getUUID())) {
            LivingEntity attacked = player.getLastHurtMob();
            if (attacked != null && attacked.isAlive() && attacked != player && !isOwnedBy(attacked, player.getUUID())
                    && player.tickCount - player.getLastHurtMobTimestamp() < 120) {
                threat = attacked;
            } else {
                threat = null;
            }
        }

        int idx = 0;
        for (UUID id : ids) {
            Entity e = level.getEntity(id);
            if (e == null || !e.isAlive()) continue;

            double distSq = e.distanceToSqr(player);
            if (distSq > 484.0) {
                double angle = idx * 2.2;
                e.teleportTo(player.getX() + Math.cos(angle) * 2.2, player.getY(), player.getZ() + Math.sin(angle) * 2.2);
                if (pack.leashEscorts() && e instanceof Leashable leashable) {
                    leashable.setLeashedTo(player, true);
                }
            } else if (pack.leashEscorts() && e instanceof Leashable leashable && !leashable.isLeashed()) {
                leashable.setLeashedTo(player, true);
            }

            if (e instanceof Mob mob) {
                if (mob.getTarget() == player || isOwnedBy(mob.getTarget(), player.getUUID())) {
                    mob.setTarget(null);
                } else if (threat != null && mob.distanceToSqr(threat) < 256.0) {
                    mob.setTarget(threat);
                }
            }
            idx++;
        }
    }

    public static int commandCaravanSpit(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle().normalize();
        int fired = 0;
        for (Entity c : getActiveCompanions(player)) {
            if (c instanceof TraderLlama) {
                LlamaSpit spit = new LlamaSpit(EntityTypes.LLAMA_SPIT, level);
                spit.setOwner(player);
                Vec3 origin = c.getEyePosition().add(look.scale(0.5));
                spit.setPos(origin);
                spit.shoot(look.x, look.y, look.z, 1.85F, 0.5F);
                level.addFreshEntity(spit);
                level.playSound(null, c.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1.0F, 1.0F);
                fired++;
            }
        }
        return fired;
    }
}
