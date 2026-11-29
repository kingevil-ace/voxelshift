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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphEchoManager {
    public static final String ECHO_TAG = "voxelshift_echo";
    public static final int MAX_RECORD_TICKS = 200;

    public record EchoFrame(double x, double y, double z, float yaw, float pitch) {}

    private static final class Recording {
        final EntityType<?> species;
        final List<EchoFrame> frames = new ArrayList<>();
        boolean active = true;

        Recording(EntityType<?> species) {
            this.species = species;
        }
    }

    private static final class ActivePlayback {
        final UUID ownerUuid;
        final UUID entityUuid;
        final ServerLevel level;
        final List<EchoFrame> frames;
        int cursor = 0;

        ActivePlayback(UUID ownerUuid, UUID entityUuid, ServerLevel level, List<EchoFrame> frames) {
            this.ownerUuid = ownerUuid;
            this.entityUuid = entityUuid;
            this.level = level;
            this.frames = frames;
        }
    }

    private static final Map<UUID, Recording> RECORDINGS = new ConcurrentHashMap<>();
    private static final Map<UUID, ActivePlayback> PLAYBACKS = new ConcurrentHashMap<>();

    public static boolean isEcho(Entity entity) {
        return entity != null && entity.entityTags().contains(ECHO_TAG);
    }

    public static boolean isRecording(UUID uuid) {
        Recording r = uuid != null ? RECORDINGS.get(uuid) : null;
        return r != null && r.active;
    }

    public static int getRecordedFrameCount(UUID uuid) {
        Recording r = uuid != null ? RECORDINGS.get(uuid) : null;
        return r != null ? r.frames.size() : 0;
    }

    public static int getRecordingRemainingSeconds(UUID uuid) {
        Recording r = uuid != null ? RECORDINGS.get(uuid) : null;
        if (r == null || !r.active) return 0;
        int rem = Math.max(0, MAX_RECORD_TICKS - r.frames.size());
        return (rem + 19) / 20;
    }

    public static boolean isPlaying(UUID uuid) {
        return uuid != null && PLAYBACKS.containsKey(uuid);
    }

    public static LivingEntity getActiveEchoEntity(UUID ownerUuid) {
        ActivePlayback pb = ownerUuid != null ? PLAYBACKS.get(ownerUuid) : null;
        if (pb == null || pb.level == null) return null;
        Entity e = pb.level.getEntity(pb.entityUuid);
        return (e instanceof LivingEntity lv && lv.isAlive()) ? lv : null;
    }

    public static boolean toggleSmartEcho(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        Recording r = RECORDINGS.get(player.getUUID());
        if (r != null && r.active) {
            r.active = false;
            return startReplay(player);
        }
        if (r != null && !r.frames.isEmpty()) {
            return startReplay(player);
        }
        return startRecording(player);
    }

    public static boolean startRecording(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        stopPlayback(player.getUUID());

        MorphData cur = MorphManager.get(player.getUUID(), false);
        EntityType<?> species = resolveEchoSpecies(cur);
        Recording rec = new Recording(species);
        rec.frames.add(new EchoFrame(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        RECORDINGS.put(player.getUUID(), rec);

        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.85F, 1.4F);
        player.sendOverlayMessage(Component.literal("§c● ECHO RECORDING §7(10s) — Move around, then press §e[Shift+/] §7to Replay!"));
        return true;
    }

    public static boolean startReplay(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        Recording rec = RECORDINGS.get(player.getUUID());
        if (rec == null || rec.frames.isEmpty()) {
            player.sendOverlayMessage(Component.literal("§7▶ No Echo recorded yet! Press [Shift+/] or /vs echo rec first."));
            return false;
        }
        rec.active = false;
        stopPlayback(player.getUUID());

        ServerLevel level = player.level();
        EchoFrame start = rec.frames.get(0);
        Entity created = rec.species.create(level, EntitySpawnReason.COMMAND);
        if (!(created instanceof LivingEntity echo)) return false;

        echo.setPos(start.x(), start.y(), start.z());
        echo.setYRot(start.yaw());
        echo.setYHeadRot(start.yaw());
        echo.setXRot(start.pitch());
        echo.setCustomName(Component.literal("§d✦ Echo: §f" + player.getName().getString()));
        echo.setCustomNameVisible(true);
        echo.addTag(ECHO_TAG);
        echo.setSilent(true);
        echo.setNoGravity(true);
        if (echo instanceof Mob m) {
            m.setNoAi(true);
            m.setPersistenceRequired();
        }
        level.addFreshEntity(echo);

        List<EchoFrame> copy = new ArrayList<>(rec.frames);
        PLAYBACKS.put(player.getUUID(), new ActivePlayback(player.getUUID(), echo.getUUID(), level, copy));

        level.sendParticles(ParticleTypes.END_ROD, start.x(), start.y() + 0.8, start.z(), 18, 0.4, 0.5, 0.4, 0.06);
        level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.35F);
        player.sendOverlayMessage(Component.literal("§d▶ Morph Echo Replaying §f" + rec.species.getDescription().getString()
                + " §7(" + copy.size() + " frames)!"));
        MorphTrialManager.notifyEvent(player, MorphTrialManager.Goal.ECHO_CLONE);
        return true;
    }

    public static void stopPlayback(UUID ownerUuid) {
        if (ownerUuid == null) return;
        ActivePlayback pb = PLAYBACKS.remove(ownerUuid);
        if (pb != null && pb.level != null) {
            Entity e = pb.level.getEntity(pb.entityUuid);
            if (e != null && e.isAlive()) {
                pb.level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.7, e.getZ(), 16, 0.4, 0.5, 0.4, 0.06);
                e.discard();
            }
        }
    }

    public static void stopAllForPlayer(ServerPlayer player) {
        if (player == null) return;
        RECORDINGS.remove(player.getUUID());
        stopPlayback(player.getUUID());
        player.sendOverlayMessage(Component.literal("§7■ Morph Echo cleared."));
    }

    public static void clearPlayer(UUID ownerUuid) {
        if (ownerUuid == null) return;
        RECORDINGS.remove(ownerUuid);
        stopPlayback(ownerUuid);
    }

    public static void tickPlayerRecording(ServerPlayer player) {
        if (player == null) return;
        Recording rec = RECORDINGS.get(player.getUUID());
        if (rec == null || !rec.active) return;

        rec.frames.add(new EchoFrame(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        if (rec.frames.size() % 10 == 0) {
            player.level().sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 0.35, player.getZ(), 2, 0.15, 0.1, 0.15, 0.01);
        }
        if (rec.frames.size() >= MAX_RECORD_TICKS) {
            rec.active = false;
            player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.3F);
            player.sendOverlayMessage(Component.literal("§a✔ Echo Recorded (10s)! §ePress [Shift+/] to Replay!"));
        }
    }

    public static void tickPlaybacks(MinecraftServer server) {
        if (PLAYBACKS.isEmpty()) return;
        Iterator<Map.Entry<UUID, ActivePlayback>> it = PLAYBACKS.entrySet().iterator();
        while (it.hasNext()) {
            ActivePlayback pb = it.next().getValue();
            Entity ent = pb.level.getEntity(pb.entityUuid);
            if (!(ent instanceof LivingEntity echo) || !echo.isAlive()) {
                it.remove();
                continue;
            }
            if (pb.cursor >= pb.frames.size()) {
                pb.level.sendParticles(ParticleTypes.POOF, echo.getX(), echo.getY() + 0.8, echo.getZ(), 22, 0.45, 0.5, 0.45, 0.08);
                pb.level.sendParticles(ParticleTypes.END_ROD, echo.getX(), echo.getY() + 0.8, echo.getZ(), 12, 0.4, 0.5, 0.4, 0.05);
                pb.level.playSound(null, echo.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.75F, 0.85F);
                echo.discard();
                it.remove();
                continue;
            }

            EchoFrame f = pb.frames.get(pb.cursor++);
            echo.setPos(f.x(), f.y(), f.z());
            echo.setYRot(f.yaw());
            echo.setYHeadRot(f.yaw());
            echo.setYBodyRot(f.yaw());
            echo.setXRot(f.pitch());

            if (pb.cursor % 6 == 0) {
                pb.level.sendParticles(ParticleTypes.END_ROD, f.x(), f.y() + 0.5, f.z(), 1, 0.18, 0.25, 0.18, 0.01);
            }
            if (pb.cursor % 20 == 1) {
                AABB box = echo.getBoundingBox().inflate(14.0);
                for (Monster m : pb.level.getEntitiesOfClass(Monster.class, box, Monster::isAlive)) {
                    if (m == echo || isEcho(m) || MorphDecoyManager.isDecoy(m) || CompanionManager.isOwnedBy(m, pb.ownerUuid)) {
                        continue;
                    }
                    m.setTarget(echo);
                }
            }
        }
    }

    private static EntityType<?> resolveEchoSpecies(MorphData data) {
        if (data != null && data.isMob()) {
            EntityType<?> t = data.resolveEntityType();
            if (t != null && t != EntityTypes.ENDER_DRAGON && t != EntityTypes.WITHER && t != EntityTypes.PLAYER) {
                return t;
            }
        }
        return EntityTypes.VILLAGER;
    }
}
