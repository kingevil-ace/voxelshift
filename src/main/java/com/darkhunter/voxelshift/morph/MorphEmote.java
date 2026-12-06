package com.darkhunter.voxelshift.morph;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum MorphEmote {
    NONE(0, "none", "Stop Emote", "", Items.BARRIER, 0, 0x8899AA),
    SIT(1, "sit", "Sit / Rest", "Ngồi nghỉ ngơi", Items.OAK_STAIRS, -1, 0x3BF5CA),
    SLEEP(2, "sleep", "Sleep (Zzz)", "Nằm ngủ (Zzz)", Items.CLOCK, -1, 0x7AA2FF),
    PLAY_DEAD(3, "play_dead", "Play Dead", "Giả chết nằm ngửa", Items.SKELETON_SKULL, -1, 0xB8C4D4),
    ROAR(4, "roar", "Roar / Threat", "Gầm thị uy", Items.GOAT_HORN, 48, 0xFF6B57),
    WAG_HAPPY(5, "wag", "Wag / Happy", "Vẫy đuôi vui vẻ", Items.GOLDEN_APPLE, 64, 0xFF85C8),
    DANCE(6, "dance", "Party Dance", "Nhảy múa sôi động", Items.JUKEBOX, -1, 0xFFD04A),
    WAVE(7, "wave", "Wave Hello", "Vẫy tay chào", Items.FEATHER, 42, 0x56E39F),
    SPIN_TAUNT(8, "spin", "Spin / Taunt", "Xoay vòng trêu chọc", Items.WIND_CHARGE, 38, 0xC88BFF);

    public final int id;
    public final String key;
    public final String displayName;
    public final String subtitle;
    public final Item iconItem;
    public final int durationTicks;
    public final int accentRgb;

    MorphEmote(int id, String key, String displayName, String subtitle, Item iconItem, int durationTicks, int accentRgb) {
        this.id = id;
        this.key = key;
        this.displayName = displayName;
        this.subtitle = subtitle;
        this.iconItem = iconItem;
        this.durationTicks = durationTicks;
        this.accentRgb = accentRgb;
    }

    public boolean isPersistent() {
        return durationTicks < 0;
    }

    public static MorphEmote byId(int id) {
        for (MorphEmote e : values()) {
            if (e.id == id) return e;
        }
        return NONE;
    }

    public static MorphEmote byKey(String key) {
        if (key == null || key.isBlank()) return NONE;
        String lower = key.trim().toLowerCase();
        for (MorphEmote e : values()) {
            if (e.key.equals(lower) || e.name().toLowerCase().equals(lower)) return e;
        }
        return NONE;
    }

    public static MorphEmote[] wheelEmotes() {
        return new MorphEmote[] { SIT, SLEEP, PLAY_DEAD, ROAR, WAG_HAPPY, DANCE, WAVE, SPIN_TAUNT };
    }
}
