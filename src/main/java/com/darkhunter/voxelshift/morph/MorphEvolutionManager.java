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
import net.minecraft.world.entity.EntityTypes;

import java.util.List;

public final class MorphEvolutionManager {

    private static final List<List<EntityType<?>>> CHAINS = List.of(
            List.of(EntityTypes.SLIME, EntityTypes.MAGMA_CUBE, EntityTypes.SULFUR_CUBE),
            List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.GIANT),
            List.of(EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED, EntityTypes.WITHER_SKELETON),
            List.of(EntityTypes.TADPOLE, EntityTypes.FROG, EntityTypes.AXOLOTL, EntityTypes.GUARDIAN, EntityTypes.ELDER_GUARDIAN),
            List.of(EntityTypes.COPPER_GOLEM, EntityTypes.SNOW_GOLEM, EntityTypes.IRON_GOLEM, EntityTypes.WARDEN),
            List.of(EntityTypes.VILLAGER, EntityTypes.PILLAGER, EntityTypes.VINDICATOR, EntityTypes.EVOKER, EntityTypes.ILLUSIONER, EntityTypes.WITCH),
            List.of(EntityTypes.PIG, EntityTypes.PIGLIN, EntityTypes.PIGLIN_BRUTE, EntityTypes.ZOMBIFIED_PIGLIN, EntityTypes.HOGLIN, EntityTypes.ZOGLIN),
            List.of(EntityTypes.GHAST, EntityTypes.HAPPY_GHAST, EntityTypes.BLAZE, EntityTypes.WITHER),
            List.of(EntityTypes.ENDERMITE, EntityTypes.ENDERMAN, EntityTypes.SHULKER, EntityTypes.ENDER_DRAGON),
            List.of(EntityTypes.HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.ZOMBIE_HORSE, EntityTypes.CAMEL, EntityTypes.CAMEL_HUSK),
            List.of(EntityTypes.OCELOT, EntityTypes.CAT, EntityTypes.FOX, EntityTypes.WOLF, EntityTypes.POLAR_BEAR),
            List.of(EntityTypes.CHICKEN, EntityTypes.PARROT, EntityTypes.BAT, EntityTypes.ALLAY, EntityTypes.VEX, EntityTypes.PHANTOM),
            List.of(EntityTypes.SQUID, EntityTypes.GLOW_SQUID, EntityTypes.NAUTILUS, EntityTypes.ZOMBIE_NAUTILUS),
            List.of(EntityTypes.COD, EntityTypes.SALMON, EntityTypes.TROPICAL_FISH, EntityTypes.PUFFERFISH, EntityTypes.DOLPHIN)
    );

    public static boolean evolveNext(ServerPlayer player) {
        if (player == null) return false;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (!cur.isMob()) {
            player.sendOverlayMessage(Component.literal("§7🧬 Morph into a creature first to evolve along its DNA chain!"));
            return false;
        }

        if (cur.isChimera() && cur.resolveChimera() != null && "SpiderPig".equalsIgnoreCase(cur.resolveChimera().name())) {
            applyEvolution(player, EntityTypes.CAVE_SPIDER, "SpiderPig");
            return true;
        }

        EntityType<?> curType = cur.resolveEntityType();
        if (curType == EntityTypes.CAVE_SPIDER) {
            applyEvolution(player, EntityTypes.SPIDER, "Cave Spider");
            return true;
        }
        if (curType == EntityTypes.SPIDER && !cur.isChimera()) {
            ChimeraSpec spiderPig = ChimeraSpec.getStarterRecipes().get(0);
            MorphManager.morphIntoChimera(player, spiderPig, cur.morphScale());
            playEvolveBurst(player);
            player.sendOverlayMessage(Component.literal("§d🧬 APEX EVOLUTION: §fSpider §d→ §e⚗ SpiderPig!"));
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

        player.sendOverlayMessage(Component.literal("§7🧬 " + (curType != null ? curType.getDescription().getString() : "This form")
                + " is already at its unique form!"));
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
