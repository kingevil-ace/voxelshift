package com.darkhunter.voxelshift.morph;

import java.util.Locale;

public enum SwarmForm {
    HUMANOID(0, "humanoid", "Voxel Humanoid", "✨"),
    BOAT(1, "boat", "Voxel Boat", "⛵"),
    MINECART(2, "minecart", "Voxel Minecart", "🛒"),
    ORB(3, "orb", "Rolling Orb", "⚪"),
    CLIMBER(4, "climber", "Spider Climber", "🕷"),
    LAVA_RAFT(5, "lava_raft", "Lava Raft", "🔥"),
    SLED(6, "sled", "Ice Sled", "❄"),
    BLOCK_SQUEEZE(7, "block", "Voxel Block", "■");

    public final int id;
    public final String key;
    public final String displayName;
    public final String icon;

    SwarmForm(int id, String key, String displayName, String icon) {
        this.id = id;
        this.key = key;
        this.displayName = displayName;
        this.icon = icon;
    }

    public static SwarmForm byId(int id) {
        SwarmForm[] vals = values();
        return (id >= 0 && id < vals.length) ? vals[id] : HUMANOID;
    }

    public static SwarmForm byKey(String raw) {
        if (raw == null) return null;
        String clean = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        for (SwarmForm f : values()) {
            if (f.key.equals(clean)) return f;
        }
        return null;
    }

    public static SwarmForm fromMorphData(MorphData data) {
        if (data == null || data.mode() != MorphMode.SWARM) return HUMANOID;
        return byId(data.variantIndex());
    }
}
