package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.network.EntityDisguiseSyncPayload;
import com.darkhunter.voxelshift.network.VoxelTransferEffectPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EntityDisguiseManager {
    private static final String TAG_BRUSH_WIRE = "voxelshift_disguise_wire";
    private static final String TAG_BRUSH_LABEL = "voxelshift_disguise_label";

    private static final Map<UUID, EntityDisguiseData> SERVER_DISGUISES = new ConcurrentHashMap<>();
    private static final Map<UUID, EntityDisguiseData> CLIENT_DISGUISES = new ConcurrentHashMap<>();

    private static final Map<UUID, EntityDisguiseData> PLAYER_PRESETS = new ConcurrentHashMap<>();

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
            if (target instanceof EntityDisguiseHolder holder) {
                holder.voxelshift$setSavedDisguise(EntityDisguiseData.NONE);
            }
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
        target.refreshDimensions();
        if (server != null) broadcast(server, target.getUUID(), disguise);

        level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 0.8, target.getZ(), 20, 0.45, 0.5, 0.45, 0.08);
        level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.95F, 1.25F);
        if (actor != null) {
            actor.sendOverlayMessage(Component.literal("§b🎭 Disguised §f" + target.getType().getDescription().getString()
                    + " §b→ §e" + disguise.describe() + " §7(AI Kept!)"));
        }
        return true;
    }

    public static void tickDisguisedMobs(ServerLevel level) {
        if (level == null || SERVER_DISGUISES.isEmpty()) return;
        for (Map.Entry<UUID, EntityDisguiseData> entry : SERVER_DISGUISES.entrySet()) {
            EntityDisguiseData d = entry.getValue();
            if (d == null || !d.isActive()) continue;
            net.minecraft.world.entity.Entity raw = level.getEntity(entry.getKey());
            if (!(raw instanceof LivingEntity mob) || !mob.isAlive() || UniversalMountManager.isControlledMount(mob)) continue;

            net.minecraft.world.entity.EntityType<?> targetType = null;
            if (d.kind() == EntityDisguiseData.Kind.MOB) {
                targetType = d.resolveEntityType();
            } else if (d.kind() == EntityDisguiseData.Kind.CHIMERA && d.resolveChimera() != null) {
                targetType = d.resolveChimera().resolveBody();
            }
            if (targetType == null || targetType == mob.getType()) continue;

            MobProfile prof = MobProfileRegistry.get(targetType, level);
            Vec3 v = mob.getDeltaMovement();
            double dx = mob.getX() - mob.xo;
            double dz = mob.getZ() - mob.zo;
            double horizSq = Math.max(v.x * v.x + v.z * v.z, dx * dx + dz * dz);

            boolean isHopper = targetType == net.minecraft.world.entity.EntityTypes.SLIME
                    || targetType == net.minecraft.world.entity.EntityTypes.MAGMA_CUBE
                    || targetType == net.minecraft.world.entity.EntityTypes.SULFUR_CUBE
                    || targetType == net.minecraft.world.entity.EntityTypes.RABBIT
                    || targetType == net.minecraft.world.entity.EntityTypes.FROG;
            if (isHopper && mob.onGround() && !mob.isInWater() && horizSq > 0.0012 && mob.tickCount % 12 == 0) {
                double hopY = (targetType == net.minecraft.world.entity.EntityTypes.RABBIT) ? 0.36 : 0.44;
                mob.setDeltaMovement(v.x * 1.25, hopY, v.z * 1.25);
                mob.hurtMarked = true;
                if (targetType == net.minecraft.world.entity.EntityTypes.SLIME
                        || targetType == net.minecraft.world.entity.EntityTypes.MAGMA_CUBE
                        || targetType == net.minecraft.world.entity.EntityTypes.SULFUR_CUBE) {
                    level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 0.55F, 1.0F);
                }
            } else if (prof != null && prof.has(MobProfile.Trait.CAN_FLY)) {
                mob.fallDistance = 0.0F;
                boolean groundClose = !level.getBlockState(mob.blockPosition().below(2)).isAir();
                if (mob.onGround() || (groundClose && v.y < 0.06)) {
                    mob.setDeltaMovement(v.x * 1.08, 0.16, v.z * 1.08);
                    mob.hurtMarked = true;
                } else if (v.y < -0.05) {
                    mob.setDeltaMovement(v.x, -0.02, v.z);
                }
            } else if (prof != null && prof.has(MobProfile.Trait.WALL_CLIMB) && mob.horizontalCollision) {
                mob.setDeltaMovement(v.x, 0.22, v.z);
                mob.fallDistance = 0.0F;
            } else if (prof != null && prof.has(MobProfile.Trait.FAST_SWIM) && mob.isInWater() && horizSq > 0.001) {
                mob.setDeltaMovement(v.x * 1.15, v.y, v.z * 1.15);
            }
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
