package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;

import java.util.List;

public final class MorphEvolutionManager {

    private static final List<List<EntityType<?>>> CHAINS = List.of(
            List.of(EntityType.SLIME, EntityType.MAGMA_CUBE),
            List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER, EntityType.GIANT),
            List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED, EntityType.PARCHED, EntityType.WITHER_SKELETON),
            List.of(EntityType.TADPOLE, EntityType.FROG, EntityType.AXOLOTL, EntityType.GUARDIAN, EntityType.ELDER_GUARDIAN),
            List.of(EntityType.COPPER_GOLEM, EntityType.SNOW_GOLEM, EntityType.IRON_GOLEM, EntityType.WARDEN),
            List.of(EntityType.VILLAGER, EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.WITCH),
            List.of(EntityType.PIG, EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.ZOMBIFIED_PIGLIN, EntityType.HOGLIN, EntityType.ZOGLIN),
            List.of(EntityType.GHAST, EntityType.HAPPY_GHAST, EntityType.BLAZE, EntityType.WITHER),
            List.of(EntityType.ENDERMITE, EntityType.ENDERMAN, EntityType.SHULKER, EntityType.ENDER_DRAGON),
            List.of(EntityType.HORSE, EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE, EntityType.CAMEL, EntityType.CAMEL_HUSK),
            List.of(EntityType.OCELOT, EntityType.CAT, EntityType.FOX, EntityType.WOLF, EntityType.POLAR_BEAR),
            List.of(EntityType.CHICKEN, EntityType.PARROT, EntityType.BAT, EntityType.ALLAY, EntityType.VEX, EntityType.PHANTOM),
            List.of(EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.NAUTILUS, EntityType.ZOMBIE_NAUTILUS),
            List.of(EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH, EntityType.PUFFERFISH, EntityType.DOLPHIN)
    );

    public static boolean evolveNext(ServerPlayer player) {
        if (player == null) return false;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (!cur.isMob()) {
            return false;
        }

        if (cur.isChimera() && cur.resolveChimera() != null && "SpiderPig".equalsIgnoreCase(cur.resolveChimera().name())) {
            applyEvolution(player, EntityType.CAVE_SPIDER, "SpiderPig");
            return true;
        }

        EntityType<?> curType = cur.resolveEntityType();
        if (curType == EntityType.CAVE_SPIDER) {
            applyEvolution(player, EntityType.SPIDER, "Cave Spider");
            return true;
        }
        if (curType == EntityType.SPIDER && !cur.isChimera()) {
            ChimeraSpec spiderPig = ChimeraSpec.getStarterRecipes().get(0);
            MorphManager.morphIntoChimera(player, spiderPig, cur.morphScale());
            playEvolveBurst(player);
            MorphTrialManager.notifyEvent(player, MorphTrialManager.Goal.DNA_EVOLVE);
            return true;
        }

        for (List<EntityType<?>> chain : CHAINS) {
            int idx = chain.indexOf(curType);
            if (idx >= 0) {
                EntityType<?> nextType = chain.get((idx + 1) % chain.size());
                String fromName = curType.getDescription().getString();
                applyEvolution(player, nextType, fromName);
                return true;
            }
        }

        return false;
    }

    private static void applyEvolution(ServerPlayer player, EntityType<?> nextType, String fromName) {
        Identifier nextId = BuiltInRegistries.ENTITY_TYPE.getKey(nextType);
        MorphManager.evolveIntoMob(player, nextId,
                "§b🧬 Evolved: §7" + fromName + " §b→ §e" + nextType.getDescription().getString() + "!",
                SoundEvents.BEACON_POWER_SELECT);
        playEvolveBurst(player);
        MorphTrialManager.notifyEvent(player, MorphTrialManager.Goal.DNA_EVOLVE);
    }

    private static void playEvolveBurst(ServerPlayer player) {
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(), 26, 0.55, 0.75, 0.55, 0.18);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75F, 1.35F);
    }
}
