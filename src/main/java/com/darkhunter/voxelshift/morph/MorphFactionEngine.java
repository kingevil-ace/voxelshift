package com.darkhunter.voxelshift.morph;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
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
        if (type == null || type == EntityTypes.PLAYER) return false;
        if (type == EntityTypes.HAPPY_GHAST || type == EntityTypes.STRIDER
                || type == EntityTypes.IRON_GOLEM || type == EntityTypes.SNOW_GOLEM
                || type == EntityTypes.COPPER_GOLEM || type == EntityTypes.VILLAGER
                || type == EntityTypes.WANDERING_TRADER) {
            return false;
        }
        if (type.getCategory() == MobCategory.MONSTER) return true;
        if (type == EntityTypes.ENDER_DRAGON || type == EntityTypes.WITHER
                || type == EntityTypes.WARDEN || type == EntityTypes.ELDER_GUARDIAN
                || type == EntityTypes.GUARDIAN || type == EntityTypes.GHAST
                || type == EntityTypes.PHANTOM || type == EntityTypes.SHULKER
                || type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE
                || type == EntityTypes.SULFUR_CUBE || type == EntityTypes.HOGLIN
                || type == EntityTypes.ZOGLIN || type == EntityTypes.BLAZE
                || type == EntityTypes.PIGLIN || type == EntityTypes.PIGLIN_BRUTE
                || type == EntityTypes.ZOMBIFIED_PIGLIN || type == EntityTypes.BREEZE
                || type == EntityTypes.CREAKING || type == EntityTypes.GIANT) {
            return true;
        }
        MobProfile profile = MobProfileRegistry.get(type, level);
        return profile.category == MobProfile.Category.HOSTILE || profile.category == MobProfile.Category.BOSS;
    }

    public static boolean isUndeadType(EntityType<?> type, Level level) {
        if (type == null) return false;
        if (type == EntityTypes.ZOMBIE || type == EntityTypes.ZOMBIE_VILLAGER || type == EntityTypes.HUSK
                || type == EntityTypes.DROWNED || type == EntityTypes.SKELETON || type == EntityTypes.STRAY
                || type == EntityTypes.BOGGED || type == EntityTypes.PARCHED || type == EntityTypes.WITHER_SKELETON
                || type == EntityTypes.WITHER || type == EntityTypes.PHANTOM || type == EntityTypes.ZOMBIFIED_PIGLIN
                || type == EntityTypes.ZOGLIN || type == EntityTypes.SKELETON_HORSE || type == EntityTypes.ZOMBIE_HORSE
                || type == EntityTypes.ZOMBIE_NAUTILUS || type == EntityTypes.CAMEL_HUSK || type == EntityTypes.GIANT) {
            return true;
        }
        MobProfile p = MobProfileRegistry.get(type, level);
        return p.faction == MobProfile.Faction.UNDEAD || p.has(MobProfile.Trait.UNDEAD_HEAL_INVERT);
    }

    private static boolean isVillageDefenderOrVillager(EntityType<?> type) {
        return type == EntityTypes.VILLAGER
                || type == EntityTypes.WANDERING_TRADER
                || type == EntityTypes.IRON_GOLEM
                || type == EntityTypes.SNOW_GOLEM
                || type == EntityTypes.COPPER_GOLEM;
    }

    private static boolean isZombieOrIllagerMorph(EntityType<?> type) {
        return type == EntityTypes.ZOMBIE || type == EntityTypes.HUSK || type == EntityTypes.DROWNED
                || type == EntityTypes.ZOMBIE_VILLAGER || type == EntityTypes.PILLAGER
                || type == EntityTypes.VINDICATOR || type == EntityTypes.EVOKER
                || type == EntityTypes.ILLUSIONER || type == EntityTypes.RAVAGER
                || type == EntityTypes.VEX;
    }

    private static boolean isSkeletonMorph(EntityType<?> type) {
        return type == EntityTypes.SKELETON || type == EntityTypes.STRAY
                || type == EntityTypes.BOGGED || type == EntityTypes.PARCHED
                || type == EntityTypes.WITHER_SKELETON;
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
                || mob.getType() == EntityTypes.RAVAGER || mob.getType() == EntityTypes.VEX) {
            return isVillageDefenderOrVillager(pType);
        }

        if (mob instanceof Wolf wolf && !wolf.isTame()) {
            return isSkeletonMorph(pType)
                    || pType == EntityTypes.SHEEP
                    || pType == EntityTypes.RABBIT
                    || pType == EntityTypes.FOX;
        }

        if (mob instanceof Piglin) {
            return pType == EntityTypes.WITHER_SKELETON || pType == EntityTypes.WITHER;
        }

        if (mob instanceof Fox) {
            return pType == EntityTypes.CHICKEN || pType == EntityTypes.RABBIT
                    || pType == EntityTypes.COD || pType == EntityTypes.SALMON
                    || pType == EntityTypes.TROPICAL_FISH;
        }

        if (mob instanceof Ocelot || (mob instanceof Cat cat && !cat.isTame())) {
            return pType == EntityTypes.CHICKEN || pType == EntityTypes.RABBIT;
        }

        if (mob instanceof Axolotl) {
            return pType == EntityTypes.DROWNED || pType == EntityTypes.GUARDIAN
                    || pType == EntityTypes.ELDER_GUARDIAN || pType == EntityTypes.COD
                    || pType == EntityTypes.SALMON || pType == EntityTypes.TROPICAL_FISH
                    || pType == EntityTypes.PUFFERFISH || pType == EntityTypes.SQUID
                    || pType == EntityTypes.GLOW_SQUID || pType == EntityTypes.TADPOLE;
        }

        if (mob instanceof Guardian) {
            return pType == EntityTypes.SQUID || pType == EntityTypes.GLOW_SQUID || pType == EntityTypes.AXOLOTL;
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
            return pType == EntityTypes.WARDEN;
        }
        if (attacker instanceof WitherBoss) {
            return isUndeadType(pType, level);
        }
        if (attacker instanceof Zoglin) {
            return pType == EntityTypes.ZOGLIN || pType == EntityTypes.CREEPER;
        }
        if (attacker instanceof EnderDragon) {
            return pType == EntityTypes.ENDER_DRAGON || pType == EntityTypes.ENDERMAN
                    || pType == EntityTypes.ENDERMITE || pType == EntityTypes.SHULKER;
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
