package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.network.EntityDisguiseSyncPayload;
import com.darkhunter.voxelshift.network.VoxelTransferEffectPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EntityDisguiseManager {
    private static final String TAG_BRUSH_WIRE = "voxelshift_disguise_wire";
    private static final String TAG_BRUSH_LABEL = "voxelshift_disguise_label";

    private static final Identifier MOD_DISGUISE_HP = VoxelShiftMod.id("disguise_scale_hp");
    private static final Identifier MOD_DISGUISE_DMG = VoxelShiftMod.id("disguise_scale_dmg");
    private static final Identifier MOD_DISGUISE_STEP = VoxelShiftMod.id("disguise_scale_step");
    private static final Identifier MOD_DISGUISE_KB = VoxelShiftMod.id("disguise_scale_kb");
    private static final Identifier MOD_DISGUISE_SPEED = VoxelShiftMod.id("disguise_scale_speed");

    private static final class CubeWalkState {
        float wanderYaw = 0.0F;
        int phaseTicks = 0;
        boolean walking = true;
    }

    private static final Map<UUID, EntityDisguiseData> SERVER_DISGUISES = new ConcurrentHashMap<>();
    private static final Map<UUID, EntityDisguiseData> CLIENT_DISGUISES = new ConcurrentHashMap<>();
    private static final Map<UUID, EntityDisguiseData> PLAYER_PRESETS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_DISGUISE_HOP_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, CubeWalkState> CUBE_WALK_STATES = new ConcurrentHashMap<>();

    public static boolean isHopperType(EntityType<?> type) {
        return type == EntityTypes.SLIME
                || type == EntityTypes.MAGMA_CUBE
                || type == EntityTypes.SULFUR_CUBE
                || type == EntityTypes.RABBIT
                || type == EntityTypes.FROG;
    }

    public static boolean isNativeFlyer(LivingEntity mob) {
        if (mob == null) return false;
        EntityType<?> t = mob.getType();
        if (t == EntityTypes.BAT || t == EntityTypes.BEE || t == EntityTypes.PHANTOM
                || t == EntityTypes.ALLAY || t == EntityTypes.BLAZE || t == EntityTypes.GHAST
                || t == EntityTypes.HAPPY_GHAST || t == EntityTypes.PARROT || t == EntityTypes.VEX
                || t == EntityTypes.WITHER || t == EntityTypes.ENDER_DRAGON) {
            return true;
        }
        MobProfile p = MobProfileRegistry.get(t, mob.level());
        return p != null && p.has(MobProfile.Trait.CAN_FLY);
    }

    public static boolean shouldSuppressNativeHop(LivingEntity mob) {
        if (mob == null || mob instanceof net.minecraft.world.entity.player.Player) return false;
        boolean nativelyHops = (mob instanceof AbstractCubeMob) || isHopperType(mob.getType());
        if (!nativelyHops) return false;
        EntityDisguiseData d = get(mob);
        if (d == null || !d.isActive() || d.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) return false;
        if (d.kind() == EntityDisguiseData.Kind.PLAYER || d.kind() == EntityDisguiseData.Kind.BLOCK) {
            return true;
        }
        EntityType<?> targetType = resolveDisguiseTargetType(d);
        return targetType == null || !isHopperType(targetType);
    }

    public static EntityType<?> resolveEffectiveLocomotionType(LivingEntity mob) {
        if (mob == null) return null;
        EntityDisguiseData d = get(mob);
        if (d == null || !d.isActive() || d.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            return mob.getType();
        }
        if (d.kind() == EntityDisguiseData.Kind.PLAYER || d.kind() == EntityDisguiseData.Kind.BLOCK) {
            return null;
        }
        return resolveDisguiseTargetType(d);
    }

    private static EntityType<?> resolveDisguiseTargetType(EntityDisguiseData d) {
        if (d == null || !d.isActive()) return null;
        if (d.kind() == EntityDisguiseData.Kind.MOB) return d.resolveEntityType();
        if (d.kind() == EntityDisguiseData.Kind.CHIMERA && d.resolveChimera() != null) {
            return d.resolveChimera().resolveBody();
        }
        return null;
    }

    public static EntityDisguiseData get(net.minecraft.world.entity.Entity entity) {
        if (entity == null || entity.level() == null) return EntityDisguiseData.NONE;
        if (entity.level().isClientSide()) {
            return getClient(entity.getUUID());
        }
        EntityDisguiseData mapVal = getServer(entity.getUUID());
        if (mapVal != null && mapVal.isActive()) return mapVal;
        if (entity instanceof EntityDisguiseHolder holder) {
            EntityDisguiseData saved = holder.voxelshift$getSavedDisguise();
            if (saved != null && saved.isActive()) return saved;
        }
        return EntityDisguiseData.NONE;
    }

    public static EntityDisguiseData getServer(UUID entityUuid) {
        return entityUuid != null ? SERVER_DISGUISES.getOrDefault(entityUuid, EntityDisguiseData.NONE) : EntityDisguiseData.NONE;
    }

    public static EntityDisguiseData getClient(UUID entityUuid) {
        return entityUuid != null ? CLIENT_DISGUISES.getOrDefault(entityUuid, EntityDisguiseData.NONE) : EntityDisguiseData.NONE;
    }

    public static void setPlayerPreset(UUID playerUuid, EntityDisguiseData data) {
        if (playerUuid == null) return;
        if (data == null || !data.isActive()) PLAYER_PRESETS.remove(playerUuid);
        else PLAYER_PRESETS.put(playerUuid, data);
    }

    public static EntityDisguiseData getPlayerPreset(ServerPlayer player) {
        if (player == null) return EntityDisguiseData.NONE;
        EntityDisguiseData saved = PLAYER_PRESETS.get(player.getUUID());
        if (saved != null && saved.isActive()) return saved;
        return EntityDisguiseData.fromPlayerMorph(MorphManager.get(player.getUUID(), false), player.getGameProfile().name());
    }

    public static void setClientDisguise(UUID entityUuid, EntityDisguiseData data) {
        if (entityUuid == null) return;
        if (data == null || !data.isActive()) {
            CLIENT_DISGUISES.remove(entityUuid);
        } else {
            CLIENT_DISGUISES.put(entityUuid, data);
        }
    }

    public static void clearClientDisguises() {
        CLIENT_DISGUISES.clear();
    }

    public static void clearServerEntity(UUID entityUuid, MinecraftServer server) {
        if (entityUuid == null) return;
        LAST_DISGUISE_HOP_TICK.remove(entityUuid);
        CUBE_WALK_STATES.remove(entityUuid);
        if (SERVER_DISGUISES.remove(entityUuid) != null && server != null) {
            broadcast(server, entityUuid, EntityDisguiseData.NONE);
        }
    }

    public static void restoreFromNbt(LivingEntity target, EntityDisguiseData disguise) {
        if (target == null || disguise == null || !disguise.isActive()) return;
        if (target instanceof EntityDisguiseHolder holder) {
            holder.voxelshift$setSavedDisguise(disguise);
        }
        SERVER_DISGUISES.put(target.getUUID(), disguise);
        applyDisguiseAttributes(target, disguise);
        target.refreshDimensions();
        if (target.level() instanceof ServerLevel sl && sl.getServer() != null) {
            broadcast(sl.getServer(), target.getUUID(), disguise);
        }
    }

    public static boolean applyDisguise(ServerPlayer actor, LivingEntity target, EntityDisguiseData disguise) {
        if (target == null || !target.isAlive()) return false;
        ServerLevel level = (ServerLevel) target.level();
        MinecraftServer server = level.getServer();

        if (disguise != null && disguise.isNaturalSelfOf(target)) {
            disguise = EntityDisguiseData.NONE;
        }

        if (disguise == null || !disguise.isActive()) {
            SERVER_DISGUISES.remove(target.getUUID());
            LAST_DISGUISE_HOP_TICK.remove(target.getUUID());
            CUBE_WALK_STATES.remove(target.getUUID());
            if (target instanceof EntityDisguiseHolder holder) {
                holder.voxelshift$setSavedDisguise(EntityDisguiseData.NONE);
            }
            clearDisguiseAttributes(target);
            target.refreshDimensions();
            if (server != null) broadcast(server, target.getUUID(), EntityDisguiseData.NONE);
            level.sendParticles(ParticleTypes.POOF, target.getX(), target.getY() + 0.7, target.getZ(), 16, 0.4, 0.4, 0.4, 0.06);
            level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.85F, 0.9F);
            if (actor != null) {
                actor.sendOverlayMessage(Component.literal("§7🎭 Cleared disguise on §f" + target.getType().getDescription().getString()));
            }
            return true;
        }

        SERVER_DISGUISES.put(target.getUUID(), disguise);
        if (target instanceof EntityDisguiseHolder holder) {
            holder.voxelshift$setSavedDisguise(disguise);
        }
        applyDisguiseAttributes(target, disguise);
        target.refreshDimensions();
        if (server != null) broadcast(server, target.getUUID(), disguise);

        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 0.8, target.getZ(), 20, 0.45, 0.5, 0.45, 0.08);
        level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.95F, 1.25F);
        if (actor != null) {
            actor.sendOverlayMessage(Component.literal("§b🎭 Transformed §f" + target.getType().getDescription().getString()
                    + " §b→ §e" + disguise.describe()));
        }
        return true;
    }

    private static void clearDisguiseAttributes(LivingEntity target) {
        if (target == null) return;
        float oldMax = Math.max(1.0F, target.getMaxHealth());
        float hpRatio = Mth.clamp(target.getHealth() / oldMax, 0.05F, 1.0F);
        removeAttr(target, Attributes.MAX_HEALTH, MOD_DISGUISE_HP);
        removeAttr(target, Attributes.ATTACK_DAMAGE, MOD_DISGUISE_DMG);
        removeAttr(target, Attributes.STEP_HEIGHT, MOD_DISGUISE_STEP);
        removeAttr(target, Attributes.KNOCKBACK_RESISTANCE, MOD_DISGUISE_KB);
        removeAttr(target, Attributes.MOVEMENT_SPEED, MOD_DISGUISE_SPEED);
        float newMax = Math.max(1.0F, target.getMaxHealth());
        target.setHealth(Mth.clamp(newMax * hpRatio, 1.0F, newMax));
    }

    private static void applyDisguiseAttributes(LivingEntity target, EntityDisguiseData d) {
        if (target == null || d == null || !d.isActive()) return;
        float oldMax = Math.max(1.0F, target.getMaxHealth());
        float hpRatio = Mth.clamp(target.getHealth() / oldMax, 0.05F, 1.0F);

        removeAttr(target, Attributes.MAX_HEALTH, MOD_DISGUISE_HP);
        removeAttr(target, Attributes.ATTACK_DAMAGE, MOD_DISGUISE_DMG);
        removeAttr(target, Attributes.STEP_HEIGHT, MOD_DISGUISE_STEP);
        removeAttr(target, Attributes.KNOCKBACK_RESISTANCE, MOD_DISGUISE_KB);
        removeAttr(target, Attributes.MOVEMENT_SPEED, MOD_DISGUISE_SPEED);

        float sc = EntityDisguiseData.sanitizeScale(d.scale());
        float phys = MorphData.clampPhysicalScale(sc);
        double stepAdd = shouldSuppressNativeHop(target) ? 0.55 : 0.0;

        if (sc > 1.01F) {
            double hpMult = Math.min(19.0, Math.pow(sc, 0.65) - 1.0);
            putAttr(target, Attributes.MAX_HEALTH, MOD_DISGUISE_HP, hpMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            putAttr(target, Attributes.ATTACK_DAMAGE, MOD_DISGUISE_DMG, Math.min(6.0, (phys - 1.0) * 0.55), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            putAttr(target, Attributes.KNOCKBACK_RESISTANCE, MOD_DISGUISE_KB, Math.min(0.95, (phys - 1.0) * 0.18), AttributeModifier.Operation.ADD_VALUE);
            putAttr(target, Attributes.MOVEMENT_SPEED, MOD_DISGUISE_SPEED, Math.min(0.65, (phys - 1.0) * 0.08), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            stepAdd = Math.max(stepAdd, Math.min(6.0, (phys - 1.0) * 0.85));
        } else if (sc < 0.99F) {
            double tinyHpMult = Math.max(-0.85, Math.pow(Math.max(0.0001, sc), 0.35) - 1.0);
            putAttr(target, Attributes.MAX_HEALTH, MOD_DISGUISE_HP, tinyHpMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            putAttr(target, Attributes.ATTACK_DAMAGE, MOD_DISGUISE_DMG, Math.max(-0.55, (phys - 1.0) * 0.45), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        if (stepAdd > 0.01) {
            putAttr(target, Attributes.STEP_HEIGHT, MOD_DISGUISE_STEP, stepAdd, AttributeModifier.Operation.ADD_VALUE);
        }

        float newMax = Math.max(1.0F, target.getMaxHealth());
        target.setHealth(Mth.clamp(newMax * hpRatio, 1.0F, newMax));
    }

    private static void putAttr(LivingEntity e, Holder<Attribute> attr, Identifier id, double val, AttributeModifier.Operation op) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst != null) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, val, op));
        }
    }

    private static void removeAttr(LivingEntity e, Holder<Attribute> attr, Identifier id) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst != null) {
            inst.removeModifier(id);
        }
    }

    public static void tickDisguisedMobs(ServerLevel level) {
        if (level == null || SERVER_DISGUISES.isEmpty()) return;
        for (Map.Entry<UUID, EntityDisguiseData> entry : SERVER_DISGUISES.entrySet()) {
            EntityDisguiseData d = entry.getValue();
            if (d == null || !d.isActive() || d.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) continue;
            net.minecraft.world.entity.Entity raw = level.getEntity(entry.getKey());
            if (!(raw instanceof LivingEntity mob) || !mob.isAlive() || UniversalMountManager.isControlledMount(mob)) continue;

            EntityType<?> targetType = resolveDisguiseTargetType(d);
            if (d.kind() == EntityDisguiseData.Kind.MOB && targetType == mob.getType()) continue;

            MobProfile prof = targetType != null ? MobProfileRegistry.get(targetType, level) : null;
            boolean targetIsHopper = targetType != null && isHopperType(targetType);
            boolean targetCanFly = prof != null && prof.has(MobProfile.Trait.CAN_FLY);
            boolean targetClimbs = prof != null && prof.has(MobProfile.Trait.WALL_CLIMB);
            boolean targetFastSwim = prof != null && prof.has(MobProfile.Trait.FAST_SWIM);
            boolean nativeFlyer = isNativeFlyer(mob);

            Vec3 v = mob.getDeltaMovement();
            double velHorizSq = v.x * v.x + v.z * v.z;
            double dx = mob.getX() - mob.xo;
            double dz = mob.getZ() - mob.zo;
            double moveHorizSq = dx * dx + dz * dz;
            double horizSq = moveHorizSq < 4.0 ? Math.max(velHorizSq, moveHorizSq) : velHorizSq;

            if ((mob instanceof AbstractCubeMob || mob.getType() == EntityTypes.RABBIT) && !targetIsHopper) {
                tickCubeMobAsNonHopper(level, mob, targetCanFly, targetClimbs, prof);
                continue;
            }

            if (nativeFlyer && !targetCanFly) {
                mob.setNoGravity(false);
                if (!mob.onGround() && !mob.isInWater()) {
                    mob.fallDistance = 0.0F;
                    if (v.y > -0.14) {
                        mob.setDeltaMovement(v.x, Math.min(v.y, -0.16), v.z);
                        mob.hurtMarked = true;
                        v = mob.getDeltaMovement();
                    }
                }
            }

            if (targetIsHopper && !isHopperType(mob.getType())) {
                if (mob.onGround() && !mob.isInWater() && horizSq > 0.0008) {
                    int lastHop = LAST_DISGUISE_HOP_TICK.getOrDefault(mob.getUUID(), -100);
                    if (mob.tickCount - lastHop >= 8 || mob.tickCount < lastHop) {
                        LAST_DISGUISE_HOP_TICK.put(mob.getUUID(), mob.tickCount);
                        double hopY = (targetType == EntityTypes.RABBIT) ? 0.36 : 0.44;
                        mob.setDeltaMovement(v.x * 1.22, hopY, v.z * 1.22);
                        mob.hurtMarked = true;
                        if (targetType == EntityTypes.SLIME || targetType == EntityTypes.MAGMA_CUBE || targetType == EntityTypes.SULFUR_CUBE) {
                            level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 0.55F, 1.0F);
                        }
                    }
                }
            } else if (targetCanFly && !nativeFlyer) {
                mob.fallDistance = 0.0F;
                boolean groundClose = !level.getBlockState(mob.blockPosition().below(2)).isAir();
                double fx = v.x;
                double fz = v.z;
                if (!mob.onGround() && velHorizSq < 0.012) {
                    float yawRad = (float) Math.toRadians(mob.getYRot());
                    double spd = prof != null ? Mth.clamp(prof.speedMultiplier * 0.14, 0.08, 0.22) : 0.14;
                    fx = Mth.lerp(0.28, v.x, -Mth.sin(yawRad) * spd);
                    fz = Mth.lerp(0.28, v.z, Mth.cos(yawRad) * spd);
                }
                if (mob.onGround() || (groundClose && v.y < 0.06)) {
                    mob.setDeltaMovement(fx * 1.05, 0.16, fz * 1.05);
                    mob.hurtMarked = true;
                } else if (v.y < -0.05) {
                    mob.setDeltaMovement(fx, -0.02, fz);
                    mob.hurtMarked = true;
                } else if (fx != v.x || fz != v.z) {
                    mob.setDeltaMovement(fx, v.y, fz);
                    mob.hurtMarked = true;
                }
            } else if (targetClimbs && mob.horizontalCollision) {
                mob.setDeltaMovement(v.x, 0.22, v.z);
                mob.fallDistance = 0.0F;
            } else if (targetFastSwim && mob.isInWater() && horizSq > 0.001) {
                mob.setDeltaMovement(v.x * 1.15, v.y, v.z * 1.15);
            }
        }
    }

    private static void tickCubeMobAsNonHopper(
            ServerLevel level, LivingEntity mob, boolean targetCanFly, boolean targetClimbs, MobProfile prof
    ) {
        CubeWalkState ws = CUBE_WALK_STATES.computeIfAbsent(mob.getUUID(), k -> {
            CubeWalkState s = new CubeWalkState();
            s.wanderYaw = mob.getYRot();
            s.phaseTicks = 30 + level.getRandom().nextInt(35);
            s.walking = true;
            return s;
        });

        Vec3 v = mob.getDeltaMovement();
        double walkSpeed = prof != null ? Mth.clamp(prof.speedMultiplier * 0.16, 0.10, 0.24) : 0.16;

        LivingEntity chaseTarget = (mob instanceof Mob m) ? m.getTarget() : null;
        boolean hasTarget = chaseTarget != null && chaseTarget.isAlive() && chaseTarget.distanceToSqr(mob) > 1.2;

        float desiredYaw;
        boolean shouldMove;
        if (hasTarget) {
            double tdx = chaseTarget.getX() - mob.getX();
            double tdz = chaseTarget.getZ() - mob.getZ();
            desiredYaw = (float) (Math.toDegrees(Math.atan2(tdz, tdx)) - 90.0);
            shouldMove = true;
        } else {
            ws.phaseTicks--;
            if (ws.phaseTicks <= 0) {
                ws.walking = !ws.walking;
                ws.phaseTicks = ws.walking ? (35 + level.getRandom().nextInt(45)) : (18 + level.getRandom().nextInt(28));
                if (ws.walking) {
                    ws.wanderYaw = Mth.wrapDegrees(ws.wanderYaw + (level.getRandom().nextFloat() - 0.5F) * 140.0F);
                }
            }
            if (mob.horizontalCollision && ws.walking) {
                ws.wanderYaw = Mth.wrapDegrees(ws.wanderYaw + 110.0F + level.getRandom().nextFloat() * 70.0F);
            }
            desiredYaw = ws.wanderYaw;
            shouldMove = ws.walking;
        }

        double vy = v.y;
        if (targetCanFly) {
            mob.fallDistance = 0.0F;
            boolean low = !level.getBlockState(mob.blockPosition().below(2)).isAir();
            vy = (mob.onGround() || low) ? 0.16 : Math.max(-0.02, vy * 0.7);
        } else if (targetClimbs && mob.horizontalCollision) {
            vy = 0.22;
            mob.fallDistance = 0.0F;
        } else if (!mob.isInWater() && vy > 0.10) {
            vy = 0.0;
        }

        if (shouldMove) {
            float yawRad = (float) Math.toRadians(desiredYaw);
            double mx = -Mth.sin(yawRad) * walkSpeed;
            double mz = Mth.cos(yawRad) * walkSpeed;
            mob.setYRot(desiredYaw);
            mob.yBodyRot = desiredYaw;
            mob.setYHeadRot(desiredYaw);
            mob.setDeltaMovement(Mth.lerp(0.45, v.x, mx), vy, Mth.lerp(0.45, v.z, mz));
            mob.hurtMarked = true;
        } else {
            mob.setDeltaMovement(v.x * 0.65, vy, v.z * 0.65);
        }
    }

    public static void syncAllToJoiningPlayer(ServerPlayer joining) {
        if (joining == null || SERVER_DISGUISES.isEmpty()) return;
        for (Map.Entry<UUID, EntityDisguiseData> entry : SERVER_DISGUISES.entrySet()) {
            ServerPlayNetworking.send(joining, new EntityDisguiseSyncPayload(entry.getKey(), entry.getValue()));
        }
    }

    public static void broadcastPixelTransfer(
            ServerLevel level, UUID sourcePlayerUuid,
            Vec3 from, Vec3 to, boolean bidirectional, int durationMs
    ) {
        if (level == null || level.getServer() == null) return;
        VoxelTransferEffectPayload pkt = new VoxelTransferEffectPayload(
                sourcePlayerUuid, from.x, from.y, from.z, to.x, to.y, to.z, bidirectional, durationMs);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.position().distanceToSqr(from) < 64.0 * 64.0 || viewer.position().distanceToSqr(to) < 64.0 * 64.0) {
                ServerPlayNetworking.send(viewer, pkt);
            }
        }
    }

    private static void broadcast(MinecraftServer server, UUID entityUuid, EntityDisguiseData data) {
        EntityDisguiseSyncPayload pkt = new EntityDisguiseSyncPayload(entityUuid, data == null ? EntityDisguiseData.NONE : data);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, pkt);
        }
    }

    public static void writeBrushTarget(ItemStack stack, EntityDisguiseData disguise) {
        if (stack == null || stack.isEmpty()) return;
        CompoundTag tag = new CompoundTag();
        String wire = disguise != null ? disguise.encodeWire() : "";
        String label = disguise != null && disguise.isActive() ? disguise.describe() : "Copy My Skin";
        tag.putString(TAG_BRUSH_WIRE, wire);
        tag.putString(TAG_BRUSH_LABEL, label);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(
                wire.isEmpty() ? "§b🎭 Disguise Brush §7(Click Air to Pick)" : ("§b🎭 Disguise Brush: §f" + label)));
    }

    public static EntityDisguiseData readBrushTarget(ItemStack stack, ServerPlayer fallbackOwner) {
        if (stack != null && !stack.isEmpty()) {
            CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
            if (cd != null) {
                String wire = cd.copyTag().getStringOr(TAG_BRUSH_WIRE, "");
                if (!wire.isEmpty()) {
                    EntityDisguiseData parsed = EntityDisguiseData.decodeWire(wire);
                    if (parsed.isActive()) return parsed;
                }
            }
        }

        if (fallbackOwner != null) {
            return EntityDisguiseData.fromPlayerMorph(MorphManager.get(fallbackOwner.getUUID(), false), fallbackOwner.getGameProfile().name());
        }
        return EntityDisguiseData.NONE;
    }
}
