package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphChaosManager {

    private static final EntityType<?>[] FUN_BODIES = {
            EntityType.PIG, EntityType.SPIDER, EntityType.CREEPER, EntityType.WARDEN,
            EntityType.IRON_GOLEM, EntityType.ENDERMAN, EntityType.ZOMBIE, EntityType.SKELETON,
            EntityType.CHICKEN, EntityType.AXOLOTL, EntityType.VILLAGER, EntityType.COW,
            EntityType.SHEEP, EntityType.WOLF, EntityType.RAVAGER, EntityType.PANDA,
            EntityType.POLAR_BEAR, EntityType.STRIDER, EntityType.CAMEL, EntityType.FROG
    };

    private static final EntityType<?>[] FUN_HEADS = {
            EntityType.PIG, EntityType.CREEPER, EntityType.VILLAGER, EntityType.WARDEN,
            EntityType.ENDERMAN, EntityType.IRON_GOLEM, EntityType.CHICKEN, EntityType.AXOLOTL,
            EntityType.WOLF, EntityType.CAT, EntityType.FOX, EntityType.COW,
            EntityType.SHEEP, EntityType.PANDA, EntityType.SKELETON, EntityType.ZOMBIE,
            EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.GUARDIAN
    };

    private static final EntityType<?>[] FUN_SKILLS = {
            EntityType.WARDEN, EntityType.CREEPER, EntityType.GUARDIAN, EntityType.ENDERMAN,
            EntityType.BLAZE, EntityType.BREEZE, EntityType.EVOKER, EntityType.IRON_GOLEM,
            EntityType.SPIDER, EntityType.GHAST, EntityType.SHULKER, EntityType.PUFFERFISH,
            EntityType.SKELETON, EntityType.PILLAGER, EntityType.DROWNED, EntityType.GOAT
    };

    private static final class ChaosSession {
        final int intervalTicks;
        final boolean chimeraMode;
        int remainingTicks;

        ChaosSession(int intervalTicks, boolean chimeraMode) {
            this.intervalTicks = intervalTicks;
            this.chimeraMode = chimeraMode;
            this.remainingTicks = intervalTicks;
        }
    }

    private static final Map<UUID, ChaosSession> SESSIONS = new ConcurrentHashMap<>();

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) SESSIONS.remove(uuid);
    }

    public static boolean isChaosActive(UUID uuid) {
        return uuid != null && SESSIONS.containsKey(uuid);
    }

    public static int getRemainingSeconds(UUID uuid) {
        ChaosSession s = uuid != null ? SESSIONS.get(uuid) : null;
        return s != null ? Math.max(0, (s.remainingTicks + 19) / 20) : 0;
    }

    public static void startChaos(ServerPlayer player, int intervalSeconds, boolean chimeraMode) {
        if (player == null) return;
        int sec = Math.max(5, Math.min(300, intervalSeconds));
        SESSIONS.put(player.getUUID(), new ChaosSession(sec * 20, chimeraMode));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.7F, 1.35F);
    }

    public static void stopChaos(ServerPlayer player) {
        if (player == null) return;
        if (SESSIONS.remove(player.getUUID()) != null) {
        }
    }

    public static boolean toggleChaos(ServerPlayer player, int defaultSeconds, boolean chimeraMode) {
        if (isChaosActive(player.getUUID())) {
            stopChaos(player);
            return false;
        }
        startChaos(player, defaultSeconds, chimeraMode);
        return true;
    }

    public static ChimeraSpec generateRandomChimera(RandomSource rng) {
        EntityType<?> body = FUN_BODIES[rng.nextInt(FUN_BODIES.length)];
        ResourceLocation bodyId = BuiltInRegistries.ENTITY_TYPE.getKey(body);

        ResourceLocation headId = null;
        if (rng.nextFloat() < 0.78F) {
            EntityType<?> h = FUN_HEADS[rng.nextInt(FUN_HEADS.length)];
            if (h != body) headId = BuiltInRegistries.ENTITY_TYPE.getKey(h);
        }

        ResourceLocation armsId = null;
        if (rng.nextFloat() < 0.58F) {
            List<ResourceLocation> armPool = ChimeraSpec.getRecommendedArmDonors();
            ResourceLocation pick = armPool.get(rng.nextInt(armPool.size()));
            if (!pick.equals(bodyId)) armsId = pick;
        }

        ResourceLocation legsId = null;
        if (rng.nextFloat() < 0.62F) {
            List<ResourceLocation> legPool = ChimeraSpec.getRecommendedLegDonors();
            ResourceLocation pick = legPool.get(rng.nextInt(legPool.size()));
            if (!pick.equals(bodyId)) legsId = pick;
        }

        ResourceLocation wingsId = null;
        if (rng.nextFloat() < 0.50F) {
            List<ResourceLocation> wingPool = ChimeraSpec.getRecommendedWingDonors();
            ResourceLocation pick = wingPool.get(rng.nextInt(wingPool.size()));
            if (!pick.equals(bodyId)) wingsId = pick;
        }

        if (headId == null && armsId == null && legsId == null && wingsId == null) {
            EntityType<?> fallbackHead = (body == EntityType.PIG) ? EntityType.CREEPER : EntityType.PIG;
            headId = BuiltInRegistries.ENTITY_TYPE.getKey(fallbackHead);
        }

        ResourceLocation zId = BuiltInRegistries.ENTITY_TYPE.getKey(FUN_SKILLS[rng.nextInt(FUN_SKILLS.length)]);
        ResourceLocation xId = BuiltInRegistries.ENTITY_TYPE.getKey(FUN_SKILLS[rng.nextInt(FUN_SKILLS.length)]);
        ResourceLocation passId = wingsId != null ? wingsId : (legsId != null ? legsId : null);

        String prefix = headId != null ? titleWord(headId.getPath())
                : (wingsId != null ? titleWord(wingsId.getPath()) : titleWord(legsId != null ? legsId.getPath() : "chaos"));
        String suffix = titleWord(bodyId.getPath());
        String name = prefix + "-" + suffix;

        return new ChimeraSpec(name, bodyId, headId, armsId, legsId, wingsId, zId, xId, passId);
    }

    public static void morphRandomChimera(ServerPlayer player) {
        if (player == null) return;
        ChimeraSpec spec = generateRandomChimera(player.level().getRandom());
        MorphManager.morphIntoChimera(player, spec, MorphManager.get(player.getUUID(), false).morphScale());
        player.serverLevel().sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.6, 0.7, 0.6, 0.15);
    }

    public static void tickChaos(ServerPlayer player) {
        if (player == null || !player.isAlive()) return;
        ChaosSession s = SESSIONS.get(player.getUUID());
        if (s == null) return;

        s.remainingTicks--;
        if (s.remainingTicks == 60 || s.remainingTicks == 40 || s.remainingTicks == 20) {
            int sec = s.remainingTicks / 20;
            player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(),
                    SoundSource.PLAYERS, 0.8F, 1.0F + (3 - sec) * 0.25F);
        } else if (s.remainingTicks <= 0) {
            s.remainingTicks = s.intervalTicks;
            ServerLevel level = player.serverLevel();
            if (s.chimeraMode || level.getRandom().nextFloat() < 0.35F) {
                morphRandomChimera(player);
            } else {
                MorphManager.morphRandom(player);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.35F);
        }
    }

    private static String titleWord(String raw) {
        if (raw == null || raw.isEmpty()) return "Hybrid";
        String first = raw.contains("_") ? raw.substring(0, raw.indexOf('_')) : raw;
        return Character.toUpperCase(first.charAt(0)) + first.substring(1);
    }
}
