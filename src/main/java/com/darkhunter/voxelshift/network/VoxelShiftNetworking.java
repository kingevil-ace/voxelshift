package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.item.VoxelShiftItems;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.EntityTargetHelper;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobSkillExecutor;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphDecoyManager;
import com.darkhunter.voxelshift.morph.MorphEchoManager;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphEvolutionManager;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphOverdriveManager;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.morph.PolymorphEngine;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class VoxelShiftNetworking {
    public static void registerPayloads() {
        PayloadTypeRegistry.serverboundPlay().register(MorphActionPayload.TYPE, MorphActionPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MorphSyncPayload.TYPE, MorphSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EntityDisguiseSyncPayload.TYPE, EntityDisguiseSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(VoxelTransferEffectPayload.TYPE, VoxelTransferEffectPayload.CODEC);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(MorphActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> handleAction(player, payload));
        });
    }

    private static void handleAction(ServerPlayer player, MorphActionPayload payload) {
        if (player == null || !player.isAlive()) return;
        MorphData current = MorphManager.get(player.getUUID(), false);

        switch (payload.action()) {
            case UNMORPH -> MorphManager.morphIntoHuman(player);
            case SET_SWARM -> {
                if (current.mode() == MorphMode.SWARM) {
                    MorphManager.morphIntoCube(player);
                } else if (current.mode() == MorphMode.CUBE) {
                    MorphManager.morphIntoHuman(player);
                } else {
                    MorphManager.morphIntoSwarm(player);
                }
            }
            case SET_CUBE -> MorphManager.morphIntoCube(player);
            case MORPH_BLOCK -> {
                BlockState state = Block.stateById(payload.blockStateId());
                if (state != null && !state.isAir()) {
                    MorphManager.morphIntoBlock(player, state, payload.floatParam());
                }
            }
            case MORPH_MOB -> {
                if (payload.entityTypeId() != null) {
                    MorphManager.morphIntoMob(player, payload.entityTypeId(), payload.blockStateId());
                }
            }
            case MORPH_PACK -> {
                String pack = !payload.stringParam().isEmpty()
                        ? payload.stringParam()
                        : (payload.entityTypeId() != null ? payload.entityTypeId().getPath() : "");
                if (!pack.isEmpty()) {
                    MorphManager.morphIntoPack(player, pack);
                }
            }
            case MORPH_PLAYER -> {
                if (!payload.stringParam().isEmpty()) {
                    MorphManager.morphIntoPlayer(player, payload.stringParam());
                }
            }
            case MORPH_CHIMERA -> {
                ChimeraSpec spec = ChimeraSpec.decode(payload.stringParam());
                if (spec != null) {
                    float scale = payload.floatParam() > 0.0F ? payload.floatParam() : current.morphScale();
                    MorphManager.morphIntoChimera(player, spec, scale);
                }
            }
            case APPLY_PRESET -> {
                MorphPresetManager.MorphPreset preset = MorphPresetManager.MorphPreset.decodeWire(payload.stringParam());
                if (preset != null) {
                    MorphManager.applyPreset(player, preset, payload.floatParam());
                }
            }
            case SET_SCALE -> MorphManager.setMorphScale(player, payload.floatParam());
            case TRIGGER_EMOTE -> {
                MorphEmote emote = payload.blockStateId() > 0
                        ? MorphEmote.byId(payload.blockStateId())
                        : MorphEmote.byKey(payload.stringParam());
                MorphManager.triggerEmote(player, emote);
            }
            case CARRY_OR_THROW -> {
                Entity explicit = payload.blockStateId() > 0 ? player.level().getEntity(payload.blockStateId()) : null;
                MorphInteractionManager.handleCarryOrThrow(player, explicit);
            }
            case RELEASE_CHARGED_SKILL -> {
                if (current.hasGameplayMob()) {
                    MobSkillExecutor.executeChargedPrimary(player, current, payload.floatParam());
                }
            }
            case TOGGLE_ROTATION_LOCK -> {
                if (current.isBlock() || current.mode() == MorphMode.CUBE) {
                    MorphManager.toggleRotationLock(player, payload.floatParam());
                } else {
                    LivingBlockEngine.triggerChameleonCamo(player);
                }
            }
            case TOGGLE_GRID_SNAP -> MorphManager.toggleGridSnap(player, payload.floatParam());
            case RELEASE_GRID_SNAP -> MorphManager.releaseGridSnap(player);
            case ROTATE_OR_VARIANT -> {
                if (current.isMob()) {
                    int raw = payload.blockStateId();
                    int step = raw == 99 ? 99 : (raw < 0 ? -1 : 1);
                    MobSkillExecutor.cycleMobVariant(player, current, step);
                } else if (current.mode() == MorphMode.SWARM) {
                    SwarmAdaptationEngine.cycleManualForm(player);
                } else {
                    MorphManager.rotateBlock90(player);
                }
            }
            case TAUNT_VOICE -> MorphManager.triggerTauntOrVoice(player);
            case RANDOM_MORPH -> MorphManager.morphRandom(player);
            case RANDOM_CHIMERA -> MorphChaosManager.morphRandomChimera(player);
            case TOGGLE_CHAOS -> MorphChaosManager.toggleChaos(player, 30, false);
            case SPAWN_DECOY -> MorphDecoyManager.spawnDecoy(player);
            case FLIP_PREVIOUS -> MorphManager.flipPreviousForm(player);
            case EVOLVE_NEXT -> MorphEvolutionManager.evolveNext(player);
            case ACTIVATE_OVERDRIVE -> MorphOverdriveManager.activateOverdrive(player);
            case CHAMELEON_CAMO -> LivingBlockEngine.triggerChameleonCamo(player);
            case ECHO_TOGGLE -> MorphEchoManager.toggleSmartEcho(player);
            case SET_BRUSH_DISGUISE -> {
                EntityDisguiseData target = EntityDisguiseData.decodeWire(payload.stringParam());
                EntityDisguiseManager.setPlayerPreset(player.getUUID(), target);
                var main = player.getMainHandItem();
                var off = player.getOffhandItem();
                var brush = main.is(VoxelShiftItems.DISGUISE_BRUSH) ? main : (off.is(VoxelShiftItems.DISGUISE_BRUSH) ? off : null);
                if (brush != null) {
                    EntityDisguiseManager.writeBrushTarget(brush, target);
                }
                player.sendOverlayMessage(Component.literal(
                        "§b🎭 Mob Disguise Ready: §f" + target.describe() + " §7(Press [Shift+J] or [G] Wheel on any Mob!)"));
            }
            case TOOL_SHAPE_SWAP -> {
                LivingEntity target = resolveToolTarget(player, payload.blockStateId(), EntityTargetHelper.DEFAULT_TOOL_RANGE);
                if (target != null) {
                    PolymorphEngine.swapAppearanceWithEntity(player, target, false);
                } else {
                    player.sendOverlayMessage(Component.literal("§7⇄ Look at any Mob, Boss, or Player (within 40m) to Shape-Swap!"));
                }
            }
            case TOOL_BODY_SWAP -> {
                LivingEntity target = resolveToolTarget(player, payload.blockStateId(), EntityTargetHelper.DEFAULT_TOOL_RANGE);
                if (target != null) {
                    PolymorphEngine.swapAppearanceWithEntity(player, target, true);
                } else {
                    player.sendOverlayMessage(Component.literal("§7⚡ Look at any Mob, Boss, or Player (within 40m) to Body-Swap!"));
                }
            }
            case TOOL_POSSESS_OR_EJECT -> {
                if (PossessionManager.isPossessing(player.getUUID())) {
                    PossessionManager.ejectHost(player, true);
                } else {
                    LivingEntity target = resolveToolTarget(player, payload.blockStateId(), EntityTargetHelper.DEFAULT_TOOL_RANGE);
                    if (target != null && !(target instanceof ServerPlayer)) {
                        PossessionManager.possessMob(player, target);
                    } else {
                        player.sendOverlayMessage(Component.literal("§7👁 Look at any Mob or Boss (within 40m) to Possess!"));
                    }
                }
            }
            case TOOL_UNIVERSAL_RIDE -> {
                if (player.isPassenger()) {
                    player.stopRiding();
                    UniversalMountManager.clearPlayer(player.getUUID());
                } else {
                    LivingEntity target = resolveToolTarget(player, payload.blockStateId(), EntityTargetHelper.DEFAULT_TOOL_RANGE);
                    if (target != null) {
                        UniversalMountManager.mountTarget(player, target);
                    } else {
                        player.sendOverlayMessage(Component.literal("§7🐴 Look at any Mob, Boss, or Player (within 40m) to Ride!"));
                    }
                }
            }
            case TOOL_DISGUISE_MOB -> {
                LivingEntity target = resolveToolTarget(player, payload.blockStateId(), EntityTargetHelper.DEFAULT_TOOL_RANGE);
                if (target == null || target instanceof ServerPlayer) {
                    player.sendOverlayMessage(Component.literal("§7🎭 Look at any Mob or Boss (within 40m) to Disguise!"));
                } else if ("CLEAR".equalsIgnoreCase(payload.stringParam())) {
                    EntityDisguiseManager.applyDisguise(player, target, EntityDisguiseData.NONE);
                } else {
                    EntityDisguiseData d = payload.stringParam() != null && !payload.stringParam().isEmpty()
                            ? EntityDisguiseData.decodeWire(payload.stringParam())
                            : EntityDisguiseManager.getPlayerPreset(player);
                    if (!d.isActive()) d = EntityDisguiseManager.getPlayerPreset(player);
                    EntityDisguiseManager.broadcastPixelTransfer(player.level(), player.getUUID(),
                            player.getEyePosition(), target.getEyePosition(), false, 700);
                    EntityDisguiseManager.applyDisguise(player, target, d);
                }
            }
            case TOOL_FUSE_MOB -> {
                LivingEntity target = resolveToolTarget(player, payload.blockStateId(), EntityTargetHelper.DEFAULT_TOOL_RANGE);
                PolymorphEngine.fuseWithLookTargetOrNearest(player, target);
            }
            case PRIMARY_SKILL -> {
                if (current.hasGameplayMob()) {
                    MobSkillExecutor.executePrimary(player, current);
                } else if (current.isHuman()) {
                    MorphManager.morphIntoSwarm(player);
                } else if (current.mode() == MorphMode.SWARM) {
                    MorphManager.morphIntoCube(player);
                } else if (current.mode() == MorphMode.CUBE) {
                    MorphManager.morphIntoHuman(player);
                } else if (current.isBlock()) {
                    LivingBlockEngine.executeBlockSkill(player, current);
                }
            }
            case SECONDARY_SKILL -> {
                if (current.hasGameplayMob()) {
                    MobSkillExecutor.executeSecondary(player, current);
                } else if (current.mode() == MorphMode.SWARM) {
                    SwarmAdaptationEngine.triggerManualShatter(player);
                } else if (current.isBlock() || current.mode() == MorphMode.CUBE) {
                    MorphManager.rotateBlock90(player);
                }
            }
        }
    }

    private static LivingEntity resolveToolTarget(ServerPlayer player, int entityId, double range) {
        if (entityId > 0) {
            Entity byId = player.level().getEntity(entityId);
            LivingEntity lv = EntityTargetHelper.unwrapLiving(byId);
            if (lv != null && lv.isAlive() && lv != player && lv.distanceToSqr(player) <= (range + 8.0) * (range + 8.0)) {
                return lv;
            }
        }
        return EntityTargetHelper.findLookTarget(player, range, true);
    }
}
