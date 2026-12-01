package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class LivingBlockEngine {
    private static final Map<UUID, Integer> ACTIVE_TNT_FUSE = new ConcurrentHashMap<>();
    private static final Map<UUID, Float> LAST_FALL_DIST = new ConcurrentHashMap<>();

    public record BlockSkillInfo(String name, int cooldownTicks) {}

    public static void clearPlayer(UUID uuid) {
        if (uuid != null) {
            ACTIVE_TNT_FUSE.remove(uuid);
            LAST_FALL_DIST.remove(uuid);
        }
    }

    public static BlockSkillInfo describeSkill(BlockState state) {
        if (state == null || state.isAir()) return new BlockSkillInfo("Prop Decoy", 60);
        Block b = state.getBlock();
        if (b == Blocks.WATER) return new BlockSkillInfo("Tidal Wave Surge", 45);
        if (b == Blocks.LAVA) return new BlockSkillInfo("Molten Eruption", 55);
        if (b == Blocks.TNT) return new BlockSkillInfo("Ignite TNT Blast", 120);
        if (b == Blocks.BELL) return new BlockSkillInfo("Raid Bell Reveal", 100);
        if (b == Blocks.JUKEBOX || b == Blocks.NOTE_BLOCK) return new BlockSkillInfo("Party Melody Buff", 100);
        if (b == Blocks.SLIME_BLOCK) return new BlockSkillInfo("Trampoline Launch", 50);
        if (b == Blocks.HONEY_BLOCK) return new BlockSkillInfo("Sticky Honey Trap", 80);
        if (b == Blocks.HAY_BLOCK || state.is(BlockTags.BEDS)) return new BlockSkillInfo("Cozy Cushion Heal", 100);
        if (b == Blocks.BEACON) return new BlockSkillInfo("Beacon Overdrive", 140);
        if (state.is(BlockTags.ANVIL)) return new BlockSkillInfo("Heavy Anvil Slam", 90);
        if (b == Blocks.DISPENSER || b == Blocks.DROPPER) return new BlockSkillInfo("Redstone Volley", 60);
        if (b == Blocks.PISTON || b == Blocks.STICKY_PISTON || b == Blocks.OBSERVER) return new BlockSkillInfo("Piston Shove", 60);
        if (b == Blocks.SPONGE || b == Blocks.WET_SPONGE) return new BlockSkillInfo("Aqua Sponge Burst", 90);
        if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL
                || b == Blocks.ENDER_CHEST || state.is(BlockTags.SHULKER_BOXES)) {
            return new BlockSkillInfo("Mimic Chest Bite", 70);
        }
        if (isLightBlock(state)) return new BlockSkillInfo("Solar Flashbang", 90);
        if (isThornsOrHotBlock(state)) return new BlockSkillInfo("Prickly Heat Pulse", 70);
        return new BlockSkillInfo("Ventriloquist Decoy", 60);
    }

    public static boolean isLightBlock(BlockState state) {
        if (state == null) return false;
        if (state.getLightEmission() >= 10) return true;
        Block b = state.getBlock();
        return b == Blocks.TORCH || b == Blocks.WALL_TORCH || b == Blocks.SOUL_TORCH || b == Blocks.SOUL_WALL_TORCH
                || b == Blocks.LANTERN || b == Blocks.SOUL_LANTERN || b == Blocks.GLOWSTONE || b == Blocks.SEA_LANTERN
                || b == Blocks.SHROOMLIGHT || b == Blocks.JACK_O_LANTERN || b == Blocks.END_ROD
                || b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE || b == Blocks.REDSTONE_LAMP;
    }

    public static boolean isThornsOrHotBlock(BlockState state) {
        if (state == null) return false;
        Block b = state.getBlock();
        return b == Blocks.CACTUS || b == Blocks.MAGMA_BLOCK || b == Blocks.SWEET_BERRY_BUSH
                || b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE || b == Blocks.POINTED_DRIPSTONE
                || b == Blocks.WITHER_ROSE;
    }

    public static boolean isCushionBlock(BlockState state) {
        if (state == null) return false;
        Block b = state.getBlock();
        return b == Blocks.SLIME_BLOCK || b == Blocks.HONEY_BLOCK || b == Blocks.HAY_BLOCK || state.is(BlockTags.BEDS);
    }

    public static void executeBlockSkill(ServerPlayer player, MorphData data) {
        if (player == null || data == null || !data.isBlock()) return;
        BlockState state = data.blockState();
        BlockSkillInfo info = describeSkill(state);

        if (data.primaryCooldownTicks() > 0) {
            float sec = data.primaryCooldownTicks() / 20.0F;
            player.sendOverlayMessage(Component.literal("§c⏳ " + info.name() + " (" + String.format(Locale.US, "%.1fs", sec) + ")"));
            return;
        }

        ServerLevel level = player.level();
        Block b = state.getBlock();
        float dmgMult = MobSkillExecutor.scaleDamageMult(data) * MorphMasteryManager.getSkillDamageMultiplier(player.getUUID(), data);
        float rngMult = MobSkillExecutor.scaleRangeMult(data);

        if (b == Blocks.WATER) {
            double rad = 5.5 * rngMult;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                e.clearFire();
                Vec3 away = e.position().subtract(player.position());
                if (away.lengthSqr() > 0.01) {
                    Vec3 push = away.normalize().scale(1.1 * MobSkillExecutor.scaleLeapMult(data));
                    e.setDeltaMovement(push.x, 0.35, push.z);
                    e.hurtMarked = true;
                }
            }
            level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.6, player.getZ(), 42, 1.4, 0.6, 1.4, 0.25);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1.1F, 1.0F);
            player.sendOverlayMessage(Component.literal("§b🌊 Tidal Wave Surge!"));
        } else if (b == Blocks.LAVA) {
            double rad = 5.0 * rngMult;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                e.igniteForSeconds(6.0F);
                e.hurtServer(level, level.damageSources().lava(), 6.0F * dmgMult);
            }
            level.sendParticles(ParticleTypes.LAVA, player.getX(), player.getY() + 0.6, player.getZ(), 28, 1.2, 0.5, 1.2, 0.15);
            level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.PLAYERS, 1.1F, 0.9F);
            player.sendOverlayMessage(Component.literal("§6🔥 Molten Eruption!"));
        } else if (b == Blocks.TNT) {
            ACTIVE_TNT_FUSE.put(player.getUUID(), 30);
            level.playSound(null, player.blockPosition(), SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 1.2F, 1.0F);
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.9, player.getZ(), 14, 0.3, 0.3, 0.3, 0.05);
            player.sendOverlayMessage(Component.literal("§c💥 TNT Fuse Lit! Detonating in 1.5s..."));
        } else if (b == Blocks.BELL) {
            double rad = 36.0 * Math.min(2.0, rngMult);
            List<LivingEntity> revealed = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad),
                    e -> e != player && e.isAlive() && (e instanceof Monster || e instanceof Player));
            for (LivingEntity e : revealed) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2.0F, 1.0F);
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.3F, 1.0F);
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.7, player.getZ(), 24, 1.2, 0.6, 1.2, 0.08);
            player.sendOverlayMessage(Component.literal("§6🔔 Raid Bell Chime — Revealed §e" + revealed.size() + " §6targets!"));
        } else if (b == Blocks.JUKEBOX || b == Blocks.NOTE_BLOCK) {
            double rad = 12.0 * rngMult;
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 200, 0));
            for (Player ally : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(rad), Player::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0));
                ally.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 200, 0));
            }
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(rad), Mob::isAlive)) {
                if (mob.onGround()) {
                    mob.setDeltaMovement(mob.getDeltaMovement().x, 0.36, mob.getDeltaMovement().z);
                }
            }
            float[] notes = {0.75F, 0.94F, 1.12F, 1.41F};
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2F, notes[level.getRandom().nextInt(notes.length)]);
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 1.1, player.getZ(), 18, 0.9, 0.5, 0.9, 1.0);
            player.sendOverlayMessage(Component.literal("§d♫ Block Party Melody! Speed + Jump Buff!"));
        } else if (b == Blocks.SLIME_BLOCK) {
            if (data.gridSnapped()) MorphManager.releaseGridSnap(player);
            double boost = 0.92 * MobSkillExecutor.scaleLeapMult(data);
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x * 1.2, boost, v.z * 1.2);
            player.fallDistance = 0.0F;
            player.hurtMarked = true;
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(3.5 * rngMult), e -> e != player && e.isAlive())) {
                near.setDeltaMovement(near.getDeltaMovement().x, boost * 0.9, near.getDeltaMovement().z);
                near.hurtMarked = true;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.2F, 0.95F);
            level.sendParticles(ParticleTypes.ITEM_SLIME, player.getX(), player.getY() + 0.3, player.getZ(), 20, 0.6, 0.3, 0.6, 0.1);
            player.sendOverlayMessage(Component.literal("§a🟩 Slime Trampoline Launch!"));
        } else if (b == Blocks.HONEY_BLOCK) {
            double rad = 5.5 * rngMult;
            int hit = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 2));
                e.setDeltaMovement(0, -0.1, 0);
                hit++;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.1F, 0.9F);
            level.sendParticles(ParticleTypes.FALLING_HONEY, player.getX(), player.getY() + 0.6, player.getZ(), 22, 1.0, 0.4, 1.0, 0.05);
            player.sendOverlayMessage(Component.literal("§6🍯 Sticky Honey Trap slowed §e" + hit + " §6targets!"));
        } else if (b == Blocks.HAY_BLOCK || state.is(BlockTags.BEDS)) {
            player.heal(4.0F * Math.min(2.0F, dmgMult));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0));
            level.playSound(null, player.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 1.1F);
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 0.9, player.getZ(), 8, 0.5, 0.3, 0.5, 0.05);
            player.sendOverlayMessage(Component.literal("§e🛏 Cozy Cushion Rest — +4 HP!"));
        } else if (b == Blocks.BEACON) {
            double rad = 14.0 * rngMult;
            for (Player ally : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(rad), Player::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1));
                ally.addEffect(new MobEffectInstance(MobEffects.HASTE, 200, 1));
                ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.1F, 1.2F);
            for (int dy = 0; dy < 12; dy++) {
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.5 + dy * 0.7, player.getZ(), 2, 0.1, 0.1, 0.1, 0.01);
            }
            player.sendOverlayMessage(Component.literal("§b✦ Beacon Overdrive — Team Buff Active!"));
        } else if (state.is(BlockTags.ANVIL)) {
            int hit = triggerAnvilSlam(player, level, 10.0F * dmgMult, 4.5 * rngMult);
            player.sendOverlayMessage(Component.literal("§7🔨 Heavy Anvil Slam hit §f" + hit + " §7enemies!"));
        } else if (b == Blocks.DISPENSER || b == Blocks.DROPPER) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            for (int i = -1; i <= 1; i++) {
                Arrow arr = new Arrow(level, player, new ItemStack(Items.ARROW), null);
                arr.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                arr.setPos(eye.x + look.x * 0.6, eye.y - 0.1, eye.z + look.z * 0.6);
                arr.setBaseDamage(3.5 * dmgMult);
                arr.shoot(look.x, look.y, look.z, 2.2F, 3.0F + Math.abs(i) * 2.5F);
                level.addFreshEntity(arr);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_LAUNCH, SoundSource.PLAYERS, 1.0F, 1.15F);
            player.sendOverlayMessage(Component.literal("§7⚙ Redstone Arrow Volley!"));
        } else if (b == Blocks.PISTON || b == Blocks.STICKY_PISTON || b == Blocks.OBSERVER) {
            double rad = 4.5 * rngMult;
            int pushed = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                Vec3 dir = e.position().subtract(player.position());
                if (dir.lengthSqr() < 0.01) dir = player.getLookAngle();
                Vec3 push = dir.normalize().scale(1.45 * MobSkillExecutor.scaleLeapMult(data));
                e.setDeltaMovement(push.x, 0.55, push.z);
                e.hurtMarked = true;
                e.hurtServer(level, level.damageSources().playerAttack(player), 4.0F * dmgMult);
                pushed++;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 1.1F, 1.05F);
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 16, 0.7, 0.3, 0.7, 0.12);
            player.sendOverlayMessage(Component.literal("§e⚙ Piston Shove launched §f" + pushed + " §etargets!"));
        } else if (b == Blocks.SPONGE || b == Blocks.WET_SPONGE) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 300, 0));
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 200, 0));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.0 * rngMult), e -> e != player && e.isAlive())) {
                Vec3 away = e.position().subtract(player.position()).normalize().scale(0.95);
                e.setDeltaMovement(away.x, 0.35, away.z);
                e.hurtMarked = true;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SPONGE_ABSORB, SoundSource.PLAYERS, 1.2F, 1.0F);
            level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + 0.7, player.getZ(), 28, 1.1, 0.5, 1.1, 0.15);
            player.sendOverlayMessage(Component.literal("§e🧽 Aqua Sponge Burst!"));
        } else if (b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL
                || b == Blocks.ENDER_CHEST || state.is(BlockTags.SHULKER_BOXES)) {
            double rad = 3.8 * rngMult;
            int bit = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                e.hurtServer(level, level.damageSources().playerAttack(player), 8.0F * dmgMult);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                bit++;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.CHEST_CLOSE, SoundSource.PLAYERS, 1.2F, 0.65F);
            level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.0F, 1.1F);
            level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 0.6, player.getZ(), 18, 0.6, 0.3, 0.6, 0.15);
            player.sendOverlayMessage(Component.literal("§6📦 Mimic Ambush Bite hit §c" + bit + " §6targets!"));
        } else if (isLightBlock(state)) {
            double rad = 6.5 * rngMult;
            int blinded = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
                blinded++;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2F, 1.7F);
            level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 0.7, player.getZ(), 18, 0.8, 0.5, 0.8, 0.25);
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.7, player.getZ(), 24, 1.2, 0.7, 1.2, 0.1);
            player.sendOverlayMessage(Component.literal("§e☀ Solar Flashbang blinded §f" + blinded + " §etargets!"));
        } else if (isThornsOrHotBlock(state)) {
            double rad = 4.5 * rngMult;
            int hit = 0;
            boolean hot = b == Blocks.MAGMA_BLOCK || b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                e.hurtServer(level, hot ? level.damageSources().inFire() : level.damageSources().thorns(player), 6.0F * dmgMult);
                if (hot) e.igniteForSeconds(4.0F);
                hit++;
            }
            level.playSound(null, player.blockPosition(), hot ? SoundEvents.BLAZE_SHOOT : SoundEvents.THORNS_HIT, SoundSource.PLAYERS, 1.0F, 1.1F);
            level.sendParticles(hot ? ParticleTypes.FLAME : ParticleTypes.CRIT, player.getX(), player.getY() + 0.5, player.getZ(), 20, 0.8, 0.4, 0.8, 0.08);
            player.sendOverlayMessage(Component.literal((hot ? "§6🔥 Heat Pulse" : "§a🌵 Prickly Burst") + " hit §f" + hit + "§e!"));
        } else {

            Vec3 decoyPos = player.position().add(player.getLookAngle().scale(8.0));
            level.playSound(null, decoyPos.x, decoyPos.y, decoyPos.z, SoundEvents.VILLAGER_AMBIENT, SoundSource.PLAYERS, 1.3F, 1.05F);
            level.sendParticles(ParticleTypes.NOTE, decoyPos.x, decoyPos.y + 1.0, decoyPos.z, 8, 0.4, 0.4, 0.4, 0.5);
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false, false));
            player.sendOverlayMessage(Component.literal("§b♪ Ventriloquist Decoy thrown 8m ahead!"));
        }

        int scaledCd = MorphOverdriveManager.applyOverdriveCooldown(
                player.getUUID(), MorphMasteryManager.applyCooldownReduction(player.getUUID(), data, info.cooldownTicks()));
        MorphManager.updateCooldowns(player, scaledCd, data.secondaryCooldownTicks());
        MorphMasteryManager.awardXp(player, data, 8);
        MorphOverdriveManager.addCharge(player, 14);
    }

    public static void tickLivingBlock(ServerPlayer player, MorphData data) {
        if (player == null || data == null || !data.isBlock()) return;
        ServerLevel level = player.level();
        BlockState state = data.blockState();
        Block b = state.getBlock();
        int ticks = player.tickCount;

        Integer fuse = ACTIVE_TNT_FUSE.get(player.getUUID());
        if (fuse != null) {
            if (fuse > 0) {
                ACTIVE_TNT_FUSE.put(player.getUUID(), fuse - 1);
                if (fuse % 3 == 0) {
                    level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.95, player.getZ(), 5, 0.25, 0.2, 0.25, 0.04);
                    level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.95, player.getZ(), 2, 0.15, 0.1, 0.15, 0.02);
                }
            } else {
                ACTIVE_TNT_FUSE.remove(player.getUUID());
                if (data.gridSnapped()) MorphManager.releaseGridSnap(player);
                float dmgMult = MobSkillExecutor.scaleDamageMult(data) * MorphMasteryManager.getSkillDamageMultiplier(player.getUUID(), data);
                double rad = 5.5 * MobSkillExecutor.scaleRangeMult(data);
                int hit = 0;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(rad), e -> e != player && e.isAlive())) {
                    e.hurtServer(level, level.damageSources().explosion(player, player), 12.0F * dmgMult);
                    Vec3 away = e.position().subtract(player.position());
                    if (away.lengthSqr() < 0.01) away = new Vec3(0, 1, 0);
                    Vec3 kb = away.normalize().scale(1.25);
                    e.setDeltaMovement(kb.x, 0.65, kb.z);
                    e.hurtMarked = true;
                    hit++;
                }
                level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6F, 0.95F);
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 0.5, player.getZ(), 2, 0.4, 0.2, 0.4, 0.0);
                player.setDeltaMovement(player.getDeltaMovement().x, 0.78, player.getDeltaMovement().z);
                player.fallDistance = 0.0F;
                player.hurtMarked = true;
                player.sendOverlayMessage(Component.literal("§c💥 KABOOM! TNT Blast hit §e" + hit + " §cenemies!"));
            }
        }

        if (!player.onGround()) {
            float prev = LAST_FALL_DIST.getOrDefault(player.getUUID(), 0.0F);
            LAST_FALL_DIST.put(player.getUUID(), Math.max(prev, (float) player.fallDistance));
        } else {
            float impactFall = LAST_FALL_DIST.getOrDefault(player.getUUID(), 0.0F);
            if (impactFall > 0.0F) {
                LAST_FALL_DIST.put(player.getUUID(), 0.0F);
                if (b == Blocks.SLIME_BLOCK && !player.isShiftKeyDown() && impactFall > 1.8F) {
                    double bounce = Math.min(1.25, 0.48 + impactFall * 0.075);
                    Vec3 v = player.getDeltaMovement();
                    player.setDeltaMovement(v.x * 1.12, bounce, v.z * 1.12);
                    player.fallDistance = 0.0F;
                    player.hurtMarked = true;
                    level.playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.9F, 1.0F);
                } else if (state.is(BlockTags.ANVIL) && impactFall >= 2.5F) {
                    float dmg = Mth.clamp(impactFall * 2.5F, 6.0F, 22.0F) * MobSkillExecutor.scaleDamageMult(data);
                    triggerAnvilSlam(player, level, dmg, 3.8 * MobSkillExecutor.scaleRangeMult(data));
                }
            }
        }

        if (isLightBlock(state) && ticks % 30 == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            if (b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE) {
                level.sendParticles(b == Blocks.SOUL_CAMPFIRE ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                        player.getX(), player.getY() + 0.55, player.getZ(), 2, 0.2, 0.15, 0.2, 0.01);
                for (Player ally : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(5.0), Player::isAlive)) {
                    if (ally.getHealth() < ally.getMaxHealth()) {
                        ally.heal(1.0F);
                        level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getEyeY(), ally.getZ(), 1, 0.2, 0.1, 0.2, 0.02);
                    }
                }
            }
        }

        if (b == Blocks.BEACON && ticks % 40 == 0) {
            for (Player ally : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(10.0), Player::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 65, 0, true, false, false));
                ally.addEffect(new MobEffectInstance(MobEffects.HASTE, 65, 0, true, false, false));
            }
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.05, player.getZ(), 2, 0.15, 0.2, 0.15, 0.02);
        }

        if (!player.isCreative() && !player.isSpectator() && isThornsOrHotBlock(state) && ticks % 16 == 0) {
            boolean hot = b == Blocks.MAGMA_BLOCK || b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(0.55),
                    ent -> ent != player && ent.isAlive() && !CompanionManager.isOwnedBy(ent, player.getUUID()))) {
                e.hurtServer(level, hot ? level.damageSources().hotFloor() : level.damageSources().cactus(), 2.0F);
                if (hot) e.igniteForSeconds(2.0F);
            }
        }
    }

    public static void onBlockDamagedByPlayer(ServerPlayer victim, MorphData data, DamageSource source) {
        if (victim == null || data == null || !data.isBlock() || source == null) return;
        if (!isThornsOrHotBlock(data.blockState())) return;
        if (source.getEntity() instanceof LivingEntity attacker && attacker != victim && attacker.isAlive()) {
            Block b = data.blockState().getBlock();
            boolean hot = b == Blocks.MAGMA_BLOCK || b == Blocks.CAMPFIRE || b == Blocks.SOUL_CAMPFIRE;
            attacker.hurtServer(victim.level(), hot ? victim.level().damageSources().inFire() : victim.level().damageSources().thorns(victim), 2.5F);
            if (hot) attacker.igniteForSeconds(3.0F);
        }
    }

    private static int triggerAnvilSlam(ServerPlayer player, ServerLevel level, float damage, double radius) {
        int hit = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                ent -> ent != player && ent.isAlive())) {
            e.hurtServer(level, level.damageSources().playerAttack(player), damage);
            e.setDeltaMovement(e.getDeltaMovement().x, 0.42, e.getDeltaMovement().z);
            e.hurtMarked = true;
            hit++;
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.3F, 0.85F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANVIL.defaultBlockState()),
                player.getX(), player.getY() + 0.2, player.getZ(), 24, 0.9, 0.2, 0.9, 0.15);
        return hit;
    }

    public static boolean triggerChameleonCamo(ServerPlayer player) {
        if (player == null) return false;
        ServerLevel level = player.level();
        net.minecraft.core.BlockPos feet = player.blockPosition();
        net.minecraft.core.BlockPos[] probes = {
                feet,
                feet.below(),
                feet.north(), feet.south(), feet.east(), feet.west()
        };
        BlockState match = null;
        for (net.minecraft.core.BlockPos p : probes) {
            BlockState st = level.getBlockState(p);
            if (!st.isAir() && st.getBlock() != Blocks.BEDROCK && st.getBlock() != Blocks.BARRIER) {
                match = st;
                break;
            }
        }
        if (match == null) {
            player.sendOverlayMessage(Component.literal("§7🦎 No terrain block nearby to blend into!"));
            return false;
        }
        MorphManager.morphIntoBlock(player, match, player.getYRot());
        if (!MorphManager.get(player.getUUID(), false).gridSnapped()) {
            MorphManager.toggleGridSnap(player, player.getYRot());
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, match),
                player.getX(), player.getY() + 0.5, player.getZ(), 20, 0.4, 0.4, 0.4, 0.08);
        player.sendOverlayMessage(Component.literal("§a🦎 Chameleon Camo: §f" + match.getBlock().getName().getString() + " §b[Blended!]"));
        return true;
    }
}
