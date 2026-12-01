package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.network.MorphSyncPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphManager {
    public static final long HEALTH_MEMORY_TICKS = 3600L;

    private record FormHealthMemory(float missingHp, long savedGameTime) {}

    private static final Map<UUID, MorphData> SERVER_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, MorphData> CLIENT_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> RECENT_COMBAT_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, FormHealthMemory>> FORM_HEALTH_MEMORY = new ConcurrentHashMap<>();

    private static final Identifier MOD_HEALTH = VoxelShiftMod.id("morph_max_health");
    private static final Identifier MOD_SPEED = VoxelShiftMod.id("morph_move_speed");
    private static final Identifier MOD_DAMAGE = VoxelShiftMod.id("morph_attack_damage");
    private static final Identifier MOD_ARMOR = VoxelShiftMod.id("morph_armor");
    private static final Identifier MOD_KB_RES = VoxelShiftMod.id("morph_kb_res");
    private static final Identifier MOD_STEP = VoxelShiftMod.id("morph_step_height");
    private static final Identifier MOD_JUMP = VoxelShiftMod.id("morph_jump");
    private static final Identifier MOD_CAMERA = VoxelShiftMod.id("morph_camera_dist");
    private static final Identifier MOD_FALL_MULT = VoxelShiftMod.id("morph_fall_mult");
    private static final Identifier MOD_SAFE_FALL = VoxelShiftMod.id("morph_safe_fall");
    private static final Identifier MOD_SCALE = VoxelShiftMod.id("morph_scale");
    private static final Identifier MOD_SCALE_ENTITY_REACH = VoxelShiftMod.id("morph_scale_entity_reach");
    private static final Identifier MOD_SCALE_BLOCK_REACH = VoxelShiftMod.id("morph_scale_block_reach");
    private static final Identifier MOD_SCALE_STEP = VoxelShiftMod.id("morph_scale_step");
    private static final Identifier MOD_SCALE_CAMERA = VoxelShiftMod.id("morph_scale_camera");
    private static final Identifier MOD_SCALE_JUMP = VoxelShiftMod.id("morph_scale_jump");
    private static final Identifier MOD_SCALE_SAFE_FALL = VoxelShiftMod.id("morph_scale_safe_fall");
    private static final Identifier MOD_SCALE_DAMAGE = VoxelShiftMod.id("morph_scale_damage");
    private static final Identifier MOD_SCALE_HEALTH = VoxelShiftMod.id("morph_scale_health");
    private static final Identifier MOD_SCALE_KNOCKBACK = VoxelShiftMod.id("morph_scale_knockback");
    private static final Identifier MOD_SCALE_SPEED = VoxelShiftMod.id("morph_scale_speed");

    private static volatile java.util.function.BooleanSupplier clientLocalModeChecker = () -> false;

    public static void setClientLocalModeChecker(java.util.function.BooleanSupplier checker) {
        clientLocalModeChecker = checker != null ? checker : () -> false;
    }

    public static boolean isClientPhysicsSuppressed(Player player) {
        return player != null && player.level() != null && player.level().isClientSide()
                && clientLocalModeChecker.getAsBoolean();
    }

    public static MorphData get(Player player) {
        if (player == null) return MorphData.HUMAN;
        return get(player.getUUID(), player.level().isClientSide());
    }

    public static MorphData get(UUID uuid, boolean isClient) {
        if (uuid == null) return MorphData.HUMAN;
        return (isClient ? CLIENT_STATES : SERVER_STATES).getOrDefault(uuid, MorphData.HUMAN);
    }

    public static MorphData getClient(UUID uuid) {
        return CLIENT_STATES.getOrDefault(uuid, MorphData.HUMAN);
    }

    public static void setClientState(UUID uuid, MorphData data) {
        CLIENT_STATES.put(uuid, data == null ? MorphData.HUMAN : data);
    }

    public static void clearClientStates() {
        CLIENT_STATES.clear();
    }

    private static final Map<UUID, MorphData> PREVIOUS_FORMS = new ConcurrentHashMap<>();

    public static void clearServerPlayer(UUID uuid) {
        SERVER_STATES.remove(uuid);
        PREVIOUS_FORMS.remove(uuid);
        RECENT_COMBAT_TICKS.remove(uuid);
        FORM_HEALTH_MEMORY.remove(uuid);
        MobTraitEngine.clearPlayerState(uuid);
        MorphOverdriveManager.clearPlayer(uuid);
        MorphEchoManager.clearPlayer(uuid);
        MorphHabitatEngine.clearPlayer(uuid);
        MorphTrialManager.clearPlayer(uuid);
        SwarmAdaptationEngine.clearPlayer(uuid);
        UniversalMountManager.clearPlayer(uuid);
        MorphFactionEngine.clearPlayer(uuid);
    }

    public static boolean flipPreviousForm(ServerPlayer player) {
        if (player == null) return false;
        MorphData prev = PREVIOUS_FORMS.get(player.getUUID());
        MorphData cur = get(player.getUUID(), false);
        if (prev == null || prev.sameFormAs(cur)) {
            player.sendOverlayMessage(Component.literal("§7↩ No previous form to swap back to yet!"));
            return false;
        }
        MorphData target = new MorphData(
                prev.mode(), prev.blockState(), prev.entityTypeId(),
                prev.rotationLocked(), prev.lockedYaw(),
                false, 0, 0, 0,
                prev.variantIndex(), prev.specialToggle(),
                0, 0, cur.transitionEpoch() + 1,
                prev.packId(), prev.playerName(), prev.morphScale(),
                prev.chimeraSpec(), 0, 0, 0
        );
        applyServerMorph(player, target, true);
        playMorphSound(player, !target.isHuman());
        return true;
    }

    public static void clearHealthMemory(UUID uuid) {
        if (uuid != null) {
            FORM_HEALTH_MEMORY.remove(uuid);
        }
    }

    public static String formHealthKey(MorphData data) {
        if (data == null || data.isHuman() || data.isPlayerDisguise()) return "human";
        if (data.isChimera()) return "chimera:" + data.chimeraSpec();
        if (data.isPack()) return "pack:" + data.packId();
        if (data.isMob() && data.entityTypeId() != null) return "mob:" + data.entityTypeId();
        return "block";
    }

    public static long getHealthMemoryRemainingTicks(UUID uuid, MorphData form, long currentGameTime) {
        Map<String, FormHealthMemory> map = FORM_HEALTH_MEMORY.get(uuid);
        if (map == null) return 0L;
        FormHealthMemory mem = map.get(formHealthKey(form));
        if (mem == null) return 0L;
        long elapsed = currentGameTime - mem.savedGameTime();
        return elapsed >= HEALTH_MEMORY_TICKS ? 0L : (HEALTH_MEMORY_TICKS - elapsed);
    }

    public static void advanceHealthMemoryForTest(UUID uuid, long deltaTicks) {
        Map<String, FormHealthMemory> map = FORM_HEALTH_MEMORY.get(uuid);
        if (map == null) return;
        for (Map.Entry<String, FormHealthMemory> entry : map.entrySet()) {
            FormHealthMemory m = entry.getValue();
            entry.setValue(new FormHealthMemory(m.missingHp(), m.savedGameTime() - deltaTicks));
        }
    }

    public static void markCombatAggro(Player player) {
        if (player != null && !player.level().isClientSide()) {
            RECENT_COMBAT_TICKS.put(player.getUUID(), player.level().getGameTime());
        }
    }

    public static boolean isInRecentCombat(Player player) {
        if (player == null) return false;
        Long t = RECENT_COMBAT_TICKS.get(player.getUUID());
        return t != null && (player.level().getGameTime() - t) < 300L;
    }

    public static void setRawServerState(UUID uuid, MorphData data) {
        SERVER_STATES.put(uuid, data == null ? MorphData.HUMAN : data);
    }

    public static void applyServerMorph(ServerPlayer player, MorphData next, boolean announce) {
        MorphData prev = get(player.getUUID(), false);
        MorphData sanitized = sanitize(next);

        if (!prev.sameFormAs(sanitized)) {
            PREVIOUS_FORMS.put(player.getUUID(), prev);
            AdaptiveInstinctManager.playMorphTransitionVfx(player, !sanitized.isHuman());
        }

        if (prev.gridSnapped() && !sanitized.gridSnapped()) {
            player.setNoGravity(false);
        }
        if (prev.mode() == MorphMode.SWARM && sanitized.mode() != MorphMode.SWARM) {
            SwarmAdaptationEngine.clearPlayer(player.getUUID());
        }

        if (sanitized.isMob()) {
            ModCompatEngine.primeIfModded(sanitized.resolveEntityType(), player.level());
        }

        SERVER_STATES.put(player.getUUID(), sanitized);
        MobTraitEngine.resetTransientTimers(player.getUUID());
        MorphInteractionManager.ejectRidersIfNotRideable(player, sanitized);
        if (!MorphInteractionManager.canCarryEntities(sanitized)) {
            MorphInteractionManager.dropCarried(player);
        }
        applyAttributesAndFlight(player, prev, sanitized, true);
        BoundWeaponManager.syncBoundWeapon(player, sanitized);
        player.refreshDimensions();
        CompanionManager.syncCompanionsForMorph(player, sanitized);

        if (sanitized.isBlock() || sanitized.isSilverfishBurrowed()) {

            player.clearFire();
            player.setAirSupply(player.getMaxAirSupply());
            clearNearbyMobAggro(player);
        }
        MorphFactionEngine.onPlayerMorphChanged(player, prev, sanitized);

        if (sanitized.gridSnapped()) {
            player.setNoGravity(true);
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(sanitized.snapX(), sanitized.snapY(), sanitized.snapZ());
        }

        syncToTrackingAndSelf(player, sanitized);

        if (announce) {
            announceForm(player, prev, sanitized);
        }
    }

    private static MorphData sanitize(MorphData data) {
        if (data == null) return MorphData.HUMAN;
        if (data.mode() == MorphMode.BLOCK && data.blockState().isAir()) {
            return new MorphData(MorphMode.HUMAN, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, 0, false, 0, 0, data.transitionEpoch(), "", "", data.morphScale());
        }
        if (data.mode() == MorphMode.MOB) {
            EntityType<?> type = data.resolveEntityType();
            if (type == null || type == EntityTypes.PLAYER) {
                return new MorphData(MorphMode.HUMAN, Blocks.AIR.defaultBlockState(), null,
                        false, 0, false, 0, 0, 0, 0, false, 0, 0, data.transitionEpoch(), "", "", data.morphScale());
            }
        }
        if (data.mode() == MorphMode.PLAYER && data.playerName().isEmpty()) {
            return new MorphData(MorphMode.HUMAN, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, 0, false, 0, 0, data.transitionEpoch(), "", "", data.morphScale());
        }
        return data;
    }

    public static void morphIntoHuman(ServerPlayer player) {
        if (PossessionManager.isPossessing(player.getUUID())) {
            PossessionManager.ejectHost(player, false);
        }
        MorphData prev = get(player.getUUID(), false);
        if (prev.isHuman()) return;
        MorphData next = new MorphData(
                MorphMode.HUMAN,
                Blocks.AIR.defaultBlockState(),
                null,
                false, 0.0F, false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", "", prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, false);
    }

    public static void morphIntoSwarm(ServerPlayer player) {
        MorphData prev = get(player.getUUID(), false);
        MorphData next = new MorphData(
                MorphMode.SWARM,
                Blocks.AIR.defaultBlockState(),
                null,
                false, 0.0F, false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", "", prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
    }

    public static void morphIntoCube(ServerPlayer player) {
        MorphData prev = get(player.getUUID(), false);
        MorphData next = new MorphData(
                MorphMode.CUBE,
                Blocks.AIR.defaultBlockState(),
                null,
                false, snapToCardinal(player.getYRot()), false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", "", prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
    }

    public static void morphIntoBlock(ServerPlayer player, BlockState state, float yaw) {
        if (state == null || state.isAir()) {
            morphIntoHuman(player);
            return;
        }

        MorphData prev = get(player.getUUID(), false);
        float cardinal = snapToCardinal(yaw);
        boolean autoSnap = VoxelShiftConfig.get().autoLockOnBlockMorph
                && player.onGround()
                && player.getDeltaMovement().horizontalDistanceSqr() < 0.015;
        double sx = Math.floor(player.getX()) + 0.5;
        double sy = Math.floor(player.getY() + 0.25);
        double sz = Math.floor(player.getZ()) + 0.5;
        MorphData next = new MorphData(
                MorphMode.BLOCK,
                state,
                null,
                true,
                cardinal,
                autoSnap,
                sx, sy, sz,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", "", prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
    }

    public static void morphIntoMob(ServerPlayer player, Identifier entityTypeId) {
        morphIntoMob(player, entityTypeId, -1, false);
    }

    public static void morphIntoMob(ServerPlayer player, Identifier entityTypeId, int explicitVariant) {
        morphIntoMob(player, entityTypeId, explicitVariant, false);
    }

    public static void morphIntoMobForced(ServerPlayer player, Identifier entityTypeId, int explicitVariant) {
        morphIntoMob(player, entityTypeId, explicitVariant, true);
    }

    private static void morphIntoMob(ServerPlayer player, Identifier entityTypeId, int explicitVariant, boolean bypassUnlockCheck) {
        if (entityTypeId == null) {
            morphIntoHuman(player);
            return;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(entityTypeId);
        if (type == null || type == EntityTypes.PLAYER) {
            morphIntoHuman(player);
            return;
        }
        String key = "mob:" + entityTypeId;
        if (!bypassUnlockCheck && !isFormUnlockedFor(player, key)) {
            player.sendOverlayMessage(Component.translatable("voxelshift.msg.mob_locked", type.getDescription()));
            return;
        }

        MorphData prev = get(player.getUUID(), false);
        int chosenVariant = explicitVariant >= 0 ? explicitVariant : MobVariantRegistry.defaultVariantFor(type);
        MorphData next = new MorphData(
                MorphMode.MOB,
                Blocks.AIR.defaultBlockState(),
                entityTypeId,
                false, 0.0F, false, 0, 0, 0,
                chosenVariant, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", "", prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
    }

    public static void morphIntoPack(ServerPlayer player, String packId) {
        MorphPackRegistry.MorphPack pack = MorphPackRegistry.get(packId);
        if (pack == null) {
            player.sendOverlayMessage(Component.literal("§cUnknown Rider Pack: " + packId));
            return;
        }
        String key = "pack:" + pack.id();
        if (!isFormUnlockedFor(player, key)
                && !isFormUnlockedFor(player, "mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(pack.baseEntity()))) {
            player.sendOverlayMessage(Component.translatable("voxelshift.msg.mob_locked", pack.baseEntity().getDescription()));
            return;
        }

        MorphData prev = get(player.getUUID(), false);
        Identifier baseId = BuiltInRegistries.ENTITY_TYPE.getKey(pack.baseEntity());
        MorphData next = new MorphData(
                MorphMode.MOB,
                Blocks.AIR.defaultBlockState(),
                baseId,
                false, 0.0F, false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                pack.id(), "", prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
    }

    public static void morphIntoPlayer(ServerPlayer player, String rawUsername) {
        String clean = MorphData.sanitizePlayerName(rawUsername);
        if (clean.isEmpty()) {
            morphIntoHuman(player);
            return;
        }
        MorphData prev = get(player.getUUID(), false);
        MorphData next = new MorphData(
                MorphMode.PLAYER,
                Blocks.AIR.defaultBlockState(),
                null,
                false, 0.0F, false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", clean, prev.morphScale()
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
    }

    public static void morphIntoChimera(ServerPlayer player, ChimeraSpec spec, float rawScale) {
        morphIntoChimera(player, spec, rawScale, false);
    }

    public static void morphIntoChimeraForced(ServerPlayer player, ChimeraSpec spec, float rawScale) {
        morphIntoChimera(player, spec, rawScale, true);
    }

    private static void morphIntoChimera(ServerPlayer player, ChimeraSpec spec, float rawScale, boolean bypassUnlockCheck) {
        if (spec == null || spec.resolveBody() == null) {
            morphIntoHuman(player);
            return;
        }
        if (!bypassUnlockCheck) {
            Identifier lockedDonor = findFirstLockedChimeraDonor(player, spec);
            if (lockedDonor != null) {
                EntityType<?> lt = BuiltInRegistries.ENTITY_TYPE.getValue(lockedDonor);
                Component name = lt != null ? lt.getDescription() : Component.literal(lockedDonor.getPath());
                player.sendOverlayMessage(Component.translatable("voxelshift.msg.chimera_part_locked", name));
                return;
            }
        }
        MorphData prev = get(player.getUUID(), false);
        float scale = rawScale > 0.0F ? MorphData.sanitizeScale(rawScale) : prev.morphScale();
        MorphData next = new MorphData(
                MorphMode.MOB,
                Blocks.AIR.defaultBlockState(),
                spec.bodyId(),
                false, 0.0F, false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1,
                "", "", scale, spec.encode(), 0, 0, 0
        );
        applyServerMorph(player, next, true);
        playMorphSound(player, true);
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 26, 0.5, 0.8, 0.5, 0.35);
    }

    public static void applyPreset(ServerPlayer player, MorphPresetManager.MorphPreset preset, float yaw) {
        if (preset == null) return;
        MorphData prev = get(player.getUUID(), false);
        float sc = MorphData.sanitizeScale(preset.sizeScale);
        MorphData next = null;

        switch (preset.mode()) {
            case HUMAN -> next = new MorphData(MorphMode.HUMAN, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, 0, false, 0, 0, prev.transitionEpoch() + 1,
                    "", "", sc, "", 0, 0, 0);
            case SWARM -> next = new MorphData(MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, 0, false, 0, 0, prev.transitionEpoch() + 1,
                    "", "", sc, "", 0, 0, 0);
            case CUBE -> next = new MorphData(MorphMode.CUBE, Blocks.AIR.defaultBlockState(), null,
                    false, snapToCardinal(yaw), false, 0, 0, 0, 0, false, 0, 0, prev.transitionEpoch() + 1,
                    "", "", sc, "", 0, 0, 0);
            case PLAYER -> {
                String pn = MorphData.sanitizePlayerName(preset.targetId);
                if (!pn.isEmpty()) {
                    next = new MorphData(MorphMode.PLAYER, Blocks.AIR.defaultBlockState(), null,
                            false, 0, false, 0, 0, 0, 0, false, 0, 0, prev.transitionEpoch() + 1,
                            "", pn, sc, "", 0, 0, 0);
                }
            }
            case BLOCK -> {
                Identifier bid = Identifier.tryParse(preset.targetId);
                if (bid != null && BuiltInRegistries.BLOCK.containsKey(bid)) {
                    Block b = BuiltInRegistries.BLOCK.getValue(bid);
                    if (b != Blocks.AIR) {
                        BlockState bs = b.defaultBlockState();
                        if (preset.blockHanging && bs.hasProperty(BlockStateProperties.HANGING)) {
                            bs = bs.setValue(BlockStateProperties.HANGING, true);
                        }
                        float card = snapToCardinal(yaw);
                        double sx = Math.floor(player.getX()) + 0.5;
                        double sy = Math.floor(player.getY() + 0.25);
                        double sz = Math.floor(player.getZ()) + 0.5;
                        next = new MorphData(MorphMode.BLOCK, bs, null,
                                true, card, false, sx, sy, sz,
                                preset.variantIndex, preset.specialToggle, 0, 0,
                                prev.transitionEpoch() + 1, "", "", sc, "", 0, 0, 0);
                    }
                }
            }
            case MOB -> {
                if (preset.isChimera()) {
                    ChimeraSpec ch = ChimeraSpec.decode(preset.chimeraSpec);
                    if (ch != null && ch.resolveBody() != null) {
                        Identifier locked = findFirstLockedChimeraDonor(player, ch);
                        if (locked != null) {
                            EntityType<?> lt = BuiltInRegistries.ENTITY_TYPE.getValue(locked);
                            Component name = lt != null ? lt.getDescription() : Component.literal(locked.getPath());
                            player.sendOverlayMessage(Component.translatable("voxelshift.msg.chimera_part_locked", name));
                            return;
                        }
                        next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), ch.bodyId(),
                                false, 0, false, 0, 0, 0, preset.variantIndex, preset.specialToggle,
                                0, 0, prev.transitionEpoch() + 1, "", "", sc, ch.encode(), 0, 0, 0);
                    }
                } else if (preset.isPack()) {
                    MorphPackRegistry.MorphPack pack = MorphPackRegistry.get(preset.targetId.substring(5));
                    if (pack != null) {
                        if (!isFormUnlockedFor(player, "pack:" + pack.id())
                                && !isFormUnlockedFor(player, "mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(pack.baseEntity()))) {
                            player.sendOverlayMessage(Component.translatable("voxelshift.msg.mob_locked", pack.baseEntity().getDescription()));
                            return;
                        }
                        next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                                BuiltInRegistries.ENTITY_TYPE.getKey(pack.baseEntity()),
                                false, 0, false, 0, 0, 0, preset.variantIndex, preset.specialToggle,
                                0, 0, prev.transitionEpoch() + 1, pack.id(), "", sc, "", 0, 0, 0);
                    }
                } else {
                    Identifier eid = Identifier.tryParse(preset.targetId);
                    if (eid != null && BuiltInRegistries.ENTITY_TYPE.containsKey(eid)) {
                        EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getValue(eid);
                        if (t != EntityTypes.PLAYER) {
                            if (!isFormUnlockedFor(player, "mob:" + eid)) {
                                player.sendOverlayMessage(Component.translatable("voxelshift.msg.mob_locked", t.getDescription()));
                                return;
                            }
                            next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), eid,
                                    false, 0, false, 0, 0, 0, preset.variantIndex, preset.specialToggle,
                                    0, 0, prev.transitionEpoch() + 1, "", "", sc, "", 0, 0, 0);
                        }
                    }
                }
            }
        }

        if (next != null) {
            applyServerMorph(player, next, false);
            playMorphSound(player, true);
            String label = !preset.name.isEmpty() ? preset.name : "Combo Preset";
            player.sendOverlayMessage(Component.literal("§a★ Loaded Combo: §f" + label
                    + String.format(java.util.Locale.US, " §b(%.2fx)", sc)
                    + (preset.visionEnabled ? " §3👁" : "")));
        }
    }

    public static void triggerEmote(ServerPlayer player, MorphEmote emote) {
        if (player == null) return;
        MorphData cur = get(player.getUUID(), false);
        if (emote == null || emote == MorphEmote.NONE || (emote.isPersistent() && cur.activeEmote() == emote)) {
            MorphData cleared = cur.withEmote(0, 0);
            SERVER_STATES.put(player.getUUID(), cleared);
            syncToTrackingAndSelf(player, cleared);
            player.sendOverlayMessage(Component.literal("§7✦ Emote stopped"));
            return;
        }

        MorphData updated = cur.withEmote(emote.id, emote.durationTicks);
        SERVER_STATES.put(player.getUUID(), updated);
        syncToTrackingAndSelf(player, updated);

        ServerLevel level = player.level();
        float pitch = MobSkillExecutor.scalePitch(cur);
        switch (emote) {
            case ROAR -> {
                EntityType<?> voiceType = resolveEffectiveVoiceType(cur);
                SoundEvent roarSound = voiceType != null ? resolveMobVoice(voiceType) : SoundEvents.WARDEN_ROAR;
                level.playSound(null, player.blockPosition(), roarSound, SoundSource.PLAYERS, 1.2F, pitch * 0.92F);
                level.sendParticles(ParticleTypes.SONIC_BOOM, player.getX(), player.getEyeY(), player.getZ(), 1, 0, 0, 0, 0);
            }
            case WAG_HAPPY -> {
                level.playSound(null, player.blockPosition(), SoundEvents.CAT_PURR_BABY.value(), SoundSource.PLAYERS, 0.85F, pitch * 0.85F);
                level.sendParticles(ParticleTypes.HEART, player.getX(), player.getEyeY() + 0.3, player.getZ(), 8, 0.45, 0.3, 0.45, 0.05);
            }
            case DANCE -> {
                level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.9F, 1.2F);
                level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getEyeY() + 0.4, player.getZ(), 10, 0.5, 0.35, 0.5, 0.5);
            }
            case WAVE -> {
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.35F);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getEyeY() + 0.2, player.getZ(), 8, 0.4, 0.3, 0.4, 0.05);
            }
            case SPIN_TAUNT -> {
                level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.8F, 1.25F);
                level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 10, 0.35, 0.25, 0.35, 0.08);
            }
            case PLAY_DEAD -> {
                level.playSound(null, player.blockPosition(), SoundEvents.AXOLOTL_HURT, SoundSource.PLAYERS, 0.75F, pitch);
            }
            case SLEEP -> {
                level.playSound(null, player.blockPosition(), SoundEvents.FOX_SLEEP, SoundSource.PLAYERS, 0.8F, pitch);
            }
            case SIT -> {
                level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.55F, 1.1F);
            }
            default -> {}
        }
        player.sendOverlayMessage(Component.literal("§d✦ Emote: §f" + emote.displayName));
    }

    private static EntityType<?> resolveEffectiveVoiceType(MorphData data) {
        if (data == null || !data.isMob()) return null;
        if (data.isChimera() && data.resolveChimera() != null) {
            EntityType<?> head = data.resolveChimera().resolveHead();
            if (head != null) return head;
        }
        return data.resolveEntityType();
    }

    public static void setMorphScale(ServerPlayer player, float rawScale) {
        float scale = MorphData.sanitizeScale(rawScale);
        MorphData cur = get(player.getUUID(), false);
        MorphData next = cur.withScale(scale);
        SERVER_STATES.put(player.getUUID(), next);
        applyAttributesAndFlight(player, cur, next, false);
        player.refreshDimensions();
        syncToTrackingAndSelf(player, next);
        String formatted = MorphData.formatScale(scale) + "x";
        player.sendOverlayMessage(Math.abs(scale - 1.0F) < 0.00005F
                ? Component.translatable("voxelshift.msg.size_reset")
                : Component.translatable("voxelshift.msg.size_set", formatted));
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.65F, Mth.clamp(1.55F - scale * 0.18F, 0.55F, 1.85F));
    }

    public static void evolveIntoMob(ServerPlayer player, Identifier targetId, String toast, SoundEvent sound) {
        if (targetId == null) return;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(targetId);
        if (type == null || type == EntityTypes.PLAYER) return;

        MorphData prev = get(player.getUUID(), false);
        MorphData next = new MorphData(
                MorphMode.MOB,
                Blocks.AIR.defaultBlockState(),
                targetId,
                false, 0.0F, false, 0, 0, 0,
                0, false, 0, 0,
                prev.transitionEpoch() + 1
        );
        applyServerMorph(player, next, false);
        if (toast != null && !toast.isEmpty()) {
            player.sendOverlayMessage(Component.literal(toast));
        }
        if (sound != null) {
            player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 28, 0.5, 0.8, 0.5, 0.3);
    }

    public static void clearNearbyMobAggro(ServerPlayer player) {
        if (player == null) return;
        ServerLevel level = player.level();
        AABB box = player.getBoundingBox().inflate(48.0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, Mob::isAlive)) {
            if (mob.getTarget() == player) {
                mob.setTarget(null);
            }
            if (mob.getLastHurtByMob() == player) {
                mob.setLastHurtByMob(null);
            }
            try {
                var brain = mob.getBrain();
                if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                        && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
                    brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
                }
                if (brain.hasMemoryValue(MemoryModuleType.ANGRY_AT)
                        && player.getUUID().equals(brain.getMemory(MemoryModuleType.ANGRY_AT).orElse(null))) {
                    brain.eraseMemory(MemoryModuleType.ANGRY_AT);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public static void toggleGridSnap(ServerPlayer player, float currentYaw) {
        MorphData cur = get(player.getUUID(), false);
        if (!cur.isBlock() && cur.mode() != MorphMode.CUBE) {
            player.sendOverlayMessage(Component.literal("§7Block Position & Rotation Lock is for Block / Cube forms"));
            return;
        }
        boolean nowSnapped = !cur.gridSnapped();
        float yaw = snapToCardinal(cur.rotationLocked() ? cur.lockedYaw() : currentYaw);
        double sx = Math.floor(player.getX()) + 0.5;
        double sy = Math.floor(player.getY() + 0.25);
        double sz = Math.floor(player.getZ()) + 0.5;

        BlockState stateToUse = cur.blockState();
        String mountTag = "";
        if (nowSnapped && cur.isBlock()) {
            BlockPos snapPos = BlockPos.containing(sx, sy + 0.1, sz);
            AutoAttachResult attach = resolveAutoAttach(player.level(), snapPos, cur.blockState(), yaw);
            stateToUse = attach.state();
            if (attach.overrideYaw()) {
                yaw = 0.0F;
            }
            mountTag = attach.label();
        }

        MorphData next = new MorphData(
                cur.mode(), stateToUse, cur.entityTypeId(),
                nowSnapped || cur.rotationLocked(), yaw,
                nowSnapped, sx, sy, sz,
                cur.variantIndex(), cur.specialToggle(),
                cur.primaryCooldownTicks(), cur.secondaryCooldownTicks(),
                cur.transitionEpoch(), cur.packId(), cur.playerName(), cur.morphScale()
        );
        SERVER_STATES.put(player.getUUID(), next);
        player.refreshDimensions();
        if (nowSnapped) {
            player.setNoGravity(true);
            player.setDeltaMovement(0, 0, 0);
            player.teleportTo(sx, sy, sz);
            String label = mountTag.isEmpty()
                    ? ("§b🔒 Block Locked to Grid (" + Math.round(yaw) + "°) §7[Space/V to unlock]")
                    : ("§b🔒 Block Locked — " + mountTag + " §7[Space/V to unlock]");
            player.sendOverlayMessage(Component.literal(label));
        } else {
            player.setNoGravity(false);
            player.sendOverlayMessage(Component.literal("§e🔓 Block Unlocked (1×1 Squeeze + Wall-Climb)"));
        }
        syncToTrackingAndSelf(player, next);
        player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, nowSnapped ? 1.5F : 0.85F);
    }

    private record AutoAttachResult(BlockState state, boolean overrideYaw, String label) {}

    private static AutoAttachResult resolveAutoAttach(ServerLevel level, BlockPos pos, BlockState state, float yaw) {
        boolean ceilingSolid = level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN);
        boolean floorSolid = level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        Direction attachedWallFace = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos wallPos = pos.relative(d);
            if (level.getBlockState(wallPos).isFaceSturdy(level, wallPos, d.getOpposite())) {
                attachedWallFace = d.getOpposite();
                break;
            }
        }

        if (state.hasProperty(BlockStateProperties.HANGING)) {
            boolean hang = ceilingSolid;
            BlockState updated = state.setValue(BlockStateProperties.HANGING, hang);
            return new AutoAttachResult(updated, false, hang ? "§eHanging from Ceiling" : "");
        }

        if (state.hasProperty(BlockStateProperties.BELL_ATTACHMENT)) {
            if (ceilingSolid) {
                return new AutoAttachResult(state.setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.CEILING), false, "§eCeiling Mounted");
            }
            if (!floorSolid && attachedWallFace != null && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                BlockState updated = state.setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.SINGLE_WALL)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, attachedWallFace);
                return new AutoAttachResult(updated, true, "§eWall Mounted");
            }
            return new AutoAttachResult(state.setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.FLOOR), false, "");
        }

        if (state.hasProperty(BlockStateProperties.VERTICAL_DIRECTION)) {
            if (ceilingSolid && !floorSolid) {
                return new AutoAttachResult(state.setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN), false, "§eCeiling Stalactite");
            }
            return new AutoAttachResult(state.setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.UP), false, "");
        }

        Block b = state.getBlock();
        if (b == Blocks.TORCH || b == Blocks.WALL_TORCH) {
            if (!floorSolid && attachedWallFace != null) {
                return new AutoAttachResult(Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, attachedWallFace), true, "§eWall Torch");
            }
            return new AutoAttachResult(Blocks.TORCH.defaultBlockState(), false, "");
        }
        if (b == Blocks.SOUL_TORCH || b == Blocks.SOUL_WALL_TORCH) {
            if (!floorSolid && attachedWallFace != null) {
                return new AutoAttachResult(Blocks.SOUL_WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, attachedWallFace), true, "§eSoul Wall Torch");
            }
            return new AutoAttachResult(Blocks.SOUL_TORCH.defaultBlockState(), false, "");
        }
        if (b == Blocks.REDSTONE_TORCH || b == Blocks.REDSTONE_WALL_TORCH) {
            if (!floorSolid && attachedWallFace != null) {
                return new AutoAttachResult(Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, attachedWallFace), true, "§eRedstone Wall Torch");
            }
            return new AutoAttachResult(Blocks.REDSTONE_TORCH.defaultBlockState(), false, "");
        }

        if (state.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            if (ceilingSolid && !floorSolid) {
                return new AutoAttachResult(state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.CEILING), false, "§eCeiling Attached");
            }
            if (!floorSolid && attachedWallFace != null && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                BlockState updated = state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, attachedWallFace);
                return new AutoAttachResult(updated, true, "§eWall Attached");
            }
            return new AutoAttachResult(state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR), false, "");
        }

        return new AutoAttachResult(state, false, ceilingSolid && !floorSolid ? "§eHanging High" : "");
    }

    public static void releaseGridSnap(ServerPlayer player) {
        MorphData cur = get(player.getUUID(), false);
        if (!cur.gridSnapped()) return;
        player.setNoGravity(false);
        MorphData next = cur.isSilverfishBurrowed()
                ? cur.withSpecialToggle(false).withGridSnap(false, cur.snapX(), cur.snapY(), cur.snapZ(), cur.lockedYaw())
                : cur.withGridSnap(false, cur.snapX(), cur.snapY(), cur.snapZ(), cur.lockedYaw());
        SERVER_STATES.put(player.getUUID(), next);
        player.refreshDimensions();
        syncToTrackingAndSelf(player, next);
    }

    public static void toggleRotationLock(ServerPlayer player, float currentYaw) {
        MorphData cur = get(player.getUUID(), false);
        if (!cur.isBlock() && cur.mode() != MorphMode.CUBE) {
            player.sendOverlayMessage(Component.literal("§7Rotation lock is for Block / Cube forms"));
            return;
        }
        boolean nowLocked = !cur.rotationLocked();
        float yaw = nowLocked ? snapToCardinal(currentYaw) : cur.lockedYaw();
        if (!nowLocked && cur.gridSnapped()) {
            player.setNoGravity(false);
        }
        MorphData next = cur.withRotationLock(nowLocked, yaw);
        SERVER_STATES.put(player.getUUID(), next);
        syncToTrackingAndSelf(player, next);
        if (nowLocked) {
            player.sendOverlayMessage(Component.literal("§a🔒 Rotation-Only Locked (" + Math.round(yaw) + "°)"));
        } else {
            player.sendOverlayMessage(Component.literal("§e🔓 Rotation Unlocked"));
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.45F, nowLocked ? 1.4F : 0.9F);
    }

    public static void rotateBlock90(ServerPlayer player) {
        MorphData cur = get(player.getUUID(), false);
        if (!cur.isBlock() && cur.mode() != MorphMode.CUBE) return;
        float newYaw = MorphData.wrapYaw(snapToCardinal(cur.lockedYaw()) + 90.0F);
        BlockState rotated = cur.blockState();
        if (cur.isBlock()) {
            try {
                if (rotated.hasProperty(BlockStateProperties.AXIS)) {
                    Direction.Axis axis = rotated.getValue(BlockStateProperties.AXIS);
                    Direction.Axis nextAxis = switch (axis) {
                        case Y -> Direction.Axis.X;
                        case X -> Direction.Axis.Z;
                        case Z -> Direction.Axis.Y;
                    };
                    rotated = rotated.setValue(BlockStateProperties.AXIS, nextAxis);
                } else {
                    BlockState candidate = rotated.rotate(Rotation.CLOCKWISE_90);
                    if (candidate != rotated) {
                        rotated = candidate;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        MorphData next = new MorphData(
                cur.mode(), rotated, null,
                true, newYaw,
                cur.gridSnapped(), cur.snapX(), cur.snapY(), cur.snapZ(),
                cur.variantIndex(), cur.specialToggle(),
                cur.primaryCooldownTicks(), cur.secondaryCooldownTicks(),
                cur.transitionEpoch(), cur.packId(), cur.playerName(), cur.morphScale()
        );
        SERVER_STATES.put(player.getUUID(), next);
        syncToTrackingAndSelf(player, next);
        player.sendOverlayMessage(Component.literal("§e↻ Block Rotated: §f" + Math.round(newYaw) + "°"));
        player.level().playSound(null, player.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.5F, 1.3F);
    }

    public static void triggerTauntOrVoice(ServerPlayer player) {
        MorphData cur = get(player.getUUID(), false);
        ServerLevel level = player.level();
        if (cur.hasGameplayMob()) {
            EntityType<?> type = cur.hasPossessedHost() ? cur.resolvePossessedHostType() : resolveEffectiveVoiceType(cur);
            SoundEvent voice = resolveMobVoice(type);
            float babyPitch = (MobVariantRegistry.isBabyVariant(cur.variantIndex()) && MobVariantRegistry.canBeBaby(type)) ? 1.45F : 1.0F;
            float scalePitch = Mth.clamp((1.0F / (float) Math.pow(cur.morphScale(), 0.32)) * babyPitch, 0.50F, 2.0F);
            level.playSound(null, player.blockPosition(), voice, SoundSource.PLAYERS,
                    Mth.clamp(0.85F + 0.25F * cur.morphScale(), 0.7F, 2.2F),
                    scalePitch * (0.95F + level.getRandom().nextFloat() * 0.12F));
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getEyeY() + 0.4, player.getZ(), 4, 0.3, 0.2, 0.3, 0.4);
            int rallied = MorphDecoyManager.rallySameSpecies(player, cur);
            if (rallied > 0 && type != null) {
                player.sendOverlayMessage(Component.literal("§a♪ Pack Call — Rallied §e" + rallied + " §a" + type.getDescription().getString() + "!"));
            }
        } else {
            SoundEvent[] taunts = {
                    SoundEvents.BELL_BLOCK,
                    SoundEvents.VILLAGER_AMBIENT,
                    SoundEvents.CREEPER_PRIMED,
                    SoundEvents.GOAT_SCREAMING_AMBIENT,
                    SoundEvents.CHICKEN_EGG,
                    SoundEvents.AMETHYST_BLOCK_CHIME
            };
            SoundEvent chosen = taunts[level.getRandom().nextInt(taunts.length)];
            level.playSound(null, player.blockPosition(), chosen, SoundSource.PLAYERS, 1.15F, 1.0F);
            level.sendParticles(ParticleTypes.NOTE, player.getX(), player.getY() + 1.1, player.getZ(), 6, 0.35, 0.25, 0.35, 0.5);
            player.sendOverlayMessage(Component.literal("§d♪ Hide & Seek Taunt!"));
        }
    }

    private static SoundEvent resolveMobVoice(EntityType<?> type) {
        if (type == EntityTypes.WARDEN) return SoundEvents.WARDEN_ROAR;
        if (type == EntityTypes.ENDER_DRAGON) return SoundEvents.ENDER_DRAGON_GROWL;
        if (type == EntityTypes.WITHER) return SoundEvents.WITHER_AMBIENT;
        if (type == EntityTypes.CREEPER) return SoundEvents.CREEPER_PRIMED;
        if (type == EntityTypes.ENDERMAN) return SoundEvents.ENDERMAN_SCREAM;
        if (type == EntityTypes.GHAST) return SoundEvents.GHAST_SCREAM;
        if (type == EntityTypes.BLAZE) return SoundEvents.BLAZE_AMBIENT;
        if (type == EntityTypes.SKELETON) return SoundEvents.SKELETON_AMBIENT;
        if (type == EntityTypes.ZOMBIE) return SoundEvents.ZOMBIE_AMBIENT;
        if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) return SoundEvents.SPIDER_AMBIENT;
        if (type == EntityTypes.RAVAGER) return SoundEvents.RAVAGER_ROAR;
        if (type == EntityTypes.EVOKER) return SoundEvents.EVOKER_CELEBRATE;
        if (type == EntityTypes.VILLAGER) return SoundEvents.VILLAGER_AMBIENT;
        if (type == EntityTypes.SHEEP) return SoundEvents.SHEEP_AMBIENT;
        if (type == EntityTypes.CHICKEN) return SoundEvents.CHICKEN_EGG;
        if (type == EntityTypes.GOAT) return SoundEvents.GOAT_SCREAMING_AMBIENT;
        if (type == EntityTypes.BREEZE) return SoundEvents.BREEZE_IDLE_GROUND;
        if (type == EntityTypes.CREAKING) return SoundEvents.CREAKING_AMBIENT;
        if (type == EntityTypes.IRON_GOLEM) return SoundEvents.IRON_GOLEM_HURT;
        return SoundEvents.EXPERIENCE_ORB_PICKUP;
    }

    public static void morphRandom(ServerPlayer player) {
        ServerLevel level = player.level();
        if (level.getRandom().nextBoolean()) {
            List<EntityType<?>> mobs = MobProfileRegistry.getAllMorphableCreatures().stream()
                    .filter(t -> isFormUnlockedFor(player, "mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(t)))
                    .toList();
            if (!mobs.isEmpty()) {
                EntityType<?> pick = mobs.get(level.getRandom().nextInt(mobs.size()));
                morphIntoMob(player, BuiltInRegistries.ENTITY_TYPE.getKey(pick));
                return;
            }
        }
        Block[] funBlocks = {
                Blocks.OAK_LOG, Blocks.GRASS_BLOCK, Blocks.CRAFTING_TABLE, Blocks.CHEST, Blocks.TNT,
                Blocks.BOOKSHELF, Blocks.DIAMOND_ORE, Blocks.HAY_BLOCK, Blocks.MELON, Blocks.CARVED_PUMPKIN,
                Blocks.FURNACE, Blocks.BARREL, Blocks.FLOWER_POT, Blocks.LANTERN, Blocks.AMETHYST_BLOCK,
                Blocks.SHROOMLIGHT, Blocks.CAKE, Blocks.BELL, Blocks.ENCHANTING_TABLE, Blocks.JUKEBOX
        };
        Block pick = funBlocks[level.getRandom().nextInt(funBlocks.length)];
        morphIntoBlock(player, pick.defaultBlockState(), player.getYRot());
    }

    public static volatile Boolean forceMultiplayerServerForTest = null;

    public static boolean isMultiplayerServer(ServerPlayer player) {
        if (forceMultiplayerServerForTest != null) return forceMultiplayerServerForTest;
        if (player == null || player.level() == null) return false;
        var server = player.level().getServer();
        if (server == null) return false;
        return server.isDedicatedServer() || server.isPublished();
    }

    public static boolean isFormUnlockedFor(ServerPlayer player, String key) {
        if (player == null) return true;
        if (key != null && (key.startsWith("block:") || key.startsWith("player:"))) return true;
        if (player.isCreative() || isMultiplayerServer(player)) return true;
        return VoxelShiftConfig.get().isUnlocked(key);
    }

    public static Identifier findFirstLockedChimeraDonor(ServerPlayer player, ChimeraSpec spec) {
        if (player == null || spec == null) return null;
        if (player.isCreative() || isMultiplayerServer(player) || !VoxelShiftConfig.get().survivalUnlockMode) return null;
        Identifier[] donors = {
                spec.bodyId(), spec.headId(), spec.armsId(), spec.legsId(), spec.wingsId(),
                spec.primarySkillId(), spec.secondarySkillId(), spec.passiveDonorId()
        };
        for (Identifier id : donors) {
            if (id != null && !isFormUnlockedFor(player, "mob:" + id)) {
                return id;
            }
        }
        return null;
    }

    public static boolean isChimeraUnlockedFor(ServerPlayer player, ChimeraSpec spec) {
        return findFirstLockedChimeraDonor(player, spec) == null;
    }

    public static void unlockForPlayer(ServerPlayer player, String key, String displayName) {
        if (player == null || key == null || key.isEmpty() || key.startsWith("block:")) return;
        if (VoxelShiftConfig.get().unlock(key)) {
            if (!isMultiplayerServer(player)) {
                player.sendOverlayMessage(Component.translatable("voxelshift.msg.unlocked", displayName));
                player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.5, 0.8, 0.5, 0.4);
                player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.35F);
            }
        }
    }

    public static float snapToCardinal(float yaw) {
        float w = MorphData.wrapYaw(yaw);
        return (Math.round(w / 90.0F) * 90.0F) % 360.0F;
    }

    public static void applyAttributesAndFlight(ServerPlayer player, MorphData prev, MorphData next) {
        applyAttributesAndFlight(player, prev, next, false);
    }

    public static void applyAttributesAndFlight(ServerPlayer player, MorphData prev, MorphData next, boolean useHealthMemory) {
        double oldMax = Math.max(1.0, player.getMaxHealth());
        float currentHpBefore = player.getHealth();
        float missingBefore = Math.max(0.0F, (float) oldMax - currentHpBefore);
        boolean switchedForm = (prev != null && next != null && !prev.sameFormAs(next));
        long gameTime = player.level().getGameTime();

        if (useHealthMemory && switchedForm) {
            Map<String, FormHealthMemory> memMap = FORM_HEALTH_MEMORY.computeIfAbsent(player.getUUID(), k -> new ConcurrentHashMap<>());
            String prevKey = formHealthKey(prev);
            if (missingBefore > 0.05F) {
                memMap.put(prevKey, new FormHealthMemory(missingBefore, gameTime));
            } else {
                memMap.remove(prevKey);
            }
        }

        clearModifiers(player);

        boolean shouldFly = false;

        if (next.hasGameplayMob()) {
            boolean possessed = next.hasPossessedHost();
            EntityType<?> type = next.resolveGameplayEntityType();
            MobProfile profile = MobProfileRegistry.get(type, player.level());
            MorphPackRegistry.MorphPack pack = possessed ? null : next.resolvePack();
            MobProfile riderProfile = (pack != null && pack.riderEntity() != null)
                    ? MobProfileRegistry.get(pack.riderEntity()) : null;

            double targetHp = pack != null ? pack.combinedMaxHealth() : MobProfileRegistry.resolveMaxHealth(type);
            if (pack == null && !possessed && (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE)) {
                int sz = Math.max(1, next.variantIndex() == 0 ? 2 : next.variantIndex());
                targetHp = sz * sz;
            }
            if (!possessed) {
                targetHp += MorphMasteryManager.getBonusMaxHealth(next);
            }
            double healthDelta = targetHp - 20.0;
            if (Math.abs(healthDelta) > 0.01) {
                putModifier(player, Attributes.MAX_HEALTH, MOD_HEALTH, healthDelta, AttributeModifier.Operation.ADD_VALUE);
            }

            double spdMult = profile.speedMultiplier;
            if (riderProfile != null) {
                spdMult = Math.max(spdMult, 1.05);
            }
            if (Math.abs(spdMult - 1.0) > 0.01) {
                putModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, spdMult - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            }

            double attrDamage = MobProfileRegistry.resolveAttribute(type, Attributes.ATTACK_DAMAGE, 0.0);
            double bonusDmg = Math.max(profile.bonusMeleeDamage, Math.max(0.0, attrDamage - 1.0));
            if (riderProfile != null) {
                bonusDmg = Math.max(bonusDmg, riderProfile.bonusMeleeDamage + 2.0);
            }
            if (!possessed && next.isChimera() && next.resolveChimera() != null) {
                EntityType<?> armsType = next.resolveChimera().resolveArms();
                if (armsType != null) {
                    MobProfile ap = MobProfileRegistry.get(armsType, player.level());
                    double armAttr = MobProfileRegistry.resolveAttribute(armsType, Attributes.ATTACK_DAMAGE, 0.0);
                    bonusDmg = Math.max(bonusDmg, Math.max(ap.bonusMeleeDamage, Math.max(0.0, armAttr - 1.0)));
                }
            }
            if (bonusDmg > 0.01) {
                putModifier(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE, bonusDmg, AttributeModifier.Operation.ADD_VALUE);
            }

            double attrArmor = MobProfileRegistry.resolveAttribute(type, Attributes.ARMOR, 0.0);
            double totalArmor = Math.max(profile.bonusArmor, attrArmor);
            if (riderProfile != null) {
                totalArmor = Math.max(totalArmor, riderProfile.bonusArmor + 2.0);
            }
            if (next.specialToggle() && (type == EntityTypes.SHULKER || type == EntityTypes.ARMADILLO)) {
                totalArmor += 16.0;
            }
            if (totalArmor > 0.01) {
                putModifier(player, Attributes.ARMOR, MOD_ARMOR, totalArmor, AttributeModifier.Operation.ADD_VALUE);
            }

            double attrKb = MobProfileRegistry.resolveAttribute(type, Attributes.KNOCKBACK_RESISTANCE, 0.0);
            double kb = Math.max(profile.knockbackResistance, attrKb);
            if (kb > 0.01) {
                putModifier(player, Attributes.KNOCKBACK_RESISTANCE, MOD_KB_RES, Math.min(1.0, kb), AttributeModifier.Operation.ADD_VALUE);
            }

            double stepH = profile.stepHeight;
            double jumpB = profile.jumpBonus;
            if (!possessed && next.isChimera() && next.resolveChimera() != null && next.resolveChimera().resolveLegs() != null) {
                MobProfile lp = MobProfileRegistry.get(next.resolveChimera().resolveLegs(), player.level());
                stepH = Math.max(stepH, lp.stepHeight);
                jumpB = Math.max(jumpB, lp.jumpBonus);
            }
            if (stepH > 0.61) {
                putModifier(player, Attributes.STEP_HEIGHT, MOD_STEP, stepH - 0.6, AttributeModifier.Operation.ADD_VALUE);
            }

            if (jumpB > 0.01) {
                putModifier(player, Attributes.JUMP_STRENGTH, MOD_JUMP, jumpB, AttributeModifier.Operation.ADD_VALUE);
            }

            double camDist = pack != null && pack.isMountedDuo() ? Math.max(profile.cameraDistance, 5.2) : profile.cameraDistance;
            if (possessed && next.isMob() && next.resolveEntityType() != null && next.resolveEntityType() != type) {
                camDist = Math.max(camDist, MobProfileRegistry.get(next.resolveEntityType(), player.level()).cameraDistance);
            }
            if (camDist > 4.01) {
                putModifier(player, Attributes.CAMERA_DISTANCE, MOD_CAMERA, camDist - 4.0, AttributeModifier.Operation.ADD_VALUE);
            }

            if (MorphPackRegistry.hasEffectiveTrait(next, MobProfile.Trait.NO_FALL_DAMAGE)) {
                putModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_MULT, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            } else if (MorphPackRegistry.hasEffectiveTrait(next, MobProfile.Trait.REDUCED_FALL_DAMAGE)) {
                putModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_SAFE_FALL, 5.0, AttributeModifier.Operation.ADD_VALUE);
                putModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_MULT, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            }

            shouldFly = MorphPackRegistry.hasEffectiveTrait(next, MobProfile.Trait.CAN_FLY);
        } else if (next.isBlock() && !next.hasPossessedHost()) {
            double masteryHp = MorphMasteryManager.getBonusMaxHealth(next);
            if (masteryHp > 0.01) {
                putModifier(player, Attributes.MAX_HEALTH, MOD_HEALTH, masteryHp, AttributeModifier.Operation.ADD_VALUE);
            }
            BlockState bs = next.blockState();
            if (bs.is(Blocks.SLIME_BLOCK)) {
                putModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_MULT, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            } else if (LivingBlockEngine.isCushionBlock(bs)) {
                putModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_MULT, -0.8, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            }
        }

        if (next.hasCustomScale()) {
            float sc = next.morphScale();
            float phys = MorphData.clampPhysicalScale(sc);
            putModifier(player, Attributes.SCALE, MOD_SCALE, phys - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            if (sc > 1.0F) {
                double hpMult = Math.min(19.0, Math.pow(sc, 0.65) - 1.0);
                putModifier(player, Attributes.MAX_HEALTH, MOD_SCALE_HEALTH, hpMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                double reachMult = Math.min(8.0, (phys - 1.0) * 0.85);
                putModifier(player, Attributes.ENTITY_INTERACTION_RANGE, MOD_SCALE_ENTITY_REACH, reachMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                putModifier(player, Attributes.BLOCK_INTERACTION_RANGE, MOD_SCALE_BLOCK_REACH, reachMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                putModifier(player, Attributes.STEP_HEIGHT, MOD_SCALE_STEP, Math.min(6.0, (phys - 1.0) * 0.85), AttributeModifier.Operation.ADD_VALUE);
                putModifier(player, Attributes.CAMERA_DISTANCE, MOD_SCALE_CAMERA, Math.min(64.0, (sc - 1.0) * 3.4), AttributeModifier.Operation.ADD_VALUE);
                putModifier(player, Attributes.JUMP_STRENGTH, MOD_SCALE_JUMP, Math.min(1.10, (phys - 1.0) * 0.16), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                putModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_SCALE_SAFE_FALL, Math.min(32.0, (phys - 1.0) * 4.0), AttributeModifier.Operation.ADD_VALUE);
                putModifier(player, Attributes.ATTACK_DAMAGE, MOD_SCALE_DAMAGE, Math.min(6.0, (phys - 1.0) * 0.55), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                putModifier(player, Attributes.ATTACK_KNOCKBACK, MOD_SCALE_KNOCKBACK, Math.min(6.0, (phys - 1.0) * 0.45), AttributeModifier.Operation.ADD_VALUE);
                putModifier(player, Attributes.MOVEMENT_SPEED, MOD_SCALE_SPEED, Math.min(0.85, (phys - 1.0) * 0.12), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            } else {
                double tinyHpMult = Math.max(-0.85, Math.pow(Math.max(0.0001, sc), 0.35) - 1.0);
                putModifier(player, Attributes.MAX_HEALTH, MOD_SCALE_HEALTH, tinyHpMult, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                double tinyDelta = Math.max(-0.55, (phys - 1.0) * 0.55);
                putModifier(player, Attributes.ENTITY_INTERACTION_RANGE, MOD_SCALE_ENTITY_REACH, tinyDelta, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                putModifier(player, Attributes.BLOCK_INTERACTION_RANGE, MOD_SCALE_BLOCK_REACH, tinyDelta * 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                putModifier(player, Attributes.ATTACK_DAMAGE, MOD_SCALE_DAMAGE, Math.max(-0.55, (phys - 1.0) * 0.45), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                if (sc <= 0.5F && player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER) != null
                        && player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER).getModifier(MOD_FALL_MULT) == null) {
                    putModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_MULT, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                }
            }
        }

        double newMax = Math.max(2.0, player.getMaxHealth());
        boolean scaleChanged = (prev != null && next != null && Math.abs(prev.morphScale() - next.morphScale()) > 0.0001F);
        if (useHealthMemory && switchedForm) {
            Map<String, FormHealthMemory> memMap = FORM_HEALTH_MEMORY.get(player.getUUID());
            String nextKey = formHealthKey(next);
            FormHealthMemory remembered = memMap != null ? memMap.get(nextKey) : null;
            if (remembered != null) {
                long elapsed = gameTime - remembered.savedGameTime();
                if (elapsed >= HEALTH_MEMORY_TICKS) {
                    memMap.remove(nextKey);
                    player.setHealth((float) newMax);
                } else {
                    float restoredHp = Mth.clamp((float) newMax - remembered.missingHp(), 1.0F, (float) newMax);
                    player.setHealth(restoredHp);
                }
            } else {
                player.setHealth((float) newMax);
            }
        } else if (scaleChanged && oldMax > 0.0) {
            float ratio = Mth.clamp(currentHpBefore / (float) oldMax, 0.05F, 1.0F);
            player.setHealth(Mth.clamp((float) (newMax * ratio), 1.0F, (float) newMax));
        } else {
            player.setHealth(Mth.clamp(currentHpBefore, 1.0F, (float) newMax));
        }

        if (!player.isCreative() && !player.isSpectator()) {
            boolean wasFlyingAllowed = player.getAbilities().mayfly;
            EntityType<?> flySource = next.hasPossessedHost()
                    ? next.resolvePossessedHostType()
                    : (next.isChimera() && next.resolveChimera() != null && next.resolveChimera().resolveWings() != null
                    ? next.resolveChimera().resolveWings()
                    : next.resolveEntityType());
            float targetFlySpeed = shouldFly ? resolveFlightSpeed(flySource) : 0.05F;
            boolean speedChanged = Math.abs(player.getAbilities().getFlyingSpeed() - targetFlySpeed) > 0.001F;
            if (shouldFly && (!wasFlyingAllowed || speedChanged)) {
                player.getAbilities().mayfly = true;
                player.getAbilities().setFlyingSpeed(targetFlySpeed);
                player.onUpdateAbilities();
            } else if (!shouldFly && (wasFlyingAllowed || speedChanged)) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.getAbilities().setFlyingSpeed(0.05F);
                player.onUpdateAbilities();
            }
        }
    }

    public static float resolveFlightSpeed(EntityType<?> type) {
        if (type == EntityTypes.ENDER_DRAGON) return 0.115F;
        if (type == EntityTypes.PHANTOM || type == EntityTypes.WITHER) return 0.085F;
        if (type == EntityTypes.GHAST || type == EntityTypes.HAPPY_GHAST || type == EntityTypes.VEX) return 0.072F;
        return 0.062F;
    }

    private static void clearModifiers(Player player) {
        removeModifier(player, Attributes.MAX_HEALTH, MOD_HEALTH);
        removeModifier(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);
        removeModifier(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE);
        removeModifier(player, Attributes.ARMOR, MOD_ARMOR);
        removeModifier(player, Attributes.KNOCKBACK_RESISTANCE, MOD_KB_RES);
        removeModifier(player, Attributes.STEP_HEIGHT, MOD_STEP);
        removeModifier(player, Attributes.JUMP_STRENGTH, MOD_JUMP);
        removeModifier(player, Attributes.CAMERA_DISTANCE, MOD_CAMERA);
        removeModifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, MOD_FALL_MULT);
        removeModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_SAFE_FALL);
        removeModifier(player, Attributes.SCALE, MOD_SCALE);
        removeModifier(player, Attributes.ENTITY_INTERACTION_RANGE, MOD_SCALE_ENTITY_REACH);
        removeModifier(player, Attributes.BLOCK_INTERACTION_RANGE, MOD_SCALE_BLOCK_REACH);
        removeModifier(player, Attributes.STEP_HEIGHT, MOD_SCALE_STEP);
        removeModifier(player, Attributes.CAMERA_DISTANCE, MOD_SCALE_CAMERA);
        removeModifier(player, Attributes.JUMP_STRENGTH, MOD_SCALE_JUMP);
        removeModifier(player, Attributes.SAFE_FALL_DISTANCE, MOD_SCALE_SAFE_FALL);
        removeModifier(player, Attributes.ATTACK_DAMAGE, MOD_SCALE_DAMAGE);
        removeModifier(player, Attributes.MAX_HEALTH, MOD_SCALE_HEALTH);
        removeModifier(player, Attributes.ATTACK_KNOCKBACK, MOD_SCALE_KNOCKBACK);
        removeModifier(player, Attributes.MOVEMENT_SPEED, MOD_SCALE_SPEED);
    }

    private static void putModifier(Player player, Holder<Attribute> attr, Identifier id, double value, AttributeModifier.Operation op) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, value, op));
        }
    }

    private static void removeModifier(Player player, Holder<Attribute> attr, Identifier id) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst != null) {
            inst.removeModifier(id);
        }
    }

    public static EntityDimensions computeDimensions(Player player, MorphData data) {
        if (data == null || data.isHuman()) {
            return null;
        }
        if (data.mode() == MorphMode.SWARM) {
            SwarmForm sf = SwarmForm.fromMorphData(data);
            return switch (sf) {
                case ORB, BLOCK_SQUEEZE -> EntityDimensions.scalable(0.58F, 0.78F).withEyeHeight(0.48F);
                case CLIMBER -> EntityDimensions.scalable(0.60F, 0.85F).withEyeHeight(0.58F);
                case BOAT, MINECART, LAVA_RAFT, SLED -> EntityDimensions.scalable(0.60F, 0.90F).withEyeHeight(0.68F);
                default -> null;
            };
        }
        if (data.mode() == MorphMode.CUBE) {
            return data.gridSnapped()
                    ? EntityDimensions.scalable(0.94F, 0.96F).withEyeHeight(0.75F)
                    : EntityDimensions.scalable(0.58F, 0.88F).withEyeHeight(0.64F);
        }
        if (data.isBlock()) {
            BlockState state = data.blockState();
            boolean locked = data.gridSnapped();
            float maxW = locked ? 0.94F : 0.58F;
            float maxH = locked ? 0.96F : 0.88F;
            float w = maxW;
            float h = maxH;
            try {
                VoxelShape shape = state.getShape(player.level(), player.blockPosition());
                if (!shape.isEmpty()) {
                    AABB box = shape.bounds();
                    w = (float) Mth.clamp(Math.max(box.getXsize(), box.getZsize()) * (locked ? 0.94 : 0.85), 0.42, maxW);
                    float rawH = (float) Mth.clamp(box.getYsize(), 0.35, 1.90);
                    h = rawH <= 1.05F ? Math.min(rawH, maxH) : rawH;
                }
            } catch (Throwable ignored) {
            }
            float eye = Mth.clamp(h * 0.74F, 0.25F, Math.max(0.25F, h - 0.11F));
            return EntityDimensions.scalable(w, h).withEyeHeight(eye);
        }
        if (data.isMob()) {
            EntityType<?> type = data.resolveEntityType();
            if (type != null) {
                if (data.isSilverfishBurrowed()) {
                    return EntityDimensions.scalable(0.35F, 0.30F).withEyeHeight(0.20F);
                }
                if (type == EntityTypes.PUFFERFISH) {
                    int puff = Math.floorMod(data.variantIndex(), 3);
                    float sz = puff == 0 ? 0.35F : (puff == 1 ? 0.52F : 0.72F);
                    return EntityDimensions.scalable(sz, sz).withEyeHeight(sz * 0.65F);
                }
                EntityDimensions base = type.getDimensions();
                float scale = 1.0F;
                if (!data.isPack() && (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE)) {
                    int sz = MobVariantRegistry.baseVariantIndex(data.variantIndex());
                    if (sz == 0) sz = 2;
                    scale = sz * 0.52F;
                }
                if (!data.isPack() && MobVariantRegistry.isBabyVariant(data.variantIndex()) && MobVariantRegistry.canBeBaby(type)) {
                    scale *= 0.55F;
                }
                MorphPackRegistry.MorphPack pack = data.resolvePack();
                float extraH = pack != null ? pack.extraHitboxHeight() : 0.0F;
                float w = Mth.clamp(base.width() * scale, 0.25F, 4.5F);
                float h = Mth.clamp(base.height() * scale + extraH, 0.28F, 6.0F);
                float eye = Mth.clamp(base.eyeHeight() * scale + extraH * 0.82F, 0.20F, Math.max(0.20F, h - 0.10F));
                return EntityDimensions.scalable(w, h).withEyeHeight(eye);
            }
        }
        return null;
    }

    public static void syncToTrackingAndSelf(ServerPlayer player, MorphData data) {
        MorphSyncPayload payload = new MorphSyncPayload(player.getUUID(), data);
        ServerPlayNetworking.send(player, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    public static void syncAllToJoiningPlayer(ServerPlayer joining) {
        if (joining.level().getServer() == null) return;
        for (ServerPlayer other : joining.level().getServer().getPlayerList().getPlayers()) {
            MorphData data = get(other.getUUID(), false);
            if (!data.isDefaultHuman()) {
                ServerPlayNetworking.send(joining, new MorphSyncPayload(other.getUUID(), data));
            }
        }
        ServerPlayNetworking.send(joining, new MorphSyncPayload(joining.getUUID(), get(joining.getUUID(), false)));
    }

    private static void announceForm(ServerPlayer player, MorphData prev, MorphData next) {
        switch (next.mode()) {
            case HUMAN -> player.sendOverlayMessage(Component.literal("Human form"));
            case SWARM -> player.sendOverlayMessage(Component.literal("Swarm form"));
            case CUBE -> player.sendOverlayMessage(Component.literal("Cube form"));
            case BLOCK -> {
                String blockName = next.blockState().getBlock().getName().getString();
                String suffix = next.gridSnapped() ? " §b[Locked]" : "";
                player.sendOverlayMessage(Component.literal("Disguised: " + blockName + suffix));
            }
            case PLAYER -> player.sendOverlayMessage(Component.literal("§b👤 Disguised as Player: §f" + next.playerName()));
            case MOB -> {
                ChimeraSpec ch = next.resolveChimera();
                MorphPackRegistry.MorphPack pack = next.resolvePack();
                EntityType<?> type = next.resolveEntityType();
                String mobName = ch != null ? ("⚗ " + ch.name())
                        : (pack != null ? pack.displayName() : (type != null ? type.getDescription().getString() : "Creature"));
                int curHp = (int) Math.ceil(player.getHealth());
                int maxHp = (int) Math.round(player.getMaxHealth());
                long remTicks = getHealthMemoryRemainingTicks(player.getUUID(), next, player.level().getGameTime());
                if (remTicks > 0 && curHp < maxHp) {
                    long secLeft = (remTicks + 19) / 20;
                    player.sendOverlayMessage(Component.literal("Disguised: " + mobName + " §e[" + curHp + "/" + maxHp + " HP • heals in " + secLeft + "s]"));
                } else {
                    player.sendOverlayMessage(Component.literal("Disguised: " + mobName + " §c[" + maxHp + " HP]"));
                }
            }
        }
    }

    private static void playMorphSound(ServerPlayer player, boolean morphingIn) {
        player.level().playSound(
                null,
                player.blockPosition(),
                morphingIn ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.AMETHYST_CLUSTER_PLACE,
                SoundSource.PLAYERS,
                0.7F,
                morphingIn ? 1.15F : 0.9F
        );
    }

    public static void updateVariantOrToggle(ServerPlayer player, MorphData updated, String toast) {
        MorphData prev = get(player.getUUID(), false);
        SERVER_STATES.put(player.getUUID(), updated);
        applyAttributesAndFlight(player, prev, updated);
        player.refreshDimensions();
        syncToTrackingAndSelf(player, updated);
        if (toast != null && !toast.isEmpty()) {
            player.sendOverlayMessage(Component.literal(toast));
        }
    }

    public static void updateCarriedBlock(ServerPlayer player, BlockState carried, String toast) {
        MorphData cur = get(player.getUUID(), false);
        MorphData updated = new MorphData(
                cur.mode(), carried == null ? Blocks.AIR.defaultBlockState() : carried, cur.entityTypeId(),
                cur.rotationLocked(), cur.lockedYaw(),
                cur.gridSnapped(), cur.snapX(), cur.snapY(), cur.snapZ(),
                cur.variantIndex(), cur.specialToggle(),
                cur.primaryCooldownTicks(), cur.secondaryCooldownTicks(),
                cur.transitionEpoch(), cur.packId(), cur.playerName(), cur.morphScale()
        );
        SERVER_STATES.put(player.getUUID(), updated);
        syncToTrackingAndSelf(player, updated);
        if (toast != null && !toast.isEmpty()) {
            player.sendOverlayMessage(Component.literal(toast));
        }
    }

    public static void updateCooldowns(ServerPlayer player, int primaryCd, int secondaryCd) {
        MorphData cur = get(player.getUUID(), false);
        MorphData updated = cur.withCooldowns(primaryCd, secondaryCd);
        SERVER_STATES.put(player.getUUID(), updated);
        ServerPlayNetworking.send(player, new MorphSyncPayload(player.getUUID(), updated));
    }

    public static void tickServerPlayer(ServerPlayer player) {
        MorphChaosManager.tickChaos(player);
        MorphData cur = get(player.getUUID(), false);
        if (AdaptiveInstinctManager.tickAdaptiveInstinct(player, cur)) {
            cur = get(player.getUUID(), false);
        }
        AdaptiveInstinctManager.tickScalePhysics(player, cur);
        MorphOverdriveManager.tick(player, cur);
        MorphEchoManager.tickPlayerRecording(player);
        MorphHabitatEngine.tick(player, cur);
        MorphTrialManager.tickCheck(player, cur);
        UniversalMountManager.tickMountSteering(player);
        MorphInteractionManager.tickServerPlayer(player, cur);
        BoundWeaponManager.tickMaintainBoundWeapon(player, cur);
        MorphTradingManager.tickPiglinBartering(player, cur);
        MorphMasteryManager.tickPassiveMastery(player, cur);

        if (cur.primaryCooldownTicks() > 0 || cur.secondaryCooldownTicks() > 0 || (cur.emoteId() > 0 && cur.emoteTicks() > 0)) {
            int prevEmote = cur.emoteId();
            MorphData ticked = cur.tickCooldowns();
            SERVER_STATES.put(player.getUUID(), ticked);
            if (ticked.emoteId() != prevEmote) {
                syncToTrackingAndSelf(player, ticked);
            } else if (ticked.primaryCooldownTicks() == 0 || ticked.secondaryCooldownTicks() == 0
                    || (player.tickCount % 4 == 0)) {
                ServerPlayNetworking.send(player, new MorphSyncPayload(player.getUUID(), ticked));
            }
            cur = ticked;
        }

        MorphEmote em = cur.activeEmote();
        if (em != MorphEmote.NONE) {
            if ((em == MorphEmote.SLEEP || em == MorphEmote.PLAY_DEAD)
                    && (player.getDeltaMovement().y > 0.25 || player.isSprinting())) {
                MorphData cleared = cur.withEmote(0, 0);
                SERVER_STATES.put(player.getUUID(), cleared);
                syncToTrackingAndSelf(player, cleared);
                cur = cleared;
            } else if (player.tickCount % 14 == 0) {
                ServerLevel lvl = player.level();
                if (em == MorphEmote.SLEEP) {
                    lvl.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getEyeY() + 0.35, player.getZ(), 1, 0.15, 0.1, 0.15, 0.02);
                } else if (em == MorphEmote.DANCE) {
                    lvl.sendParticles(ParticleTypes.NOTE, player.getX(), player.getEyeY() + 0.5, player.getZ(), 2, 0.35, 0.2, 0.35, 0.5);
                } else if (em == MorphEmote.WAG_HAPPY) {
                    lvl.sendParticles(ParticleTypes.HEART, player.getX(), player.getEyeY() + 0.4, player.getZ(), 1, 0.3, 0.2, 0.3, 0.04);
                }
            }
        }

        if (cur.isHuman()) {
            if (player.isNoGravity() && !player.isSpectator()) {
                player.setNoGravity(false);
            }
            return;
        }

        if (cur.isBlock() && !cur.hasPossessedHost()) {
            if (player.isOnFire()) player.clearFire();
            if (player.getAirSupply() < player.getMaxAirSupply()) {
                player.setAirSupply(player.getMaxAirSupply());
            }
            LivingBlockEngine.tickLivingBlock(player, cur);
        }

        if ((cur.isBlock() || cur.mode() == MorphMode.CUBE || cur.isSilverfishBurrowed()) && cur.gridSnapped()) {
            if (cur.isSilverfishBurrowed()) {
                BlockPos hostPos = BlockPos.containing(cur.snapX(), cur.snapY(), cur.snapZ());
                if (player.level().getBlockState(hostPos).isAir()) {

                    releaseGridSnap(player);
                    player.sendOverlayMessage(Component.literal("§e🐛 Stone broken — popped out of burrow!"));
                    cur = get(player.getUUID(), false);
                }
            }
            if (cur.gridSnapped()) {
                double dx = player.getX() - cur.snapX();
                double dy = player.getY() - cur.snapY();
                double dz = player.getZ() - cur.snapZ();

                if (dy > 0.28 || dx * dx + dz * dz > 0.28) {
                    releaseGridSnap(player);
                } else {
                    if (!player.isNoGravity()) player.setNoGravity(true);
                    player.setDeltaMovement(0, 0, 0);
                    player.fallDistance = 0.0F;
                    if (dx * dx + dy * dy + dz * dz > 0.0004) {
                        player.teleportTo(cur.snapX(), cur.snapY(), cur.snapZ());
                    }
                }
            }
        }

        if (cur.mode() == MorphMode.SWARM) {
            cur = SwarmAdaptationEngine.tickServer(player, cur);
        }

        if (VoxelShiftConfig.get().voxelAuraTrail && cur.isParticleOnly() && player.tickCount % 4 == 0
                && player.getDeltaMovement().lengthSqr() > 0.008) {
            player.level().sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 0.7, player.getZ(), 1, 0.25, 0.35, 0.25, 0.01);
        }

        if (cur.hasGameplayMob()) {

            EntityType<?> mobType = cur.resolveGameplayEntityType();
            if (mobType != null && MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.CAN_FLY)) {
                if (!player.isCreative() && !player.isSpectator()) {
                    EntityType<?> flySource = cur.hasPossessedHost()
                            ? mobType
                            : (cur.isChimera() && cur.resolveChimera() != null && cur.resolveChimera().resolveWings() != null
                            ? cur.resolveChimera().resolveWings()
                            : mobType);
                    float desiredSpeed = resolveFlightSpeed(flySource);
                    if (!player.getAbilities().mayfly || Math.abs(player.getAbilities().getFlyingSpeed() - desiredSpeed) > 0.001F) {
                        player.getAbilities().mayfly = true;
                        player.getAbilities().setFlyingSpeed(desiredSpeed);
                        player.onUpdateAbilities();
                    }
                }
                if (player.getAbilities().flying) {
                    player.fallDistance = 0.0F;
                }
            }
            MobTraitEngine.tickMobTraits(player, cur);
            MorphFactionEngine.tickEcosystemReactions(player, cur);
            MorphDecoyManager.tickSocialDiplomacy(player, cur);
            CompanionManager.tickCompanions(player, cur);
        }
    }
}
