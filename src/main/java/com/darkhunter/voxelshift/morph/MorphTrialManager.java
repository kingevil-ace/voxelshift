package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphTrialManager {

    public enum Goal {
        MORPH_FLYER("Morph into any Flying Creature (Dragon/Phantom/Bee...)"),
        BLOCK_CAMO("Disguise as a Block & Grid-Lock ([V] or [Shift+V])"),
        CHIMERA_FUSE("Become a Modular Chimera ([Shift+M] / /vs fuse / [Shift+,])"),
        DNA_EVOLVE("Trigger an Active DNA Evolution ([Shift+C] / /vs evolve)"),
        OVERDRIVE("Unleash Morph Overdrive ([Shift+Z] / /vs overdrive)"),
        POSSESS("Mind-Possess a living creature (Shift+RClick Siphon / /vs possess)"),
        ECHO_CLONE("Record & Replay a Morph Echo Clone ([Shift+/] / /vs echo)"),
        GIANT_OR_TINY("Resize to Tiny (<=0.5x) or Giant (>=2.5x) via [M] or /vs size");

        public final String description;

        Goal(String description) {
            this.description = description;
        }
    }

    private static final class TrialRun {
        final List<Goal> goals;
        int index = 0;

        TrialRun(List<Goal> goals) {
            this.goals = goals;
        }

        Goal current() {
            return index < goals.size() ? goals.get(index) : null;
        }
    }

    private static final Map<UUID, TrialRun> ACTIVE_TRIALS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> COMPLETED_COUNT = new ConcurrentHashMap<>();

    public static boolean isTrialActive(UUID uuid) {
        return uuid != null && ACTIVE_TRIALS.containsKey(uuid);
    }

    public static int getCompletedTrials(UUID uuid) {
        return uuid != null ? COMPLETED_COUNT.getOrDefault(uuid, 0) : 0;
    }

    public static Goal getCurrentGoal(UUID uuid) {
        TrialRun run = uuid != null ? ACTIVE_TRIALS.get(uuid) : null;
        return run != null ? run.current() : null;
    }

    public static String getHudSummary(UUID uuid) {
        TrialRun run = uuid != null ? ACTIVE_TRIALS.get(uuid) : null;
        if (run == null || run.current() == null) return "";
        return "§6🏆 Trial " + (run.index + 1) + "/" + run.goals.size() + ": §f" + run.current().description;
    }

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) ACTIVE_TRIALS.remove(uuid);
    }

    public static boolean startTrial(ServerPlayer player) {
        if (player == null) return false;
        List<Goal> pool = new ArrayList<>(List.of(Goal.values()));
        Collections.shuffle(pool);
        return startTrialWithGoals(player, new ArrayList<>(pool.subList(0, 5)));
    }

    public static boolean startTrialWithGoals(ServerPlayer player, List<Goal> goals) {
        if (player == null || goals == null || goals.isEmpty()) return false;
        TrialRun run = new TrialRun(new ArrayList<>(goals));
        ACTIVE_TRIALS.put(player.getUUID(), run);
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.75F, 1.15F);
        player.sendOverlayMessage(Component.literal("§6🏆 SHAPESHIFTER TRIAL STARTED! §e1/" + goals.size() + ": §f" + run.current().description));
        return true;
    }

    public static boolean skipCurrentGoal(ServerPlayer player) {
        if (player == null) return false;
        TrialRun run = ACTIVE_TRIALS.get(player.getUUID());
        if (run == null) return false;
        advance(player, run, false);
        return true;
    }

    public static void stopTrial(ServerPlayer player) {
        if (player != null && ACTIVE_TRIALS.remove(player.getUUID()) != null) {
            player.sendOverlayMessage(Component.literal("§7🏆 Shapeshifter Trial stopped."));
        }
    }

    public static void notifyEvent(ServerPlayer player, Goal goal) {
        if (player == null || goal == null) return;
        TrialRun run = ACTIVE_TRIALS.get(player.getUUID());
        if (run != null && run.current() == goal) {
            advance(player, run, true);
        }
    }

    public static void tickCheck(ServerPlayer player, MorphData cur) {
        if (player == null || cur == null || player.tickCount % 10 != 0) return;
        TrialRun run = ACTIVE_TRIALS.get(player.getUUID());
        if (run == null || run.current() == null) return;

        boolean met = switch (run.current()) {
            case MORPH_FLYER -> cur.isMob() && MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.CAN_FLY);
            case BLOCK_CAMO -> cur.isBlock() && cur.gridSnapped();
            case CHIMERA_FUSE -> cur.isChimera() && cur.resolveChimera() != null;
            case GIANT_OR_TINY -> cur.morphScale() <= 0.5F || cur.morphScale() >= 2.5F;
            default -> false;
        };
        if (met) {
            advance(player, run, true);
        }
    }

    private static void advance(ServerPlayer player, TrialRun run, boolean rewarded) {
        ServerLevel level = player.level();
        MorphData cur = MorphManager.get(player.getUUID(), false);
        run.index++;

        if (run.index >= run.goals.size()) {
            ACTIVE_TRIALS.remove(player.getUUID());
            COMPLETED_COUNT.merge(player.getUUID(), 1, Integer::sum);
            if (rewarded) {
                MorphMasteryManager.awardXp(player, cur, 250);
                MorphOverdriveManager.addCharge(player, MorphOverdriveManager.MAX_CHARGE);
            }
            level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 1.5, player.getZ(), 36, 0.8, 0.8, 0.8, 0.16);
            level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.1F, 1.0F);
            player.sendOverlayMessage(Component.literal("§6§l🏆 SHAPESHIFTER TRIAL COMPLETE! §e(+250 Mastery XP • 100% Overdrive!)"));
            return;
        }

        if (rewarded) {
            MorphMasteryManager.awardXp(player, cur, 50);
            MorphOverdriveManager.addCharge(player, 35);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.1, player.getZ(), 14, 0.5, 0.4, 0.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.85F, 1.35F);
        }
        player.sendOverlayMessage(Component.literal("§a✔ Objective Cleared! §6Next (" + (run.index + 1) + "/" + run.goals.size() + "): §f" + run.current().description));
    }
}
