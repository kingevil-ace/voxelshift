package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class MorphPresetManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path presetsPath() {
        return VoxelShiftPlatform.getConfigDir().resolve("voxelshift_presets.json");
    }
    private static final Type LIST_TYPE = new TypeToken<List<MorphPreset>>() {}.getType();

    public static final class MorphPreset {
        public String id = "";
        public String name = "";
        public int modeId = MorphMode.MOB.id;
        public String targetId = "";
        public String chimeraSpec = "";
        public float sizeScale = 1.0F;
        public int variantIndex = 0;
        public boolean specialToggle = false;
        public boolean blockHanging = false;
        public boolean visionEnabled = false;

        public MorphPreset() {}

        public MorphPreset(
                String id, String name, MorphMode mode, String targetId, String chimeraSpec,
                float sizeScale, int variantIndex, boolean specialToggle, boolean blockHanging, boolean visionEnabled
        ) {
            this.id = sanitizeSlug(id);
            this.name = sanitizeLabel(name);
            this.modeId = mode == null ? MorphMode.HUMAN.id : mode.id;
            this.targetId = targetId == null ? "" : targetId.trim();
            this.chimeraSpec = chimeraSpec == null ? "" : chimeraSpec.trim();
            this.sizeScale = MorphData.sanitizeScale(sizeScale);
            this.variantIndex = variantIndex;
            this.specialToggle = specialToggle;
            this.blockHanging = blockHanging;
            this.visionEnabled = visionEnabled;
        }

        public MorphMode mode() { return MorphMode.byId(modeId); }
        public boolean isChimera() { return mode() == MorphMode.MOB && chimeraSpec != null && !chimeraSpec.isEmpty(); }
        public boolean isPack() { return mode() == MorphMode.MOB && targetId != null && targetId.startsWith("pack:"); }
        public String favKey() { return "preset:" + id; }

        public String encodeWire() {
            return modeId + "|" + safe(targetId) + "|" + safe(chimeraSpec) + "|"
                    + String.format(Locale.US, "%.2f", sizeScale) + "|" + variantIndex + "|"
                    + (specialToggle ? "1" : "0") + "|" + (blockHanging ? "1" : "0") + "|"
                    + (visionEnabled ? "1" : "0") + "|" + safe(name);
        }

        public static MorphPreset decodeWire(String raw) {
            if (raw == null || raw.isEmpty()) return null;
            String[] p = raw.split("\\|", -1);
            if (p.length < 8) return null;
            try {
                int mId = Integer.parseInt(p[0]);
                String target = p[1];
                String chim = p[2];
                float scale = Float.parseFloat(p[3]);
                int var = Integer.parseInt(p[4]);
                boolean spec = "1".equals(p[5]);
                boolean hang = "1".equals(p[6]);
                boolean vis = "1".equals(p[7]);
                String nm = p.length >= 9 ? p[8] : "";
                return new MorphPreset("wire", nm, MorphMode.byId(mId), target, chim, scale, var, spec, hang, vis);
            } catch (Throwable t) {
                return null;
            }
        }

        public String describeSummary() {
            StringBuilder sb = new StringBuilder();
            if (isChimera()) sb.append("Chimera ");
            else if (isPack()) sb.append("Pack ");
            else sb.append(mode().name()).append(" ");
            sb.append(String.format(Locale.US, "%.2fx", sizeScale));
            if (variantIndex > 0) sb.append(" • Var:").append(variantIndex);
            if (specialToggle) sb.append(" • Special");
            if (blockHanging) sb.append(" • Hanging");
            if (visionEnabled) sb.append(" • 👁Vis");
            return sb.toString();
        }

        private static String safe(String s) {
            return s == null ? "" : s.replace('|', ' ').trim();
        }
    }

    private static List<MorphPreset> presets = null;

    public static synchronized List<MorphPreset> getAll() {
        if (presets == null) {
            load();
        }
        return Collections.unmodifiableList(presets);
    }

    public static synchronized MorphPreset getById(String id) {
        if (id == null || id.isBlank()) return null;
        if (presets == null) load();
        for (MorphPreset p : presets) {
            if (p.id.equalsIgnoreCase(id.trim())) return p;
        }
        return null;
    }

    public static synchronized MorphPreset findByNameOrId(String query) {
        if (query == null || query.isBlank()) return null;
        if (presets == null) load();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (MorphPreset p : presets) {
            if (p.id.equalsIgnoreCase(q) || p.name.equalsIgnoreCase(q)) return p;
        }
        for (MorphPreset p : presets) {
            if (p.name.toLowerCase(Locale.ROOT).contains(q) || p.id.toLowerCase(Locale.ROOT).contains(q)) return p;
        }
        return null;
    }

    public static synchronized MorphPreset saveOrUpdate(MorphPreset preset) {
        if (preset == null) return null;
        if (presets == null) load();
        if (preset.id == null || preset.id.isBlank()) {
            preset.id = generateUniqueId(preset.name);
        }
        presets.removeIf(existing -> existing.id.equalsIgnoreCase(preset.id));
        presets.add(0, preset);
        if (presets.size() > 48) {
            presets = new ArrayList<>(presets.subList(0, 48));
        }
        save();
        return preset;
    }

    public static synchronized boolean delete(String idOrName) {
        if (presets == null) load();
        MorphPreset target = findByNameOrId(idOrName);
        if (target == null) return false;
        boolean removed = presets.remove(target);
        if (removed) save();
        return removed;
    }

    public static MorphPreset captureFromCurrent(MorphData data, boolean visionEnabled, String customName) {
        if (data == null) data = MorphData.HUMAN;
        String target = "";
        boolean hanging = false;
        String autoName;
        if (data.isBlock()) {
            ResourceLocation bid = BuiltInRegistries.BLOCK.getKey(data.blockState().getBlock());
            target = bid.toString();
            if (data.blockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING)) {
                hanging = data.blockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING);
            }
            autoName = (hanging ? "Hanging " : "") + data.blockState().getBlock().getName().getString();
        } else if (data.isChimera()) {
            ChimeraSpec ch = data.resolveChimera();
            target = data.entityTypeId() != null ? data.entityTypeId().toString() : "";
            autoName = ch != null ? ch.name() : "Chimera";
        } else if (data.isPack()) {
            target = "pack:" + data.packId();
            MorphPackRegistry.MorphPack pk = data.resolvePack();
            autoName = pk != null ? pk.displayName() : data.packId();
        } else if (data.isMob()) {
            target = data.entityTypeId() != null ? data.entityTypeId().toString() : "";
            var t = data.resolveEntityType();
            autoName = t != null ? t.getDescription().getString() : "Creature";
        } else if (data.isPlayerDisguise()) {
            target = data.playerName();
            autoName = data.playerName();
        } else {
            autoName = data.mode().name();
        }

        if (data.hasCustomScale()) {
            autoName += " " + String.format(Locale.US, "%.2fx", data.morphScale());
        }
        String finalName = (customName == null || customName.isBlank()) ? autoName : customName.trim();
        String id = generateUniqueId(finalName);
        return new MorphPreset(
                id, finalName, data.mode(), target, data.chimeraSpec(),
                data.morphScale(), data.variantIndex(), data.specialToggle(), hanging, visionEnabled
        );
    }

    public static synchronized void load() {
        if (Files.exists(presetsPath())) {
            try (Reader reader = Files.newBufferedReader(presetsPath())) {
                List<MorphPreset> loaded = GSON.fromJson(reader, LIST_TYPE);
                if (loaded != null) {
                    presets = new ArrayList<>();
                    for (MorphPreset p : loaded) {
                        if (p != null && p.id != null && !p.id.isBlank()) {
                            p.sizeScale = MorphData.sanitizeScale(p.sizeScale);
                            if (p.name == null || p.name.isBlank()) p.name = p.id;
                            if (p.targetId == null) p.targetId = "";
                            if (p.chimeraSpec == null) p.chimeraSpec = "";
                            presets.add(p);
                        }
                    }
                    return;
                }
            } catch (Exception e) {
                VoxelShiftMod.LOGGER.warn("Failed reading voxelshift_presets.json, recreating defaults: {}", e.getMessage());
            }
        }
        presets = createDefaultPresets();
        save();
    }

    public static synchronized void save() {
        if (presets == null) return;
        try {
            Files.createDirectories(presetsPath().getParent());
            try (Writer writer = Files.newBufferedWriter(presetsPath())) {
                GSON.toJson(presets, writer);
            }
        } catch (Exception e) {
            VoxelShiftMod.LOGGER.warn("Failed saving voxelshift_presets.json: {}", e.getMessage());
        }
    }

    private static List<MorphPreset> createDefaultPresets() {
        List<MorphPreset> list = new ArrayList<>();
        list.add(new MorphPreset(
                "warden_mini",
                "Warden Mini 0.25x",
                MorphMode.MOB,
                BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.WARDEN).toString(),
                "",
                0.25F, 0, false, false, true
        ));
        list.add(new MorphPreset(
                "puffer_giant",
                "Pufferfish 5x Max",
                MorphMode.MOB,
                BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.PUFFERFISH).toString(),
                "",
                5.0F, 2, true, false, true
        ));
        list.add(new MorphPreset(
                "hanging_lantern",
                "Hanging Lantern",
                MorphMode.BLOCK,
                BuiltInRegistries.BLOCK.getKey(Blocks.LANTERN).toString(),
                "",
                1.0F, 0, false, true, false
        ));
        ChimeraSpec spiderPig = ChimeraSpec.getStarterRecipes().get(0);
        list.add(new MorphPreset(
                "spider_pig_chimera",
                "SpiderPig Classic",
                MorphMode.MOB,
                spiderPig.bodyId().toString(),
                spiderPig.encode(),
                1.0F, 0, false, false, false
        ));
        ChimeraSpec dragonWarden = ChimeraSpec.getStarterRecipes().get(2);
        list.add(new MorphPreset(
                "dragon_warden_chimera",
                "Dragon Warden 1.25x",
                MorphMode.MOB,
                dragonWarden.bodyId().toString(),
                dragonWarden.encode(),
                1.25F, 0, false, false, false
        ));
        return list;
    }

    public static String sanitizeSlug(String raw) {
        if (raw == null) return "combo";
        String s = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        if (s.isEmpty()) s = "combo";
        if (s.length() > 32) s = s.substring(0, 32);
        return s;
    }

    public static String sanitizeLabel(String raw) {
        if (raw == null) return "Combo";
        String s = raw.replace('|', ' ').replace('\n', ' ').trim();
        if (s.length() > 34) s = s.substring(0, 34);
        return s.isEmpty() ? "Combo" : s;
    }

    private static String generateUniqueId(String baseName) {
        String slug = sanitizeSlug(baseName);
        if (presets == null) return slug;
        String candidate = slug;
        int idx = 2;
        while (getById(candidate) != null) {
            candidate = slug + "_" + idx++;
        }
        return candidate;
    }
}
