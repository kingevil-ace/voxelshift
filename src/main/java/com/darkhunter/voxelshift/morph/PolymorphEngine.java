package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class PolymorphEngine {

    private static final EntityType<?>[] PEACEFUL_POLYMORPHS = {
            EntityTypes.PIG, EntityTypes.CHICKEN, EntityTypes.SHEEP,
            EntityTypes.FROG, EntityTypes.AXOLOTL, EntityTypes.RABBIT,
            EntityTypes.CAT, EntityTypes.PANDA, EntityTypes.TURTLE, EntityTypes.BEE
    };

    public static LivingEntity polymorphEntity(ServerPlayer caster, LivingEntity target, EntityType<?> explicitTargetType) {
        if (caster == null || target == null || !target.isAlive() || target == caster) return null;
        ServerLevel level = caster.level();

        if (target instanceof ServerPlayer otherPlayer) {
            MorphData a = MorphManager.get(caster.getUUID(), false);
            MorphData b = MorphManager.get(otherPlayer.getUUID(), false);
            applySwappedState(caster, b);
            applySwappedState(otherPlayer, a);
            spawnPolymorphBurst(level, caster.getEyePosition());
            spawnPolymorphBurst(level, otherPlayer.getEyePosition());
            level.playSound(null, caster.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.25F);
            caster.sendOverlayMessage(Component.literal("§d✦ Swapped morph form with §f" + otherPlayer.getName().getString() + "§d!"));
            otherPlayer.sendOverlayMessage(Component.literal("§d✦ " + caster.getName().getString() + " swapped morph forms with you!"));
            return otherPlayer;
        }

        EntityType<?> curType = target.getType();
        EntityType<?> newType = explicitTargetType;
        if (newType == null) {
            MorphData casterMorph = MorphManager.get(caster.getUUID(), false);
            EntityType<?> casterSpecies = casterMorph.isMob() ? casterMorph.resolveEntityType() : null;
            if (casterSpecies != null && casterSpecies != curType) {
                newType = casterSpecies;
            } else {

                for (int tries = 0; tries < 6; tries++) {
                    EntityType<?> cand = PEACEFUL_POLYMORPHS[level.getRandom().nextInt(PEACEFUL_POLYMORPHS.length)];
                    if (cand != curType) {
                        newType = cand;
                        break;
                    }
                }
                if (newType == null) newType = EntityTypes.PIG;
            }
        }

        if (newType == EntityTypes.PLAYER) return null;
        Entity created = newType.create(level, EntitySpawnReason.COMMAND);
        if (!(created instanceof LivingEntity replacement)) return null;

        float hpRatio = Mth.clamp(target.getHealth() / Math.max(1.0F, target.getMaxHealth()), 0.1F, 1.0F);
        replacement.setPos(target.getX(), target.getY(), target.getZ());
        replacement.setYRot(target.getYRot());
        replacement.setXRot(target.getXRot());
        replacement.setYHeadRot(target.getYHeadRot());
        replacement.setDeltaMovement(target.getDeltaMovement());
        if (target.hasCustomName()) {
            replacement.setCustomName(target.getCustomName());
            replacement.setCustomNameVisible(target.isCustomNameVisible());
        }
        replacement.setHealth(Math.max(1.0F, replacement.getMaxHealth() * hpRatio));

        String oldName = target.getType().getDescription().getString();
        String newName = newType.getDescription().getString();
        Vec3 burstPos = target.getEyePosition();

        target.discard();
        level.addFreshEntity(replacement);

        spawnPolymorphBeam(level, caster.getEyePosition(), burstPos);
        spawnPolymorphBurst(level, burstPos);
        level.playSound(null, replacement.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.35F);
        caster.sendOverlayMessage(Component.literal("§d🪄 Polymorphed §7" + oldName + " §d→ §b" + newName + "!"));
        return replacement;
    }

    public static boolean bodySwapWithMob(ServerPlayer caster, LivingEntity target) {
        return swapAppearanceWithEntity(caster, target, true);
    }

    public static boolean swapAppearanceWithEntity(ServerPlayer caster, LivingEntity target, boolean swapPositions) {
        if (caster == null || target == null || !target.isAlive() || target == caster) return false;
        ServerLevel level = caster.level();

        MorphData casterPrev = MorphManager.get(caster.getUUID(), false);
        float casterEffScale = Math.abs(casterPrev.morphScale() - 1.0F) > 0.0005F
                ? casterPrev.morphScale()
                : MorphData.sanitizeScale(caster.getScale());
        EntityDisguiseData disguiseForTarget = EntityDisguiseData.fromPlayerMorph(
                casterPrev.withScale(casterEffScale), caster.getGameProfile().name());

        Vec3 casterPos = caster.position();
        float casterYaw = caster.getYRot();
        Vec3 targetPos = target.position();
        float targetYaw = target.getYRot();

        EntityDisguiseManager.broadcastPixelTransfer(level, caster.getUUID(),
                caster.getEyePosition(), target.getEyePosition(), true, 820);
        spawnPolymorphBurst(level, caster.getEyePosition());
        spawnPolymorphBurst(level, target.getEyePosition());

        if (swapPositions) {
            caster.teleportTo(targetPos.x, targetPos.y, targetPos.z);
            caster.setYRot(targetYaw);
            target.teleportTo(casterPos.x, casterPos.y, casterPos.z);
            target.setYRot(casterYaw);
        }

        if (target instanceof ServerPlayer other) {
            MorphData otherPrev = MorphManager.get(other.getUUID(), false);
            float otherEffScale = Math.abs(otherPrev.morphScale() - 1.0F) > 0.0005F
                    ? otherPrev.morphScale()
                    : MorphData.sanitizeScale(other.getScale());
            if (otherPrev.isHuman()) {
                MorphManager.morphIntoPlayer(caster, other.getGameProfile().name());
                MorphManager.setMorphScale(caster, otherEffScale);
            } else {
                applySwappedState(caster, otherPrev.withScale(otherEffScale));
            }
            if (casterPrev.isHuman()) {
                MorphManager.morphIntoPlayer(other, caster.getGameProfile().name());
                MorphManager.setMorphScale(other, casterEffScale);
            } else {
                applySwappedState(other, casterPrev.withScale(casterEffScale));
            }
            other.sendOverlayMessage(Component.literal("§b⇄ Swapped appearance with §f" + caster.getName().getString() + "!"));
        } else if (target.getType() != EntityTypes.PLAYER) {
            ModCompatEngine.recordObservedMobEquipment(target);
            EntityDisguiseData targetExisting = EntityDisguiseManager.get(target);
            float targetNaturalScale = MorphData.sanitizeScale(target.getScale());
            if (targetExisting.isActive()) {
                applyDisguiseToPlayer(caster, targetExisting);
            } else {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
                int worldVariant = MobVariantRegistry.extractVariantIndex(target);
                MorphManager.morphIntoMobForced(caster, id, worldVariant);
                if (Math.abs(MorphManager.get(caster.getUUID(), false).morphScale() - targetNaturalScale) > 0.0005F) {
                    MorphManager.setMorphScale(caster, targetNaturalScale);
                }
            }

            EntityDisguiseData effectiveForTarget = disguiseForTarget.isNaturalSelfOf(target)
                    ? EntityDisguiseData.NONE
                    : disguiseForTarget;
            EntityDisguiseManager.applyDisguise(null, target, effectiveForTarget);
        }

        level.playSound(null, caster.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.05F, 1.2F);
        String mobDesc = disguiseForTarget.isNaturalSelfOf(target) ? "Original Form" : disguiseForTarget.describe();
        caster.sendOverlayMessage(Component.literal((swapPositions ? "§b⇄ Body & Shape Swapped" : "§b⇄ Shape Swapped")
                + " with §f" + target.getType().getDescription().getString()
                + " §7(Mob: §e" + mobDesc + "§7 • Hitbox & AI synced!)"));
        return true;
    }

    private static void applyDisguiseToPlayer(ServerPlayer player, EntityDisguiseData d) {
        float sc = d.scale();
        switch (d.kind()) {
            case CHIMERA -> {
                ChimeraSpec ch = d.resolveChimera();
                if (ch != null) {
                    MorphManager.morphIntoChimeraForced(player, ch, sc);
                    return;
                }
            }
            case MOB -> {
                if (d.entityTypeId() != null) MorphManager.morphIntoMobForced(player, d.entityTypeId(), -1);
            }
            case BLOCK -> MorphManager.morphIntoBlock(player, d.blockState(), player.getYRot());
            case PLAYER, SKIN_IMPRINT -> {

                if (d.playerName() != null && d.playerName().equalsIgnoreCase(player.getGameProfile().name())) {
                    MorphManager.morphIntoHuman(player);
                } else {
                    MorphManager.morphIntoPlayer(player, d.playerName());
                }
            }
            default -> MorphManager.morphIntoHuman(player);
        }
        if (Math.abs(MorphManager.get(player.getUUID(), false).morphScale() - sc) > 0.0005F) {
            MorphManager.setMorphScale(player, sc);
        }
    }

    private static void applySwappedState(ServerPlayer player, MorphData targetState) {
        if (targetState == null || targetState.isHuman()) {
            MorphManager.morphIntoHuman(player);
        } else if (targetState.isBlock()) {
            MorphManager.morphIntoBlock(player, targetState.blockState(), player.getYRot());
        } else if (targetState.isPlayerDisguise()) {
            MorphManager.morphIntoPlayer(player, targetState.playerName());
        } else if (targetState.isChimera() && targetState.resolveChimera() != null) {
            MorphManager.morphIntoChimeraForced(player, targetState.resolveChimera(), targetState.morphScale());
            return;
        } else if (targetState.isPack()) {
            MorphManager.morphIntoPack(player, targetState.packId());
        } else if (targetState.isMob() && targetState.entityTypeId() != null) {
            MorphManager.morphIntoMobForced(player, targetState.entityTypeId(), targetState.variantIndex());
        }
        float sc = targetState != null ? targetState.morphScale() : 1.0F;
        if (Math.abs(MorphManager.get(player.getUUID(), false).morphScale() - sc) > 0.0005F) {
            MorphManager.setMorphScale(player, sc);
        }
    }

    private static void spawnPolymorphBurst(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y, pos.z, 26, 0.5, 0.6, 0.5, 0.12);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 14, 0.4, 0.5, 0.4, 0.08);
    }

    private static void spawnPolymorphBeam(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        int steps = Math.max(6, Math.min(48, (int) (delta.length() * 2.2)));
        for (int i = 1; i < steps; i++) {
            Vec3 p = from.add(delta.scale(i / (double) steps));
            level.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.0);
        }
    }

    public static ChimeraSpec fuseTwoCreaturesAndMorph(ServerPlayer player, EntityType<?> bodyType, EntityType<?> donorType) {
        if (player == null || bodyType == null || donorType == null
                || bodyType == EntityTypes.PLAYER || donorType == EntityTypes.PLAYER) {
            return null;
        }
        Identifier bodyId = BuiltInRegistries.ENTITY_TYPE.getKey(bodyType);
        Identifier donorId = BuiltInRegistries.ENTITY_TYPE.getKey(donorType);

        Identifier headId = null;
        Identifier armsId = null;
        Identifier legsId = null;
        Identifier wingsId = null;

        if (ChimeraSpec.getRecommendedWingDonors().contains(donorId)) {
            wingsId = donorId;
        } else if (bodyType == EntityTypes.SPIDER && donorType == EntityTypes.PIG) {
            headId = donorId;
        } else if (ChimeraSpec.getRecommendedArmDonors().contains(donorId) && bodyType != donorType) {
            armsId = donorId;
            if (donorType == EntityTypes.ENDERMAN || donorType == EntityTypes.WARDEN) {
                legsId = donorId;
            }
        } else {
            headId = donorId;
        }

        if (headId == null && armsId == null && legsId == null && wingsId == null) {
            headId = donorId;
        }

        String name = (bodyType == EntityTypes.SPIDER && donorType == EntityTypes.PIG)
                ? "SpiderPig"
                : (donorType.getDescription().getString() + "-" + bodyType.getDescription().getString());
        ChimeraSpec spec = new ChimeraSpec(name, bodyId, headId, armsId, legsId, wingsId, bodyId, donorId, donorId);
        MorphManager.morphIntoChimera(player, spec, MorphManager.get(player.getUUID(), false).morphScale());

        ServerLevel level = player.level();
        spawnPolymorphBurst(level, player.getEyePosition());
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.35F);
        player.sendOverlayMessage(Component.literal("§d⚗ LIVE DNA FUSION: §f" + bodyType.getDescription().getString()
                + " §d+ §f" + donorType.getDescription().getString() + " §d→ §e" + spec.name() + "!"));
        return spec;
    }

    public static ChimeraSpec fuseNearestTwoMobs(ServerPlayer player) {
        if (player == null) return null;
        ServerLevel level = player.level();
        java.util.List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(20.0),
                e -> e != player && e.isAlive() && !(e instanceof ServerPlayer) && !MorphDecoyManager.isDecoy(e));
        nearby.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        if (nearby.size() < 2) {
            player.sendOverlayMessage(Component.literal("§7⚗ Need at least 2 nearby creatures within 20m to run Live DNA Fusion!"));
            return null;
        }
        LivingEntity a = nearby.get(0);
        LivingEntity b = nearby.get(1);
        spawnPolymorphBeam(level, a.getEyePosition(), player.getEyePosition());
        spawnPolymorphBeam(level, b.getEyePosition(), player.getEyePosition());
        return fuseTwoCreaturesAndMorph(player, a.getType(), b.getType());
    }

    public static ChimeraSpec fuseWithLookTargetOrNearest(ServerPlayer player, LivingEntity lookedAt) {
        if (player == null) return null;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (lookedAt != null && lookedAt.isAlive() && !(lookedAt instanceof ServerPlayer)
                && cur.isMob() && cur.resolveEntityType() != null && cur.resolveEntityType() != lookedAt.getType()) {
            spawnPolymorphBeam(player.level(), lookedAt.getEyePosition(), player.getEyePosition());
            return fuseTwoCreaturesAndMorph(player, cur.resolveEntityType(), lookedAt.getType());
        }
        return fuseNearestTwoMobs(player);
    }
}
