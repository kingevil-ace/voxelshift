package com.darkhunter.voxelshift.morph;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphFactionEngine {
    private static final long PROVOCATION_TICKS = 400L;

    private static final Map<UUID, Map<UUID, Long>> PROVOKED_MOBS = new ConcurrentHashMap<>();

    private MorphFactionEngine() {}

    public static void clearPlayer(UUID playerUuid) {
        if (playerUuid != null) {
            PROVOKED_MOBS.remove(playerUuid);
        }
    }

    public static void markProvoked(Player player, Entity target) {
        if (player == null || target == null || player.level().isClientSide()) return;
        LivingEntity lv = EntityTargetHelper.unwrapLiving(target);
        if (lv == null || lv == player) return;
        long until = player.level().getGameTime() + PROVOCATION_TICKS;
        Map<UUID, Long> map = PROVOKED_MOBS.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
        if (map.size() > 64) {
            long now = player.level().getGameTime();
            map.entrySet().removeIf(e -> e.getValue() < now);
        }
        map.put(lv.getUUID(), until);
    }

    public static boolean hasProvoked(Player player, Mob mob) {
        if (player == null || mob == null) return false;
        if (mob.getLastHurtByMob() == player) return true;
        Map<UUID, Long> map = PROVOKED_MOBS.get(player.getUUID());
        if (map == null) return false;
        Long until = map.get(mob.getUUID());
        if (until == null) return false;
        if (mob.level().getGameTime() > until) {
            map.remove(mob.getUUID());
            return false;
        }
        return true;
    }

    public static boolean isHostileMonsterType(EntityType<?> type, Level level) {
        if (type == null || type == EntityType.PLAYER) return false;
        if (type == EntityType.HAPPY_GHAST || type == EntityType.STRIDER
                || type == EntityType.IRON_GOLEM || type == EntityType.SNOW_GOLEM
                || type == EntityType.COPPER_GOLEM || type == EntityType.VILLAGER
                || type == EntityType.WANDERING_TRADER) {
            return false;
        }
        if (type.getCategory() == MobCategory.MONSTER) return true;
        if (type == EntityType.ENDER_DRAGON || type == EntityType.WITHER
                || type == EntityType.WARDEN || type == EntityType.ELDER_GUARDIAN
                || type == EntityType.GUARDIAN || type == EntityType.GHAST
                || type == EntityType.PHANTOM || type == EntityType.SHULKER
                || type == EntityType.SLIME || type == EntityType.MAGMA_CUBE
                 || type == EntityType.HOGLIN
                || type == EntityType.ZOGLIN || type == EntityType.BLAZE
                || type == EntityType.PIGLIN || type == EntityType.PIGLIN_BRUTE
                || type == EntityType.ZOMBIFIED_PIGLIN || type == EntityType.BREEZE
                || type == EntityType.CREAKING || type == EntityType.GIANT) {
            return true;
        }
        MobProfile profile = MobProfileRegistry.get(type, level);
        return profile.category == MobProfile.Category.HOSTILE || profile.category == MobProfile.Category.BOSS;
    }

    public static boolean isUndeadType(EntityType<?> type, Level level) {
        if (type == null) return false;
        if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.HUSK
                || type == EntityType.DROWNED || type == EntityType.SKELETON || type == EntityType.STRAY
                || type == EntityType.BOGGED || type == EntityType.PARCHED || type == EntityType.WITHER_SKELETON
                || type == EntityType.WITHER || type == EntityType.PHANTOM || type == EntityType.ZOMBIFIED_PIGLIN
                || type == EntityType.ZOGLIN || type == EntityType.SKELETON_HORSE || type == EntityType.ZOMBIE_HORSE
                || type == EntityType.ZOMBIE_NAUTILUS || type == EntityType.CAMEL_HUSK || type == EntityType.GIANT) {
            return true;
        }
        MobProfile p = MobProfileRegistry.get(type, level);
        return p.faction == MobProfile.Faction.UNDEAD || p.has(MobProfile.Trait.UNDEAD_HEAL_INVERT);
    }

    private static boolean isVillageDefenderOrVillager(EntityType<?> type) {
        return type == EntityType.VILLAGER
                || type == EntityType.WANDERING_TRADER
                || type == EntityType.IRON_GOLEM
                || type == EntityType.SNOW_GOLEM
                || type == EntityType.COPPER_GOLEM;
    }

    private static boolean isZombieOrIllagerMorph(EntityType<?> type) {
        return type == EntityType.ZOMBIE || type == EntityType.HUSK || type == EntityType.DROWNED
                || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.PILLAGER
                || type == EntityType.VINDICATOR || type == EntityType.EVOKER
                || type == EntityType.ILLUSIONER || type == EntityType.RAVAGER
                || type == EntityType.VEX;
    }

    private static boolean isSkeletonMorph(EntityType<?> type) {
        return type == EntityType.SKELETON || type == EntityType.STRAY
                || type == EntityType.BOGGED || type == EntityType.PARCHED
                || type == EntityType.WITHER_SKELETON;
    }

    public static boolean shouldMobProactivelyHuntPlayer(Mob mob, Player player) {
        if (mob == null || player == null || !mob.isAlive() || !player.isAlive()) return false;
        if (player.isCreative() || player.isSpectator()) return false;
        if (CompanionManager.isOwnedBy(mob, player.getUUID())) return false;
        if (MorphDecoyManager.isDecoy(mob) || MorphEchoManager.isEcho(mob)) return false;
        if (mob instanceof TamableAnimal ta && ta.isOwnedBy(player)) return false;

        MorphData data = MorphManager.get(player);
        if (!data.isMob() || data.isSilverfishBurrowed()) return false;
        EntityType<?> pType = data.resolveEntityType();
        if (pType == null) return false;
        Level level = mob.level();

        if (mob instanceof IronGolem || mob instanceof SnowGolem) {
            return isHostileMonsterType(pType, level);
        }

        if (mob instanceof Zombie || mob instanceof AbstractIllager
                || mob.getType() == EntityType.RAVAGER || mob.getType() == EntityType.VEX) {
            return isVillageDefenderOrVillager(pType);
        }

        if (mob instanceof Wolf wolf && !wolf.isTame()) {
            return isSkeletonMorph(pType)
                    || pType == EntityType.SHEEP
                    || pType == EntityType.RABBIT
                    || pType == EntityType.FOX;
        }

        if (mob instanceof Piglin) {
            return pType == EntityType.WITHER_SKELETON || pType == EntityType.WITHER;
        }

        if (mob instanceof Fox) {
            return pType == EntityType.CHICKEN || pType == EntityType.RABBIT
                    || pType == EntityType.COD || pType == EntityType.SALMON
                    || pType == EntityType.TROPICAL_FISH;
        }

        if (mob instanceof Ocelot || (mob instanceof Cat cat && !cat.isTame())) {
            return pType == EntityType.CHICKEN || pType == EntityType.RABBIT;
        }

        if (mob instanceof Axolotl) {
            return pType == EntityType.DROWNED || pType == EntityType.GUARDIAN
                    || pType == EntityType.ELDER_GUARDIAN || pType == EntityType.COD
                    || pType == EntityType.SALMON || pType == EntityType.TROPICAL_FISH
                    || pType == EntityType.PUFFERFISH || pType == EntityType.SQUID
                    || pType == EntityType.GLOW_SQUID || pType == EntityType.TADPOLE;
        }

        if (mob instanceof Guardian) {
            return pType == EntityType.SQUID || pType == EntityType.GLOW_SQUID || pType == EntityType.AXOLOTL;
        }

        return false;
    }

    public static boolean shouldMobIgnorePlayer(Mob attacker, Player player) {
        if (attacker == null || player == null) return false;
        if (player.isCreative() || player.isSpectator()) return true;
        if (CompanionManager.isOwnedBy(attacker, player.getUUID())) return true;

        MorphData data = MorphManager.get(player);
        if (data.isBlock() || data.isSilverfishBurrowed()) return true;
        if (!data.isMob()) return false;

        EntityType<?> pType = data.resolveEntityType();
        if (pType == null) return false;

        if (hasProvoked(player, attacker)) return false;

        if (shouldMobProactivelyHuntPlayer(attacker, player)) return false;

        Level level = attacker.level();

        if (attacker instanceof Warden) {
            return pType == EntityType.WARDEN;
        }
        if (attacker instanceof WitherBoss) {
            return isUndeadType(pType, level);
        }
        if (attacker instanceof Zoglin) {
            return pType == EntityType.ZOGLIN || pType == EntityType.CREEPER;
        }
        if (attacker instanceof EnderDragon) {
            return pType == EntityType.ENDER_DRAGON || pType == EntityType.ENDERMAN
                    || pType == EntityType.ENDERMITE || pType == EntityType.SHULKER;
        }

        boolean attackerHostile = attacker instanceof Enemy || isHostileMonsterType(attacker.getType(), level);
        if (attackerHostile) {
            if (isHostileMonsterType(pType, level)) {
                return true;
            }
            if (!isVillageDefenderOrVillager(pType)) {
                return true;
            }
        }

        return pType == attacker.getType() || MobTraitEngine.isSameMobFaction(player, attacker);
    }

    public static void tickEcosystemReactions(ServerPlayer player, MorphData data) {
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()) return;
        if (!data.isMob() || data.isSilverfishBurrowed()) return;
        if (player.tickCount % 10 != 0) return;

        EntityType<?> pType = data.resolveEntityType();
        if (pType == null) return;
        ServerLevel level = player.level();
        AABB area = player.getBoundingBox().inflate(16.0);
        boolean scaryToVillagers = isZombieOrIllagerMorph(pType);

        for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m != null && m.isAlive() && !m.isNoAi())) {
            if (CompanionManager.isOwnedBy(mob, player.getUUID())
                    || MorphDecoyManager.isDecoy(mob) || MorphEchoManager.isEcho(mob)) {
                continue;
            }

            if (mob.getTarget() == player && shouldMobIgnorePlayer(mob, player)) {
                dropMobAggro(mob, player);
                continue;
            }

            if (scaryToVillagers && mob instanceof Villager vil && vil.distanceToSqr(player) <= 100.0) {
                try {
                    vil.getBrain().setMemory(MemoryModuleType.NEAREST_HOSTILE, player);
                } catch (Throwable ignored) {
                }
                continue;
            }

            if (mob.getTarget() == null && shouldMobProactivelyHuntPlayer(mob, player)) {
                double distSq = mob.distanceToSqr(player);
                if (distSq <= 36.0 || mob.hasLineOfSight(player)) {
                    engageTarget(mob, player);
                }
            }
        }
    }

    public static void onPlayerMorphChanged(ServerPlayer player, MorphData prev, MorphData next) {
        if (player == null || !player.isAlive()) return;
        ServerLevel level = player.level();
        AABB area = player.getBoundingBox().inflate(32.0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m != null && m.isAlive())) {
            if (mob.getTarget() == player) {
                if (shouldMobIgnorePlayer(mob, player)) {
                    dropMobAggro(mob, player);
                } else if ((mob instanceof IronGolem || mob instanceof SnowGolem)
                        && !hasProvoked(player, mob)
                        && !shouldMobProactivelyHuntPlayer(mob, player)) {
                    dropMobAggro(mob, player);
                }
            }
        }
    }

    private static void engageTarget(Mob mob, ServerPlayer player) {
        mob.setTarget(player);
        if (mob instanceof IronGolem ig) {
            ig.setPersistentAngerTarget(EntityReference.of(player));
            ig.setTimeToRemainAngry(160L);
        }
        try {
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                    || mob instanceof Piglin || mob instanceof Axolotl) {
                mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void dropMobAggro(Mob mob, ServerPlayer player) {
        mob.setTarget(null);
        if (mob instanceof IronGolem ig && !hasProvoked(player, ig)) {
            ig.stopBeingAngry();
        }
        try {
            if (mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        } catch (Throwable ignored) {
        }
    }
}
