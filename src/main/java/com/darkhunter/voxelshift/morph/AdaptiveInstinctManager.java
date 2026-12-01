package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AdaptiveInstinctManager {
    public static final List<String> VFX_STYLES = List.of("voxel", "lightning", "sculk", "ender", "flame", "cherry");
    private static final long REFLEX_COOLDOWN_TICKS = 80L;

    private static final Map<UUID, Long> REFLEX_COOLDOWN = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> GIANT_AIR_FALL = new ConcurrentHashMap<>();

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) {
            REFLEX_COOLDOWN.remove(uuid);
            GIANT_AIR_FALL.remove(uuid);
        }
    }

    public static int tickScalePhysics(ServerPlayer player, MorphData cur) {
        if (player == null || cur == null || cur.morphScale() < 2.5F || cur.isBlock()) {
            if (player != null) GIANT_AIR_FALL.remove(player.getUUID());
            return 0;
        }
        if (!player.onGround()) {
            float prev = GIANT_AIR_FALL.getOrDefault(player.getUUID(), 0.0F);
            GIANT_AIR_FALL.put(player.getUUID(), Math.max(prev, (float) player.fallDistance));
            return 0;
        }
        float impact = GIANT_AIR_FALL.getOrDefault(player.getUUID(), 0.0F);
        if (impact < 1.35F) {
            if (impact > 0.0F) GIANT_AIR_FALL.put(player.getUUID(), 0.0F);
            return 0;
        }
        GIANT_AIR_FALL.put(player.getUUID(), 0.0F);
        return triggerGiantStomp(player, cur, impact);
    }

    public static int triggerGiantStomp(ServerPlayer player, MorphData cur, float fallDist) {
        ServerLevel level = player.level();
        float sc = cur != null ? MorphData.clampPhysicalScale(cur.morphScale()) : 2.5F;
        double rad = Math.min(14.0, 2.2 * sc);
        float dmg = Math.min(30.0F, (2.4F * sc) + fallDist * 0.8F);
        int hit = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad),
                ent -> ent != player && ent.isAlive() && !CompanionManager.isOwnedBy(ent, player.getUUID()))) {
            Vec3 away = e.position().subtract(player.position());
            Vec3 push = (away.lengthSqr() > 0.01 ? away.normalize() : new Vec3(0, 1, 0)).scale(0.65 + sc * 0.18);
            e.setDeltaMovement(push.x, Math.min(1.15, 0.35 + sc * 0.14), push.z);
            e.hurtMarked = true;
            e.hurtServer(level, level.damageSources().playerAttack(player), dmg);
            hit++;
        }
        BlockPos below = player.blockPosition().below();
        BlockState ground = level.getBlockState(below);
        if (ground.isAir()) ground = Blocks.STONE.defaultBlockState();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                player.getX(), player.getY() + 0.15, player.getZ(), Math.min(80, (int) (14 * sc)), rad * 0.45, 0.2, rad * 0.45, 0.18);
        level.sendParticles(ParticleTypes.CLOUD,
                player.getX(), player.getY() + 0.25, player.getZ(), Math.min(48, (int) (8 * sc)), rad * 0.4, 0.15, rad * 0.4, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, Math.min(2.4F, 0.8F + sc * 0.3F), 0.55F);
        return hit;
    }

    public static void resetCooldownForTest(UUID uuid) {
        if (uuid != null) REFLEX_COOLDOWN.remove(uuid);
    }

    public static boolean tickAdaptiveInstinct(ServerPlayer player, MorphData cur) {
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()) return false;
        if (!VoxelShiftConfig.get().enableAdaptiveInstinct) return false;
        if (cur != null && cur.isBlock()) return false;

        long now = player.level().getGameTime();
        if (now < REFLEX_COOLDOWN.getOrDefault(player.getUUID(), 0L)) return false;

        if ((player.isInLava() || player.isOnFire())
                && !MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.FIRE_IMMUNE)) {
            triggerReflex(player, EntityTypes.STRIDER, "§6🔥 Instinct Shift: §fStrider §7(Fire-Immune Rescue!)");
            player.clearFire();
            return true;
        }

        if (player.isUnderWater() && player.getAirSupply() < 90
                && !player.canBreatheUnderwater()) {
            triggerReflex(player, EntityTypes.DOLPHIN, "§b🌊 Instinct Shift: §fDolphin §7(Aqua Rescue!)");
            player.setAirSupply(player.getMaxAirSupply());
            return true;
        }

        boolean safeFallAlready = MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.CAN_FLY)
                || MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.NO_FALL_DAMAGE)
                || MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.SLOW_FALL);
        if (!safeFallAlready && !player.onGround() && !player.isInWater()
                && player.fallDistance >= 4.5F && player.getDeltaMovement().y < -0.50) {
            triggerReflex(player, EntityTypes.CHICKEN, "§e🪶 Instinct Shift: §fChicken §7(Safe Feather Glide!)");
            player.fallDistance = 0.0F;
            return true;
        }

        if (player.getMaxHealth() >= 8.0F
                && player.getHealth() <= player.getMaxHealth() * 0.25F
                && player.getHealth() < player.getMaxHealth() - 1.0F
                && MorphManager.isInRecentCombat(player)) {
            triggerReflex(player, EntityTypes.IRON_GOLEM, "§a🛡 Instinct Shift: §fIron Golem §7(Emergency Tank!)");
            return true;
        }

        return false;
    }

    private static void triggerReflex(ServerPlayer player, EntityType<?> targetType, String toast) {
        REFLEX_COOLDOWN.put(player.getUUID(), player.level().getGameTime() + REFLEX_COOLDOWN_TICKS);
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(targetType);
        MorphManager.morphIntoMob(player, id);
        player.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0, player.getZ(), 18, 0.5, 0.6, 0.5, 0.15);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.75F, 1.45F);
        player.sendOverlayMessage(Component.literal(toast));
    }

    public static void playMorphTransitionVfx(ServerPlayer player, boolean morphingIn) {
        if (player == null) return;
        String style = VoxelShiftConfig.get().morphVfxStyle;
        if (style == null) style = "voxel";
        style = style.toLowerCase(Locale.ROOT);
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY() + player.getBbHeight() * 0.55;
        double z = player.getZ();

        switch (style) {
            case "lightning" -> {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 36, 0.6, 0.9, 0.6, 0.25);
                level.sendParticles(ParticleTypes.END_ROD, x, y, z, 12, 0.35, 0.7, 0.35, 0.1);
                level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.45F, 1.75F);
            }
            case "sculk" -> {
                level.sendParticles(ParticleTypes.SCULK_SOUL, x, y, z, 28, 0.6, 0.8, 0.6, 0.08);
                level.sendParticles(ParticleTypes.SONIC_BOOM, x, y, z, 1, 0, 0, 0, 0);
                level.playSound(null, player.blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.5F, 1.35F);
            }
            case "ender" -> {
                level.sendParticles(ParticleTypes.PORTAL, x, y, z, 42, 0.55, 0.85, 0.55, 0.45);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 18, 0.4, 0.6, 0.4, 0.12);
                level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, morphingIn ? 1.15F : 0.85F);
            }
            case "flame" -> {
                level.sendParticles(ParticleTypes.FLAME, x, y, z, 34, 0.55, 0.8, 0.55, 0.12);
                level.sendParticles(ParticleTypes.LAVA, x, y, z, 8, 0.4, 0.5, 0.4, 0.05);
                level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.75F, 1.2F);
            }
            case "cherry" -> {
                level.sendParticles(ParticleTypes.CHERRY_LEAVES, x, y + 0.3, z, 34, 0.7, 0.8, 0.7, 0.08);
                level.sendParticles(ParticleTypes.END_ROD, x, y, z, 10, 0.4, 0.5, 0.4, 0.06);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.35F);
            }
            default -> {

                level.sendParticles(ParticleTypes.ENCHANT, x, y, z, 12, 0.4, 0.6, 0.4, 0.25);
            }
        }
    }
}
