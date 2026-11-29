package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphDecoyManager {
    public static final String DECOY_TAG = "voxelshift_decoy";
    private static final int DECOY_DURATION_TICKS = 200;
    private static final long DECOY_COOLDOWN_TICKS = 360L;

    private static final class ActiveDecoy {
        final UUID ownerUuid;
        final UUID entityUuid;
        final ServerLevel level;
        final long expiresAtTick;
        final Vec3 walkDir;

        ActiveDecoy(UUID ownerUuid, UUID entityUuid, ServerLevel level, long expiresAtTick, Vec3 walkDir) {
            this.ownerUuid = ownerUuid;
            this.entityUuid = entityUuid;
            this.level = level;
            this.expiresAtTick = expiresAtTick;
            this.walkDir = walkDir;
        }
    }

    private static final Map<UUID, ActiveDecoy> ACTIVE_DECOYS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> DECOY_COOLDOWNS = new ConcurrentHashMap<>();

    public static boolean isDecoy(Entity entity) {
        return entity != null && entity.entityTags().contains(DECOY_TAG);
    }

    public static void clearPlayer(UUID uuid, MinecraftServer server) {
        if (uuid == null) return;
        DECOY_COOLDOWNS.remove(uuid);
        ActiveDecoy prev = ACTIVE_DECOYS.remove(uuid);
        if (prev != null && prev.level != null) {
            Entity e = prev.level.getEntity(prev.entityUuid);
            if (e != null && e.isAlive()) e.discard();
        }
    }

    public static void resetCooldownForTest(UUID uuid) {
        if (uuid != null) DECOY_COOLDOWNS.remove(uuid);
    }

    public static boolean spawnDecoy(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        ServerLevel level = player.level();
        long now = level.getGameTime();
        long readyAt = DECOY_COOLDOWNS.getOrDefault(player.getUUID(), 0L);
        if (now < readyAt && !player.isCreative()) {
            float sec = (readyAt - now) / 20.0F;
            player.sendOverlayMessage(Component.literal(
                    String.format(java.util.Locale.US, "§c⏳ Shadow Decoy ready in %.1fs", sec)));
            return false;
        }

        ActiveDecoy old = ACTIVE_DECOYS.remove(player.getUUID());
        if (old != null) {
            Entity oe = old.level.getEntity(old.entityUuid);
            if (oe != null && oe.isAlive()) oe.discard();
        }

        MorphData cur = MorphManager.get(player.getUUID(), false);
        EntityType<?> decoyType = resolveDecoyType(cur);
        Entity spawned = decoyType.create(level, EntitySpawnReason.COMMAND);
        if (!(spawned instanceof LivingEntity decoy)) return false;

        decoy.setPos(player.getX(), player.getY(), player.getZ());
        decoy.setYRot(player.getYRot());
        decoy.setYHeadRot(player.getYRot());
        decoy.setCustomName(Component.literal("§b" + player.getName().getString() + " §7[Decoy]"));
        decoy.setCustomNameVisible(true);
        decoy.addTag(DECOY_TAG);
        decoy.setSilent(true);
        if (decoy instanceof Mob dm) {
            dm.setNoAi(false);
            dm.setPersistenceRequired();
        }
        level.addFreshEntity(decoy);

        Vec3 lookHoriz = new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z);
        Vec3 dir = lookHoriz.lengthSqr() > 0.01 ? lookHoriz.normalize() : new Vec3(0, 0, 1);
        ACTIVE_DECOYS.put(player.getUUID(), new ActiveDecoy(player.getUUID(), decoy.getUUID(), level, now + DECOY_DURATION_TICKS, dir));
        DECOY_COOLDOWNS.put(player.getUUID(), now + DECOY_COOLDOWN_TICKS);

        MorphManager.clearNearbyMobAggro(player);
        int taunted = redirectHostilesToDecoy(player, decoy, level);

        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0, true, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1, true, false, false));

        level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.1F, 1.15F);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.8, player.getZ(), 22, 0.45, 0.55, 0.45, 0.08);
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 0.8, player.getZ(), 16, 0.4, 0.5, 0.4, 0.25);

        player.sendOverlayMessage(Component.literal("§b👻 Shadow Decoy spawned! §7Lured §e" + taunted + " §7mobs — Vanish & Escape!"));
        MorphMasteryManager.awardXp(player, cur, 8);
        return true;
    }

    private static EntityType<?> resolveDecoyType(MorphData data) {
        if (data != null && data.isMob()) {
            EntityType<?> t = data.resolveEntityType();
            if (t != null && t != EntityTypes.ENDER_DRAGON && t != EntityTypes.WITHER && t != EntityTypes.PLAYER) {
                return t;
            }
        }
        return EntityTypes.VILLAGER;
    }

    private static int redirectHostilesToDecoy(ServerPlayer owner, LivingEntity decoy, ServerLevel level) {
        int count = 0;
        AABB box = owner.getBoundingBox().inflate(24.0);
        for (Monster m : level.getEntitiesOfClass(Monster.class, box, Monster::isAlive)) {
            if (m == decoy || isDecoy(m) || CompanionManager.isOwnedBy(m, owner.getUUID())) continue;
            m.setTarget(decoy);
            count++;
        }
        return count;
    }

    public static void tickDecoys(MinecraftServer server) {
        if (ACTIVE_DECOYS.isEmpty()) return;
        Iterator<Map.Entry<UUID, ActiveDecoy>> it = ACTIVE_DECOYS.entrySet().iterator();
        while (it.hasNext()) {
            ActiveDecoy d = it.next().getValue();
            Entity ent = d.level.getEntity(d.entityUuid);
            if (!(ent instanceof LivingEntity decoy) || !decoy.isAlive()) {
                it.remove();
                continue;
            }
            long now = d.level.getGameTime();
            if (now >= d.expiresAtTick) {

                d.level.sendParticles(ParticleTypes.POOF, decoy.getX(), decoy.getY() + 0.8, decoy.getZ(), 24, 0.5, 0.6, 0.5, 0.08);
                d.level.playSound(null, decoy.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.8F, 0.75F);
                decoy.discard();
                it.remove();
                continue;
            }

            if (decoy.tickCount % 8 == 0) {
                d.level.sendParticles(ParticleTypes.SMOKE, decoy.getX(), decoy.getY() + 0.6, decoy.getZ(), 2, 0.25, 0.35, 0.25, 0.01);
                if (decoy.onGround()) {
                    decoy.setDeltaMovement(d.walkDir.x * 0.22, decoy.getDeltaMovement().y, d.walkDir.z * 0.22);
                }
            }
        }
    }

    public static LivingEntity getActiveDecoy(UUID ownerUuid) {
        ActiveDecoy d = ACTIVE_DECOYS.get(ownerUuid);
        if (d == null || d.level == null) return null;
        Entity e = d.level.getEntity(d.entityUuid);
        return (e instanceof LivingEntity lv && lv.isAlive()) ? lv : null;
    }

    public static int rallySameSpecies(ServerPlayer player, MorphData data) {
        if (player == null || data == null || !data.isMob()) return 0;
        EntityType<?> species = data.resolveEntityType();
        if (species == null) return 0;

        ServerLevel level = player.level();
        List<Mob> allies = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(18.0),
                m -> m.isAlive() && m.getType() == species && !isDecoy(m));
        int rallied = 0;
        for (Mob m : allies) {
            if (m.getTarget() == player) m.setTarget(null);
            m.getNavigation().moveTo(player, 1.15);
            level.sendParticles(ParticleTypes.HEART, m.getX(), m.getEyeY() + 0.3, m.getZ(), 3, 0.25, 0.2, 0.25, 0.03);
            rallied++;
        }
        return rallied;
    }

    public static void tickSocialDiplomacy(ServerPlayer player, MorphData data) {
        if (player == null || data == null || !data.isMob() || player.tickCount % 30 != 0) return;
        EntityType<?> type = data.resolveEntityType();
        ServerLevel level = player.level();

        if (type == EntityTypes.VILLAGER || type == EntityTypes.IRON_GOLEM) {
            boolean nearVillager = !level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(10.0),
                    m -> m.isAlive() && m.getType() == EntityTypes.VILLAGER).isEmpty();
            if (nearVillager) {
                player.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 80, 0, true, false, false));
            }
        }

        boolean apex = type == EntityTypes.WARDEN || type == EntityTypes.ENDER_DRAGON
                || type == EntityTypes.WITHER || data.morphScale() >= 3.0F;
        if (apex && player.isSprinting()) {
            List<Mob> prey = new ArrayList<>(level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(8.5),
                    m -> m.isAlive() && !isDecoy(m) && !CompanionManager.isOwnedBy(m, player.getUUID())
                            && m.getMaxHealth() <= 24.0F));
            for (Mob m : prey) {
                Vec3 away = m.position().subtract(player.position());
                if (away.lengthSqr() > 0.05) {
                    Vec3 dir = away.normalize().scale(0.32);
                    m.setDeltaMovement(dir.x, Math.max(m.getDeltaMovement().y, 0.12), dir.z);
                }
            }
        }
    }
}
