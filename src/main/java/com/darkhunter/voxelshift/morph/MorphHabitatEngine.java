package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphHabitatEngine {

    public enum Habitat {
        NONE("", ""),
        RAIN("§b🌧", "Rain Surge"),
        INFERNAL("§6🔥", "Infernal Domain"),
        FROST("§b❄", "Frostborn Stride"),
        SHADOW("§5🌑", "Shadow Predator"),
        SKY("§d✦", "Sky/Void Domain"),
        LUNAR("§e🌙", "Full Moon Frenzy");

        public final String icon;
        public final String displayName;

        Habitat(String icon, String displayName) {
            this.icon = icon;
            this.displayName = displayName;
        }
    }

    private static final Map<UUID, Habitat> ACTIVE_HABITAT = new ConcurrentHashMap<>();

    public static Habitat getActiveHabitat(UUID uuid) {
        return uuid != null ? ACTIVE_HABITAT.getOrDefault(uuid, Habitat.NONE) : Habitat.NONE;
    }

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) ACTIVE_HABITAT.remove(uuid);
    }

    public static void tick(ServerPlayer player, MorphData data) {
        if (player == null || data == null || !data.isMob() || !VoxelShiftConfig.get().enableHabitatSynergy) {
            if (player != null) ACTIVE_HABITAT.remove(player.getUUID());
            return;
        }
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return;
        ServerLevel level = player.level();
        int ticks = player.tickCount;

        if (ticks % 20 == 0) {
            Habitat hab = detectHabitat(player, level, type, data);
            ACTIVE_HABITAT.put(player.getUUID(), hab);
            applyHabitatBuff(player, level, hab);
        }

        if (isFrostWalkerSpecies(type) && player.onGround() && !player.isShiftKeyDown() && ticks % 4 == 0) {
            applyFrostWalkerPaws(player, level);
        }
        if ((type == EntityType.BEE || type == EntityType.ALLAY || type == EntityType.SNIFFER) && ticks % 25 == 0) {
            applyPollinatorBloom(player, level);
        }
        if ((type == EntityType.ALLAY || type == EntityType.COPPER_GOLEM) && ticks % 5 == 0) {
            applyItemMagnet(player, level);
        }
        if (isWardenForm(type, data) && player.isShiftKeyDown() && ticks % 30 == 0) {
            triggerWardenCrouchSonar(player, level);
        }
    }

    public static Habitat detectHabitat(ServerPlayer player, ServerLevel level, EntityType<?> type, MorphData data) {
        BlockPos pos = player.blockPosition();

        if (level.isDarkOutside() && level.getMoonBrightness(pos) >= 0.9F && isLunarSpecies(type)) {
            return Habitat.LUNAR;
        }

        if ((level.isRaining() || level.isThundering()) && isRainSpecies(type)) {
            return Habitat.RAIN;
        }

        if (isInfernalSpecies(type) && (level.dimension() == Level.NETHER || isNearHeatBlock(level, pos))) {
            return Habitat.INFERNAL;
        }

        if (isFrostSpecies(type) && isColdTerrain(level, pos)) {
            return Habitat.FROST;
        }

        if (isSkyOrEndSpecies(type, data) && (level.dimension() == Level.END || player.getY() >= 140.0)) {
            return Habitat.SKY;
        }

        if (isShadowSpecies(type) && (level.getMaxLocalRawBrightness(pos) <= 5 || level.isDarkOutside())) {
            return Habitat.SHADOW;
        }
        return Habitat.NONE;
    }

    private static void applyHabitatBuff(ServerPlayer player, ServerLevel level, Habitat hab) {
        if (hab == Habitat.NONE) return;
        switch (hab) {
            case RAIN -> {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 45, 0, true, false, false));
                level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.5, player.getZ(), 4, 0.35, 0.25, 0.35, 0.04);
            }
            case INFERNAL -> {
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 45, 0, true, false, false));
                level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.5, player.getZ(), 3, 0.35, 0.3, 0.35, 0.02);
            }
            case FROST -> {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 45, 0, true, false, false));
                level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.6, player.getZ(), 4, 0.35, 0.3, 0.35, 0.02);
            }
            case SHADOW -> {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 240, 0, true, false, false));
                level.sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY() + 0.4, player.getZ(), 2, 0.3, 0.2, 0.3, 0.02);
            }
            case SKY -> {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 45, 0, true, false, false));
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.6, player.getZ(), 2, 0.35, 0.25, 0.35, 0.02);
            }
            case LUNAR -> {
                player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
                level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 0.7, player.getZ(), 3, 0.35, 0.35, 0.35, 0.03);
            }
            case NONE -> {}
        }
    }

    public static int applyFrostWalkerPaws(ServerPlayer player, ServerLevel level) {
        BlockPos base = player.blockPosition().below();
        int frozen = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos target = base.offset(dx, 0, dz);
                BlockState cur = level.getBlockState(target);
                BlockState above = level.getBlockState(target.above());
                if (above.isAir() && cur.is(Blocks.WATER) && cur.getFluidState().is(Fluids.WATER) && cur.getFluidState().isSource()) {
                    level.setBlockAndUpdate(target, Blocks.FROSTED_ICE.defaultBlockState());
                    level.scheduleTick(target, Blocks.FROSTED_ICE, 60 + level.getRandom().nextInt(60));
                    frozen++;
                }
            }
        }
        if (frozen > 0) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.1, player.getZ(), 6, 0.5, 0.1, 0.5, 0.02);
        }
        return frozen;
    }

    public static boolean applyPollinatorBloom(ServerPlayer player, ServerLevel level) {
        BlockPos center = player.blockPosition();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState st = level.getBlockState(p);
                    if (st.getBlock() instanceof CropBlock crop && !crop.isMaxAge(st)) {
                        crop.performBonemeal(level, level.getRandom(), p, st);
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.25, 0.3, 0.02);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static int applyItemMagnet(ServerPlayer player, ServerLevel level) {
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6.5),
                it -> it.isAlive() && !it.hasPickUpDelay());
        int pulled = 0;
        Vec3 dest = player.position().add(0, 0.5, 0);
        for (ItemEntity item : items) {
            Vec3 delta = dest.subtract(item.position());
            if (delta.lengthSqr() > 0.25) {
                Vec3 v = delta.normalize().scale(0.36);
                item.setDeltaMovement(v.x, Math.max(0.08, v.y), v.z);
                item.hurtMarked = true;
                pulled++;
            }
        }
        if (pulled > 0 && player.tickCount % 15 == 0) {
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getEyeY(), player.getZ(), 2, 0.3, 0.2, 0.3, 0.5);
        }
        return pulled;
    }

    public static int triggerWardenCrouchSonar(ServerPlayer player, ServerLevel level) {
        int pinged = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(16.0),
                ent -> ent != player && ent.isAlive())) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, true, false, false));
            pinged++;
        }
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, player.getX(), player.getY() + 0.9, player.getZ(), 10, 0.8, 0.4, 0.8, 0.05);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.75F, 1.0F);
        return pinged;
    }

    private static boolean isNearHeatBlock(ServerLevel level, BlockPos pos) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    Block b = level.getBlockState(pos.offset(dx, dy, dz)).getBlock();
                    if (b == Blocks.LAVA || b == Blocks.FIRE || b == Blocks.SOUL_FIRE || b == Blocks.MAGMA_BLOCK) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isColdTerrain(ServerLevel level, BlockPos pos) {
        Block under = level.getBlockState(pos.below()).getBlock();
        Block at = level.getBlockState(pos).getBlock();
        return under == Blocks.SNOW_BLOCK || under == Blocks.SNOW || under == Blocks.ICE
                || under == Blocks.PACKED_ICE || under == Blocks.BLUE_ICE || under == Blocks.FROSTED_ICE
                || under == Blocks.POWDER_SNOW || at == Blocks.SNOW || at == Blocks.POWDER_SNOW;
    }

    private static boolean isFrostWalkerSpecies(EntityType<?> t) {
        return t == EntityType.POLAR_BEAR || t == EntityType.STRAY || t == EntityType.SNOW_GOLEM;
    }

    private static boolean isRainSpecies(EntityType<?> t) {
        return t == EntityType.FROG || t == EntityType.AXOLOTL || t == EntityType.DROWNED
                || t == EntityType.GUARDIAN || t == EntityType.ELDER_GUARDIAN || t == EntityType.TURTLE
                || t == EntityType.DOLPHIN || t == EntityType.SQUID || t == EntityType.GLOW_SQUID;
    }

    private static boolean isInfernalSpecies(EntityType<?> t) {
        return t == EntityType.BLAZE || t == EntityType.GHAST || t == EntityType.MAGMA_CUBE
                || t == EntityType.PIGLIN || t == EntityType.PIGLIN_BRUTE || t == EntityType.STRIDER
                || t == EntityType.WITHER_SKELETON || t == EntityType.HOGLIN || t == EntityType.ZOGLIN;
    }

    private static boolean isFrostSpecies(EntityType<?> t) {
        return t == EntityType.POLAR_BEAR || t == EntityType.STRAY || t == EntityType.SNOW_GOLEM
                || t == EntityType.WOLF || t == EntityType.FOX || t == EntityType.GOAT;
    }

    private static boolean isShadowSpecies(EntityType<?> t) {
        return t == EntityType.WARDEN || t == EntityType.SPIDER || t == EntityType.CAVE_SPIDER
                || t == EntityType.PHANTOM || t == EntityType.BAT || t == EntityType.ENDERMAN;
    }

    private static boolean isSkyOrEndSpecies(EntityType<?> t, MorphData data) {
        return t == EntityType.ENDER_DRAGON || t == EntityType.ENDERMAN || t == EntityType.SHULKER
                || t == EntityType.PHANTOM || t == EntityType.BEE || t == EntityType.PARROT
                || t == EntityType.ALLAY || t == EntityType.HAPPY_GHAST || t == EntityType.VEX
                || (data != null && MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.CAN_FLY));
    }

    private static boolean isLunarSpecies(EntityType<?> t) {
        return t == EntityType.WOLF || t == EntityType.CAT || t == EntityType.PHANTOM
                || t == EntityType.SPIDER || t == EntityType.CREEPER || t == EntityType.ZOMBIE
                || t == EntityType.SKELETON;
    }

    private static boolean isWardenForm(EntityType<?> t, MorphData data) {
        if (t == EntityType.WARDEN) return true;
        if (data != null && data.isChimera() && data.resolveChimera() != null) {
            return data.resolveChimera().resolveHead() == EntityType.WARDEN;
        }
        return false;
    }
}
