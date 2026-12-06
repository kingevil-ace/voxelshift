package com.darkhunter.voxelshift.morph;

import net.minecraft.util.registry.Registry;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.EntityType;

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

    public EntityType<?> resolveEntityType() {
        if (entityId.isEmpty()) return null;
        ResourceLocation id = ResourceLocation.tryParse(entityId);
        if (id == null || !Registry.ENTITY_TYPE.containsKey(id)) return null;
        return Registry.ENTITY_TYPE.get(id);
    }

    public MorphData withScale(float nextScale) {
        return new MorphData(entityId, nextScale, baby, cooldownTicks);
    }

    public MorphData withBaby(boolean nextBaby) {
        return new MorphData(entityId, scale, nextBaby, cooldownTicks);
    }

    public MorphData withCooldown(int ticks) {
        return new MorphData(entityId, scale, baby, ticks);
    }

    public void write(PacketBuffer buf) {
        buf.writeUtf(entityId, 128);
        buf.writeFloat(scale);
        buf.writeBoolean(baby);
        buf.writeVarInt(cooldownTicks);
    }

    public static MorphData read(PacketBuffer buf) {
        String id = buf.readUtf(128);
        float sc = buf.readFloat();
        boolean bb = buf.readBoolean();
        int cd = buf.readVarInt();
        return new MorphData(id, sc, bb, cd);
    }

    public static String formatScale(float s) {
        if (s >= 10.0F) return String.format(java.util.Locale.ROOT, "%.0f", s);
        if (Math.abs(s - Math.round(s)) < 0.02F) return String.format(java.util.Locale.ROOT, "%.0f", s);
        return String.format(java.util.Locale.ROOT, "%.2f", s);
    }
}
