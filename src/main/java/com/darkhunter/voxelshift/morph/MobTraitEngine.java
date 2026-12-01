package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MobProfile.Respiration;
import com.darkhunter.voxelshift.morph.MobProfile.Trait;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MobTraitEngine {

    private static final class PlayerBioState {
        int landAir = 300;
        int dryTicks = 0;
        int submergeEvolveTicks = 0;
        int freezeEvolveTicks = 0;
        int overworldZombifyTicks = 0;
        int rainOxidizeTicks = 0;
        int grazeTicks = 0;
        long autoPassiveCooldownUntil = 0L;
        long autoBlinkCooldownUntil = 0L;
        long playDeadEndTick = 0L;
        long pufferBurstUntilTick = 0L;
        long lastParrotAlertTick = 0L;
        long lastSunWarnTick = 0L;
    }

    public static void markPufferBurst(UUID uuid, long untilTick) {
        if (uuid != null) {
            bio(uuid).pufferBurstUntilTick = untilTick;
        }
    }

    private static final Map<UUID, PlayerBioState> BIO_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_CLIENT_HOP_TICK = new ConcurrentHashMap<>();

    private static PlayerBioState bio(UUID uuid) {
        return BIO_STATES.computeIfAbsent(uuid, k -> new PlayerBioState());
    }

    public static void clearPlayerState(UUID uuid) {
        if (uuid != null) {
            BIO_STATES.remove(uuid);
            LAST_CLIENT_HOP_TICK.remove(uuid);
        }
    }

    public static void resetTransientTimers(UUID uuid) {
        if (uuid == null) return;
        PlayerBioState st = BIO_STATES.get(uuid);
        if (st != null) {
            st.landAir = 300;
            st.dryTicks = 0;
            st.submergeEvolveTicks = 0;
            st.freezeEvolveTicks = 0;
            st.overworldZombifyTicks = 0;
            st.rainOxidizeTicks = 0;
            st.grazeTicks = 0;
            st.autoPassiveCooldownUntil = 0L;
            st.autoBlinkCooldownUntil = 0L;
            st.playDeadEndTick = 0L;
            st.pufferBurstUntilTick = 0L;
            st.lastParrotAlertTick = 0L;
            st.lastSunWarnTick = 0L;
        }
    }

    public static void tickClientMovement(Player player, MorphData data) {
        if (player == null || data == null || (!data.hasGameplayMob() && !data.isMob())) return;
        EntityType<?> type = data.resolveLocomotionEntityType();
        Vec3 v = player.getDeltaMovement();

        if (player.getAbilities().flying) {
            if (type == EntityTypes.PHANTOM && !player.onGround()) {
                double horiz = Math.hypot(v.x, v.z);
                if (horiz > 0.04) {
                    Vec3 look = player.getLookAngle().normalize();
                    double spd = Math.max(0.42, Math.min(0.75, horiz * 1.15));
                    double targetVy = net.minecraft.util.Mth.clamp(look.y * spd * 1.05, -0.45, 0.45);
                    player.setDeltaMovement(
                            net.minecraft.util.Mth.lerp(0.22, v.x, look.x * spd),
                            net.minecraft.util.Mth.lerp(0.22, v.y, targetVy),
                            net.minecraft.util.Mth.lerp(0.22, v.z, look.z * spd)
                    );
                }
            }
            return;
        }

        boolean isHopper = type != null && EntityDisguiseManager.isHopperType(type);
        if (isHopper && player.onGround() && !player.isInWater() && !player.isShiftKeyDown()) {
            double horiz = Math.hypot(v.x, v.z);
            double stepDist = Math.hypot(player.getX() - player.xOld, player.getZ() - player.zOld);
            int lastHop = LAST_CLIENT_HOP_TICK.getOrDefault(player.getUUID(), -100);
            int minGap = (type == EntityTypes.RABBIT) ? 5 : 6;
            if (Math.max(horiz, stepDist) > 0.030 && (player.tickCount - lastHop >= minGap || player.tickCount < lastHop)) {
                LAST_CLIENT_HOP_TICK.put(player.getUUID(), player.tickCount);
                double hopY = (type == EntityTypes.RABBIT) ? 0.36 : ((type == EntityTypes.FROG) ? 0.42 : 0.46);
                player.setDeltaMovement(v.x * 1.18, hopY, v.z * 1.18);
                v = player.getDeltaMovement();
                if (player.level() != null && player.level().isClientSide()
                        && (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE)) {
                    player.playSound(SoundEvents.SLIME_JUMP, 0.42F, 1.0F);
                }
            }
        }

        if (MorphPackRegistry.hasEffectiveTrait(data, Trait.SLOW_FALL) && !player.onGround() && v.y < -0.22) {
            player.setDeltaMovement(v.x, -0.22, v.z);
            player.fallDistance = 0.0F;
            v = player.getDeltaMovement();
        }

        if (MorphPackRegistry.hasLocomotionTrait(data, Trait.WALL_CLIMB)
                && SwarmAdaptationEngine.isTouchingClimbableWall(player)) {
            double horiz = Math.hypot(v.x, v.z);
            double vy;
            if (player.isShiftKeyDown()) {
                vy = 0.0;
            } else if (player.horizontalCollision || horiz > 0.012 || v.y > 0.06) {
                vy = Math.max(v.y, 0.22);
            } else {
                vy = Math.max(v.y, -0.08);
            }
            player.setDeltaMovement(v.x, vy, v.z);
            player.fallDistance = 0.0F;
            v = player.getDeltaMovement();
        }

        if (MorphPackRegistry.hasLocomotionTrait(data, Trait.WALK_ON_LAVA)) {
            double surfY = SwarmAdaptationEngine.findFluidSurfaceY(player.level(), player, FluidTags.LAVA);
            if (!Double.isNaN(surfY) || player.isInLava()) {
                double vy = v.y;
                if (v.y <= 0.25 && !player.isShiftKeyDown()) {
                    if (!Double.isNaN(surfY)) {
                        double err = (surfY + 0.03) - player.getY();
                        if (err > 0.05) vy = net.minecraft.util.Mth.clamp(err * 0.35, 0.03, 0.16);
                        else if (vy < 0.0) vy = 0.0;
                    } else {
                        vy = Math.max(vy, 0.10);
                    }
                }
                player.setDeltaMovement(v.x, vy, v.z);
                player.fallDistance = 0.0F;
                v = player.getDeltaMovement();
            }
        } else if (MorphPackRegistry.hasEffectiveTrait(data, Trait.FIRE_IMMUNE) && player.isInLava()) {

            double horiz = Math.hypot(v.x, v.z);
            if (horiz > 0.015 && horiz < 0.26) {
                player.setDeltaMovement(v.x * 1.10, v.y, v.z * 1.10);
                v = player.getDeltaMovement();
            }
        }

        if (type == EntityTypes.HAPPY_GHAST && data.specialToggle() && !player.onGround()) {
            player.setDeltaMovement(v.x, 0.0, v.z);
            player.fallDistance = 0.0F;
        }
    }

    public static void tickMobTraits(ServerPlayer player, MorphData data) {
        EntityType<?> type = data.resolveGameplayEntityType();
        if (type == null) return;
        ServerLevel level = player.level();
        MobProfile profile = MobProfileRegistry.get(type, level);
        int ticks = player.tickCount;
        long gameTime = level.getGameTime();
        boolean survivalLike = !player.isCreative() && !player.isSpectator();
        boolean realisticBio = VoxelShiftConfig.get().enableRealisticBiology;
        boolean evolveOn = VoxelShiftConfig.get().enableEnvironmentalEvolution;
        PlayerBioState bio = bio(player.getUUID());

        tickRespiration(player, type, profile, level, bio, ticks, survivalLike, realisticBio);

        if (MorphPackRegistry.hasLocomotionTrait(data, Trait.FAST_SWIM) && player.isInWater() && ticks % 10 == 0) {
            int amp = MorphPackRegistry.hasLocomotionTrait(data, Trait.SWIM_SPEED_BOOST) ? 1 : 0;
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 35, amp, true, false, false));
        }
        if (MorphPackRegistry.hasEffectiveTrait(data, Trait.CONDUIT_SUBMERGED) && player.isUnderWater() && ticks % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 60, 0, true, false, false));
        }

        if (MorphPackRegistry.hasEffectiveTrait(data, Trait.SLOW_FALL) && !player.onGround() && player.getDeltaMovement().y < -0.15) {
            player.fallDistance = 0.0F;
        }

        if (MorphPackRegistry.hasEffectiveTrait(data, Trait.NIGHT_VISION) && ticks % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
        }
        if (MorphPackRegistry.hasEffectiveTrait(data, Trait.NIGHT_HUNTER) && level.isDarkOutside() && ticks % 20 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
        }

        boolean burnsInSun = MorphPackRegistry.hasEffectiveTrait(data, Trait.SUNLIGHT_BURN)
                && !MorphPackRegistry.hasEffectiveTrait(data, Trait.FIRE_IMMUNE);
        if (realisticBio && burnsInSun && survivalLike && ticks % 20 == 0) {
            boolean monstersBurnNow = Boolean.TRUE.equals(
                    level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position()))
                    || (level.dimension() == Level.OVERWORLD && level.isBrightOutside());
            BlockPos headPos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
            boolean protectedWet = player.isInWaterOrRain() || player.isInPowderSnow || level.isRainingAt(headPos);
            if (monstersBurnNow && !protectedWet && (level.canSeeSky(headPos) || level.canSeeSky(headPos.above()))) {
                ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
                if (!helmet.isEmpty()) {

                    if (survivalLike && helmet.isDamageableItem() && level.getRandom().nextBoolean()) {
                        helmet.hurtAndBreak(1, player, EquipmentSlot.HEAD);
                    }
                } else {
                    player.igniteForSeconds(8.0F);
                    if (gameTime - bio.lastSunWarnTick >= 160L) {
                        bio.lastSunWarnTick = gameTime;
                        player.sendOverlayMessage(Component.literal("§c☀ Burning in direct sunlight! Seek shade, water, or wear a helmet!"));
                    }
                }
            }
        }

        if (realisticBio && profile.has(Trait.WATER_SENSITIVE) && survivalLike && ticks % 20 == 0) {
            if (player.isInWaterOrRain()) {
                player.hurtServer(level, level.damageSources().drown(), 1.0F);
                level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.8, player.getZ(), 6, 0.25, 0.3, 0.25, 0.02);

                if (type == EntityTypes.ENDERMAN && gameTime >= bio.autoBlinkCooldownUntil) {
                    if (tryEndermanDryBlink(player, level)) {
                        bio.autoBlinkCooldownUntil = gameTime + 60L;
                    }
                }
            }
        }

        if (profile.has(Trait.FIRE_IMMUNE)) {
            if (player.isOnFire()) {
                player.clearFire();
            }
            if (player.isInLava()) {

                if (ticks % 10 == 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 45, 0, true, false, false));
                }
            }
        }

        if (type == EntityTypes.TURTLE && player.isShiftKeyDown() && ticks % 10 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30, 2, true, false, false));
        }
        if (realisticBio && profile.has(Trait.HOT_BIOME_MELT) && survivalLike && ticks % 20 == 0) {
            BlockPos pos = player.blockPosition();
            float temp = level.getBiome(pos).value().getBaseTemperature();
            if (level.dimension() == Level.NETHER || temp > 1.0F) {
                player.hurtServer(level, level.damageSources().onFire(), 1.0F);
                level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.0, player.getZ(), 5, 0.3, 0.4, 0.3, 0.02);
                if (ticks % 60 == 0) {
                    player.sendOverlayMessage(Component.literal("§c☀ Snow Golem is melting in this hot biome!"));
                }
            }
        }
        if (profile.has(Trait.WALK_ON_LAVA)) {
            BlockPos below = player.blockPosition();
            boolean warmLava = level.getFluidState(below).is(FluidTags.LAVA)
                    || level.getFluidState(below.below()).is(FluidTags.LAVA)
                    || player.isInLava();
            if (warmLava) {
                player.fallDistance = 0.0F;
                if (ticks % 10 == 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, 1, true, false, false));
                }
            } else if (realisticBio && profile.has(Trait.COLD_SHIVER) && ticks % 20 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 35, 0, true, false, false));
                level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.9, player.getZ(), 2, 0.3, 0.3, 0.3, 0.01);
            }
        }

        if (profile.has(Trait.SNOW_TRAIL) && player.onGround() && ticks % 5 == 0) {
            BlockPos pos = player.blockPosition();
            if (level.getBlockState(pos).isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) {
                if (level.getBiome(pos).value().getBaseTemperature() < 0.8F) {
                    level.setBlockAndUpdate(pos, Blocks.SNOW.defaultBlockState());
                }
            }
        }
        if (profile.has(Trait.RAIN_HEAL) && ticks % 40 == 0) {
            if (level.isRainingAt(player.blockPosition()) || player.isInWaterOrRain()) {
                if (player.getHealth() < player.getMaxHealth()) {
                    player.heal(1.5F);
                    level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.5, player.getZ(), 2, 0.5, 0.5, 0.5, 0.02);
                }
            }
        }

        if (profile.has(Trait.BOUNCY) && !player.isShiftKeyDown()) {
            if (player.onGround() && player.fallDistance > 2.2F) {
                double bounce = Math.min(1.15, 0.42 + player.fallDistance * 0.065);
                Vec3 v = player.getDeltaMovement();
                player.setDeltaMovement(v.x * 1.1, bounce, v.z * 1.1);
                player.hurtMarked = true;
                level.playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.7F, 1.0F);
            } else if (player.onGround() && !player.isInWater() && ticks % 12 == 0) {
                double movedSq = (player.getX() - player.xo) * (player.getX() - player.xo)
                        + (player.getZ() - player.zo) * (player.getZ() - player.zo);
                if (movedSq > 0.0025) {
                    level.playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.55F, 1.0F);
                }
            }
        }

        if (profile.has(Trait.AUTO_WITCH_BREW) && gameTime >= bio.autoPassiveCooldownUntil && ticks % 10 == 0) {
            if (player.isOnFire() || player.isInLava()) {
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 240, 0));
                level.playSound(null, player.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.9F, 1.0F);
                player.sendOverlayMessage(Component.literal("§6🧪 Witch Instinct: Auto-drank Fire Resistance!"));
                bio.autoPassiveCooldownUntil = gameTime + 200L;
            } else if (player.getAirSupply() < 80 && player.isUnderWater()) {
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 240, 0));
                level.playSound(null, player.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.9F, 1.05F);
                player.sendOverlayMessage(Component.literal("§3🧪 Witch Instinct: Auto-drank Water Breathing!"));
                bio.autoPassiveCooldownUntil = gameTime + 200L;
            } else if (player.getHealth() <= player.getMaxHealth() * 0.45F) {
                player.heal(6.0F);
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1));
                level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.4, 0.5, 0.4, 0.05);
                level.playSound(null, player.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 0.9F, 1.1F);
                player.sendOverlayMessage(Component.literal("§d🧪 Witch Instinct: Auto-drank Healing Brew!"));
                bio.autoPassiveCooldownUntil = gameTime + 220L;
            }
        }

        if (type == EntityTypes.AXOLOTL && data.specialToggle() && bio.playDeadEndTick > 0L && gameTime >= bio.playDeadEndTick) {
            bio.playDeadEndTick = 0L;
            MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(false), null);
        }

        if (profile.has(Trait.AUTO_CROUCH_SHELL) && player.isShiftKeyDown() && ticks % 10 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 28, 2, true, false, false));
        }

        if (profile.has(Trait.AUTO_VANISH_DANGER) && level.isDarkOutside() && gameTime >= bio.autoPassiveCooldownUntil && ticks % 40 == 0) {
            boolean hostileNear = !level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(10.0), LivingEntity::isAlive).isEmpty();
            if (hostileNear && !player.hasEffect(MobEffects.INVISIBILITY)) {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0));
                level.playSound(null, player.blockPosition(), SoundEvents.WANDERING_TRADER_DRINK_POTION, SoundSource.PLAYERS, 0.9F, 1.0F);
                player.sendOverlayMessage(Component.literal("§b🧪 Trader Instinct: Vanished from Night Hostiles!"));
                bio.autoPassiveCooldownUntil = gameTime + 320L;
            }
        }

        if (profile.has(Trait.ALLAY_PASSIVE_REGEN)) {
            if (ticks % 20 == 0 && player.getHealth() < player.getMaxHealth()) {
                player.heal(1.0F);
            }
            if (ticks % 10 == 0) {
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(5.0))) {
                    Vec3 pull = player.position().add(0, 0.4, 0).subtract(item.position());
                    if (pull.lengthSqr() > 0.25) {
                        item.setDeltaMovement(pull.normalize().scale(0.32));
                    }
                }
            }
        }

        if (profile.has(Trait.LAY_EGGS_PASSIVE) && survivalLike && player.onGround() && ticks % 1800 == 900) {
            ItemEntity egg = new ItemEntity(level, player.getX(), player.getY() + 0.2, player.getZ(), new ItemStack(Items.EGG));
            level.addFreshEntity(egg);
            level.playSound(null, player.blockPosition(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 0.8F, 1.0F);
        }

        if (profile.has(Trait.GRAZE_GRASS_PASSIVE) && player.isShiftKeyDown() && player.onGround()) {
            BlockPos below = player.blockPosition().below();
            if (level.getBlockState(below).is(Blocks.GRASS_BLOCK)
                    && (player.getHealth() < player.getMaxHealth() || player.getFoodData().needsFood())) {
                bio.grazeTicks++;
                if (bio.grazeTicks >= 50) {
                    bio.grazeTicks = 0;
                    level.setBlockAndUpdate(below, Blocks.DIRT.defaultBlockState());
                    player.heal(2.0F);
                    player.getFoodData().eat(2, 0.3F);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRASS_BLOCK.defaultBlockState()),
                            player.getX(), player.getY() + 0.1, player.getZ(), 10, 0.3, 0.1, 0.3, 0.05);
                    level.playSound(null, player.blockPosition(), SoundEvents.GRASS_BREAK, SoundSource.PLAYERS, 0.8F, 1.1F);
                }
            } else {
                bio.grazeTicks = 0;
            }
        } else if (bio.grazeTicks > 0) {
            bio.grazeTicks = 0;
        }

        if (profile.has(Trait.POLLINATE_PASSIVE) && ticks % 60 == 0) {
            BlockPos center = player.blockPosition();
            for (int dy = -2; dy <= 0; dy++) {
                BlockPos check = center.offset(0, dy, 0);
                BlockState st = level.getBlockState(check);
                if (st.getBlock() instanceof BonemealableBlock growable
                        && (st.is(BlockTags.CROPS) || st.is(BlockTags.BEE_GROWABLES))
                        && growable.isValidBonemealTarget(level, check, st)) {
                    growable.performBonemeal(level, level.getRandom(), check, st);
                    level.sendParticles(ParticleTypes.FALLING_NECTAR, check.getX() + 0.5, check.getY() + 0.6, check.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.02);
                    level.playSound(null, check, SoundEvents.BEE_POLLINATE, SoundSource.PLAYERS, 0.55F, 1.2F);
                    break;
                }
            }
        }

        if (profile.has(Trait.PARROT_DANGER_ALERT) && ticks % 30 == 0 && gameTime - bio.lastParrotAlertTick >= 120L) {
            List<Monster> hostiles = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(14.0), LivingEntity::isAlive);
            if (!hostiles.isEmpty()) {
                Monster m = hostiles.get(0);
                bio.lastParrotAlertTick = gameTime;
                SoundEvent mimic = resolveParrotAlertSound(m.getType());
                level.playSound(null, player.blockPosition(), mimic, SoundSource.PLAYERS, 0.85F, 1.25F);
                player.sendOverlayMessage(Component.literal("§e🦜 Parrot Alert: §c" + m.getType().getDescription().getString() + " §enearby!"));
            }
        }

        if (profile.has(Trait.GOLD_LOVER) && ticks % 20 == 0) {
            if (isWearingOrHoldingGold(player)) {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 45, 0, true, false, false));
            }
        }

        if (profile.has(Trait.PACK_INSTINCT) && ticks % 25 == 0) {
            boolean packNear = !level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12.0),
                    e -> e != player && e.isAlive() && e.getType() == EntityTypes.WOLF).isEmpty();
            if (packNear || level.isDarkOutside()) {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 50, 0, true, false, false));
                if (packNear) {
                    player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 50, 0, true, false, false));
                }
            }
        }

        if (profile.has(Trait.STONE_SPEED) && player.onGround() && ticks % 15 == 0) {
            BlockState below = level.getBlockState(player.blockPosition().below());
            if (below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(Blocks.END_STONE)
                    || below.is(Blocks.COBBLESTONE) || below.is(Blocks.STONE_BRICKS)) {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 35, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.HASTE, 35, 0, true, false, false));
            }
        }

        if (type == EntityTypes.WITHER && ticks % 20 == 0) {
            if (player.getHealth() < player.getMaxHealth()) {
                player.heal(1.0F);
            }
            if (player.getHealth() <= player.getMaxHealth() * 0.5F) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.4, player.getZ(), 6, 0.7, 0.9, 0.7, 0.02);
            }
        }

        if (type == EntityTypes.RAVAGER && player.isSprinting() && ticks % 3 == 0) {
            AABB box = player.getBoundingBox().inflate(0.45, 0.2, 0.45);
            BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
            BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
            for (BlockPos p : BlockPos.betweenClosed(min, max)) {
                BlockState st = level.getBlockState(p);
                if (st.is(BlockTags.LEAVES) || st.is(BlockTags.CROPS)) {
                    level.destroyBlock(p, true, player);
                }
            }
        }

        if (profile.has(Trait.VIBRATION_SENSE) && ticks % 30 == 0) {
            AABB box = player.getBoundingBox().inflate(24.0);
            List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != player && e.isAlive() && e.getDeltaMovement().lengthSqr() > 0.002);
            for (LivingEntity target : nearby) {
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 35, 0, true, false, false));
            }
            if (!nearby.isEmpty() && ticks % 60 == 0) {
                level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.35F, 1.0F);
            }
        }

        if (profile.has(Trait.SCARE_CREEPERS) && ticks % 12 == 0) {
            AABB box = player.getBoundingBox().inflate(10.0);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, box,
                    m -> (m instanceof Creeper || m instanceof Phantom) && m.isAlive())) {
                if (mob.getTarget() == player) mob.setTarget(null);
                Vec3 away = mob.position().subtract(player.position());
                if (away.lengthSqr() > 0.01) {
                    Vec3 dir = away.normalize().scale(0.32);
                    mob.setDeltaMovement(dir.x, Math.max(mob.getDeltaMovement().y, 0.1), dir.z);
                }
            }
        }
        if (profile.has(Trait.SCARE_SKELETONS) && ticks % 12 == 0) {
            AABB box = player.getBoundingBox().inflate(9.0);
            for (Mob mob : level.getEntitiesOfClass(Mob.class, box,
                    m -> m instanceof AbstractSkeleton && m.isAlive())) {
                if (mob.getTarget() == player) mob.setTarget(null);
                Vec3 away = mob.position().subtract(player.position());
                if (away.lengthSqr() > 0.01) {
                    Vec3 dir = away.normalize().scale(0.28);
                    mob.setDeltaMovement(dir.x, Math.max(mob.getDeltaMovement().y, 0.08), dir.z);
                }
            }
        }

        if (profile.has(Trait.THORNS_PUFFER) && ticks % 12 == 0) {
            AABB warnBox = player.getBoundingBox().inflate(3.8);
            List<LivingEntity> threats = level.getEntitiesOfClass(LivingEntity.class, warnBox,
                    e -> e != player && e.isAlive() && !CompanionManager.isOwnedBy(e, player.getUUID()));
            int currentPuff = Math.floorMod(data.variantIndex(), 3);
            int desiredPuff = currentPuff;

            if (data.specialToggle()) {

                desiredPuff = Math.max(1, currentPuff);
            } else if (gameTime < bio.pufferBurstUntilTick) {
                desiredPuff = 2;
            } else if (!threats.isEmpty()) {
                desiredPuff = Math.min(2, currentPuff + 1);
            } else if (currentPuff > 0) {
                desiredPuff = currentPuff - 1;
            }

            if (desiredPuff != currentPuff) {
                MorphManager.updateVariantOrToggle(player, data.withVariant(desiredPuff), null);
                level.playSound(null, player.blockPosition(),
                        desiredPuff > currentPuff ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT,
                        SoundSource.PLAYERS, 0.85F, 0.95F + desiredPuff * 0.1F);
                data = MorphManager.get(player.getUUID(), false);
            }

            if (survivalLike && desiredPuff >= 2) {
                for (LivingEntity target : threats) {
                    if (target.distanceToSqr(player) < 5.5) {
                        target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                        target.hurtServer(level, level.damageSources().thorns(player), 2.5F);
                    }
                }
            }
        }

        if (data.isSilverfishBurrowed() && ticks % 20 == 0) {
            BlockState host = data.blockState().isAir() ? Blocks.STONE.defaultBlockState() : data.blockState();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, host),
                    player.getX(), player.getY() + 0.5, player.getZ(), 4, 0.35, 0.35, 0.35, 0.02);
        }

        if (data.specialToggle()) {
            if (type == EntityTypes.CREEPER && ticks % 5 == 0) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.9, player.getZ(), 4, 0.35, 0.5, 0.35, 0.02);
            } else if (type == EntityTypes.HAPPY_GHAST) {
                player.fallDistance = 0.0F;
            } else if ((type == EntityTypes.ARMADILLO || type == EntityTypes.SHULKER || type == EntityTypes.CREAKING) && ticks % 10 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 30, 2, true, false, false));
                if (type == EntityTypes.ARMADILLO || type == EntityTypes.CREAKING) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 2, true, false, false));
                }
            }
        }

        if (evolveOn && survivalLike) {
            tickEnvironmentalEvolutions(player, type, profile, data, level, bio, ticks);
        }
    }

    private static void tickRespiration(
            ServerPlayer player, EntityType<?> type, MobProfile profile,
            ServerLevel level, PlayerBioState bio, int ticks, boolean survivalLike, boolean realisticBio
    ) {
        Respiration resp = profile.respiration;
        int maxAir = player.getMaxAirSupply();

        switch (resp) {
            case AMPHIBIOUS_FULL, CONSTRUCT_NO_BREATH -> {
                bio.landAir = maxAir;
                bio.dryTicks = 0;
                player.setAirSupply(maxAir);
            }
            case AIR_BREATHER -> {

                bio.landAir = maxAir;
                bio.dryTicks = 0;
            }
            case PURE_AQUATIC -> {

                if (!realisticBio || !survivalLike || player.isInWaterOrRain()) {
                    bio.landAir = Math.min(maxAir, bio.landAir + 12);
                    player.setAirSupply(maxAir);
                    bio.dryTicks = 0;
                } else {
                    bio.landAir = Math.max(-20, bio.landAir - 2);
                    player.setAirSupply(Math.max(0, bio.landAir));

                    if (player.onGround() && ticks % 40 == 0) {
                        Vec3 v = player.getDeltaMovement();
                        player.setDeltaMovement(v.x + (level.getRandom().nextDouble() - 0.5) * 0.2, 0.28, v.z + (level.getRandom().nextDouble() - 0.5) * 0.2);
                        player.hurtMarked = true;
                        level.playSound(null, player.blockPosition(), resolveFlopSound(type), SoundSource.PLAYERS, 0.7F, 1.05F);
                    }
                    if (bio.landAir <= 0 && ticks % 20 == 0) {
                        player.hurtServer(level, level.damageSources().dryOut(), 2.0F);
                        level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.3, player.getZ(), 8, 0.3, 0.2, 0.3, 0.05);
                        player.sendOverlayMessage(Component.literal("§c💧 Suffocating on dry land! Return to water!"));
                    } else if (bio.landAir == 100) {
                        player.sendOverlayMessage(Component.literal("§e💧 Gasping for water!"));
                    }
                }
            }
            case MARINE_MAMMAL -> {

                if (!realisticBio || !survivalLike || player.isInWaterOrRain()) {
                    bio.dryTicks = 0;
                } else {
                    bio.dryTicks++;
                    if (bio.dryTicks == 240) {
                        player.sendOverlayMessage(Component.literal("§e🐬 Dolphin skin drying out! Dive into water!"));
                    } else if (bio.dryTicks >= 400 && ticks % 20 == 0) {
                        player.hurtServer(level, level.damageSources().dryOut(), 1.5F);
                        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.4, player.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
                    }
                }
            }
            case AMPHIBIOUS_MOIST -> {

                player.setAirSupply(maxAir);
                if (!realisticBio || !survivalLike || player.isInWaterOrRain()) {
                    bio.dryTicks = 0;
                } else {
                    bio.dryTicks++;
                    if (bio.dryTicks == 700) {
                        player.sendOverlayMessage(Component.literal("§d💧 Axolotl drying out! Find water or rain!"));
                    } else if (bio.dryTicks >= 900 && ticks % 25 == 0) {
                        player.hurtServer(level, level.damageSources().dryOut(), 1.0F);
                    }
                }
            }
        }
    }

    private static void tickEnvironmentalEvolutions(
            ServerPlayer player, EntityType<?> type, MobProfile profile, MorphData data,
            ServerLevel level, PlayerBioState bio, int ticks
    ) {

        if ((type == EntityTypes.ZOMBIE || type == EntityTypes.HUSK) && player.isEyeInFluid(FluidTags.WATER)) {
            bio.submergeEvolveTicks++;
            if (bio.submergeEvolveTicks == 160) {
                player.sendOverlayMessage(Component.literal("§3🌊 Transforming underwater..."));
            }
            if (bio.submergeEvolveTicks >= 300) {
                bio.submergeEvolveTicks = 0;
                if (type == EntityTypes.HUSK) {
                    MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE),
                            "§a🌊 Husk hydrated into Zombie!", SoundEvents.HUSK_CONVERTED_TO_ZOMBIE);
                } else {
                    MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.DROWNED),
                            "§3🌊 Zombie evolved into Drowned!", SoundEvents.ZOMBIE_CONVERTED_TO_DROWNED);
                }
                return;
            }
        } else {
            bio.submergeEvolveTicks = Math.max(0, bio.submergeEvolveTicks - 2);
        }

        if (type == EntityTypes.SKELETON
                && (player.isInPowderSnow || level.getBlockState(player.blockPosition()).is(Blocks.POWDER_SNOW))) {
            bio.freezeEvolveTicks++;
            if (bio.freezeEvolveTicks == 100) {
                player.sendOverlayMessage(Component.literal("§b❄ Freezing into a Stray..."));
            }
            if (bio.freezeEvolveTicks >= 200) {
                bio.freezeEvolveTicks = 0;
                MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.STRAY),
                        "§b❄ Skeleton froze into a Stray!", SoundEvents.SKELETON_CONVERTED_TO_STRAY);
                return;
            }
        } else {
            bio.freezeEvolveTicks = Math.max(0, bio.freezeEvolveTicks - 2);
        }

        if (profile.has(Trait.OVERWORLD_ZOMBIFY) && level.dimension() == Level.OVERWORLD) {
            bio.overworldZombifyTicks++;
            if (bio.overworldZombifyTicks == 150) {
                player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, true, false, false));
                player.sendOverlayMessage(Component.literal("§c☣ Nether creature shivering in the Overworld..."));
            }
            if (bio.overworldZombifyTicks >= 300) {
                bio.overworldZombifyTicks = 0;
                if (type == EntityTypes.HOGLIN) {
                    MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOGLIN),
                            "§c☣ Hoglin zombified into Zoglin!", SoundEvents.HOGLIN_CONVERTED_TO_ZOMBIFIED);
                } else {
                    MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIFIED_PIGLIN),
                            "§c☣ Piglin zombified into Zombified Piglin!", SoundEvents.PIGLIN_CONVERTED_TO_ZOMBIFIED);
                }
                return;
            }
        } else {
            bio.overworldZombifyTicks = 0;
        }

        if (type == EntityTypes.COPPER_GOLEM && level.isRainingAt(player.blockPosition()) && data.variantIndex() < 3) {
            bio.rainOxidizeTicks++;
            if (bio.rainOxidizeTicks >= 500) {
                bio.rainOxidizeTicks = 0;
                int nextOx = data.variantIndex() + 1;
                String[] names = {"Unaffected", "Exposed", "Weathered", "Oxidized"};
                MorphManager.updateVariantOrToggle(player, data.withVariant(nextOx), "§3🌧 Rain oxidized Copper Golem -> " + names[nextOx]);
            }
        } else if (ticks % 20 == 0 && bio.rainOxidizeTicks > 0) {
            bio.rainOxidizeTicks = Math.max(0, bio.rainOxidizeTicks - 10);
        }
    }

    public static void onPlayerAttackTarget(ServerPlayer player, Entity target) {
        MorphManager.markCombatAggro(player);
        MorphData data = MorphManager.get(player.getUUID(), false);
        if (!data.hasGameplayMob() || !(target instanceof LivingEntity victim)) return;

        EntityType<?> gType = data.resolveGameplayEntityType();
        MobProfile profile = MobProfileRegistry.get(gType, player.level());
        if (profile.has(Trait.POISON_MELEE)) victim.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 0));
        if (profile.has(Trait.WITHER_MELEE)) victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 0));
        if (profile.has(Trait.HUNGER_MELEE)) victim.addEffect(new MobEffectInstance(MobEffects.HUNGER, 140, 0));
        if (profile.has(Trait.SLOWNESS_MELEE)) victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 140, 1));
        if (profile.has(Trait.WEAKNESS_MELEE)) victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 0));
        if (profile.has(Trait.FIRE_MELEE)) victim.igniteForSeconds(5.0F);
        if (profile.has(Trait.UPPERCUT_MELEE)) {
            Vec3 v = victim.getDeltaMovement();
            victim.setDeltaMovement(v.x * 1.4, Math.max(v.y, 0.58), v.z * 1.4);
            victim.hurtMarked = true;
        }

        if (gType == EntityTypes.AXOLOTL && victim.isInWater()) {
            victim.hurtServer(player.level(), player.level().damageSources().mobAttack(player), 4.0F);
        }

        ModCompatEngine.tryApplyModdedMeleeEffect(player, victim, gType);
    }

    public static boolean tryNegateIncomingHit(ServerPlayer player, DamageSource source) {
        if (player.isCreative() || player.isSpectator()) return false;
        MorphData data = MorphManager.get(player.getUUID(), false);
        if (!data.hasGameplayMob()) return false;
        ServerLevel level = player.level();
        EntityType<?> type = data.resolveGameplayEntityType();
        MobProfile profile = MobProfileRegistry.get(type);

        if (VoxelShiftConfig.get().enableEnvironmentalEvolution && source.is(DamageTypes.LIGHTNING_BOLT)) {
            if (type == EntityTypes.CREEPER) {
                MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(true), "§b⚡ Lightning Charged your Creeper form!");
                return true;
            } else if (type == EntityTypes.PIG) {
                MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIFIED_PIGLIN),
                        "§e⚡ Lightning transformed Pig -> Zombified Piglin!", SoundEvents.PIGLIN_CONVERTED_TO_ZOMBIFIED);
                return true;
            } else if (type == EntityTypes.VILLAGER) {
                MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WITCH),
                        "§5⚡ Lightning transformed Villager -> Witch!", SoundEvents.WITCH_DRINK);
                return true;
            } else if (type == EntityTypes.MOOSHROOM) {
                int flipped = (data.variantIndex() + 1) % 2;
                MorphManager.updateVariantOrToggle(player, data.withVariant(flipped),
                        flipped == 0 ? "§c⚡ Lightning shifted Mooshroom -> Red!" : "§6⚡ Lightning shifted Mooshroom -> Brown!");
                return true;
            } else if (type == EntityTypes.COPPER_GOLEM) {
                player.heal(8.0F);
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 1));
                MorphManager.updateVariantOrToggle(player, data.withVariant(0), "§b⚡ Lightning scrubbed & supercharged Copper Golem!");
                return true;
            }
        }

        if (type == EntityTypes.ENDERMAN && source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (tryEndermanDryBlink(player, level)) {
                return true;
            }
        }

        if (type == EntityTypes.BREEZE && source.is(DamageTypeTags.IS_PROJECTILE)) {
            Entity proj = source.getDirectEntity();
            if (proj != null) {
                proj.setDeltaMovement(proj.getDeltaMovement().scale(-1.25));
                proj.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.GUST, player.getX(), player.getY() + 0.9, player.getZ(), 1, 0, 0, 0, 0);
            level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 1.0F, 1.0F);
            return true;
        }

        if (type == EntityTypes.WITHER && source.is(DamageTypeTags.IS_PROJECTILE) && player.getHealth() <= player.getMaxHealth() * 0.5F) {
            level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 0.7F);
            return true;
        }

        boolean shellActive = (type == EntityTypes.SHULKER || type == EntityTypes.ARMADILLO)
                && (data.specialToggle() || (profile.has(Trait.AUTO_CROUCH_SHELL) && player.isShiftKeyDown()));
        if (shellActive && source.is(DamageTypeTags.IS_PROJECTILE)) {
            level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
            return true;
        }

        return false;
    }

    public static float onPlayerDamaged(ServerPlayer player, DamageSource source, float amount) {
        if (player.isCreative() || player.isSpectator()) return amount;
        MorphData data = MorphManager.get(player.getUUID(), false);
        ServerLevel level = player.level();

        if (data.isBlock() && !data.hasPossessedHost() && amount > 0.0F) {
            BlockState bs = data.blockState();
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, bs),
                    player.getX(), player.getY() + 0.55, player.getZ(),
                    16, 0.35, 0.35, 0.35, 0.12
            );
            level.playSound(null, player.blockPosition(), bs.getSoundType().getHitSound(), SoundSource.PLAYERS, 1.0F, 1.0F);
            LivingBlockEngine.onBlockDamagedByPlayer(player, data, source);
            if (data.gridSnapped() && source.getEntity() instanceof LivingEntity) {
                MorphManager.releaseGridSnap(player);
            }
            return amount;
        }

        if (!data.hasGameplayMob()) return amount;

        EntityType<?> type = data.resolveGameplayEntityType();
        MobProfile profile = MobProfileRegistry.get(type);
        PlayerBioState bio = bio(player.getUUID());
        long gameTime = level.getGameTime();

        if (VoxelShiftConfig.get().enableEnvironmentalEvolution && source.is(DamageTypes.LIGHTNING_BOLT)) {
            if (type == EntityTypes.CREEPER) {
                MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(true), "§b⚡ Lightning Charged your Creeper form!");
                return 0.0F;
            } else if (type == EntityTypes.PIG) {
                MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIFIED_PIGLIN),
                        "§e⚡ Lightning transformed Pig -> Zombified Piglin!", SoundEvents.PIGLIN_CONVERTED_TO_ZOMBIFIED);
                return 0.0F;
            } else if (type == EntityTypes.VILLAGER) {
                MorphManager.evolveIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WITCH),
                        "§5⚡ Lightning transformed Villager -> Witch!", SoundEvents.WITCH_DRINK);
                return 0.0F;
            } else if (type == EntityTypes.MOOSHROOM) {
                int flipped = (data.variantIndex() + 1) % 2;
                MorphManager.updateVariantOrToggle(player, data.withVariant(flipped),
                        flipped == 0 ? "§c⚡ Lightning shifted Mooshroom -> Red!" : "§6⚡ Lightning shifted Mooshroom -> Brown!");
                return 0.0F;
            } else if (type == EntityTypes.COPPER_GOLEM) {
                player.heal(8.0F);
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 160, 1));
                MorphManager.updateVariantOrToggle(player, data.withVariant(0), "§b⚡ Lightning scrubbed & supercharged Copper Golem!");
                return 0.0F;
            }
        }

        if (VoxelShiftConfig.get().enableRealisticBiology && profile.has(Trait.SNOWBALL_WEAK)
                && source.getDirectEntity() instanceof Snowball) {
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
            amount = Math.max(amount, 0.0F) + 3.0F;
        }

        if (type == EntityTypes.ENDERMAN && source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (tryEndermanDryBlink(player, level)) {
                return 0.0F;
            }
        }

        if (type == EntityTypes.BREEZE && source.is(DamageTypeTags.IS_PROJECTILE)) {
            Entity proj = source.getDirectEntity();
            if (proj != null) {
                proj.setDeltaMovement(proj.getDeltaMovement().scale(-1.25));
                proj.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.GUST, player.getX(), player.getY() + 0.9, player.getZ(), 1, 0, 0, 0, 0);
            level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 1.0F, 1.0F);
            return 0.0F;
        }

        if (type == EntityTypes.WITHER && source.is(DamageTypeTags.IS_PROJECTILE) && player.getHealth() <= player.getMaxHealth() * 0.5F) {
            level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 0.7F);
            return 0.0F;
        }

        if (profile.has(Trait.FIRE_IMMUNE) && source.is(DamageTypeTags.IS_FIRE)) return 0.0F;
        if (profile.has(Trait.FREEZE_IMMUNE) && source.is(DamageTypeTags.IS_FREEZING)) return 0.0F;
        if (profile.has(Trait.NO_FALL_DAMAGE) && source.is(DamageTypeTags.IS_FALL)) return 0.0F;
        if (profile.has(Trait.REDUCED_FALL_DAMAGE) && source.is(DamageTypeTags.IS_FALL)) amount *= 0.45F;
        if (profile.has(Trait.MAGIC_RESISTANT) && source.is(DamageTypeTags.WITCH_RESISTANT_TO)) amount *= 0.15F;
        if (profile.has(Trait.BERRY_IMMUNE) && source.is(DamageTypes.SWEET_BERRY_BUSH)) return 0.0F;
        if (profile.has(Trait.CREAKING_RESILIENCE) && (data.specialToggle() || player.getDeltaMovement().horizontalDistanceSqr() < 0.001)) {
            amount *= 0.15F;
        }

        boolean shellActive = (type == EntityTypes.SHULKER || type == EntityTypes.ARMADILLO)
                && (data.specialToggle() || (profile.has(Trait.AUTO_CROUCH_SHELL) && player.isShiftKeyDown()));
        if (shellActive) {
            if (source.is(DamageTypeTags.IS_PROJECTILE)) {
                level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
                return 0.0F;
            }
            amount *= 0.35F;
        }

        if (amount > 0.0F && gameTime >= bio.autoPassiveCooldownUntil) {
            float postHp = player.getHealth() - amount;
            if (profile.has(Trait.AUTO_PLAY_DEAD) && postHp > 0.0F && postHp <= player.getMaxHealth() * 0.38F) {
                bio.autoPassiveCooldownUntil = gameTime + 300L;
                bio.playDeadEndTick = gameTime + 80L;
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 2));
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 1));
                for (Mob m : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(16.0))) {
                    if (m.getTarget() == player) m.setTarget(null);
                }
                MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(true), "§d💧 Axolotl Instinct: Auto Play Dead!");
                level.playSound(null, player.blockPosition(), SoundEvents.AXOLOTL_SPLASH, SoundSource.PLAYERS, 0.9F, 1.1F);
            } else if (profile.has(Trait.AUTO_INK_ESCAPE) && postHp <= player.getMaxHealth() * 0.65F) {
                bio.autoPassiveCooldownUntil = gameTime + 160L;
                MobSkillExecutor.castInkEscape(player, level, type == EntityTypes.GLOW_SQUID, player.getLookAngle().normalize());
                player.sendOverlayMessage(Component.literal("§8🦑 Squid Instinct: Auto Ink Cloud Escape!"));
            } else if (profile.has(Trait.AUTO_VANISH_DANGER) && postHp <= player.getMaxHealth() * 0.50F) {
                bio.autoPassiveCooldownUntil = gameTime + 320L;
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 180, 0));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
                level.playSound(null, player.blockPosition(), SoundEvents.WANDERING_TRADER_DRINK_POTION, SoundSource.PLAYERS, 0.9F, 1.0F);
                player.sendOverlayMessage(Component.literal("§b🧪 Trader Instinct: Auto Invisibility Escape!"));
            }
        }

        Entity attacker = source.getDirectEntity();
        if (attacker instanceof LivingEntity livingAttacker && livingAttacker != player) {
            if (profile.has(Trait.THORNS_GUARDIAN)) {
                livingAttacker.hurtServer(level, level.damageSources().thorns(player), 2.5F);
            }
            if (profile.has(Trait.THORNS_PUFFER)) {
                livingAttacker.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
                livingAttacker.hurtServer(level, level.damageSources().thorns(player), 2.0F);
            }
            if (profile.has(Trait.THORNS_FIRE)) {
                livingAttacker.igniteForSeconds(4.0F);
            }
        }

        return amount;
    }

    private static boolean tryEndermanDryBlink(ServerPlayer player, ServerLevel level) {
        for (int attempt = 0; attempt < 10; attempt++) {
            double rx = player.getX() + (level.getRandom().nextDouble() - 0.5) * 14.0;
            double rz = player.getZ() + (level.getRandom().nextDouble() - 0.5) * 14.0;
            double ry = player.getY() + (level.getRandom().nextDouble() - 0.5) * 4.0;
            BlockPos pos = BlockPos.containing(rx, ry, rz);
            if (!level.getFluidState(pos).isEmpty() || level.isRainingAt(pos)) continue;
            if (!level.getBlockState(pos).isSolidRender()
                    && !level.getBlockState(pos.above()).isSolidRender()
                    && level.getBlockState(pos.below()).isSolidRender()) {
                level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.4, 0.8, 0.4, 0.2);
                player.teleportTo(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5);
                level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 1.1F);
                return true;
            }
        }
        return false;
    }

    private static boolean isWearingOrHoldingGold(ServerPlayer player) {
        if (player.getMainHandItem().is(ItemTags.PIGLIN_LOVED) || player.getOffhandItem().is(ItemTags.PIGLIN_LOVED)) {
            return true;
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.is(ItemTags.PIGLIN_SAFE_ARMOR) || stack.is(ItemTags.PIGLIN_LOVED)) {
                return true;
            }
        }
        return false;
    }

    private static SoundEvent resolveFlopSound(EntityType<?> type) {
        if (type == EntityTypes.SALMON) return SoundEvents.SALMON_FLOP;
        if (type == EntityTypes.TROPICAL_FISH) return SoundEvents.TROPICAL_FISH_FLOP;
        if (type == EntityTypes.PUFFERFISH) return SoundEvents.PUFFER_FISH_FLOP;
        if (type == EntityTypes.TADPOLE) return SoundEvents.TADPOLE_FLOP;
        return SoundEvents.COD_FLOP;
    }

    private static SoundEvent resolveParrotAlertSound(EntityType<?> monsterType) {
        if (monsterType == EntityTypes.CREEPER) return SoundEvents.PARROT_IMITATE_CREEPER;
        if (monsterType == EntityTypes.SKELETON) return SoundEvents.PARROT_IMITATE_SKELETON;
        if (monsterType == EntityTypes.SPIDER || monsterType == EntityTypes.CAVE_SPIDER) return SoundEvents.PARROT_IMITATE_SPIDER;
        if (monsterType == EntityTypes.WARDEN) return SoundEvents.PARROT_IMITATE_WARDEN;
        if (monsterType == EntityTypes.WITCH) return SoundEvents.PARROT_IMITATE_WITCH;
        if (monsterType == EntityTypes.PHANTOM) return SoundEvents.PARROT_IMITATE_PHANTOM;
        if (monsterType == EntityTypes.BLAZE) return SoundEvents.PARROT_IMITATE_BLAZE;
        if (monsterType == EntityTypes.BREEZE) return SoundEvents.PARROT_IMITATE_BREEZE;
        if (monsterType == EntityTypes.CREAKING) return SoundEvents.PARROT_IMITATE_CREAKING;
        return SoundEvents.PARROT_IMITATE_ZOMBIE;
    }

    public static boolean isSameMobFaction(Player player, Mob attacker) {
        MorphData data = MorphManager.get(player);
        if (!data.isMob()) return false;
        MobProfile playerProfile = MobProfileRegistry.get(data.resolveEntityType());
        MobProfile mobProfile = MobProfileRegistry.get(attacker.getType());
        if (playerProfile.faction == MobProfile.Faction.NONE) return false;
        return playerProfile.faction == mobProfile.faction;
    }
}
