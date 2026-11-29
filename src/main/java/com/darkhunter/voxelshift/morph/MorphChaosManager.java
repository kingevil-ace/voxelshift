package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphChaosManager {

    private static final EntityType<?>[] FUN_BODIES = {
            EntityTypes.PIG, EntityTypes.SPIDER, EntityTypes.CREEPER, EntityTypes.WARDEN,
            EntityTypes.IRON_GOLEM, EntityTypes.ENDERMAN, EntityTypes.ZOMBIE, EntityTypes.SKELETON,
            EntityTypes.CHICKEN, EntityTypes.AXOLOTL, EntityTypes.VILLAGER, EntityTypes.COW,
            EntityTypes.SHEEP, EntityTypes.WOLF, EntityTypes.RAVAGER, EntityTypes.PANDA,
            EntityTypes.POLAR_BEAR, EntityTypes.STRIDER, EntityTypes.CAMEL, EntityTypes.FROG
    };

    private static final EntityType<?>[] FUN_HEADS = {
            EntityTypes.PIG, EntityTypes.CREEPER, EntityTypes.VILLAGER, EntityTypes.WARDEN,
            EntityTypes.ENDERMAN, EntityTypes.IRON_GOLEM, EntityTypes.CHICKEN, EntityTypes.AXOLOTL,
            EntityTypes.WOLF, EntityTypes.CAT, EntityTypes.FOX, EntityTypes.COW,
            EntityTypes.SHEEP, EntityTypes.PANDA, EntityTypes.SKELETON, EntityTypes.ZOMBIE,
            EntityTypes.BLAZE, EntityTypes.WITHER_SKELETON, EntityTypes.GUARDIAN
    };

    private static final EntityType<?>[] FUN_SKILLS = {
            EntityTypes.WARDEN, EntityTypes.CREEPER, EntityTypes.GUARDIAN, EntityTypes.ENDERMAN,
            EntityTypes.BLAZE, EntityTypes.BREEZE, EntityTypes.EVOKER, EntityTypes.IRON_GOLEM,
            EntityTypes.SPIDER, EntityTypes.GHAST, EntityTypes.SHULKER, EntityTypes.PUFFERFISH,
            EntityTypes.SKELETON, EntityTypes.PILLAGER, EntityTypes.DROWNED, EntityTypes.GOAT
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
        player.sendOverlayMessage(Component.literal(
                "§d⚡ CHAOS MORPH ON! §fRandom " + (chimeraMode ? "Chimera" : "Form") + " every §e" + sec + "s §7(/vs chaos off)"));
    }

    public static void stopChaos(ServerPlayer player) {
        if (player == null) return;
        if (SESSIONS.remove(player.getUUID()) != null) {
            player.sendOverlayMessage(Component.literal("§7⚡ Chaos Morph Mode stopped."));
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
        Identifier bodyId = BuiltInRegistries.ENTITY_TYPE.getKey(body);

        Identifier headId = null;
        if (rng.nextFloat() < 0.78F) {
            EntityType<?> h = FUN_HEADS[rng.nextInt(FUN_HEADS.length)];
            if (h != body) headId = BuiltInRegistries.ENTITY_TYPE.getKey(h);
        }

        Identifier armsId = null;
        if (rng.nextFloat() < 0.58F) {
            List<Identifier> armPool = ChimeraSpec.getRecommendedArmDonors();
            Identifier pick = armPool.get(rng.nextInt(armPool.size()));
            if (!pick.equals(bodyId)) armsId = pick;
        }

        Identifier legsId = null;
        if (rng.nextFloat() < 0.62F) {
            List<Identifier> legPool = ChimeraSpec.getRecommendedLegDonors();
            Identifier pick = legPool.get(rng.nextInt(legPool.size()));
            if (!pick.equals(bodyId)) legsId = pick;
        }

        Identifier wingsId = null;
        if (rng.nextFloat() < 0.50F) {
            List<Identifier> wingPool = ChimeraSpec.getRecommendedWingDonors();
            Identifier pick = wingPool.get(rng.nextInt(wingPool.size()));
            if (!pick.equals(bodyId)) wingsId = pick;
        }

        if (headId == null && armsId == null && legsId == null && wingsId == null) {
            EntityType<?> fallbackHead = (body == EntityTypes.PIG) ? EntityTypes.CREEPER : EntityTypes.PIG;
            headId = BuiltInRegistries.ENTITY_TYPE.getKey(fallbackHead);
        }

        Identifier zId = BuiltInRegistries.ENTITY_TYPE.getKey(FUN_SKILLS[rng.nextInt(FUN_SKILLS.length)]);
        Identifier xId = BuiltInRegistries.ENTITY_TYPE.getKey(FUN_SKILLS[rng.nextInt(FUN_SKILLS.length)]);
        Identifier passId = wingsId != null ? wingsId : (legsId != null ? legsId : null);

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
        player.level().sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.6, 0.7, 0.6, 0.15);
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
            player.sendOverlayMessage(Component.literal("§d⚡ Chaos Shift in §e" + sec + "..."));
        } else if (s.remainingTicks <= 0) {
            s.remainingTicks = s.intervalTicks;
            ServerLevel level = player.level();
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
