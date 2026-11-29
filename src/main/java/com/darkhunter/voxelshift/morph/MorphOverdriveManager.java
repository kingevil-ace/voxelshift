package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphOverdriveManager {
    public static final int MAX_CHARGE = 100;
    public static final int OVERDRIVE_DURATION_TICKS = 240;

    private static final class OverdriveState {
        int charge = 0;
        int activeTicks = 0;
        float savedScale = 1.0F;
        boolean boostedScale = false;
    }

    private static final Map<UUID, OverdriveState> STATES = new ConcurrentHashMap<>();

    private static OverdriveState state(UUID uuid) {
        return STATES.computeIfAbsent(uuid, k -> new OverdriveState());
    }

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) STATES.remove(uuid);
    }

    public static int getCharge(UUID uuid) {
        if (uuid == null) return 0;
        OverdriveState st = STATES.get(uuid);
        return st != null ? st.charge : 0;
    }

    public static boolean isOverdriveActive(UUID uuid) {
        if (uuid == null) return false;
        OverdriveState st = STATES.get(uuid);
        return st != null && st.activeTicks > 0;
    }

    public static int getActiveSeconds(UUID uuid) {
        if (uuid == null) return 0;
        OverdriveState st = STATES.get(uuid);
        return st != null && st.activeTicks > 0 ? (st.activeTicks + 19) / 20 : 0;
    }

    public static void addCharge(ServerPlayer player, int amount) {
        if (player == null || amount <= 0) return;
        OverdriveState st = state(player.getUUID());
        if (st.activeTicks > 0) return;
        int prev = st.charge;
        st.charge = Math.min(MAX_CHARGE, st.charge + amount);
        if (prev < MAX_CHARGE && st.charge >= MAX_CHARGE) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.55F);
            player.sendOverlayMessage(Component.literal("§6§l⚡ OVERDRIVE 100% READY! §ePress [Shift + Z] to unleash!"));
        }
    }

    public static void setChargeForTest(UUID uuid, int charge) {
        if (uuid != null) {
            OverdriveState st = state(uuid);
            st.charge = Mth.clamp(charge, 0, MAX_CHARGE);
            st.activeTicks = 0;
            st.boostedScale = false;
        }
    }

    public static int applyOverdriveCooldown(UUID uuid, int cooldownTicks) {
        if (cooldownTicks <= 0 || !isOverdriveActive(uuid)) return cooldownTicks;
        return Math.max(4, cooldownTicks / 2);
    }

    public static boolean activateOverdrive(ServerPlayer player) {
        if (player == null || !player.isAlive()) return false;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.isHuman()) {
            player.sendOverlayMessage(Component.literal("§7⚡ Morph into a creature, Chimera, or block first to trigger Overdrive!"));
            return false;
        }
        OverdriveState st = state(player.getUUID());
        if (st.activeTicks > 0) {
            player.sendOverlayMessage(Component.literal("§e⚡ Overdrive already active (" + getActiveSeconds(player.getUUID()) + "s left)!"));
            return false;
        }
        if (st.charge < MAX_CHARGE && !player.isCreative()) {
            player.sendOverlayMessage(Component.literal("§e⚡ Overdrive Charge: §f" + st.charge + "% §7(use skills & fight to reach 100%)"));
            return false;
        }

        st.charge = 0;
        st.activeTicks = OVERDRIVE_DURATION_TICKS;
        st.savedScale = cur.morphScale();
        st.boostedScale = false;

        MorphManager.updateCooldowns(player, 0, 0);
        if (!cur.isBlock()) {
            float boosted = MorphData.sanitizeScale(st.savedScale * 1.35F);
            st.boostedScale = true;
            MorphData next = MorphManager.get(player.getUUID(), false).withScale(boosted);
            MorphManager.setRawServerState(player.getUUID(), next);
            MorphManager.applyAttributesAndFlight(player, cur, next, false);
            player.refreshDimensions();
            MorphManager.syncToTrackingAndSelf(player, next);
        }

        ServerLevel level = player.level();
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, OVERDRIVE_DURATION_TICKS, 1));
        player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, OVERDRIVE_DURATION_TICKS, 1));
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, OVERDRIVE_DURATION_TICKS, 0));

        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(6.0),
                ent -> ent != player && ent.isAlive() && !CompanionManager.isOwnedBy(ent, player.getUUID()))) {
            Vec3 away = e.position().subtract(player.position());
            Vec3 push = (away.lengthSqr() > 0.01 ? away.normalize() : new Vec3(0, 1, 0)).scale(1.15);
            e.setDeltaMovement(push.x, 0.52, push.z);
            e.hurtMarked = true;
        }

        SimpleParticleType aura = resolveAuraParticle(cur);
        level.sendParticles(aura, player.getX(), player.getY() + 1.0, player.getZ(), 42, 0.9, 1.0, 0.9, 0.14);
        level.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getEyeY(), player.getZ(), 1, 0, 0, 0, 0);
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.3F, 1.2F);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 0.85F, 1.15F);
        player.sendOverlayMessage(Component.literal("§6§l⚡ MORPH OVERDRIVE UNLEASHED! §e(-50% CD • +35% Size • 12s!)"));
        MorphTrialManager.notifyEvent(player, MorphTrialManager.Goal.OVERDRIVE);
        return true;
    }

    public static void tick(ServerPlayer player, MorphData cur) {
        if (player == null) return;
        OverdriveState st = STATES.get(player.getUUID());
        if (st == null || st.activeTicks <= 0) return;

        st.activeTicks--;
        if (st.activeTicks % 5 == 0) {
            SimpleParticleType aura = resolveAuraParticle(cur);
            player.level().sendParticles(aura,
                    player.getX(), player.getY() + player.getBbHeight() * 0.5, player.getZ(),
                    4, 0.45 * cur.morphScale(), 0.45 * cur.morphScale(), 0.45 * cur.morphScale(), 0.04);
        }

        if (st.activeTicks <= 0) {
            endOverdrive(player, st);
        }
    }

    private static void endOverdrive(ServerPlayer player, OverdriveState st) {
        st.activeTicks = 0;
        if (st.boostedScale) {
            st.boostedScale = false;
            MorphData cur = MorphManager.get(player.getUUID(), false);
            MorphData restored = cur.withScale(st.savedScale);
            MorphManager.setRawServerState(player.getUUID(), restored);
            MorphManager.applyAttributesAndFlight(player, cur, restored, false);
            player.refreshDimensions();
            MorphManager.syncToTrackingAndSelf(player, restored);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.75F, 1.1F);
        player.sendOverlayMessage(Component.literal("§7⚡ Morph Overdrive faded."));
    }

    private static SimpleParticleType resolveAuraParticle(MorphData data) {
        if (data != null && data.isMob()) {
            EntityType<?> t = data.resolveEntityType();
            if (t == EntityTypes.WARDEN || t == EntityTypes.WITHER || t == EntityTypes.SKELETON || t == EntityTypes.ZOMBIE) {
                return ParticleTypes.SCULK_SOUL;
            }
            if (t == EntityTypes.BLAZE || t == EntityTypes.GHAST || t == EntityTypes.STRIDER || t == EntityTypes.MAGMA_CUBE) {
                return ParticleTypes.FLAME;
            }
            if (t == EntityTypes.GUARDIAN || t == EntityTypes.ELDER_GUARDIAN || t == EntityTypes.DOLPHIN || t == EntityTypes.AXOLOTL) {
                return ParticleTypes.BUBBLE_POP;
            }
        }
        return ParticleTypes.ELECTRIC_SPARK;
    }
}
