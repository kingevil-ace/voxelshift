package com.darkhunter.voxelshift.morph;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MobSkillExecutor {

    public static float scaleDamageMult(MorphData data) {
        float s = data != null ? data.morphScale() : 1.0F;
        float scaled = s > 1.0F ? (float) Math.pow(s, 0.58) : (0.40F + 0.60F * s);
        float base = Mth.clamp(scaled, 0.40F, 12.0F);
        return base * MorphMasteryManager.getSkillDamageMultiplier(null, data);
    }

    public static float scaleRangeMult(MorphData data) {
        float s = data != null ? data.morphScale() : 1.0F;
        float scaled = s > 1.0F ? (float) Math.pow(s, 0.48) : (0.45F + 0.55F * s);
        return Mth.clamp(scaled, 0.45F, 8.0F);
    }

    public static float scaleLeapMult(MorphData data) {
        float s = data != null ? data.morphScale() : 1.0F;
        float scaled = s > 1.0F ? (float) Math.pow(s, 0.30) : (0.65F + 0.35F * s);
        return Mth.clamp(scaled, 0.65F, 3.20F);
    }

    public static float scalePitch(MorphData data) {
        float s = data != null ? data.morphScale() : 1.0F;
        float babyBoost = (data != null && data.isMob() && MobVariantRegistry.isBabyVariant(data.variantIndex())
                && MobVariantRegistry.canBeBaby(data.resolveEntityType())) ? 1.45F : 1.0F;
        return Mth.clamp((1.0F / (float) Math.pow(s, 0.32)) * babyBoost, 0.50F, 2.0F);
    }

    public static void executePrimary(ServerPlayer player, MorphData data) {

        if (data.hasPossessedHost()) {
            EntityType<?> hostType = data.resolvePossessedHostType();
            if (hostType != null) {
                MobProfile hp = MobProfileRegistry.get(hostType, player.level());
                if (hp.has(MobProfile.Trait.CHARGED_WEAPON_SKILL)) {
                    executeChargedPrimary(player, data, 0.45F);
                    return;
                }
                executePrimaryForType(player, data, hostType, hp.primarySkillName, hp.primaryCooldownTicks);
                return;
            }
        }
        if (data.isChimera()) {
            ChimeraSpec ch = data.resolveChimera();
            if (ch != null) {
                EntityType<?> zType = ch.resolvePrimarySkill();
                if (zType != null) {
                    MobProfile zp = MobProfileRegistry.get(zType, player.level());
                    if (zp.has(MobProfile.Trait.CHARGED_WEAPON_SKILL)) {
                        executeChargedPrimary(player, data, 0.45F);
                        return;
                    }
                    executePrimaryForType(player, data, zType, zp.primarySkillName, zp.primaryCooldownTicks);
                    return;
                }
            }
        }
        MorphPackRegistry.MorphPack pack = data.resolvePack();
        if (pack != null) {
            if (pack.chargedPrimary()) {
                executeChargedPrimary(player, data, 0.45F);
                return;
            }
            if (pack.riderEntity() != null) {
                executePrimaryForType(player, data, pack.riderEntity(), pack.primarySkillName(), pack.primaryCooldownTicks());
                return;
            }
        }
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return;
        MobProfile profile = MobProfileRegistry.get(type, player.level());
        if (profile.has(MobProfile.Trait.CHARGED_WEAPON_SKILL)) {
            executeChargedPrimary(player, data, 0.45F);
            return;
        }
        executePrimaryForType(player, data, type, profile.primarySkillName, profile.primaryCooldownTicks);
    }

    public static void executeChargedPrimary(ServerPlayer player, MorphData data, float rawCharge) {
        MorphPackRegistry.MorphPack pack = data.hasPossessedHost() ? null : data.resolvePack();
        EntityType<?> shooterType;
        if (data.hasPossessedHost()) {
            shooterType = data.resolvePossessedHostType();
        } else if (data.isChimera() && data.resolveChimera() != null) {
            shooterType = data.resolveChimera().resolvePrimarySkill();
        } else {
            shooterType = (pack != null && pack.riderEntity() != null) ? pack.riderEntity() : data.resolveEntityType();
        }
        if (shooterType == null) return;

        MobProfile profile = MobProfileRegistry.get(shooterType);
        String skillName = pack != null ? pack.primarySkillName() : profile.primarySkillName;
        int cdTicks = pack != null ? pack.primaryCooldownTicks() : profile.primaryCooldownTicks;

        if (data.primaryCooldownTicks() > 0) {
            float sec = data.primaryCooldownTicks() / 20.0F;
            player.sendOverlayMessage(Component.literal("§c⏳ " + skillName + " (" + String.format(Locale.US, "%.1fs", sec) + ")"));
            return;
        }

        int scaledCd = MorphOverdriveManager.applyOverdriveCooldown(
                player.getUUID(), MorphMasteryManager.applyCooldownReduction(player.getUUID(), data, cdTicks));
        float charge = Mth.clamp(rawCharge, 0.20F, 1.0F);
        float dm = scaleDamageMult(data);
        float lm = scaleLeapMult(data);
        float sp = scalePitch(data);
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        MorphManager.markCombatAggro(player);

        if (pack != null && pack.riderWeapon() == Items.IRON_SPEAR) {
            double lunge = (0.85 + charge * 1.15) * lm;
            player.setDeltaMovement(look.x * lunge, Math.max(0.24, (look.y * 0.6 + 0.22) * lm), look.z * lunge);
            player.hurtMarked = true;
            float dmg = 6.0F + charge * 9.0F;
            MobEffectInstance debuff = shooterType == EntityTypes.HUSK
                    ? new MobEffectInstance(MobEffects.HUNGER, 160, 1)
                    : null;
            castFrontCleave(player, level, eye, look, 4.8 + charge * 1.4, dmg, debuff,
                    charge >= 0.9F ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK);
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, (0.85F + charge * 0.35F) * sp);
            MorphManager.updateCooldowns(player, scaledCd, data.secondaryCooldownTicks());
            MorphMasteryManager.awardXp(player, data, 6);
            return;
        }

        if (shooterType == EntityTypes.SKELETON || shooterType == EntityTypes.STRAY
                || shooterType == EntityTypes.BOGGED || shooterType == EntityTypes.PARCHED
                || shooterType == EntityTypes.ILLUSIONER) {
            float speed = (1.25F + charge * 1.85F) * Mth.clamp(0.85F + 0.15F * data.morphScale(), 0.85F, 1.45F);
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
            arrow.setPos(eye.add(look.scale(0.6 * scaleRangeMult(data))));
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            arrow.setBaseDamage((2.0 + charge * 3.5) * dm);
            if (charge >= 0.90F) arrow.setCritArrow(true);
            applySpeciesArrowTip(arrow, shooterType);
            shootWithSmartAim90(player, level, arrow, look, speed, 0.0F);
            level.addFreshEntity(arrow);

            if (shooterType == EntityTypes.ILLUSIONER) {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 140, 0));
                LivingEntity aimed = findSmartAimTarget(player, level, 28.0 * scaleRangeMult(data));
                if (aimed != null) aimed.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 120, 0));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.PLAYERS, 1.0F, (0.85F + charge * 0.35F) * sp);
            MorphManager.updateCooldowns(player, scaledCd, data.secondaryCooldownTicks());
            MorphMasteryManager.awardXp(player, data, 6);
            return;
        }

        if (shooterType == EntityTypes.PILLAGER || shooterType == EntityTypes.PIGLIN) {
            int shots = (shooterType == EntityTypes.PILLAGER && charge >= 0.85F) ? (data.morphScale() >= 2.0F ? 5 : 3) : 1;
            float speed = (1.85F + charge * 1.35F) * Mth.clamp(0.85F + 0.15F * data.morphScale(), 0.85F, 1.45F);
            for (int i = 0; i < shots; i++) {
                float sideAngle = shots == 1 ? 0.0F : (i - (shots - 1) * 0.5F) * 0.085F;
                Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
                arrow.setPos(eye.add(look.scale(0.6 * scaleRangeMult(data))));
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                arrow.setBaseDamage((2.5 + charge * 3.5) * dm);
                if (charge >= 0.85F) arrow.setCritArrow(true);
                shootWithSmartAim90(player, level, arrow, look, speed, sideAngle);
                level.addFreshEntity(arrow);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, (0.9F + charge * 0.2F) * sp);
            MorphManager.updateCooldowns(player, scaledCd, data.secondaryCooldownTicks());
            MorphMasteryManager.awardXp(player, data, 6);
            return;
        }

        if (shooterType == EntityTypes.DROWNED) {
            float speed = (1.35F + charge * 1.45F) * Mth.clamp(0.85F + 0.15F * data.morphScale(), 0.85F, 1.45F);
            ThrownTrident trident = new ThrownTrident(level, player, new ItemStack(Items.TRIDENT));
            trident.setPos(eye.add(look.scale(0.6 * scaleRangeMult(data))));
            trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            trident.setBaseDamage((4.0 + charge * 5.0) * dm);
            if (charge >= 0.90F) trident.setCritArrow(true);
            shootWithSmartAim90(player, level, trident, look, speed, 0.0F);
            level.addFreshEntity(trident);
            level.playSound(null, player.blockPosition(), SoundEvents.DROWNED_SHOOT, SoundSource.PLAYERS, 1.0F, (0.9F + charge * 0.25F) * sp);
            MorphManager.updateCooldowns(player, scaledCd, data.secondaryCooldownTicks());
            MorphMasteryManager.awardXp(player, data, 6);
            return;
        }

        executePrimaryForType(player, data, shooterType, skillName, cdTicks);
    }

    public static void onPlayerAnyProjectileSpawned(ServerPlayer shooter, Projectile proj) {
        if (shooter == null || proj == null) return;
        if (proj instanceof AbstractArrow arrow) {
            onPlayerProjectileSpawned(shooter, arrow);
            if (arrow instanceof ThrownTrident) {
                MorphData data = MorphManager.get(shooter.getUUID(), false);
                EntityType<?> src = BoundWeaponManager.resolveRangedSource(data);
                if (src == EntityTypes.DROWNED) {
                    arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                    BoundWeaponManager.restoreBoundStackAfterUse(shooter, data, Items.TRIDENT);
                }
            }
            return;
        }
        if (proj.entityTags().contains("voxelshift_smart_aimed")) return;
        MorphData data = MorphManager.get(shooter.getUUID(), false);
        EntityType<?> src = BoundWeaponManager.resolveRangedSource(data);
        if (src == null) return;

        boolean isBoundThrow = false;
        double grav = 0.03;
        if (proj instanceof Snowball && src == EntityTypes.SNOW_GOLEM) {
            isBoundThrow = true;
            grav = 0.03;
            BoundWeaponManager.restoreBoundStackAfterUse(shooter, data, Items.SNOWBALL);
        } else if (proj instanceof ThrownEgg && src == EntityTypes.CHICKEN) {
            isBoundThrow = true;
            grav = 0.03;
            BoundWeaponManager.restoreBoundStackAfterUse(shooter, data, Items.EGG);
        } else if (proj instanceof net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion && src == EntityTypes.WITCH) {
            isBoundThrow = true;
            grav = 0.05;
            BoundWeaponManager.restoreBoundStackAfterUse(shooter, data, Items.SPLASH_POTION);
        } else if (proj instanceof WindCharge && src == EntityTypes.BREEZE) {
            isBoundThrow = true;
            grav = 0.0;
            BoundWeaponManager.restoreBoundStackAfterUse(shooter, data, Items.WIND_CHARGE);
        }
        if (isBoundThrow) {
            double speed = Math.max(1.0, proj.getDeltaMovement().length());
            shootWithSmartAim90(shooter, shooter.level(), proj, shooter.getLookAngle().normalize(), (float) speed, 0.0F, grav);
        }
    }

    public static void onPlayerProjectileSpawned(ServerPlayer shooter, AbstractArrow arrow) {
        if (shooter == null || arrow == null) return;

        if (arrow.entityTags().contains("voxelshift_smart_aimed")) return;

        MorphData data = MorphManager.get(shooter.getUUID(), false);
        if (!MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.INFINITE_AMMO)
                && !MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.CHARGED_WEAPON_SKILL)
                && !BoundWeaponManager.isBoundWeapon(shooter.getMainHandItem())) {
            return;
        }

        EntityType<?> shooterType = BoundWeaponManager.resolveRangedSource(data);
        if (arrow instanceof Arrow realArrow) {
            applySpeciesArrowTip(realArrow, shooterType);
        }
        if (MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.INFINITE_AMMO)
                && !(arrow instanceof ThrownTrident)) {
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }

        double speed = Math.max(1.2, arrow.getDeltaMovement().length());
        shootWithSmartAim90(shooter, shooter.level(), arrow, shooter.getLookAngle().normalize(), (float) speed, 0.0F);
    }

    private static void applySpeciesArrowTip(Arrow arrow, EntityType<?> shooterType) {
        if (shooterType == EntityTypes.STRAY) {
            arrow.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 1));
        } else if (shooterType == EntityTypes.BOGGED) {
            arrow.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
        } else if (shooterType == EntityTypes.PARCHED) {
            arrow.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
        }
    }

    public static boolean shootWithSmartAim90(
            ServerPlayer shooter,
            ServerLevel level,
            Projectile proj,
            Vec3 rawLook,
            float speed,
            float sideSpread
    ) {
        return shootWithSmartAim90(shooter, level, proj, rawLook, speed, sideSpread, 0.05);
    }

    public static boolean shootWithSmartAim90(
            ServerPlayer shooter,
            ServerLevel level,
            Projectile proj,
            Vec3 rawLook,
            float speed,
            float sideSpread,
            double gravity
    ) {
        proj.addTag("voxelshift_smart_aimed");
        Vec3 dir = rawLook;
        if (Math.abs(sideSpread) > 1e-4F) {
            Vec3 side = rawLook.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() > 1e-4) {
                dir = rawLook.add(side.normalize().scale(sideSpread)).normalize();
            }
        }

        LivingEntity target = Math.abs(sideSpread) < 0.01F ? findSmartAimTarget(shooter, level, 36.0) : null;
        if (target != null && level.getRandom().nextFloat() < 0.90F) {
            Vec3 origin = proj.position();
            Vec3 center = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ());
            double dist = origin.distanceTo(center);
            double flightTicks = dist / Math.max(0.6, speed);
            Vec3 leadPos = center.add(target.getDeltaMovement().scale(Math.min(flightTicks, 18.0) * 0.85));
            double gravityDrop = 0.5 * gravity * flightTicks * flightTicks * 0.92;
            Vec3 aim = leadPos.add(0.0, gravityDrop, 0.0).subtract(origin).normalize();
            proj.shoot(aim.x, aim.y, aim.z, speed, 0.12F);
            proj.addTag("voxelshift_aim_locked");
            return true;
        }

        proj.shoot(dir.x, dir.y, dir.z, speed, target != null ? 2.4F : 0.45F);
        return false;
    }

    public static LivingEntity findSmartAimTarget(ServerPlayer player, ServerLevel level, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        double minCos = Math.cos(Math.toRadians(18.0));
        AABB search = player.getBoundingBox().expandTowards(look.scale(range)).inflate(8.0);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, search,
                en -> en != player && en.isAlive() && !en.isSpectator()
                        && !CompanionManager.isOwnedBy(en, player.getUUID()))) {
            Vec3 toTarget = new Vec3(e.getX(), e.getY() + e.getBbHeight() * 0.55, e.getZ()).subtract(eye);
            double dist = toTarget.length();
            if (dist < 0.5 || dist > range) continue;
            double dot = toTarget.scale(1.0 / dist).dot(look);
            if (dot < minCos) continue;
            if (!player.hasLineOfSight(e)) continue;
            double anglePenalty = (1.0 - dot) * 40.0;
            double score = anglePenalty + dist * 0.05;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    private static void executePrimaryForType(ServerPlayer player, MorphData data, EntityType<?> type, String skillName, int primaryCd) {
        if (type == null) return;
        if (data.primaryCooldownTicks() > 0) {
            float sec = data.primaryCooldownTicks() / 20.0F;
            player.sendOverlayMessage(Component.literal("§c⏳ " + skillName + " (" + String.format(Locale.US, "%.1fs", sec) + ")"));
            return;
        }

        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        float rm = scaleRangeMult(data);
        float lm = scaleLeapMult(data);
        float sp = scalePitch(data);
        MorphManager.markCombatAggro(player);

        if (type == EntityTypes.WARDEN) {
            castWardenSonicBoom(player, level, eye, look);
        } else if (type == EntityTypes.ENDER_DRAGON) {
            int balls = data.morphScale() >= 4.0F ? 3 : 1;
            for (int i = 0; i < balls; i++) {
                float off = (i - (balls - 1) * 0.5F) * 0.14F;
                Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(off);
                Vec3 dir = look.add(side).normalize();
                DragonFireball fb = new DragonFireball(level, player, dir.scale(1.4 * Mth.clamp(lm, 0.9F, 1.8F)));
                fb.setPos(eye.add(dir.scale(1.5 * rm)));
                level.addFreshEntity(fb);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.WITHER) {
            int skulls = data.morphScale() >= 4.0F ? 7 : (data.morphScale() >= 2.0F ? 5 : 3);
            for (int i = 0; i < skulls; i++) {
                float off = (i - (skulls - 1) * 0.5F) * 0.08F;
                Vec3 dir = look.add(off, 0, off).normalize();
                WitherSkull skull = new WitherSkull(level, player, dir.scale(1.3));
                skull.setPos(eye.add(look.scale(1.2 * rm)).add(0, (i == skulls / 2 ? 0.2 : -0.05), 0));
                skull.setDangerous(data.morphScale() >= 3.0F && i == skulls / 2);
                level.addFreshEntity(skull);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.ELDER_GUARDIAN || type == EntityTypes.GUARDIAN) {
            castGuardianLaser(player, level, eye, look, type == EntityTypes.ELDER_GUARDIAN ? 12.0F : 7.5F);
        }

        else if (type == EntityTypes.CREEPER) {
            float basePower = data.specialToggle() ? 6.0F : 3.2F;
            float power = Mth.clamp(basePower * rm, 1.4F, 14.0F);
            level.playSound(null, player.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.PLAYERS, 1.0F, 0.8F * sp);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12, 4, true, false, false));
            level.explode(player, player.getX(), player.getY() + 0.5 * MorphData.clampPhysicalScale(data.morphScale()), player.getZ(), power, Level.ExplosionInteraction.MOB);
        } else if (type == EntityTypes.ENDERMAN) {
            castEnderBlink(player, level, eye, look, 32.0);
        } else if (type == EntityTypes.BLAZE) {
            int half = data.morphScale() >= 4.0F ? 3 : (data.morphScale() >= 2.0F ? 2 : 1);
            for (int i = -half; i <= half; i++) {
                Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(i * 0.14);
                Vec3 dir = look.add(side).normalize();
                SmallFireball sf = new SmallFireball(level, player, dir.scale(1.2));
                sf.setPos(eye.add(dir.scale(0.9 * rm)));
                level.addFreshEntity(sf);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9F, sp);
        } else if (type == EntityTypes.GHAST) {
            int blastPow = Mth.clamp(Math.round(2.2F * rm), 1, 10);
            LargeFireball lf = new LargeFireball(level, player, look.scale(1.15), blastPow);
            lf.setPos(eye.add(look.scale(1.8 * rm)));
            level.addFreshEntity(lf);
            level.playSound(null, player.blockPosition(), SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1.1F, sp);
        } else if (type == EntityTypes.HAPPY_GHAST) {
            AABB box = player.getBoundingBox().inflate(10.0 * rm);
            for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                ally.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0));
                ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            }
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1.5 * MorphData.clampPhysicalScale(data.morphScale()), player.getZ(), Math.min(120, Math.round(35 * rm)), 2.5 * rm, 1.5 * rm, 2.5 * rm, 0.04);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F * sp);
        } else if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.BOGGED || type == EntityTypes.PARCHED) {
            fireMobArrow(player, level, eye, look, type);
        } else if (type == EntityTypes.WITHER_SKELETON) {
            castFrontCleave(player, level, eye, look, 4.8 * rm, 10.0F * scaleDamageMult(data), new MobEffectInstance(MobEffects.WITHER, 160, 1), ParticleTypes.SMOKE);
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SKELETON_HURT, SoundSource.PLAYERS, 1.0F, 0.7F * sp);
        } else if (type == EntityTypes.BREEZE) {
            int count = data.morphScale() >= 3.0F ? 3 : 1;
            for (int i = 0; i < count; i++) {
                float off = (i - (count - 1) * 0.5F) * 0.14F;
                WindCharge wc = new WindCharge(player, level, eye.x + look.x * 0.7 * rm, eye.y + look.y * 0.7 * rm, eye.z + look.z * 0.7 * rm);
                shootWithSmartAim90(player, level, wc, look, 1.65F * Math.min(2.0F, lm), off, 0.0);
                level.addFreshEntity(wc);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.CREAKING) {
            AABB box = player.getBoundingBox().inflate(8.0 * rm);
            float dmg = 5.0F * scaleDamageMult(data);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 3));
                e.hurtServer(level, level.damageSources().mobAttack(player), dmg);
                level.sendParticles(ParticleTypes.PALE_OAK_LEAVES, e.getX(), e.getY() + 1.0, e.getZ(), 14, 0.4, 0.6, 0.4, 0.05);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.CREAKING_ATTACK, SoundSource.PLAYERS, 1.0F, 0.9F * sp);
        } else if (type == EntityTypes.EVOKER) {
            castEvokerFangLine(player, level, look);
        } else if (type == EntityTypes.ILLUSIONER) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0));
            fireMobArrow(player, level, eye, look, EntityTypes.SKELETON);
            LivingEntity aimed = findAimedEntity(player, level, 24.0);
            if (aimed != null) {
                aimed.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 140, 0));
            }
            level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 30, 0.6, 0.9, 0.6, 0.2);
            level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.PILLAGER || type == EntityTypes.PIGLIN) {
            int shots = type == EntityTypes.PILLAGER ? 3 : 1;
            for (int i = 0; i < shots; i++) {
                float spread = shots == 1 ? 0.0F : (i - 1) * 0.09F;
                Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(spread);
                Vec3 dir = look.add(side).normalize();
                Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
                arrow.setPos(eye.add(dir.scale(0.6)));
                arrow.shoot(dir.x, dir.y, dir.z, 2.8F, 0.4F);
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                level.addFreshEntity(arrow);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.VINDICATOR || type == EntityTypes.PIGLIN_BRUTE) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 80, 1));
            player.setDeltaMovement(look.scale(1.05).add(0, 0.22, 0));
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 4.2, 11.0F, null, ParticleTypes.CRIT);
            level.playSound(null, player.blockPosition(), SoundEvents.VINDICATOR_CELEBRATE, SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityTypes.RAVAGER) {
            castShockwave(player, level, 6.5, 10.0F, 1.6, 0.65, ParticleTypes.CLOUD);
            level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.3F, 1.0F);
        } else if (type == EntityTypes.WITCH) {
            ItemStack potStack = net.minecraft.world.item.alchemy.PotionContents.createItemStack(
                    Items.SPLASH_POTION,
                    level.getRandom().nextBoolean() ? net.minecraft.world.item.alchemy.Potions.HARMING : net.minecraft.world.item.alchemy.Potions.POISON);
            var pot = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion(level, player, potStack);
            pot.setPos(eye.add(look.scale(0.6)));
            shootWithSmartAim90(player, level, pot, look, 0.95F, 0.0F, 0.05);
            level.addFreshEntity(pot);
            level.playSound(null, player.blockPosition(), SoundEvents.WITCH_THROW, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.SHULKER) {
            LivingEntity target = findAimedEntity(player, level, 28.0);
            if (target == null) {
                target = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(20.0),
                        e -> e != player && e.isAlive()).stream()
                        .min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
            }
            if (target != null) {
                ShulkerBullet bullet = new ShulkerBullet(level, player, target, Direction.Axis.Y);
                bullet.setPos(eye.add(look.scale(0.8)));
                level.addFreshEntity(bullet);
                level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
            } else {
                player.sendOverlayMessage(Component.literal("§dNo target in range for Shulker Bullet"));
                return;
            }
        } else if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) {
            Vec3 impact = raycastPoint(player, level, 14.0);
            AABB webBox = new AABB(impact.x - 2.6, impact.y - 1.5, impact.z - 2.6, impact.x + 2.6, impact.y + 2.5, impact.z + 2.6);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, webBox, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 4));
                if (type == EntityTypes.CAVE_SPIDER) {
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1));
                }
                e.hurtServer(level, level.damageSources().mobAttack(player), 4.0F);
            }
            level.sendParticles(ParticleTypes.ITEM_COBWEB, impact.x, impact.y + 0.5, impact.z, 24, 1.2, 0.7, 1.2, 0.02);
            level.playSound(null, player.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.3F);
        } else if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE) {
            player.setDeltaMovement(look.x * 1.15, 0.85, look.z * 1.15);
            player.hurtMarked = true;
            castShockwave(player, level, 4.5, type == EntityTypes.MAGMA_CUBE ? 8.0F : 5.5F, 1.0, 0.45,
                    type == EntityTypes.MAGMA_CUBE ? ParticleTypes.FLAME : ParticleTypes.ITEM_SLIME);
            if (type == EntityTypes.MAGMA_CUBE) {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(4.5), en -> en != player)) {
                    e.igniteForSeconds(5.0F);
                }
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 0.85F);
        } else if (type == EntityTypes.SULFUR_CUBE) {
            castShockwave(player, level, 5.5, 9.5F, 1.45, 0.55, ParticleTypes.EXPLOSION);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.9F, 1.2F);
        } else if (type == EntityTypes.PHANTOM) {
            player.setDeltaMovement(look.scale(1.65));
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 4.2, 8.0F, null, ParticleTypes.SWEEP_ATTACK);
            level.playSound(null, player.blockPosition(), SoundEvents.PHANTOM_SWOOP, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.VEX) {
            Vec3 dest = player.position().add(look.scale(4.5));
            BlockPos destPos = BlockPos.containing(dest);
            if (!level.getBlockState(destPos).isSolidRender() || !level.getBlockState(destPos.above()).isSolidRender()) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 0.5, player.getZ(), 18, 0.3, 0.4, 0.3, 0.05);
                player.teleportTo(dest.x, dest.y, dest.z);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, dest.x, dest.y + 0.5, dest.z, 18, 0.3, 0.4, 0.3, 0.05);
                level.playSound(null, destPos, SoundEvents.VEX_CHARGE, SoundSource.PLAYERS, 0.9F, 1.2F);
            } else {
                player.setDeltaMovement(look.scale(1.35));
                player.hurtMarked = true;
                level.playSound(null, player.blockPosition(), SoundEvents.VEX_CHARGE, SoundSource.PLAYERS, 0.9F, 1.2F);
            }
        } else if (type == EntityTypes.DROWNED) {
            ThrownTrident trident = new ThrownTrident(level, player, new ItemStack(Items.TRIDENT));
            trident.setPos(eye.add(look.scale(0.6)));
            trident.shoot(look.x, look.y, look.z, 2.5F, 0.5F);
            trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            level.addFreshEntity(trident);
            level.playSound(null, player.blockPosition(), SoundEvents.DROWNED_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.ZOMBIE || type == EntityTypes.ZOMBIE_VILLAGER || type == EntityTypes.ZOMBIFIED_PIGLIN) {
            player.setDeltaMovement(look.scale(0.95).add(0, 0.28, 0));
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 80, 0));
            int hits = castFrontCleave(player, level, eye, look, 3.6, 7.0F, null, ParticleTypes.CRIT);
            if (hits > 0) player.heal(2.5F * hits);
            level.playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityTypes.HUSK || type == EntityTypes.CAMEL_HUSK) {
            player.setDeltaMovement(look.scale(1.25).add(0, 0.32, 0));
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 4.5, 6.5F, new MobEffectInstance(MobEffects.HUNGER, 180, 2), ParticleTypes.CLOUD);
            level.playSound(null, player.blockPosition(), SoundEvents.HUSK_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityTypes.HOGLIN || type == EntityTypes.ZOGLIN) {
            player.setDeltaMovement(look.x * 1.35, 0.28, look.z * 1.35);
            player.hurtMarked = true;
            castShockwave(player, level, 4.2, 8.5F, 1.3, 0.72, ParticleTypes.CRIT);
            level.playSound(null, player.blockPosition(), SoundEvents.HOGLIN_ATTACK, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.SILVERFISH) {
            castSilverfishBurrowOrEmerge(player, data, level, eye, look);
        } else if (type == EntityTypes.ENDERMITE) {
            player.setDeltaMovement(look.scale(1.15).add(0, 0.25, 0));
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 50, 1));
            level.sendParticles(ParticleTypes.PORTAL,
                    player.getX(), player.getY() + 0.3, player.getZ(), 18, 0.3, 0.2, 0.3, 0.08);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMITE_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.3F);
        } else if (type == EntityTypes.GIANT) {
            castShockwave(player, level, 10.0, 16.0F, 2.0, 0.85, ParticleTypes.EXPLOSION);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.55F);
        }

        else if (type == EntityTypes.IRON_GOLEM) {
            castShockwave(player, level, 5.5, 14.0F, 1.2, 0.95, ParticleTypes.CRIT);
            level.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.1F, 0.85F);
        } else if (type == EntityTypes.SNOW_GOLEM) {
            for (int i = -1; i <= 1; i++) {
                Snowball sb = new Snowball(level, player, new ItemStack(Items.SNOWBALL));
                sb.setPos(eye.add(look.scale(0.6)));
                shootWithSmartAim90(player, level, sb, look, 1.85F, i * 0.06F, 0.03);
                level.addFreshEntity(sb);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.COPPER_GOLEM) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
            AABB box = player.getBoundingBox().inflate(6.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.hurtServer(level, level.damageSources().lightningBolt(), 7.0F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, e.getX(), e.getY() + 1.0, e.getZ(), 18, 0.4, 0.6, 0.4, 0.1);
            }
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.8, player.getZ(), 25, 1.2, 0.8, 1.2, 0.15);
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.65F, 1.6F);
        } else if (type == EntityTypes.ALLAY) {
            AABB box = player.getBoundingBox().inflate(16.0);
            int pulled = 0;
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
                item.teleportTo(player.getX(), player.getY() + 0.4, player.getZ());
                pulled++;
            }
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 1.0, player.getZ(), 16, 1.0, 0.6, 1.0, 0.5);
            level.playSound(null, player.blockPosition(), SoundEvents.ALLAY_ITEM_GIVEN, SoundSource.PLAYERS, 1.0F, 1.2F);
            player.sendOverlayMessage(Component.literal("§b♪ Swept " + pulled + " nearby items!"));
        } else if (type == EntityTypes.ARMADILLO) {
            player.setDeltaMovement(look.x * 1.25, 0.30, look.z * 1.25);
            player.hurtMarked = true;
            castShockwave(player, level, 3.4, 4.5F, 1.1, 0.35, ParticleTypes.CRIT);
            level.playSound(null, player.blockPosition(), SoundEvents.ARMADILLO_ROLL, SoundSource.PLAYERS, 0.9F, 1.1F);
        } else if (type == EntityTypes.BAT) {
            AABB box = player.getBoundingBox().inflate(30.0);
            int found = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                found++;
            }
            level.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getY() + 0.5, player.getZ(), 1, 0, 0, 0, 0);
            level.playSound(null, player.blockPosition(), SoundEvents.BAT_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.4F);
            player.sendOverlayMessage(Component.literal("§bEcholocation detected " + found + " creatures"));
        } else if (type == EntityTypes.BEE) {
            player.setDeltaMovement(look.scale(1.25));
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 3.4, 5.5F, new MobEffectInstance(MobEffects.POISON, 140, 1), ParticleTypes.FALLING_NECTAR);
            level.playSound(null, player.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.CAMEL) {
            player.setDeltaMovement(look.x * 1.95 * lm, 0.52 * lm, look.z * 1.95 * lm);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.CAMEL_DASH, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.CAT || type == EntityTypes.OCELOT) {
            player.setDeltaMovement(look.x * 1.25 * lm, 0.45 * lm, look.z * 1.25 * lm);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.CAT_HISS_BABY.value(), SoundSource.PLAYERS, 1.0F, 0.75F * sp);
        } else if (type == EntityTypes.CHICKEN) {
            ThrownEgg egg = new ThrownEgg(level, player, new ItemStack(Items.EGG));
            egg.setPos(eye.add(look.scale(0.5)));
            shootWithSmartAim90(player, level, egg, look, 1.8F, 0.0F, 0.03);
            level.addFreshEntity(egg);
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, Math.max(v.y, 0.48), v.z);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (type == EntityTypes.COW || type == EntityTypes.MOOSHROOM) {
            player.setDeltaMovement(look.x * 1.2, 0.25, look.z * 1.2);
            player.hurtMarked = true;
            castShockwave(player, level, 3.6, 5.0F, 1.1, 0.35, ParticleTypes.CLOUD);
            level.playSound(null, player.blockPosition(), SoundEvents.COW_MILK, SoundSource.PLAYERS, 1.0F, 0.85F);
        } else if (type == EntityTypes.FOX) {
            player.setDeltaMovement(look.x * 1.35, 0.62, look.z * 1.35);
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 3.5, 5.0F, null, ParticleTypes.SNOWFLAKE);
            level.playSound(null, player.blockPosition(), SoundEvents.FOX_AGGRO, SoundSource.PLAYERS, 0.9F, 1.1F);
        } else if (type == EntityTypes.FROG) {
            LivingEntity aimed = findAimedEntity(player, level, 10.0 * rm);
            if (aimed != null) {
                Vec3 pull = player.position().subtract(aimed.position()).normalize().scale(1.25 * lm);
                aimed.setDeltaMovement(pull.x, 0.38 * lm, pull.z);
                aimed.hurtMarked = true;
                aimed.hurtServer(level, level.damageSources().mobAttack(player), 4.0F * scaleDamageMult(data));
            }
            player.setDeltaMovement(look.x * 0.95 * lm, 0.78 * lm, look.z * 0.95 * lm);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.FROG_TONGUE, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.GOAT) {
            player.setDeltaMovement(look.x * 1.55, 0.38, look.z * 1.55);
            player.hurtMarked = true;
            castShockwave(player, level, 4.2, 7.0F, 1.85, 0.65, ParticleTypes.CLOUD);
            level.playSound(null, player.blockPosition(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.PLAYERS, 1.1F, 1.0F);
        } else if (type == EntityTypes.HORSE || type == EntityTypes.DONKEY || type == EntityTypes.MULE
                || type == EntityTypes.SKELETON_HORSE || type == EntityTypes.ZOMBIE_HORSE) {
            player.setDeltaMovement(look.x * 1.5, 0.68, look.z * 1.5);
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 70, 1));
            castShockwave(player, level, 3.6, 5.5F, 1.1, 0.4, ParticleTypes.CLOUD);
            level.playSound(null, player.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA) {
            LlamaSpit spit = new LlamaSpit(EntityTypes.LLAMA_SPIT, level);
            spit.setOwner(player);
            spit.setPos(eye.add(look.scale(0.6)));
            shootWithSmartAim90(player, level, spit, look, 1.6F, 0.0F, 0.06);
            level.addFreshEntity(spit);
            level.playSound(null, player.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1.0F, sp);
        } else if (type == EntityTypes.PANDA) {
            player.setDeltaMovement(look.x * 1.3, 0.35, look.z * 1.3);
            player.hurtMarked = true;
            castShockwave(player, level, 4.0, 6.5F, 1.15, 0.45, ParticleTypes.HAPPY_VILLAGER);
            level.playSound(null, player.blockPosition(), SoundEvents.PANDA_SNEEZE, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.PARROT) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x + look.x * 0.5, 0.65, v.z + look.z * 0.5);
            player.hurtMarked = true;
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 0.8, player.getZ(), 12, 0.6, 0.5, 0.6, 0.5);
            level.playSound(null, player.blockPosition(), SoundEvents.PARROT_IMITATE_CREEPER, SoundSource.PLAYERS, 1.0F, 1.2F);
        } else if (type == EntityTypes.PIG) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
            player.setDeltaMovement(look.x * 1.15, 0.25, look.z * 1.15);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.PIG_AMBIENT_BABY.value(), SoundSource.PLAYERS, 1.0F, 0.72F);
        } else if (type == EntityTypes.POLAR_BEAR) {
            castFrontCleave(player, level, eye, look, 4.2, 9.5F, new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), ParticleTypes.SNOWFLAKE);
            level.playSound(null, player.blockPosition(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.PLAYERS, 1.0F, 0.9F);
        } else if (type == EntityTypes.RABBIT) {
            player.setDeltaMovement(look.x * 1.35, 0.72, look.z * 1.35);
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 1));
            level.playSound(null, player.blockPosition(), SoundEvents.RABBIT_JUMP, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (type == EntityTypes.SHEEP) {
            BlockPos below = player.blockPosition().below();
            if (level.getBlockState(below).is(Blocks.GRASS_BLOCK)) {
                level.setBlockAndUpdate(below, Blocks.DIRT.defaultBlockState());
                player.heal(4.0F);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.6, player.getZ(), 10, 0.4, 0.4, 0.4, 0.05);
            } else {
                player.heal(2.0F);
            }
            player.setDeltaMovement(look.x * 0.6, 0.55, look.z * 0.6);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.SHEEP_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.SNIFFER) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.5, player.getZ(), 16, 1.0, 0.4, 1.0, 0.05);
            AABB box = player.getBoundingBox().inflate(24.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
            }
            if (level.getBlockState(player.blockPosition().below()).is(Blocks.GRASS_BLOCK) && level.getRandom().nextFloat() < 0.45F) {
                ItemStack seed = level.getRandom().nextBoolean() ? new ItemStack(Items.TORCHFLOWER_SEEDS) : new ItemStack(Items.PITCHER_POD);
                player.getInventory().add(seed);
                player.sendOverlayMessage(Component.literal("§aSniffer unearthed " + seed.getHoverName().getString() + "!"));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SNIFFER_SNIFFING, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.STRIDER) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 2));
            player.setDeltaMovement(look.x * 1.35, 0.3, look.z * 1.35);
            player.hurtMarked = true;
            level.sendParticles(ParticleTypes.LAVA, player.getX(), player.getY() + 0.4, player.getZ(), 14, 0.5, 0.2, 0.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.STRIDER_HAPPY, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.VILLAGER) {
            if (!MorphTradingManager.tryOpenVillagerTrade(player, player)) {
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.6, 0.8, 0.6, 0.05);
                level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        } else if (type == EntityTypes.WANDERING_TRADER) {
            if (player.isShiftKeyDown()) {
                MorphTradingManager.tryOpenVillagerTrade(player, player);
            } else {
                player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0));
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1));
                level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.4, 0.7, 0.4, 0.05);
                level.playSound(null, player.blockPosition(), SoundEvents.WANDERING_TRADER_DRINK_POTION, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        } else if (type == EntityTypes.WOLF) {
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 100, 0));
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1));
            player.setDeltaMovement(look.x * 1.25, 0.32, look.z * 1.25);
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 3.6, 7.0F, null, ParticleTypes.CRIT);
            level.playSound(null, player.blockPosition(), SoundEvents.WOLF_GROWL_BABY.value(), SoundSource.PLAYERS, 1.0F, 0.72F);
        }

        else if (type == EntityTypes.AXOLOTL) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2));
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 1));
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 0.6, player.getZ(), 10, 0.5, 0.4, 0.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.AXOLOTL_IDLE_WATER, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (type == EntityTypes.DOLPHIN || type == EntityTypes.NAUTILUS || type == EntityTypes.ZOMBIE_NAUTILUS) {
            player.setDeltaMovement(look.scale(player.isInWater() ? 1.85 : 1.05).add(0, player.isInWater() ? 0.15 : 0.42, 0));
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 100, 1));
            level.sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getY() + 0.5, player.getZ(), 24, 0.5, 0.4, 0.5, 0.1);
            level.playSound(null, player.blockPosition(), SoundEvents.DOLPHIN_SPLASH, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (type == EntityTypes.TURTLE) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 120, 3));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
            level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0F, 0.75F);
        } else if (type == EntityTypes.SQUID || type == EntityTypes.GLOW_SQUID) {
            castInkEscape(player, level, type == EntityTypes.GLOW_SQUID, look);
        } else if (type == EntityTypes.PUFFERFISH) {

            MorphManager.updateVariantOrToggle(player, data.withVariant(2), "§e🐡 Pufferfish Inflated! (Giant Spiky Burst)");
            MobTraitEngine.markPufferBurst(player.getUUID(), level.getGameTime() + 80L);
            castShockwave(player, level, 4.4, 5.5F, 1.25, 0.38, ParticleTypes.BUBBLE);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(4.4),
                    en -> en != player && !CompanionManager.isOwnedBy(en, player.getUUID()))) {
                e.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 2));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.PLAYERS, 1.05F, 1.0F);
        } else if (type == EntityTypes.COD || type == EntityTypes.SALMON || type == EntityTypes.TROPICAL_FISH || type == EntityTypes.TADPOLE) {
            player.setDeltaMovement(look.scale(player.isInWater() ? 1.45 : 0.75).add(0, 0.42, 0));
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.COD_FLOP, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (!MobProfileRegistry.hasExplicitVanillaProfile(type)) {

            ModCompatEngine.executeModdedSkill(player, type, false);
        } else {
            player.setDeltaMovement(look.scale(0.85).add(0, 0.32, 0));
            player.hurtMarked = true;
            castShockwave(player, level, 3.8, 5.0F, 0.9, 0.35, ParticleTypes.END_ROD);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.1F);
        }

        int finalCd = primaryCd > 0 ? MorphOverdriveManager.applyOverdriveCooldown(
                player.getUUID(), MorphMasteryManager.applyCooldownReduction(player.getUUID(), data, primaryCd)) : 0;
        MorphManager.updateCooldowns(player, finalCd, data.secondaryCooldownTicks());
        if (primaryCd > 0) {
            MorphMasteryManager.awardXp(player, data, 6);
            MorphOverdriveManager.addCharge(player, 14);
        }
    }

    public static void executeSecondary(ServerPlayer player, MorphData data) {

        if (!data.hasPossessedHost()) {

            if (data.isChimera()) {
                ChimeraSpec ch = data.resolveChimera();
                if (ch != null) {
                    EntityType<?> xType = ch.resolveSecondarySkill();
                    if (xType != null) {
                        MobProfile xp = MobProfileRegistry.get(xType, player.level());
                        boolean useDonorPrimary = ch.hasCustomSecondary() || xp.secondarySkillName.isEmpty();
                        if (useDonorPrimary) {
                            if (data.secondaryCooldownTicks() > 0) {
                                float sec = data.secondaryCooldownTicks() / 20.0F;
                                player.sendOverlayMessage(Component.literal("§c⏳ " + xp.primarySkillName + " (" + String.format(Locale.US, "%.1fs", sec) + ")"));
                                return;
                            }
                            int savedPrimaryCd = data.primaryCooldownTicks();
                            MorphData shim = data.withCooldowns(0, data.secondaryCooldownTicks());
                            if (xp.has(MobProfile.Trait.CHARGED_WEAPON_SKILL)) {
                                executeChargedPrimary(player, shim, 0.85F);
                            } else {
                                executePrimaryForType(player, shim, xType, xp.primarySkillName, 0);
                            }
                            MorphManager.updateCooldowns(player, savedPrimaryCd, Math.max(15, xp.primaryCooldownTicks));
                            return;
                        }
                    }
                }
            }

            MorphPackRegistry.MorphPack pack = data.resolvePack();
            if (pack != null) {
                if (data.secondaryCooldownTicks() > 0) {
                    float sec = data.secondaryCooldownTicks() / 20.0F;
                    player.sendOverlayMessage(Component.literal("§c⏳ " + pack.secondarySkillName() + " (" + String.format(Locale.US, "%.1fs", sec) + ")"));
                    return;
                }
                if ("wandering_trader_caravan".equals(pack.id())) {
                    int fired = CompanionManager.commandCaravanSpit(player);
                    if (fired == 0) {
                        player.sendOverlayMessage(Component.literal("§eNo Caravan Llamas nearby!"));
                    } else {
                        player.sendOverlayMessage(Component.literal("§e🦙 Caravan Spit Volley (" + fired + " Llamas)!"));
                    }
                    MorphManager.updateCooldowns(player, data.primaryCooldownTicks(), pack.secondaryCooldownTicks());
                    return;
                }
                if (pack.isMountedDuo()) {

                    int savedPrimaryCd = data.primaryCooldownTicks();
                    MorphData mountShim = data.withCooldowns(0, data.secondaryCooldownTicks());
                    executePrimaryForType(player, mountShim, pack.baseEntity(), pack.secondarySkillName(), 0);
                    MorphManager.updateCooldowns(player, savedPrimaryCd, pack.secondaryCooldownTicks());
                    return;
                }
            }
        }

        EntityType<?> type = data.resolveGameplayEntityType();
        if (type == null) return;
        MobProfile profile = MobProfileRegistry.get(type, player.level());
        if (profile.secondarySkillName.isEmpty()) return;

        if (data.secondaryCooldownTicks() > 0) {
            float sec = data.secondaryCooldownTicks() / 20.0F;
            player.sendOverlayMessage(Component.literal("§c⏳ " + profile.secondarySkillName + " (" + String.format(Locale.US, "%.1fs", sec) + ")"));
            return;
        }

        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        if (type == EntityTypes.CREEPER) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 70, 1));
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 35, 0));
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.6, player.getZ(), 14, 0.4, 0.5, 0.4, 0.03);
            level.playSound(null, player.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.PLAYERS, 0.55F, 1.4F);
        } else if (type == EntityTypes.ARMADILLO) {
            boolean curled = !data.specialToggle();
            MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(curled),
                    curled ? "§6Armadillo Shell Curled (+Armor & Projectile Immunity)" : "§eArmadillo Uncurled");
            level.playSound(null, player.blockPosition(), SoundEvents.ARMADILLO_ROLL, SoundSource.PLAYERS, 0.9F, curled ? 0.9F : 1.2F);
        } else if (type == EntityTypes.SHULKER) {
            boolean closed = !data.specialToggle();
            MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(closed),
                    closed ? "§dArmored Shulker Shell Closed" : "§dShulker Shell Opened");
            level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_CLOSE, SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityTypes.CREAKING) {
            boolean statue = !data.specialToggle();
            MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(statue),
                    statue ? "§7Heartlink Statue Mode Active (Ultra Resist)" : "§7Heartlink Statue Released");
            level.playSound(null, player.blockPosition(), SoundEvents.CREAKING_FREEZE, SoundSource.PLAYERS, 0.9F, 0.95F);
        } else if (type == EntityTypes.HAPPY_GHAST) {
            boolean hover = !data.specialToggle();
            MorphManager.updateVariantOrToggle(player, data.withSpecialToggle(hover),
                    hover ? "§bSky Hover Lock Enabled" : "§7Sky Hover Lock Released");
        } else if (type == EntityTypes.WARDEN) {
            AABB box = player.getBoundingBox().inflate(28.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 180, 0));
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
            }
            level.sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY() + 1.4, player.getZ(), 45, 2.5, 1.5, 2.5, 0.08);
            level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 1.3F, 0.9F);
        } else if (type == EntityTypes.ENDER_DRAGON) {
            castShockwave(player, level, 9.0, 12.0F, 2.2, 1.1, PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F));
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 1.4F, 0.9F);
        } else if (type == EntityTypes.WITHER) {
            WitherSkull blueSkull = new WitherSkull(level, player, look.scale(1.2));
            blueSkull.setPos(eye.add(look.scale(1.4)));
            blueSkull.setDangerous(true);
            level.addFreshEntity(blueSkull);
            int hits = castShockwave(player, level, 7.5, 9.0F, 1.4, 0.5, ParticleTypes.SMOKE);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(7.5), en -> en != player)) {
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 1));
            }
            if (hits > 0) player.heal(4.0F * hits);
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.1F, 0.7F);
        } else if (type == EntityTypes.ELDER_GUARDIAN) {
            AABB box = player.getBoundingBox().inflate(24.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 400, 2));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 1.2F, 1.0F);
        } else if (type == EntityTypes.BLAZE) {
            castShockwave(player, level, 5.5, 6.5F, 1.2, 0.4, ParticleTypes.FLAME);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(5.5), en -> en != player)) {
                e.igniteForSeconds(6.0F);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_BURN, SoundSource.PLAYERS, 1.0F, 0.9F);
        } else if (type == EntityTypes.GHAST) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, 1.15, v.z);
            player.hurtMarked = true;
            level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 20, 1.5, 0.4, 1.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.GHAST_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.2F);
        } else if (type == EntityTypes.BREEZE) {
            player.setDeltaMovement(look.x * 1.15, 1.22, look.z * 1.15);
            player.hurtMarked = true;
            castShockwave(player, level, 5.0, 4.0F, 1.6, 0.75, ParticleTypes.GUST);
            level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.1F, 1.0F);
        } else if (type == EntityTypes.EVOKER) {
            castEvokerFangRing(player, level);
            for (int i = 0; i < 2; i++) {
                Vex vex = EntityTypes.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
                if (vex != null) {
                    vex.setPos(player.getX() + (i == 0 ? 1.2 : -1.2), player.getY() + 1.5, player.getZ());
                    vex.setLimitedLife(260);
                    vex.addTag(CompanionManager.TAG_COMPANION);
                    vex.addTag(CompanionManager.TAG_OWNER_PREFIX + player.getUUID());
                    LivingEntity target = findAimedEntity(player, level, 24.0);
                    if (target != null) vex.setTarget(target);
                    level.addFreshEntity(vex);
                }
            }
            level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.ILLUSIONER) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0));
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 1));
            level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.5, 0.8, 0.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (type == EntityTypes.WITCH) {
            if (player.isOnFire()) {
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 300, 0));
                player.sendOverlayMessage(Component.literal("§6Brewed: Fire Resistance!"));
            } else if (player.getHealth() < player.getMaxHealth() * 0.75F) {
                player.heal(8.0F);
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                player.sendOverlayMessage(Component.literal("§dBrewed: Instant Healing!"));
            } else {
                player.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1));
                player.sendOverlayMessage(Component.literal("§bBrewed: Swiftness II!"));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.WITCH_DRINK, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) {
            player.setDeltaMovement(look.x * 1.45, 0.55, look.z * 1.45);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.SPIDER_STEP, SoundSource.PLAYERS, 0.9F, 1.4F);
        } else if (type == EntityTypes.RAVAGER) {
            player.setDeltaMovement(look.x * 1.65, 0.28, look.z * 1.65);
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 4.5, 11.0F, null, ParticleTypes.CRIT);
            level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, 1.1F, 0.9F);
        } else if (type == EntityTypes.ENDERMAN) {
            castEndermanBlockGrabOrPlace(player, level, look);
        } else if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) {
            player.setDeltaMovement(look.x * 1.35, 1.12, look.z * 1.35);
            player.hurtMarked = true;
            level.sendParticles(type == EntityTypes.MAGMA_CUBE ? ParticleTypes.LAVA : ParticleTypes.ITEM_SLIME,
                    player.getX(), player.getY() + 0.3, player.getZ(), 20, 0.6, 0.3, 0.6, 0.08);
            level.playSound(null, player.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.0F, 1.25F);
        } else if (type == EntityTypes.SNOW_GOLEM) {
            castShockwave(player, level, 4.8, 3.5F, 1.2, 0.35, ParticleTypes.SNOWFLAKE);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(4.8), en -> en != player)) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.SNOW_PLACE, SoundSource.PLAYERS, 1.0F, 1.2F);
        } else if (type == EntityTypes.COPPER_GOLEM) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 2));
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, 100, 1));
            player.setDeltaMovement(look.x * 1.35, 0.32, look.z * 1.35);
            player.hurtMarked = true;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.6, player.getZ(), 16, 0.4, 0.5, 0.4, 0.08);
            level.playSound(null, player.blockPosition(), SoundEvents.COPPER_PLACE, SoundSource.PLAYERS, 0.9F, 1.4F);
        } else if (type == EntityTypes.VILLAGER) {
            var golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (golem != null) {
                golem.setPos(player.getX() + look.x * 2.0, player.getY(), player.getZ() + look.z * 2.0);
                golem.setPlayerCreated(true);
                golem.addTag(CompanionManager.TAG_COMPANION);
                golem.addTag(CompanionManager.TAG_OWNER_PREFIX + player.getUUID());
                level.addFreshEntity(golem);
                level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.0F, 0.9F);
                player.sendOverlayMessage(Component.literal("§aSummoned Village Iron Golem Guardian!"));
            }
        } else if (type == EntityTypes.IRON_GOLEM) {
            player.heal(16.0F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.2, player.getZ(), 20, 0.6, 0.8, 0.6, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.literal("§a⚒ Iron Frame Repaired (+16 HP)"));
        } else if (type == EntityTypes.BEE) {
            BlockPos center = player.blockPosition();
            int grown = 0;
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 1, 3))) {
                BlockState st = level.getBlockState(p);
                if (st.getBlock() instanceof BonemealableBlock growable && growable.isValidBonemealTarget(level, p, st)) {
                    growable.performBonemeal(level, level.getRandom(), p, st);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.02);
                    grown++;
                }
            }
            level.playSound(null, center, SoundEvents.BEE_POLLINATE, SoundSource.PLAYERS, 1.0F, 1.1F);
            player.sendOverlayMessage(Component.literal("§ePollinated " + grown + " plants!"));
        } else if (type == EntityTypes.COW || type == EntityTypes.MOOSHROOM) {
            player.removeAllEffects();
            if (type == EntityTypes.MOOSHROOM) {
                player.getFoodData().eat(6, 0.6F);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.COW_MILK, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.literal(type == EntityTypes.MOOSHROOM ? "§cMushroom Stew & Effect Cleanse!" : "§fMilk Cleansed All Effects!"));
        } else if (type == EntityTypes.SHEEP) {
            player.setDeltaMovement(look.x * 1.15, 0.45, look.z * 1.15);
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 50, 1));
            level.playSound(null, player.blockPosition(), SoundEvents.SHEEP_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.15F);
        } else if (type == EntityTypes.FOX) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 45, 0));
            player.setDeltaMovement(look.x * 1.4, 0.25, look.z * 1.4);
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.FOX_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.2F);
        } else if (type == EntityTypes.AXOLOTL) {
            player.setDeltaMovement(look.scale(player.isInWater() ? 1.65 : 1.05).add(0, 0.25, 0));
            player.hurtMarked = true;
            castFrontCleave(player, level, eye, look, 3.6, 5.5F, null, ParticleTypes.BUBBLE);
            level.playSound(null, player.blockPosition(), SoundEvents.AXOLOTL_ATTACK, SoundSource.PLAYERS, 1.0F, 1.1F);
        } else if (type == EntityTypes.PARROT) {
            AABB box = player.getBoundingBox().inflate(24.0);
            int hostiles = 0;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                hostiles++;
            }
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 0.8, player.getZ(), 16, 0.8, 0.5, 0.8, 0.5);
            level.playSound(null, player.blockPosition(), SoundEvents.PARROT_IMITATE_ZOMBIE, SoundSource.PLAYERS, 1.0F, 1.1F);
            player.sendOverlayMessage(Component.literal("§e🦜 Parrot Sonar spotted " + hostiles + " creatures!"));
        } else if (type == EntityTypes.RABBIT) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 2));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 120, 2));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.4, player.getZ(), 12, 0.4, 0.3, 0.4, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.RABBIT_JUMP, SoundSource.PLAYERS, 1.0F, 1.3F);
        } else if (type == EntityTypes.GOAT) {
            castShockwave(player, level, 6.0, 4.0F, 1.35, 0.5, ParticleTypes.NOTE);
            level.playSound(null, player.blockPosition(), SoundEvents.GOAT_SCREAMING_AMBIENT, SoundSource.PLAYERS, 1.2F, 1.0F);
        } else if (type == EntityTypes.SILVERFISH) {

            LivingEntity aimed = findAimedEntity(player, level, 22.0);
            for (int i = 0; i < 2; i++) {
                Silverfish ally = EntityTypes.SILVERFISH.create(level, EntitySpawnReason.MOB_SUMMONED);
                if (ally != null) {
                    ally.setPos(player.getX() + (i == 0 ? 0.9 : -0.9), player.getY() + 0.2, player.getZ() + 0.5);
                    ally.addTag(CompanionManager.TAG_COMPANION);
                    ally.addTag(CompanionManager.TAG_OWNER_PREFIX + player.getUUID());
                    if (aimed != null) ally.setTarget(aimed);
                    level.addFreshEntity(ally);
                }
            }
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    player.getX(), player.getY() + 0.4, player.getZ(), 20, 0.7, 0.3, 0.7, 0.08);
            level.playSound(null, player.blockPosition(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.25F);
            player.sendOverlayMessage(Component.literal("§7🐛 Called 2 allied Silverfish from the stone!"));
        } else if (type == EntityTypes.PUFFERFISH) {
            int nextPuff = (Math.floorMod(data.variantIndex(), 3) + 1) % 3;
            boolean lockInflated = nextPuff > 0;
            String[] labels = {"Deflated (Small)", "Half-Puffed (Medium)", "Fully Inflated (Giant Spiky!)"};
            MorphManager.updateVariantOrToggle(player, data.withVariantAndToggle(nextPuff, lockInflated),
                    "§e🐡 Pufferfish: §f" + labels[nextPuff]);
            level.playSound(null, player.blockPosition(),
                    nextPuff > 0 ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT,
                    SoundSource.PLAYERS, 0.95F, 0.95F + nextPuff * 0.12F);
        } else if (type == EntityTypes.DOLPHIN || type == EntityTypes.NAUTILUS || type == EntityTypes.ZOMBIE_NAUTILUS) {
            player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 200, 0));
            AABB box = player.getBoundingBox().inflate(32.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 0.85F, 1.2F);
        } else if (!MobProfileRegistry.hasExplicitVanillaProfile(type)) {
            ModCompatEngine.executeModdedSkill(player, type, true);
        }

        int secCd = MorphOverdriveManager.applyOverdriveCooldown(
                player.getUUID(), MorphMasteryManager.applyCooldownReduction(player.getUUID(), data, profile.secondaryCooldownTicks));
        MorphManager.updateCooldowns(player, data.primaryCooldownTicks(), secCd);
        MorphMasteryManager.awardXp(player, data, 6);
        MorphOverdriveManager.addCharge(player, 12);
    }

    public static void cycleMobVariant(ServerPlayer player, MorphData data) {
        cycleMobVariant(player, data, 1);
    }

    public static void cycleMobVariant(ServerPlayer player, MorphData data, int step) {
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return;
        ServerLevel level = player.level();

        if (!MobVariantRegistry.hasVariants(type)) {
            player.sendOverlayMessage(Component.literal("§7This creature has no alternate variants"));
            return;
        }

        MorphData next = MobVariantRegistry.stepVariant(data, level, step);
        String varLabel = MobVariantRegistry.describeVariant(type, next.variantIndex(), next.specialToggle(), level);
        int count = MobVariantRegistry.getVariantCount(type, level);
        String idxBadge = "";
        if (step != 99 && count > 2 && type != EntityTypes.SLIME && type != EntityTypes.MAGMA_CUBE && type != EntityTypes.SULFUR_CUBE) {
            int shownIdx = Math.floorMod(MobVariantRegistry.baseVariantIndex(next.variantIndex()), count) + 1;
            idxBadge = " §7(" + shownIdx + "/" + count + ")";
        }

        String toast;
        if (type == EntityTypes.CREEPER) {
            toast = next.specialToggle() ? "§b⚡ Charged Creeper Aura Activated!" : "§7Charged Aura Disabled";
            level.playSound(null, player.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.5F, 1.6F);
        } else if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) {
            int nextSz = next.variantIndex() == 0 ? 2 : next.variantIndex();
            String szLabel = nextSz == 1 ? "Small (1 HP)" : (nextSz == 2 ? "Medium (4 HP)" : "Large (16 HP)");
            toast = "§aCube Size: §f" + szLabel;
            level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.8F, nextSz == 1 ? 1.5F : (nextSz == 4 ? 0.65F : 1.0F));
        } else if (type == EntityTypes.SHEEP) {
            toast = "§fWool Color: §e" + varLabel + idxBadge;
            level.playSound(null, player.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.7F, 1.2F);
        } else if (type == EntityTypes.COPPER_GOLEM) {
            toast = "§6Copper Oxidation: §b" + varLabel + idxBadge;
            level.playSound(null, player.blockPosition(), SoundEvents.COPPER_PLACE, SoundSource.PLAYERS, 0.8F, 1.1F);
        } else if (type == EntityTypes.SNOW_GOLEM) {
            toast = next.specialToggle() ? "§fSnow Golem: Pumpkin Off" : "§6Snow Golem: Pumpkin On";
            level.playSound(null, player.blockPosition(), SoundEvents.SNOW_GOLEM_SHEAR, SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityTypes.PUFFERFISH) {
            toast = "§e🐡 Pufferfish: §f" + varLabel;
            level.playSound(null, player.blockPosition(),
                    next.variantIndex() > 0 ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT,
                    SoundSource.PLAYERS, 0.9F, 1.0F + next.variantIndex() * 0.15F);
        } else {
            toast = "§d✦ " + type.getDescription().getString() + ": §f" + varLabel + idxBadge;
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 1.2F);
        }
        MorphManager.updateVariantOrToggle(player, next, toast);
    }

    public static boolean isSilverfishHostStone(BlockState state) {
        if (state == null || state.isAir()) return false;
        return InfestedBlock.isCompatibleHostBlock(state)
                || state.getBlock() instanceof InfestedBlock
                || state.is(BlockTags.BASE_STONE_OVERWORLD);
    }

    private static void castSilverfishBurrowOrEmerge(ServerPlayer player, MorphData data, ServerLevel level, Vec3 eye, Vec3 look) {
        BlockPos currentBurrowPos = data.isSilverfishBurrowed()
                ? BlockPos.containing(data.snapX(), data.snapY(), data.snapZ())
                : null;

        double reach = data.isSilverfishBurrowed() ? 2.6 : 4.0;
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        BlockPos targetStone = null;
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hp = hit.getBlockPos();
            if (!hp.equals(currentBurrowPos) && isSilverfishHostStone(level.getBlockState(hp))) {
                targetStone = hp;
            }
        }

        if (targetStone == null && !data.isSilverfishBurrowed()) {
            BlockPos bp = player.blockPosition();
            BlockPos[] candidates = {bp.below(), bp.north(), bp.south(), bp.east(), bp.west()};
            for (BlockPos c : candidates) {
                if (isSilverfishHostStone(level.getBlockState(c))) {
                    targetStone = c;
                    break;
                }
            }
        }

        if (targetStone != null) {
            BlockState stoneState = level.getBlockState(targetStone);
            double sx = targetStone.getX() + 0.5;
            double sy = targetStone.getY() + 0.25;
            double sz = targetStone.getZ() + 0.5;
            MorphData burrowed = new MorphData(
                    MorphMode.MOB, stoneState, data.entityTypeId(),
                    false, 0.0F, true, sx, sy, sz,
                    data.variantIndex(), true,
                    data.primaryCooldownTicks(), data.secondaryCooldownTicks(),
                    data.transitionEpoch(), data.packId(), data.playerName(), data.morphScale()
            );
            MorphManager.setRawServerState(player.getUUID(), burrowed);
            player.setNoGravity(true);
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(sx, sy, sz);
            player.refreshDimensions();
            MorphManager.clearNearbyMobAggro(player);
            MorphManager.syncToTrackingAndSelf(player, burrowed);

            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, stoneState),
                    sx, targetStone.getY() + 0.5, sz, 18, 0.35, 0.35, 0.35, 0.08);
            level.playSound(null, targetStone, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.85F, 1.35F);
            player.sendOverlayMessage(Component.literal(data.isSilverfishBurrowed()
                    ? "§7🐛 Tunneled into §f" + stoneState.getBlock().getName().getString()
                    : "§7🐛 Burrowed inside §f" + stoneState.getBlock().getName().getString() + " §8([Z]/[Space] emerge)"));
            return;
        }

        if (data.isSilverfishBurrowed()) {

            BlockPos exitPos = currentBurrowPos != null ? currentBurrowPos.above() : player.blockPosition().above();
            if (level.getBlockState(exitPos).isSolidRender()) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos side = currentBurrowPos.relative(d);
                    if (!level.getBlockState(side).isSolidRender()) {
                        exitPos = side;
                        break;
                    }
                }
            }
            MorphManager.releaseGridSnap(player);
            player.teleportTo(exitPos.getX() + 0.5, exitPos.getY() + 0.05, exitPos.getZ() + 0.5);
            player.setDeltaMovement(look.x * 0.55, 0.36, look.z * 0.55);
            player.hurtMarked = true;
            BlockState host = data.blockState().isAir() ? Blocks.STONE.defaultBlockState() : data.blockState();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, host),
                    exitPos.getX() + 0.5, exitPos.getY() + 0.3, exitPos.getZ() + 0.5, 22, 0.4, 0.3, 0.4, 0.12);
            level.playSound(null, exitPos, SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 0.9F, 1.25F);
            player.sendOverlayMessage(Component.literal("§e🐛 Burst out of stone!"));
            return;
        }

        player.setDeltaMovement(look.scale(1.15).add(0, 0.25, 0));
        player.hurtMarked = true;
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 50, 1));
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.3, player.getZ(), 14, 0.3, 0.2, 0.3, 0.06);
        level.playSound(null, player.blockPosition(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    public static void castInkEscape(ServerPlayer player, ServerLevel level, boolean glowing, Vec3 look) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float rm = scaleRangeMult(cur);
        float lm = scaleLeapMult(cur);
        AABB box = player.getBoundingBox().inflate(5.5 * rm);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, Math.round(100 * rm), 0));
        }
        player.setDeltaMovement(look.scale(-1.35 * lm).add(0, 0.25 * lm, 0));
        player.hurtMarked = true;
        level.sendParticles(glowing ? ParticleTypes.GLOW_SQUID_INK : ParticleTypes.SQUID_INK,
                player.getX(), player.getY() + 0.5 * cur.morphScale(), player.getZ(),
                Math.min(120, Math.round(36 * rm)), 0.9 * rm, 0.6 * rm, 0.9 * rm, 0.12);
        level.playSound(null, player.blockPosition(),
                glowing ? SoundEvents.GLOW_SQUID_SQUIRT : SoundEvents.SQUID_SQUIRT,
                SoundSource.PLAYERS, 1.0F, scalePitch(cur));
    }

    private static void castWardenSonicBoom(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 look) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float dm = scaleDamageMult(cur);
        float rm = scaleRangeMult(cur);
        float lm = scaleLeapMult(cur);
        int beamLen = Mth.clamp(Math.round(20 * rm), 10, 64);
        double hitR = 1.3 * rm;
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS,
                Math.min(3.0F, 1.6F * rm), scalePitch(cur));
        for (int i = 1; i <= beamLen; i++) {
            Vec3 pt = eye.add(look.scale(i));
            level.sendParticles(ParticleTypes.SONIC_BOOM, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
            AABB hitBox = new AABB(pt.x - hitR, pt.y - hitR, pt.z - hitR, pt.x + hitR, pt.y + hitR, pt.z + hitR);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, hitBox, e -> e != player && e.isAlive())) {
                victim.hurtServer(level, level.damageSources().sonicBoom(player), 18.0F * dm);
                victim.setDeltaMovement(look.x * 2.2 * lm, 0.55 * lm, look.z * 2.2 * lm);
                victim.hurtMarked = true;
            }
        }
    }

    private static void castGuardianLaser(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 look, float damage) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float dm = scaleDamageMult(cur);
        float rm = scaleRangeMult(cur);
        double reach = 22.0 * rm;
        LivingEntity target = findAimedEntity(player, level, reach);
        if (target == null) {
            target = findSmartAimTarget(player, level, reach);
        }
        Vec3 end = target != null ? target.getEyePosition() : raycastPoint(player, level, reach);
        Vec3 delta = end.subtract(eye);
        int steps = Math.max(8, Math.min(120, (int) (delta.length() * 2.5)));
        for (int i = 1; i <= steps; i++) {
            Vec3 p = eye.add(delta.scale(i / (double) steps));
            level.sendParticles(ParticleTypes.BUBBLE_POP, p.x, p.y, p.z, 1, 0.05 * rm, 0.05 * rm, 0.05 * rm, 0.0);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.02 * rm, 0.02 * rm, 0.02 * rm, 0.0);
        }
        if (target != null) {
            target.hurtServer(level, level.damageSources().indirectMagic(player, player), damage * dm);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.GUARDIAN_ATTACK, SoundSource.PLAYERS, 1.0F, 1.15F * scalePitch(cur));
    }

    private static void castEnderBlink(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 look, double range) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float rm = scaleRangeMult(cur);
        double scaledRange = Math.min(96.0, range * rm);
        Vec3 end = eye.add(look.scale(scaledRange));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 dest;
        if (hit.getType() == HitResult.Type.BLOCK) {
            Direction face = hit.getDirection();
            BlockPos placePos = hit.getBlockPos().relative(face);
            dest = new Vec3(placePos.getX() + 0.5, placePos.getY() + 0.1, placePos.getZ() + 0.5);
        } else {
            dest = end;
        }
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0 * cur.morphScale(), player.getZ(), 32, 0.4 * rm, 0.9 * rm, 0.4 * rm, 0.4);
        level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, scalePitch(cur));
        player.teleportTo(dest.x, dest.y, dest.z);
        player.fallDistance = 0.0F;
        level.sendParticles(ParticleTypes.PORTAL, dest.x, dest.y + 1.0 * cur.morphScale(), dest.z, 32, 0.4 * rm, 0.9 * rm, 0.4 * rm, 0.4);
        level.playSound(null, BlockPos.containing(dest), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.1F * scalePitch(cur));
    }

    private static void fireMobArrow(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 look, EntityType<?> type) {
        Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
        arrow.setPos(eye.add(look.scale(0.6)));
        arrow.shoot(look.x, look.y, look.z, 2.6F, 0.5F);
        arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        if (type == EntityTypes.STRAY) {
            arrow.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 1));
        } else if (type == EntityTypes.BOGGED) {
            arrow.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
        } else if (type == EntityTypes.PARCHED) {
            arrow.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
        }
        level.addFreshEntity(arrow);
        level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void castEvokerFangRing(ServerPlayer player, ServerLevel level) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float rm = scaleRangeMult(cur);
        int rings = cur.morphScale() >= 2.2F ? 3 : 2;
        for (int ring = 1; ring <= rings; ring++) {
            double r = ring * 2.2 * rm;
            int count = (ring == 1 ? 8 : (ring == 2 ? 14 : 20));
            for (int i = 0; i < count; i++) {
                double ang = (Math.PI * 2.0 * i) / count;
                double fx = player.getX() + Math.cos(ang) * r;
                double fz = player.getZ() + Math.sin(ang) * r;
                EvokerFangs fangs = new EvokerFangs(level, fx, player.getY(), fz, (float) ang, ring * 3, player);
                level.addFreshEntity(fangs);
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.1F, 0.9F * scalePitch(cur));
    }

    private static void castEndermanBlockGrabOrPlace(ServerPlayer player, ServerLevel level, Vec3 look) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(6.0)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return;

        BlockState carried = cur.blockState();
        if (carried.isAir()) {
            BlockPos pos = hit.getBlockPos();
            BlockState target = level.getBlockState(pos);
            if (!target.isAir() && target.getDestroySpeed(level, pos) >= 0.0F && level.getBlockEntity(pos) == null) {
                level.removeBlock(pos, false);
                MorphManager.updateCarriedBlock(player, target, "§dPicked up: " + target.getBlock().getName().getString());
                level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.65F, 1.3F);
            }
        } else {
            BlockPos placePos = hit.getBlockPos().relative(hit.getDirection());
            if (level.getBlockState(placePos).canBeReplaced()) {
                level.setBlockAndUpdate(placePos, carried);
                MorphManager.updateCarriedBlock(player, Blocks.AIR.defaultBlockState(), "§dPlaced block!");
                level.playSound(null, placePos, carried.getSoundType().getPlaceSound(), SoundSource.PLAYERS, 0.85F, 1.0F);
            }
        }
    }

    private static void castEvokerFangLine(ServerPlayer player, ServerLevel level, Vec3 look) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float rm = scaleRangeMult(cur);
        int fangCount = Mth.clamp(Math.round(12 * rm), 6, 28);
        Vec3 flat = new Vec3(look.x, 0, look.z);
        if (flat.lengthSqr() < 1e-4) flat = new Vec3(0, 0, 1);
        flat = flat.normalize();
        float yaw = (float) Math.atan2(flat.z, flat.x);
        for (int i = 1; i <= fangCount; i++) {
            double fx = player.getX() + flat.x * i * 1.25;
            double fz = player.getZ() + flat.z * i * 1.25;
            double fy = player.getY();
            BlockPos check = BlockPos.containing(fx, fy + 2, fz);
            for (int dy = 0; dy < 5; dy++) {
                if (level.getBlockState(check.below(dy + 1)).isSolidRender() && !level.getBlockState(check.below(dy)).isSolidRender()) {
                    fy = check.below(dy).getY();
                    break;
                }
            }
            EvokerFangs fangs = new EvokerFangs(level, fx, fy, fz, yaw, i * 2, player);
            level.addFreshEntity(fangs);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, scalePitch(cur));
    }

    private static int castFrontCleave(ServerPlayer player, ServerLevel level, Vec3 eye, Vec3 look, double range, float damage,
                                       MobEffectInstance effect, net.minecraft.core.particles.ParticleOptions particle) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float dm = scaleDamageMult(cur);
        float rm = scaleRangeMult(cur);
        double scaledRange = range * rm;
        float scaledDmg = damage * dm;
        Vec3 center = eye.add(look.scale(scaledRange * 0.55));
        AABB box = new AABB(center.x - scaledRange * 0.55, center.y - 1.5 * rm, center.z - scaledRange * 0.55,
                center.x + scaledRange * 0.55, center.y + 1.5 * rm, center.z + scaledRange * 0.55);
        level.sendParticles(particle, center.x, center.y, center.z, Math.min(80, Math.round(18 * rm)), 0.8 * rm, 0.5 * rm, 0.8 * rm, 0.08);
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
            e.hurtServer(level, level.damageSources().mobAttack(player), scaledDmg);
            if (effect != null) {
                e.addEffect(new MobEffectInstance(effect));
            }
            hits++;
        }
        return hits;
    }

    private static int castShockwave(ServerPlayer player, ServerLevel level, double radius, float damage, double kbH, double kbY,
                                     net.minecraft.core.particles.ParticleOptions particle) {
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float dm = scaleDamageMult(cur);
        float rm = scaleRangeMult(cur);
        float lm = scaleLeapMult(cur);
        double scaledRadius = radius * rm;
        float scaledDmg = damage * dm;
        level.sendParticles(particle, player.getX(), player.getY() + 0.5 * cur.morphScale(), player.getZ(),
                Math.min(120, Math.round(28 * rm)), scaledRadius * 0.35, 0.4 * rm, scaledRadius * 0.35, 0.12);
        AABB box = player.getBoundingBox().inflate(scaledRadius);
        int hits = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
            e.hurtServer(level, level.damageSources().mobAttack(player), scaledDmg);
            Vec3 push = e.position().subtract(player.position());
            if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
            push = push.normalize();
            e.setDeltaMovement(push.x * kbH * lm, Math.max(e.getDeltaMovement().y, kbY * lm), push.z * kbH * lm);
            e.hurtMarked = true;
            hits++;
        }
        return hits;
    }

    private static LivingEntity findAimedEntity(ServerPlayer player, ServerLevel level, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB search = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.5);
        LivingEntity best = null;
        double bestDist = range * range;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, search, en -> en != player && en.isAlive())) {
            AABB inflated = e.getBoundingBox().inflate(0.6);
            var hit = inflated.clip(eye, eye.add(look.scale(range)));
            if (hit.isPresent()) {
                double d = eye.distanceToSqr(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                }
            }
        }
        return best;
    }

    private static Vec3 raycastPoint(ServerPlayer player, ServerLevel level, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().normalize().scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getLocation();
    }
}
