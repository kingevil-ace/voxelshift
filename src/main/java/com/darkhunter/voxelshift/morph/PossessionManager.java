package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PossessionManager {

    private record PossessedHost(
            EntityType<?> entityType,
            Component customName,
            boolean customNameVisible,
            float originalMaxHp,
            float prePossessPlayerHp,
            MorphData prePossessMorph,
            EntityDisguiseData originalDisguise,
            CompoundTag savedNbt
    ) {}

    private static final Map<UUID, PossessedHost> ACTIVE_HOSTS = new ConcurrentHashMap<>();

    public static boolean isPossessing(UUID uuid) {
        return uuid != null && ACTIVE_HOSTS.containsKey(uuid);
    }

    public static String getHostName(UUID uuid) {
        PossessedHost host = uuid != null ? ACTIVE_HOSTS.get(uuid) : null;
        if (host == null) return "";
        if (host.originalDisguise() != null && host.originalDisguise().isActive()) {
            return host.originalDisguise().describe();
        }
        if (host.customName() != null) return host.customName().getString();
        return host.entityType().getDescription().getString();
    }

    public static boolean possessMob(ServerPlayer player, LivingEntity target) {
        if (player == null || target == null || !target.isAlive() || target == player) return false;
        if (target instanceof ServerPlayer) {
            player.sendOverlayMessage(Component.literal("§c👁 Cannot possess another Player!"));
            return false;
        }
        if (MorphDecoyManager.isDecoy(target) || MorphEchoManager.isEcho(target)) return false;

        EntityType<?> type = target.getType();

        if (isPossessing(player.getUUID())) {
            ejectHost(player, false);
        }

        ServerLevel level = player.level();
        MorphData prePossessMorph = MorphManager.get(player.getUUID(), false);
        float prePossessHp = Mth.clamp(player.getHealth(), 6.0F, Math.max(20.0F, player.getMaxHealth()));
        float hpRatio = Mth.clamp(target.getHealth() / Math.max(1.0F, target.getMaxHealth()), 0.1F, 1.0F);
        int worldVariant = MobVariantRegistry.extractVariantIndex(target);
        ModCompatEngine.recordObservedMobEquipment(target);
        EntityDisguiseData activeDisguise = EntityDisguiseManager.getServer(target.getUUID());
        if ((activeDisguise == null || !activeDisguise.isActive()) && target instanceof EntityDisguiseHolder holder) {
            activeDisguise = holder.voxelshift$getSavedDisguise();
        }
        if (activeDisguise == null) activeDisguise = EntityDisguiseData.NONE;

        CompoundTag savedNbt = captureEntityNbt(level, target);
        PossessedHost host = new PossessedHost(
                type,
                target.hasCustomName() ? target.getCustomName() : null,
                target.isCustomNameVisible(),
                target.getMaxHealth(),
                prePossessHp,
                prePossessMorph,
                activeDisguise,
                savedNbt
        );

        Vec3 from = player.getEyePosition();
        Vec3 to = target.getEyePosition();
        double tx = target.getX();
        double ty = target.getY();
        double tz = target.getZ();
        float tyaw = target.getYRot();

        target.discard();
        ACTIVE_HOSTS.put(player.getUUID(), host);

        player.teleportTo(tx, ty, tz);
        player.setYRot(tyaw);

        boolean applySkinImprint = true;
        float hostScale = activeDisguise.isActive()
                ? activeDisguise.scale()
                : MorphData.sanitizeScale(target.getScale());
        if (activeDisguise.isActive() && activeDisguise.kind() != EntityDisguiseData.Kind.SKIN_IMPRINT) {
            switch (activeDisguise.kind()) {
                case CHIMERA -> {
                    ChimeraSpec ch = activeDisguise.resolveChimera();
                    if (ch != null) {
                        MorphManager.morphIntoChimeraForced(player, ch, activeDisguise.scale());
                    } else {
                        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                        MorphManager.morphIntoMobForced(player, id, worldVariant);
                    }
                }
                case MOB -> {
                    Identifier mid = activeDisguise.entityTypeId() != null
                            ? activeDisguise.entityTypeId()
                            : BuiltInRegistries.ENTITY_TYPE.getKey(type);
                    MorphManager.morphIntoMobForced(player, mid, -1);
                }
                case BLOCK -> {
                    MorphManager.morphIntoBlock(player, activeDisguise.blockState(), tyaw);
                    applySkinImprint = false;
                }
                case PLAYER -> {
                    MorphManager.morphIntoPlayer(player, activeDisguise.playerName());
                    applySkinImprint = false;
                }
                default -> {
                    Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                    MorphManager.morphIntoMobForced(player, id, worldVariant);
                }
            }
        } else {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            MorphManager.morphIntoMobForced(player, id, worldVariant);
        }
        if (Math.abs(MorphManager.get(player.getUUID(), false).morphScale() - hostScale) > 0.0005F) {
            MorphManager.setMorphScale(player, hostScale);
        }

        Identifier realHostId = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        MorphData curMob = MorphManager.get(player.getUUID(), false);
        MorphData possessedState = curMob.withPossessionContext(
                applySkinImprint ? player.getGameProfile().name() : null,
                realHostId
        );
        MorphManager.setRawServerState(player.getUUID(), possessedState);

        MorphManager.applyAttributesAndFlight(player, MorphData.HUMAN, possessedState, false);
        MorphManager.syncToTrackingAndSelf(player, possessedState);
        player.setHealth(Mth.clamp(player.getMaxHealth() * hpRatio, 1.0F, player.getMaxHealth()));

        EntityDisguiseManager.broadcastPixelTransfer(level, player.getUUID(), from, to, false, 880);
        spawnSoulTrail(level, from, to);
        level.sendParticles(ParticleTypes.SCULK_SOUL, tx, ty + 0.9, tz, 22, 0.45, 0.55, 0.45, 0.06);
        level.playSound(null, player.blockPosition(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.75F, 1.45F);
        String realHostLabel = host.customName() != null
                ? host.customName().getString()
                : host.entityType().getDescription().getString();
        boolean disguisedHost = activeDisguise.isActive() && activeDisguise.kind() != EntityDisguiseData.Kind.SKIN_IMPRINT;
        if (disguisedHost) {
            player.sendOverlayMessage(Component.literal("§d👁 Possessed §f" + realHostLabel
                    + " §7(Body: §e" + activeDisguise.describe() + "§7 • Host HP & Skills!)"));
        } else {
            player.sendOverlayMessage(Component.literal("§d👁 Possessed §f" + realHostLabel
                    + " §b(Skin Imprinted!) §7— [J] or [Shift+B] to release"));
        }
        MorphTrialManager.notifyEvent(player, MorphTrialManager.Goal.POSSESS);
        return true;
    }

    public static LivingEntity ejectHost(ServerPlayer player, boolean morphToHuman) {
        if (player == null) return null;
        PossessedHost host = ACTIVE_HOSTS.remove(player.getUUID());
        if (host == null) return null;

        ServerLevel level = player.level();
        float hpRatio = Mth.clamp(player.getHealth() / Math.max(1.0F, player.getMaxHealth()), 0.1F, 1.0F);
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        float yaw = player.getYRot();

        LivingEntity released = null;
        Entity created = host.entityType().create(level, EntitySpawnReason.COMMAND);
        if (created instanceof LivingEntity lv) {
            restoreEntityNbt(level, lv, host.savedNbt());
            lv.setPos(px, py, pz);
            lv.setYRot(yaw);
            lv.setYHeadRot(yaw);
            lv.setYBodyRot(yaw);
            lv.setDeltaMovement(Vec3.ZERO);
            if (host.customName() != null) {
                lv.setCustomName(host.customName());
                lv.setCustomNameVisible(host.customNameVisible());
            }
            lv.setHealth(Mth.clamp(lv.getMaxHealth() * hpRatio, 1.0F, lv.getMaxHealth()));

            if (host.originalDisguise() != null && host.originalDisguise().isActive()) {
                if (lv instanceof EntityDisguiseHolder holder) {
                    holder.voxelshift$setSavedDisguise(host.originalDisguise());
                }
            }
            level.addFreshEntity(lv);
            if (host.originalDisguise() != null && host.originalDisguise().isActive()) {
                EntityDisguiseManager.restoreFromNbt(lv, host.originalDisguise());
            }
            released = lv;
        }

        Vec3 back = player.getLookAngle().scale(-0.75);
        Vec3 hostEye = new Vec3(px, py + 0.9, pz);
        Vec3 ejectEye = hostEye.add(back.x * 2.2, 0.6, back.z * 2.2);
        EntityDisguiseManager.broadcastPixelTransfer(level, player.getUUID(), hostEye, ejectEye, false, 650);
        player.setDeltaMovement(back.x, 0.35, back.z);
        player.hurtMarked = true;

        level.sendParticles(ParticleTypes.SCULK_SOUL, px, py + 0.9, pz, 20, 0.45, 0.5, 0.45, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.95F, 0.9F);
        if (morphToHuman) {
            restorePrePossessMorph(player, host.prePossessMorph());
        }
        String relName = (host.originalDisguise() != null && host.originalDisguise().isActive())
                ? host.originalDisguise().describe()
                : host.entityType().getDescription().getString();
        player.sendOverlayMessage(Component.literal("§b👁 Soul Ejected — Released §f" + relName + "!"));
        return released;
    }

    private static void restorePrePossessMorph(ServerPlayer player, MorphData pre) {
        if (pre == null || pre.isHuman()) {
            float targetScale = pre != null ? pre.morphScale() : 1.0F;
            MorphManager.morphIntoHuman(player);
            if (Math.abs(MorphManager.get(player.getUUID(), false).morphScale() - targetScale) > 0.0005F) {
                MorphManager.setMorphScale(player, targetScale);
            }
            return;
        }
        MorphData cur = MorphManager.get(player.getUUID(), false);
        MorphData clean = new MorphData(
                pre.mode(), pre.blockState(), pre.entityTypeId(),
                pre.rotationLocked(), pre.lockedYaw(),
                false, 0, 0, 0,
                pre.variantIndex(), pre.specialToggle(),
                0, 0, cur.transitionEpoch() + 1,
                pre.packId(), pre.playerName(), pre.morphScale(),
                pre.chimeraSpec(), 0, 0, 0
        );
        MorphManager.applyServerMorph(player, clean, false);
    }

    public static boolean handlePossessedFatalDamage(ServerPlayer player, DamageSource source) {
        if (player == null || !isPossessing(player.getUUID())) return false;
        if (source != null && source.is(DamageTypes.GENERIC_KILL)) return false;

        PossessedHost host = ACTIVE_HOSTS.remove(player.getUUID());
        if (host == null) return false;

        ServerLevel level = player.level();
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        float yaw = player.getYRot();

        Entity created = host.entityType().create(level, EntitySpawnReason.COMMAND);
        if (created instanceof LivingEntity lv) {
            restoreEntityNbt(level, lv, host.savedNbt());
            lv.setPos(px, py, pz);
            lv.setYRot(yaw);
            lv.setYHeadRot(yaw);
            lv.setYBodyRot(yaw);
            lv.setDeltaMovement(Vec3.ZERO);
            if (host.customName() != null) {
                lv.setCustomName(host.customName());
                lv.setCustomNameVisible(host.customNameVisible());
            }
            if (host.originalDisguise() != null && host.originalDisguise().isActive()) {
                if (lv instanceof EntityDisguiseHolder holder) {
                    holder.voxelshift$setSavedDisguise(host.originalDisguise());
                }
            }
            level.addFreshEntity(lv);
            if (host.originalDisguise() != null && host.originalDisguise().isActive()) {
                EntityDisguiseManager.restoreFromNbt(lv, host.originalDisguise());
            }
            lv.invulnerableTime = 0;
            lv.setHealth(0.01F);
            DamageSource killSrc = source != null ? source : level.damageSources().generic();
            try {
                lv.hurtServer(level, killSrc, 9999.0F);
            } catch (Throwable ignored) {
            }
            if (lv.isAlive()) {
                lv.setHealth(0.0F);
                lv.die(killSrc);
            }
        }

        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.fallDistance = 0.0F;
        restorePrePossessMorph(player, host.prePossessMorph());
        float restoredHp = Mth.clamp(host.prePossessPlayerHp(), 6.0F, player.getMaxHealth());
        player.setHealth(restoredHp);
        player.invulnerableTime = 40;
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 4, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 60, 0, true, false, true));
        if (source != null && source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 35, 3, true, false, true));
        }

        Vec3 back = player.getLookAngle().scale(-0.85);
        Vec3 hostEye = new Vec3(px, py + 0.9, pz);
        Vec3 ejectEye = hostEye.add(back.x * 2.4, 0.7, back.z * 2.4);
        EntityDisguiseManager.broadcastPixelTransfer(level, player.getUUID(), hostEye, ejectEye, false, 700);
        player.setDeltaMovement(back.x, 0.42, back.z);
        player.hurtMarked = true;

        level.sendParticles(ParticleTypes.SCULK_SOUL, px, py + 0.9, pz, 28, 0.55, 0.6, 0.55, 0.10);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, py + 0.7, pz, 18, 0.45, 0.5, 0.45, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.65F, 1.35F);
        level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.95F, 0.85F);

        String relName = (host.originalDisguise() != null && host.originalDisguise().isActive())
                ? host.originalDisguise().describe()
                : host.entityType().getDescription().getString();
        player.sendOverlayMessage(Component.literal("§e👁 Host §f" + relName + " §cdied! §aYour soul escaped safely!"));
        return true;
    }

    private static CompoundTag captureEntityNbt(ServerLevel level, LivingEntity target) {
        try {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            target.saveWithoutId(out);
            CompoundTag tag = out.buildResult();
            tag.remove("UUID");
            tag.remove("Pos");
            tag.remove("Motion");
            tag.remove("Rotation");
            tag.remove("Passengers");
            tag.remove("FallDistance");
            tag.remove("HurtTime");
            tag.remove("DeathTime");
            return tag;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void restoreEntityNbt(ServerLevel level, LivingEntity target, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return;
        try {
            target.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag.copy()));
        } catch (Throwable ignored) {
        }
    }

    public static void clearPlayer(ServerPlayer player) {
        if (player != null && isPossessing(player.getUUID())) {
            ejectHost(player, false);
        }
    }

    private static void spawnSoulTrail(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        int steps = Math.max(6, Math.min(40, (int) (d.length() * 2.2)));
        for (int i = 1; i < steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            level.sendParticles(ParticleTypes.SCULK_SOUL, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }
}
