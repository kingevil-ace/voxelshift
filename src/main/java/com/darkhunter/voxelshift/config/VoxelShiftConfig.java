package com.darkhunter.voxelshift.config;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class VoxelShiftConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("voxelshift.json");

    private static VoxelShiftConfig instance;

    public int configSchemaVersion = 2;
    public boolean survivalUnlockMode = true;
    public boolean spoofF3DebugScreen = true;
    public boolean autoLockOnBlockMorph = true;
    public boolean voxelAuraTrail = true;
    public boolean enableBlockAttackRedirect = true;
    public boolean enableRealisticBiology = true;
    public boolean enableEnvironmentalEvolution = true;
    public boolean showMorphHud = true;
    public int keyHintsMode = 1;
    public boolean enableCreatureVision = true;
    public int radialSlicesPerPage = 12;
    public boolean forceLocalOnlyMode = false;
    public boolean enableLocalPeerSync = true;
    public boolean enableAdaptiveInstinct = false;
    public String morphVfxStyle = "voxel";
    public boolean enableHabitatSynergy = true;
    public float thirdPersonCamDistance = -1.0F;
    public float thirdPersonFov = -1.0F;
    public boolean disableSwarmDoorCameraZoom = true;

    public List<String> favorites = new ArrayList<>(List.of(
            "block:minecraft:oak_log",
            "block:minecraft:grass_block",
            "block:minecraft:chest",
            "mob:minecraft:warden",
            "mob:minecraft:enderman",
            "mob:minecraft:ender_dragon",
            "mob:minecraft:creeper",
            "mob:minecraft:breeze"
    ));
    public List<String> recents = new ArrayList<>();

    public Set<String> unlockedMorphs = new LinkedHashSet<>();

    public static VoxelShiftConfig get() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                VoxelShiftConfig loaded = GSON.fromJson(reader, VoxelShiftConfig.class);
                if (loaded != null) {
                    if (loaded.favorites == null) loaded.favorites = new ArrayList<>();
                    if (loaded.recents == null) loaded.recents = new ArrayList<>();
                    if (loaded.unlockedMorphs == null) loaded.unlockedMorphs = new LinkedHashSet<>();
                    boolean migrated = false;
                    if (loaded.configSchemaVersion < 2) {

                        loaded.survivalUnlockMode = true;
                        loaded.configSchemaVersion = 2;
                        migrated = true;
                    }
                    instance = loaded;
                    if (migrated) save();
                    return;
                }
            } catch (Exception e) {
                VoxelShiftMod.LOGGER.warn("Failed to read voxelshift.json, using defaults: {}", e.getMessage());
            }
        }
        instance = new VoxelShiftConfig();
        save();
    }

    public static void save() {
        if (instance == null) return;
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(instance, writer);
            }
        } catch (Exception e) {
            VoxelShiftMod.LOGGER.warn("Failed to save voxelshift.json: {}", e.getMessage());
        }
    }

    public boolean toggleFavorite(String key) {
        if (favorites.contains(key)) {
            favorites.remove(key);
            save();
            return false;
        }
        favorites.add(0, key);
        if (favorites.size() > 60) {
            favorites = new ArrayList<>(favorites.subList(0, 60));
        }
        save();
        return true;
    }

    public void clearFavorites() {
        favorites.clear();
        save();
    }

    public boolean isFavorite(String key) {
        return favorites.contains(key);
    }

    public void pushRecent(String key) {
        if (key == null || key.isEmpty()) return;
        recents.remove(key);
        recents.add(0, key);
        if (recents.size() > 16) {
            recents = new ArrayList<>(recents.subList(0, 16));
        }
        save();
    }

    public boolean isUnlocked(String key) {
        if (!survivalUnlockMode) return true;

        if (key == null || key.isEmpty()
                || key.startsWith("block:")
                || key.startsWith("player:")
                || key.startsWith("preset:")) {
            return true;
        }
        return unlockedMorphs.contains(key);
    }

    public boolean unlock(String key) {
        if (key == null || key.isEmpty()) return false;
        boolean added = unlockedMorphs.add(key);
        if (added) save();
        return added;
    }
}
