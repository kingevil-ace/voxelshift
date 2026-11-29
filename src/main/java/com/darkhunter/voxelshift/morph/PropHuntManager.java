package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class PropHuntManager {
    public enum Phase { IDLE, HIDING, HUNTING }

    private static volatile Phase phase = Phase.IDLE;
    private static int ticksRemaining = 0;
    private static final Set<UUID> SEEKERS = new HashSet<>();
    private static final Set<UUID> HIDERS = new HashSet<>();

    public static Phase getPhase() { return phase; }
    public static boolean isRunning() { return phase != Phase.IDLE; }
    public static int getSecondsRemaining() { return Math.max(0, (ticksRemaining + 19) / 20); }
    public static int getAliveHiderCount() { return HIDERS.size(); }
    public static boolean isSeeker(UUID uuid) { return uuid != null && SEEKERS.contains(uuid); }
    public static boolean isHider(UUID uuid) { return uuid != null && HIDERS.contains(uuid); }

    public static String getHudSummary() {
        if (phase == Phase.IDLE) return "";
        int sec = getSecondsRemaining();
        String timeStr = String.format("%d:%02d", sec / 60, sec % 60);
        return phase == Phase.HIDING
                ? ("§e🙈 Hide: " + sec + "s")
                : ("§6🔍 Hunt: " + timeStr + " §7(" + HIDERS.size() + " left)");
    }

    public static boolean startMatch(MinecraftServer server, int huntSeconds, ServerPlayer preferredSeeker) {
        if (server == null) return false;
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        if (players.isEmpty()) return false;

        SEEKERS.clear();
        HIDERS.clear();
        VoxelShiftConfig.get().spoofF3DebugScreen = true;
        VoxelShiftConfig.get().enableBlockAttackRedirect = true;

        if (players.size() == 1) {

            HIDERS.add(players.get(0).getUUID());
        } else {
            ServerPlayer seeker = preferredSeeker != null
                    ? preferredSeeker
                    : players.get(players.get(0).level().getRandom().nextInt(players.size()));
            SEEKERS.add(seeker.getUUID());
            MorphManager.morphIntoHuman(seeker);
            seeker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400, 0));
            seeker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 400, 4));
            for (ServerPlayer p : players) {
                if (p != seeker) {
                    HIDERS.add(p.getUUID());
                }
            }
        }

        phase = Phase.HIDING;
        ticksRemaining = Math.max(3, Math.min(20, huntSeconds > 30 ? 20 : 5)) * 20;
        pendingHuntDurationTicks = Math.max(20, Math.min(900, huntSeconds)) * 20;

        broadcast(server, "§b§l✦ PROP HUNT STARTED! §eHiders have " + (ticksRemaining / 20) + "s to disguise & hide!");
        for (ServerPlayer p : players) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0F, 1.15F);
        }
        return true;
    }

    private static int pendingHuntDurationTicks = 180 * 20;

    public static void stopMatch(MinecraftServer server, String reason) {
        if (phase == Phase.IDLE) return;
        phase = Phase.IDLE;
        ticksRemaining = 0;
        SEEKERS.clear();
        HIDERS.clear();
        if (server != null && reason != null && !reason.isEmpty()) {
            broadcast(server, reason);
        }
    }

    public static boolean onHiderFound(MinecraftServer server, ServerPlayer hider, ServerPlayer seeker) {
        if (phase != Phase.HUNTING || hider == null || !HIDERS.remove(hider.getUUID())) return false;
        SEEKERS.add(hider.getUUID());
        MorphManager.morphIntoHuman(hider);
        hider.setHealth(hider.getMaxHealth());
        hider.level().sendParticles(ParticleTypes.FIREWORK, hider.getX(), hider.getY() + 1.0, hider.getZ(), 28, 0.5, 0.6, 0.5, 0.2);
        hider.level().playSound(null, hider.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.25F);

        String finder = seeker != null ? seeker.getName().getString() : "Seeker";
        broadcast(server, "§c🎯 " + hider.getName().getString() + " was found by " + finder + "! §e(" + HIDERS.size() + " Hiders left)");
        if (HIDERS.isEmpty()) {
            stopMatch(server, "§6§l🏆 SEEKERS WIN! §eAll disguised Hiders were caught!");
        }
        return true;
    }

    public static void tick(MinecraftServer server) {
        if (phase == Phase.IDLE || server == null) return;
        ticksRemaining--;

        if (phase == Phase.HIDING) {
            if (ticksRemaining == 60 || ticksRemaining == 40 || ticksRemaining == 20) {
                broadcast(server, "§e🙈 Seekers releasing in §c" + (ticksRemaining / 20) + "...");
            } else if (ticksRemaining <= 0) {
                phase = Phase.HUNTING;
                ticksRemaining = pendingHuntDurationTicks;
                for (UUID sid : SEEKERS) {
                    ServerPlayer sp = server.getPlayerList().getPlayer(sid);
                    if (sp != null) {
                        sp.removeEffect(MobEffects.BLINDNESS);
                        sp.removeEffect(MobEffects.SLOWNESS);
                    }
                }
                broadcast(server, "§c§l🔍 HUNT BEGINS! §fSeekers released — survive " + (ticksRemaining / 20) + "s!");
            }
            return;
        }

        if (ticksRemaining > 0 && ticksRemaining % 600 == 0) {

            for (UUID hid : HIDERS) {
                ServerPlayer hp = server.getPlayerList().getPlayer(hid);
                if (hp != null && hp.isAlive()) {
                    hp.level().playSound(null, hp.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2F, 1.35F);
                    hp.level().sendParticles(ParticleTypes.NOTE, hp.getX(), hp.getY() + 1.1, hp.getZ(), 5, 0.3, 0.3, 0.3, 0.5);
                }
            }
            broadcast(server, "§d♪ Auto-Whistle! §7Listen closely for hidden props...");
        } else if (ticksRemaining <= 0) {
            stopMatch(server, "§a§l🏆 HIDERS WIN! §b" + HIDERS.size() + " shapeshifter(s) stayed hidden!");
        }
    }

    private static void broadcast(MinecraftServer server, String msg) {
        Component c = Component.literal(msg);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendOverlayMessage(c);
        }
    }
}
