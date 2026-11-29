package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphMasteryManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path MASTERY_PATH = FabricLoader.getInstance().getConfigDir().resolve("voxelshift_mastery.json");
    private static final Type STORE_TYPE = new TypeToken<Map<String, Integer>>() {}.getType();

    public static final int[] LEVEL_THRESHOLDS = { 0, 50, 150, 350, 700 };
    public static final String[] RANK_NAMES = { "Novice", "Adept", "Expert", "Elite", "MASTER" };

    private static final Map<String, Integer> FORM_XP = new ConcurrentHashMap<>();
    private static long lastSaveMs = 0L;
    private static boolean dirty = false;

    public static void load() {
        FORM_XP.clear();
        if (Files.exists(MASTERY_PATH)) {
            try (Reader reader = Files.newBufferedReader(MASTERY_PATH)) {
                Map<String, Integer> loaded = GSON.fromJson(reader, STORE_TYPE);
                if (loaded != null) {
                    for (var e : loaded.entrySet()) {
                        if (e.getKey() != null && e.getValue() != null && e.getValue() > 0) {
                            FORM_XP.put(e.getKey(), e.getValue());
                        }
                    }
                }
            } catch (Exception e) {
                VoxelShiftMod.LOGGER.warn("Failed reading voxelshift_mastery.json: {}", e.getMessage());
            }
        }
    }

    public static void saveNow() {
        dirty = false;
        lastSaveMs = System.currentTimeMillis();
        try {
            Files.createDirectories(MASTERY_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(MASTERY_PATH)) {
                GSON.toJson(new LinkedHashMap<>(FORM_XP), writer);
            }
        } catch (Exception e) {
            VoxelShiftMod.LOGGER.warn("Failed saving voxelshift_mastery.json: {}", e.getMessage());
        }
    }

    private static void saveThrottled() {
        dirty = true;
        long now = System.currentTimeMillis();
        if (now - lastSaveMs >= 8000L) {
            saveNow();
        }
    }

    public static String formKey(MorphData data) {
        if (data == null || data.isHuman()) return "";
        if (data.hasPossessedHost()) {
            return "mob:" + data.possessedHostTypeId();
        }
        if (data.isBlock()) {
            return "block:" + BuiltInRegistries.BLOCK.getKey(data.blockState().getBlock());
        }
        if (data.isChimera() && data.resolveChimera() != null) {
            return "chimera:" + data.resolveChimera().bodyId().getPath()
                    + "+" + (data.resolveChimera().headId() != null ? data.resolveChimera().headId().getPath() : "base");
        }
        if (data.isPack()) {
            return "pack:" + data.packId();
        }
        if (data.isMob() && data.entityTypeId() != null) {
            return "mob:" + data.entityTypeId();
        }
        if (data.isPlayerDisguise()) {
            return "player:" + data.playerName().toLowerCase(java.util.Locale.ROOT);
        }
        return "mode:" + data.mode().name().toLowerCase(java.util.Locale.ROOT);
    }

    public static int getXp(String key) {
        if (key == null || key.isEmpty()) return 0;
        return FORM_XP.getOrDefault(key, 0);
    }

    public static int getXp(MorphData data) {
        return getXp(formKey(data));
    }

    public static int getLevelForXp(int xp) {
        int lvl = 1;
        for (int i = LEVEL_THRESHOLDS.length - 1; i >= 0; i--) {
            if (xp >= LEVEL_THRESHOLDS[i]) {
                lvl = i + 1;
                break;
            }
        }
        return lvl;
    }

    public static int getLevel(MorphData data) {
        if (data == null || data.isHuman()) return 1;
        return getLevelForXp(getXp(data));
    }

    public static int getNextThreshold(int level) {
        if (level >= LEVEL_THRESHOLDS.length) return LEVEL_THRESHOLDS[LEVEL_THRESHOLDS.length - 1];
        return LEVEL_THRESHOLDS[Math.max(1, level)];
    }

    public static String getRankName(int level) {
        int idx = Math.max(0, Math.min(RANK_NAMES.length - 1, level - 1));
        return RANK_NAMES[idx];
    }

    public static int applyCooldownReduction(UUID uuid, MorphData data, int baseCooldownTicks) {
        if (baseCooldownTicks <= 0 || data == null || data.isHuman()) return baseCooldownTicks;
        int lvl = getLevel(data);
        float mult = 1.0F - (lvl - 1) * 0.06F;
        return Math.max(4, Math.round(baseCooldownTicks * mult));
    }

    public static float getSkillDamageMultiplier(UUID uuid, MorphData data) {
        if (data == null || data.isHuman()) return 1.0F;
        int lvl = getLevel(data);
        return 1.0F + (lvl - 1) * 0.08F;
    }

    public static double getBonusMaxHealth(MorphData data) {
        if (data == null || data.isHuman()) return 0.0;
        int lvl = getLevel(data);
        if (lvl >= 5) return 4.0;
        if (lvl >= 3) return 2.0;
        return 0.0;
    }

    public static int awardXp(ServerPlayer player, MorphData data, int deltaXp) {
        if (player == null || data == null || data.isHuman() || deltaXp <= 0) return 1;
        String key = formKey(data);
        if (key.isEmpty()) return 1;

        int beforeXp = FORM_XP.getOrDefault(key, 0);
        int beforeLvl = getLevelForXp(beforeXp);
        int afterXp = Math.min(999999, beforeXp + deltaXp);
        FORM_XP.put(key, afterXp);
        int afterLvl = getLevelForXp(afterXp);

        if (afterLvl > beforeLvl) {
            saveNow();

            MorphManager.applyAttributesAndFlight(player, data, data, false);
            ServerLevel level = player.level();
            level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.85F, 1.15F);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getEyeY(), player.getZ(), 26, 0.6, 0.5, 0.6, 0.25);
            String rank = getRankName(afterLvl);
            int cdrPct = (afterLvl - 1) * 6;
            int dmgPct = (afterLvl - 1) * 8;
            player.sendOverlayMessage(Component.literal(
                    "§6★ MASTERY LEVEL UP! §eLv." + afterLvl + " " + rank
                            + " §7(-" + cdrPct + "% CD, +" + dmgPct + "% Power"
                            + (afterLvl == 3 ? ", +1♥" : (afterLvl == 5 ? ", +2♥" : "")) + ")"));
        } else {
            saveThrottled();
        }
        return afterLvl;
    }

    public static void tickPassiveMastery(ServerPlayer player, MorphData data) {
        if (player == null || data == null || data.isHuman()) return;
        if (player.tickCount % 60 == 0) {
            awardXp(player, data, 1);
        }

        if (player.tickCount % 30 == 0 && getLevel(data) >= 5 && player.getDeltaMovement().lengthSqr() > 0.004) {
            player.level().sendParticles(ParticleTypes.WAX_ON, player.getX(), player.getY() + 0.6, player.getZ(), 1, 0.35, 0.35, 0.35, 0.01);
        }
        if (dirty && System.currentTimeMillis() - lastSaveMs >= 15000L) {
            saveNow();
        }
    }

    public static List<Map.Entry<String, Integer>> getTopForms(int limit) {
        return FORM_XP.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(limit)
                .toList();
    }

    public static void resetForTest(String key) {
        if (key != null) FORM_XP.remove(key);
    }
}
