package com.darkhunter.voxelshift.morph;

import net.minecraft.util.Identifier;
import net.minecraft.util.PacketByteBuf;
import net.minecraft.util.math.MathHelper;

import java.util.Locale;

public final class MorphData {
    public static final float MIN_SCALE = 0.05F;
    public static final float MAX_SCALE = 16.0F;
    public static final MorphData HUMAN = new MorphData("", 1.0F, false, 0);

    private final String entityId;
    private final float scale;
    private final boolean baby;
    private final int cooldownTicks;

    public MorphData(String entityId, float scale, boolean baby, int cooldownTicks) {
        this.entityId = entityId == null ? "" : entityId.trim();
        this.scale = sanitizeScale(scale);
        this.baby = baby;
        this.cooldownTicks = Math.max(0, cooldownTicks);
    }

    public static float sanitizeScale(float raw) {
        if (Float.isNaN(raw) || Float.isInfinite(raw) || raw <= 0.0F) return 1.0F;
        return MathHelper.clamp(raw, MIN_SCALE, MAX_SCALE);
    }

    public String entityId() { return entityId; }
    public float scale() { return scale; }
    public boolean baby() { return baby; }
    public int cooldownTicks() { return cooldownTicks; }
    public boolean isHuman() { return entityId.isEmpty(); }
    public boolean hasCustomScale() { return Math.abs(scale - 1.0F) > 0.002F; }
    public boolean isDefaultHuman() { return isHuman() && !hasCustomScale(); }

    public Identifier entityKey() {
        return entityId.isEmpty() ? null : new Identifier(entityId);
    }

    public MorphData withScale(float s) { return new MorphData(entityId, s, baby, cooldownTicks); }
    public MorphData withBaby(boolean b) { return new MorphData(entityId, scale, b, cooldownTicks); }
    public MorphData withCooldown(int cd) { return new MorphData(entityId, scale, baby, cd); }

    public void write(PacketByteBuf buf) {
        buf.writeString(entityId);
        buf.writeFloat(scale);
        buf.writeBoolean(baby);
        buf.writeVarInt(cooldownTicks);
    }

    public static MorphData read(PacketByteBuf buf) {
        String id = buf.readString(128);
        float sc = buf.readFloat();
        boolean bb = buf.readBoolean();
        int cd = buf.readVarInt();
        return new MorphData(id, sc, bb, cd);
    }

    public static String formatScale(float s) {
        if (s >= 10.0F || Math.abs(s - Math.round(s)) < 0.02F) {
            return String.format(Locale.ROOT, "%.0f", s);
        }
        return String.format(Locale.ROOT, "%.2f", s);
    }
}
