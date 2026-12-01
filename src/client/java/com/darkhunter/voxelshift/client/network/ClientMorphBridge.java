package com.darkhunter.voxelshift.client.network;

import com.darkhunter.voxelshift.client.render.VoxelSwarmAnimator;
import com.darkhunter.voxelshift.client.render.VoxelTransferEffectRenderer;
import com.darkhunter.voxelshift.client.vision.CreatureVisionManager;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.SwarmForm;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class ClientMorphBridge {
    private static final Random RNG = new Random();
    private static boolean announcedLocalModeThisSession = false;
    private static boolean pendingWorldModeSync = false;
    private static Boolean lastSingleplayerCreative = null;
    private static MorphData previousLocalForm = null;
    private static EntityDisguiseData localBrushPreset = EntityDisguiseData.NONE;

    public static void setLocalBrushPreset(EntityDisguiseData data) {
        localBrushPreset = data == null ? EntityDisguiseData.NONE : data;
    }

    public static EntityDisguiseData getLocalBrushPreset() {
        return localBrushPreset;
    }

    public static boolean performLocalSkinSwap(net.minecraft.world.entity.LivingEntity target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || target == null || target == mc.player) return false;
        Player self = mc.player;
        MorphData selfPrev = MorphManager.getClient(self.getUUID());
        String myName = (self.getGameProfile() != null && self.getGameProfile().name() != null && !self.getGameProfile().name().isEmpty())
                ? self.getGameProfile().name()
                : self.getScoreboardName();
        EntityDisguiseData disguiseForTarget = EntityDisguiseData.fromPlayerMorph(selfPrev, myName);

        VoxelTransferEffectRenderer.startLocalTransfer(
                self.getUUID(),
                self.getEyePosition().x, self.getEyePosition().y, self.getEyePosition().z,
                target.getEyePosition().x, target.getEyePosition().y, target.getEyePosition().z,
                true, 800
        );

        EntityDisguiseData existingOnTarget = EntityDisguiseManager.getClient(target.getUUID());

        EntityDisguiseData effectiveForTarget = disguiseForTarget.isNaturalSelfOf(target)
                ? EntityDisguiseData.NONE
                : disguiseForTarget;
        EntityDisguiseManager.setClientDisguise(target.getUUID(), effectiveForTarget);
        target.refreshDimensions();

        if (target instanceof Player other) {
            MorphData otherCur = MorphManager.getClient(other.getUUID());
            if (otherCur.isChimera() && otherCur.resolveChimera() != null) {
                applyLocalAction(MorphActionPayload.morphChimera(otherCur.resolveChimera(), otherCur.morphScale()));
            } else if (otherCur.isPlayerDisguise()) {
                if (otherCur.playerName().equalsIgnoreCase(myName)) {
                    applyLocalAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
                } else {
                    applyLocalAction(MorphActionPayload.morphPlayer(otherCur.playerName()));
                }
            } else if (otherCur.isBlock()) {
                applyLocalAction(MorphActionPayload.morphBlock(otherCur.blockState(), self.getYRot()));
            } else if (otherCur.isMob() && otherCur.entityTypeId() != null) {
                applyLocalAction(MorphActionPayload.morphMob(otherCur.entityTypeId()));
            } else {
                applyLocalAction(MorphActionPayload.morphPlayer(other.getScoreboardName()));
            }
        } else if (target.getType() != EntityTypes.PLAYER) {
            if (existingOnTarget != null && existingOnTarget.isActive()) {
                switch (existingOnTarget.kind()) {
                    case CHIMERA -> {
                        if (existingOnTarget.resolveChimera() != null) {
                            applyLocalAction(MorphActionPayload.morphChimera(existingOnTarget.resolveChimera(), existingOnTarget.scale()));
                        }
                    }
                    case BLOCK -> applyLocalAction(MorphActionPayload.morphBlock(existingOnTarget.blockState(), self.getYRot()));
                    case PLAYER, SKIN_IMPRINT -> {
                        if (existingOnTarget.playerName() != null && existingOnTarget.playerName().equalsIgnoreCase(myName)) {
                            applyLocalAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
                        } else {
                            applyLocalAction(MorphActionPayload.morphPlayer(existingOnTarget.playerName()));
                        }
                    }
                    case MOB -> {
                        if (existingOnTarget.entityTypeId() != null) {
                            applyLocalAction(MorphActionPayload.morphMob(existingOnTarget.entityTypeId()));
                        }
                    }
                    default -> applyLocalAction(MorphActionPayload.morphMob(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType())));
                }
                applyLocalAction(MorphActionPayload.setScale(existingOnTarget.scale()));
            } else {
                applyLocalAction(MorphActionPayload.morphMob(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType())));
                applyLocalAction(MorphActionPayload.setScale(1.0F));
            }
        }

        self.sendOverlayMessage(Component.literal("§b[LOCAL] ⇄ Swapped Skins with §f"
                + target.getName().getString() + " §7(Visual only • No teleport)"));
        return true;
    }

    public static net.minecraft.world.entity.LivingEntity findLookTarget(double range) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) return null;
        return com.darkhunter.voxelshift.morph.EntityTargetHelper.findLookTarget(mc.player, range, true);
    }

    public static void transformSpecificMob(int targetEntityId, EntityDisguiseData disguise) {
        if (targetEntityId <= 0 || disguise == null || !disguise.isActive()) return;
        setLocalBrushPreset(disguise);
        Minecraft mc = Minecraft.getInstance();
        if (!isLocalMode()) {
            sendAction(MorphActionPayload.setBrushDisguise(disguise.encodeWire()));
            sendAction(MorphActionPayload.toolAction(MorphActionPayload.Action.TOOL_DISGUISE_MOB, targetEntityId, disguise.encodeWire()));
            return;
        }
        if (mc != null && mc.level != null && mc.player != null) {
            net.minecraft.world.entity.Entity e = mc.level.getEntity(targetEntityId);
            if (e instanceof net.minecraft.world.entity.LivingEntity lv && !(lv instanceof Player)) {
                EntityDisguiseManager.setClientDisguise(lv.getUUID(), disguise);
                lv.refreshDimensions();
                mc.player.sendOverlayMessage(Component.literal("§b[LOCAL] 🎭 Transformed " + lv.getName().getString() + " → " + disguise.describe()));
            }
        }
    }

    public static void triggerToolAction(MorphActionPayload.Action action, String param) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) return;
        net.minecraft.world.entity.LivingEntity target = findLookTarget(com.darkhunter.voxelshift.morph.EntityTargetHelper.DEFAULT_TOOL_RANGE);
        int targetId = target != null ? target.getId() : 0;

        if (!isLocalMode()) {
            sendAction(MorphActionPayload.toolAction(action, targetId, param));
            return;
        }

        switch (action) {
            case TOOL_SHAPE_SWAP, TOOL_BODY_SWAP -> {
                if (target != null) performLocalSkinSwap(target);
                else mc.player.sendOverlayMessage(Component.literal("§7[LOCAL] Look at a Player or Mob (24m) to Swap Skins!"));
            }
            case TOOL_DISGUISE_MOB -> {
                if (target == null || target instanceof Player) {
                    mc.player.sendOverlayMessage(Component.literal("§7[LOCAL] Look at a Mob (24m) to Disguise!"));
                } else if ("CLEAR".equalsIgnoreCase(param)) {
                    EntityDisguiseManager.setClientDisguise(target.getUUID(), EntityDisguiseData.NONE);
                    target.refreshDimensions();
                    mc.player.sendOverlayMessage(Component.literal("§7[LOCAL] 🧹 Cleared disguise on " + target.getName().getString()));
                } else {
                    EntityDisguiseData d = getLocalBrushPreset();
                    if (!d.isActive()) {
                        d = EntityDisguiseData.fromPlayerMorph(MorphManager.getClient(mc.player.getUUID()), mc.player.getScoreboardName());
                    }
                    EntityDisguiseManager.setClientDisguise(target.getUUID(), d);
                    target.refreshDimensions();
                    mc.player.sendOverlayMessage(Component.literal("§b[LOCAL] 🎭 Disguised " + target.getName().getString() + " → " + d.describe()));
                }
            }
            default -> mc.player.sendOverlayMessage(Component.literal("§7[LOCAL] This server action requires VoxelShift on the server!"));
        }
    }

    public static void triggerLookTargetSwap() {
        triggerToolAction(MorphActionPayload.Action.TOOL_SHAPE_SWAP, "");
    }

    public static void resetSessionFlags() {
        announcedLocalModeThisSession = false;
        pendingWorldModeSync = false;
        lastSingleplayerCreative = null;
    }

    public static void onWorldJoin(Minecraft mc) {
        announcedLocalModeThisSession = false;
        lastSingleplayerCreative = null;
        pendingWorldModeSync = true;
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        if (cfg.forceLocalOnlyMode) {
            cfg.forceLocalOnlyMode = false;
            VoxelShiftConfig.save();
        }
        if (mc != null && mc.player != null) {
            syncModeWithCurrentWorld(mc);
        }
    }

    private static void syncModeWithCurrentWorld(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        String auto = System.getenv("VOXELSHIFT_AUTOTEST");
        if ("1".equals(auto) || "471".equals(auto)) return;
        boolean mp = com.darkhunter.voxelshift.client.gui.MorphCatalogScreen.isMultiplayerServerClient(mc);
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        if (pendingWorldModeSync) {
            pendingWorldModeSync = false;
            if (!mp) {
                boolean isCre = mc.player.isCreative();
                lastSingleplayerCreative = isCre;
                boolean wantSurvival = !isCre;
                if (cfg.survivalUnlockMode != wantSurvival) {
                    cfg.survivalUnlockMode = wantSurvival;
                    VoxelShiftConfig.save();
                }
            }
            return;
        }
        if (!mp) {
            boolean isCre = mc.player.isCreative();
            if (lastSingleplayerCreative != null && lastSingleplayerCreative != isCre) {
                lastSingleplayerCreative = isCre;
                boolean wantSurvival = !isCre;
                if (cfg.survivalUnlockMode != wantSurvival) {
                    cfg.survivalUnlockMode = wantSurvival;
                    VoxelShiftConfig.save();
                }
            } else if (lastSingleplayerCreative == null) {
                lastSingleplayerCreative = isCre;
            }
        }
    }

    public static boolean serverSupportsVoxelShift() {
        try {
            return ClientPlayNetworking.canSend(MorphActionPayload.TYPE);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isLocalMode() {
        return VoxelShiftConfig.get().forceLocalOnlyMode || !serverSupportsVoxelShift();
    }

    public static void sendAction(MorphActionPayload payload) {
        if (payload == null) return;

        if (payload.action() == MorphActionPayload.Action.APPLY_PRESET) {
            MorphPresetManager.MorphPreset preset = MorphPresetManager.MorphPreset.decodeWire(payload.stringParam());
            if (preset != null) {
                VoxelShiftConfig cfg = VoxelShiftConfig.get();
                cfg.enableCreatureVision = preset.visionEnabled;
                VoxelShiftConfig.save();
                CreatureVisionManager.tickPostEffect(Minecraft.getInstance());
            }
        }
        if (!isLocalMode()) {
            ClientPlayNetworking.send(payload);
            return;
        }
        applyLocalAction(payload);
    }

    public static void applyPresetClient(MorphPresetManager.MorphPreset preset) {
        if (preset == null) return;
        Minecraft mc = Minecraft.getInstance();
        float yaw = mc != null && mc.player != null ? mc.player.getYRot() : 0.0F;
        sendAction(MorphActionPayload.applyPreset(preset, yaw));
    }

    public static void tickLocalMode(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        syncModeWithCurrentWorld(mc);
        if (!isLocalMode()) return;
        MorphData cur = MorphManager.getClient(mc.player.getUUID());
        if (cur.mode() == MorphMode.SWARM && !cur.specialToggle()) {
            SwarmForm auto = SwarmAdaptationEngine.detectEnvironmentForm(mc.player);
            if (auto == SwarmForm.CLIMBER || auto == SwarmForm.ORB) {
                auto = SwarmForm.HUMANOID;
            }
            if (auto.id != cur.variantIndex()) {
                cur = cur.withVariant(auto.id);
                MorphManager.setClientState(mc.player.getUUID(), cur);
                VoxelSwarmAnimator.getOrUpdate(mc.player.getUUID(), cur);
            }
        }
        if (cur.primaryCooldownTicks() > 0 || cur.secondaryCooldownTicks() > 0 || (cur.emoteId() > 0 && cur.emoteTicks() > 0)) {
            MorphManager.setClientState(mc.player.getUUID(), cur.tickCooldowns());
        }
        if (!cur.isDefaultHuman()) {
            LocalPeerSync.broadcastLocalState(mc.player.getUUID(), cur, false);
        }
    }

    private static void applyLocalAction(MorphActionPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;
        Player player = mc.player;
        MorphData cur = MorphManager.getClient(player.getUUID());

        if (!announcedLocalModeThisSession && payload.action() != MorphActionPayload.Action.RELEASE_GRID_SNAP) {
            announcedLocalModeThisSession = true;
            player.sendOverlayMessage(Component.literal(
                    "§b✦ Local Morph Mode §7(Vanilla server — visible to you & VoxelShift peers)"));
        }

        MorphData next = null;
        String toast = null;
        SoundEvent sound = SoundEvents.AMETHYST_CLUSTER_BREAK;
        float pitch = 1.12F;

        switch (payload.action()) {
            case UNMORPH -> {
                next = new MorphData(MorphMode.HUMAN, Blocks.AIR.defaultBlockState(), null,
                        false, 0, false, 0, 0, 0, 0, false, 0, 0,
                        cur.transitionEpoch() + 1, "", "", cur.morphScale());
                toast = "§7[LOCAL] Human form";
                sound = SoundEvents.AMETHYST_CLUSTER_PLACE;
                pitch = 0.9F;
            }
            case SET_SWARM -> {
                if (cur.mode() == MorphMode.SWARM) {
                    next = new MorphData(MorphMode.CUBE, Blocks.AIR.defaultBlockState(), null,
                            false, MorphManager.snapToCardinal(player.getYRot()), false, 0, 0, 0, 0, false, 0, 0,
                            cur.transitionEpoch() + 1, "", "", cur.morphScale());
                    toast = "§6[LOCAL] Cube form";
                } else if (cur.mode() == MorphMode.CUBE) {
                    next = new MorphData(MorphMode.HUMAN, Blocks.AIR.defaultBlockState(), null,
                            false, 0, false, 0, 0, 0, 0, false, 0, 0,
                            cur.transitionEpoch() + 1, "", "", cur.morphScale());
                    toast = "§7[LOCAL] Human form";
                } else {
                    next = new MorphData(MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                            false, 0, false, 0, 0, 0, 0, false, 0, 0,
                            cur.transitionEpoch() + 1, "", "", cur.morphScale());
                    toast = "§e[LOCAL] Swarm form";
                }
            }
            case SET_CUBE -> {
                next = new MorphData(MorphMode.CUBE, Blocks.AIR.defaultBlockState(), null,
                        false, MorphManager.snapToCardinal(player.getYRot()), false, 0, 0, 0, 0, false, 0, 0,
                        cur.transitionEpoch() + 1, "", "", cur.morphScale());
                toast = "§6[LOCAL] Cube form";
            }
            case MORPH_BLOCK -> {
                BlockState bs = Block.stateById(payload.blockStateId());
                if (bs != null && !bs.isAir()) {
                    float yaw = MorphManager.snapToCardinal(payload.floatParam());
                    next = new MorphData(MorphMode.BLOCK, bs, null,
                            true, yaw, false,
                            Math.floor(player.getX()) + 0.5, Math.floor(player.getY() + 0.25), Math.floor(player.getZ()) + 0.5,
                            0, false, 0, 0, cur.transitionEpoch() + 1, "", "", cur.morphScale());
                    toast = "§b[LOCAL] Disguised: §f" + bs.getBlock().getName().getString();
                }
            }
            case MORPH_MOB -> {
                Identifier id = payload.entityTypeId();
                EntityType<?> type = id != null ? BuiltInRegistries.ENTITY_TYPE.getValue(id) : null;
                if (type != null && type != EntityTypes.PLAYER) {
                    int chosenVar = payload.blockStateId() >= 0
                            ? payload.blockStateId()
                            : com.darkhunter.voxelshift.morph.MobVariantRegistry.defaultVariantFor(type);
                    next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), id,
                            false, 0, false, 0, 0, 0, chosenVar, false, 0, 0,
                            cur.transitionEpoch() + 1, "", "", cur.morphScale());
                    toast = "§d[LOCAL] Disguised: §f" + type.getDescription().getString();
                }
            }
            case MORPH_PACK -> {
                String packId = !payload.stringParam().isEmpty()
                        ? payload.stringParam()
                        : (payload.entityTypeId() != null ? payload.entityTypeId().getPath() : "");
                MorphPackRegistry.MorphPack pack = MorphPackRegistry.get(packId);
                if (pack != null) {
                    Identifier baseId = BuiltInRegistries.ENTITY_TYPE.getKey(pack.baseEntity());
                    next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), baseId,
                            false, 0, false, 0, 0, 0, 0, false, 0, 0,
                            cur.transitionEpoch() + 1, pack.id(), "", cur.morphScale());
                    toast = "§6[LOCAL] Rider Pack: §f" + pack.displayName();
                }
            }
            case MORPH_PLAYER -> {
                String name = MorphData.sanitizePlayerName(payload.stringParam());
                if (!name.isEmpty()) {
                    next = new MorphData(MorphMode.PLAYER, Blocks.AIR.defaultBlockState(), null,
                            false, 0, false, 0, 0, 0, 0, false, 0, 0,
                            cur.transitionEpoch() + 1, "", name, cur.morphScale());
                    toast = "§b[LOCAL] Disguised as Player: §f" + name;
                }
            }
            case MORPH_CHIMERA -> {
                ChimeraSpec spec = ChimeraSpec.decode(payload.stringParam());
                if (spec != null && spec.resolveBody() != null) {
                    float sc = payload.floatParam() > 0.0F ? MorphData.sanitizeScale(payload.floatParam()) : cur.morphScale();
                    next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), spec.bodyId(),
                            false, 0, false, 0, 0, 0, 0, false, 0, 0,
                            cur.transitionEpoch() + 1, "", "", sc, spec.encode(), 0, 0, 0);
                    toast = "§d[LOCAL] Chimera: §f" + spec.name();
                }
            }
            case APPLY_PRESET -> {
                MorphPresetManager.MorphPreset pr = MorphPresetManager.MorphPreset.decodeWire(payload.stringParam());
                if (pr != null) {
                    float sc = MorphData.sanitizeScale(pr.sizeScale);
                    if (pr.mode() == MorphMode.BLOCK) {
                        Identifier bid = Identifier.tryParse(pr.targetId);
                        Block b = (bid != null && BuiltInRegistries.BLOCK.containsKey(bid)) ? BuiltInRegistries.BLOCK.getValue(bid) : Blocks.AIR;
                        if (b != Blocks.AIR) {
                            BlockState bs = b.defaultBlockState();
                            if (pr.blockHanging && bs.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING)) {
                                bs = bs.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING, true);
                            }
                            next = new MorphData(MorphMode.BLOCK, bs, null, true, MorphManager.snapToCardinal(payload.floatParam()),
                                    false, Math.floor(player.getX()) + 0.5, Math.floor(player.getY() + 0.25), Math.floor(player.getZ()) + 0.5,
                                    pr.variantIndex, pr.specialToggle, 0, 0, cur.transitionEpoch() + 1, "", "", sc, "", 0, 0, 0);
                        }
                    } else if (pr.mode() == MorphMode.PLAYER) {
                        next = new MorphData(MorphMode.PLAYER, Blocks.AIR.defaultBlockState(), null,
                                false, 0, false, 0, 0, 0, 0, false, 0, 0, cur.transitionEpoch() + 1,
                                "", pr.targetId, sc, "", 0, 0, 0);
                    } else if (pr.mode() == MorphMode.MOB) {
                        if (pr.isChimera()) {
                            ChimeraSpec ch = ChimeraSpec.decode(pr.chimeraSpec);
                            if (ch != null) {
                                next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), ch.bodyId(),
                                        false, 0, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0,
                                        cur.transitionEpoch() + 1, "", "", sc, ch.encode(), 0, 0, 0);
                            }
                        } else if (pr.isPack()) {
                            MorphPackRegistry.MorphPack pk = MorphPackRegistry.get(pr.targetId.substring(5));
                            if (pk != null) {
                                next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                                        BuiltInRegistries.ENTITY_TYPE.getKey(pk.baseEntity()),
                                        false, 0, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0,
                                        cur.transitionEpoch() + 1, pk.id(), "", sc, "", 0, 0, 0);
                            }
                        } else {
                            Identifier eid = Identifier.tryParse(pr.targetId);
                            if (eid != null && BuiltInRegistries.ENTITY_TYPE.containsKey(eid)) {
                                next = new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), eid,
                                        false, 0, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0,
                                        cur.transitionEpoch() + 1, "", "", sc, "", 0, 0, 0);
                            }
                        }
                    } else {
                        next = new MorphData(pr.mode(), Blocks.AIR.defaultBlockState(), null,
                                false, 0, false, 0, 0, 0, 0, false, 0, 0, cur.transitionEpoch() + 1,
                                "", "", sc, "", 0, 0, 0);
                    }
                    toast = "§a[LOCAL] Combo: §f" + (pr.name.isEmpty() ? "Preset" : pr.name);
                }
            }
            case TRIGGER_EMOTE -> {
                MorphEmote em = payload.blockStateId() > 0 ? MorphEmote.byId(payload.blockStateId()) : MorphEmote.byKey(payload.stringParam());
                if (em == MorphEmote.NONE || (em.isPersistent() && cur.activeEmote() == em)) {
                    next = cur.withEmote(0, 0);
                    toast = "§7[LOCAL] Emote stopped";
                } else {
                    next = cur.withEmote(em.id, em.durationTicks);
                    toast = "§d[LOCAL] Emote: §f" + em.displayName;
                    sound = SoundEvents.NOTE_BLOCK_CHIME.value();
                }
            }
            case CARRY_OR_THROW -> {
                toast = "§7[LOCAL] Carry/Throw requires VoxelShift on the server!";
                sound = SoundEvents.UI_BUTTON_CLICK.value();
            }
            case SET_SCALE -> {
                float sc = MorphData.sanitizeScale(payload.floatParam());
                next = cur.withScale(sc);
                toast = Math.abs(sc - 1.0F) < 0.005F
                        ? "§a[LOCAL] Size Reset: §f1.00x"
                        : "§b[LOCAL] Morph Size: §e" + String.format(Locale.US, "%.2fx", sc);
                sound = SoundEvents.AMETHYST_BLOCK_CHIME;
                pitch = 1.25F;
            }
            case TOGGLE_GRID_SNAP, TOGGLE_ROTATION_LOCK -> {
                if (cur.isBlock() || cur.mode() == MorphMode.CUBE) {
                    boolean nowLocked = !cur.rotationLocked();
                    float yaw = MorphManager.snapToCardinal(payload.floatParam());
                    next = cur.withRotationLock(nowLocked, yaw);
                    toast = nowLocked
                            ? ("§a[LOCAL] Visual Angle Locked (" + Math.round(yaw) + "°)")
                            : "§e[LOCAL] Visual Angle Unlocked";
                    sound = SoundEvents.UI_BUTTON_CLICK.value();
                }
            }
            case RELEASE_GRID_SNAP -> {
                if (cur.gridSnapped()) {
                    next = cur.withGridSnap(false, cur.snapX(), cur.snapY(), cur.snapZ(), cur.lockedYaw());
                    sound = null;
                }
            }
            case ROTATE_OR_VARIANT -> {
                if (cur.isMob()) {
                    EntityType<?> type = cur.resolveEntityType();
                    if (com.darkhunter.voxelshift.morph.MobVariantRegistry.hasVariants(type)) {
                        int raw = payload.blockStateId();
                        int step = raw == 99 ? 99 : (raw < 0 ? -1 : 1);
                        next = com.darkhunter.voxelshift.morph.MobVariantRegistry.stepVariant(cur, mc.level, step);
                        String vLabel = com.darkhunter.voxelshift.morph.MobVariantRegistry.describeVariant(
                                type, next.variantIndex(), next.specialToggle(), mc.level);
                        toast = "§d[LOCAL] " + type.getDescription().getString() + ": §f" + vLabel;
                        sound = type == EntityTypes.PUFFERFISH
                                ? (next.variantIndex() > 0 ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT)
                                : SoundEvents.AMETHYST_BLOCK_CHIME;
                    } else {
                        toast = "§7[LOCAL] This creature has no alternate variants";
                        sound = SoundEvents.UI_BUTTON_CLICK.value();
                    }
                } else if (cur.mode() == MorphMode.SWARM) {
                    if (!cur.specialToggle()) {
                        next = cur.withVariantAndToggle(SwarmForm.BOAT.id, true);
                        toast = "§e[LOCAL] " + SwarmForm.BOAT.icon + " Manual: " + SwarmForm.BOAT.displayName;
                    } else {
                        int n = cur.variantIndex() + 1;
                        if (n >= SwarmForm.values().length) {
                            SwarmForm auto = SwarmAdaptationEngine.detectEnvironmentForm(player);
                            next = cur.withVariantAndToggle(auto.id, false);
                            toast = "§a[LOCAL] ✨ Swarm Auto-Adapt: ON";
                        } else {
                            SwarmForm nf = SwarmForm.byId(n);
                            next = cur.withVariantAndToggle(nf.id, true);
                            toast = "§e[LOCAL] " + nf.icon + " Manual: " + nf.displayName;
                        }
                    }
                    sound = SoundEvents.AMETHYST_BLOCK_CHIME;
                } else if (cur.isBlock() || cur.mode() == MorphMode.CUBE) {
                    float newYaw = MorphData.wrapYaw(MorphManager.snapToCardinal(cur.lockedYaw()) + 90.0F);
                    BlockState rot = cur.blockState();
                    try { rot = rot.rotate(Rotation.CLOCKWISE_90); } catch (Throwable ignored) {}
                    next = new MorphData(cur.mode(), rot, null, true, newYaw, false,
                            cur.snapX(), cur.snapY(), cur.snapZ(), 0, false, 0, 0,
                            cur.transitionEpoch(), "", "", cur.morphScale());
                    toast = "§e[LOCAL] Rotated: " + Math.round(newYaw) + "°";
                    sound = SoundEvents.WOOD_PLACE;
                }
            }
            case PRIMARY_SKILL, RELEASE_CHARGED_SKILL -> {
                if (cur.isHuman()) {
                    applyLocalAction(MorphActionPayload.simple(MorphActionPayload.Action.SET_SWARM));
                    return;
                }
                if (cur.isMob()) {
                    EntityType<?> t = cur.resolveEntityType();
                    MobProfile p = MobProfileRegistry.get(t, mc.level);
                    if (t == EntityTypes.PUFFERFISH) {
                        next = cur.withVariant(2).withCooldowns(p.primaryCooldownTicks, cur.secondaryCooldownTicks());
                        sound = SoundEvents.PUFFER_FISH_BLOW_UP;
                    } else {
                        next = cur.withCooldowns(Math.max(15, p.primaryCooldownTicks), cur.secondaryCooldownTicks());
                        sound = SoundEvents.AMETHYST_BLOCK_CHIME;
                    }
                    if (mc.level != null) {
                        for (int i = 0; i < 8; i++) {
                            mc.level.addParticle(ParticleTypes.END_ROD,
                                    player.getX() + (RNG.nextDouble() - 0.5),
                                    player.getY() + 0.8 + RNG.nextDouble() * 0.5,
                                    player.getZ() + (RNG.nextDouble() - 0.5), 0, 0.05, 0);
                        }
                    }
                    toast = "§b[LOCAL FX] " + p.primarySkillName;
                } else if (cur.isBlock()) {
                    var info = LivingBlockEngine.describeSkill(cur.blockState());
                    next = cur.withCooldowns(info.cooldownTicks(), cur.secondaryCooldownTicks());
                    sound = SoundEvents.AMETHYST_BLOCK_CHIME;
                    toast = "§b[LOCAL FX] " + info.name();
                }
            }
            case SECONDARY_SKILL -> {
                if (cur.isMob() && cur.resolveEntityType() == EntityTypes.PUFFERFISH) {
                    int nv = (Math.floorMod(cur.variantIndex(), 3) + 1) % 3;
                    next = cur.withVariantAndToggle(nv, nv > 0);
                    sound = nv > 0 ? SoundEvents.PUFFER_FISH_BLOW_UP : SoundEvents.PUFFER_FISH_BLOW_OUT;
                    toast = "§e[LOCAL] Pufferfish Puff: " + nv;
                } else if (cur.mode() == MorphMode.SWARM) {
                    next = cur.withCooldowns(cur.primaryCooldownTicks(), SwarmAdaptationEngine.SHATTER_ANIM_TICKS);
                    sound = SoundEvents.AMETHYST_CLUSTER_BREAK;
                    toast = "§e[LOCAL] ✦ Voxel Shatter Burst!";
                } else if (cur.isMob()) {
                    next = cur.withSpecialToggle(!cur.specialToggle());
                    sound = SoundEvents.UI_BUTTON_CLICK.value();
                    toast = "§b[LOCAL FX] Secondary Toggle";
                }
            }
            case TAUNT_VOICE -> {
                sound = SoundEvents.AMETHYST_BLOCK_CHIME;
                toast = "§d[LOCAL] ♪ Voice / Taunt";
            }
            case RANDOM_MORPH -> {
                List<EntityType<?>> mobs = MobProfileRegistry.getAllMorphableCreatures();
                if (!mobs.isEmpty()) {
                    EntityType<?> pick = mobs.get(RNG.nextInt(mobs.size()));
                    applyLocalAction(MorphActionPayload.morphMob(BuiltInRegistries.ENTITY_TYPE.getKey(pick)));
                    return;
                }
            }
            case RANDOM_CHIMERA -> {
                if (mc.level != null) {
                    ChimeraSpec ch = MorphChaosManager.generateRandomChimera(mc.level.getRandom());
                    applyLocalAction(MorphActionPayload.morphChimera(ch, cur.morphScale()));
                    return;
                }
            }
            case TOGGLE_CHAOS -> {
                toast = "§7[LOCAL] Chaos Timer requires VoxelShift on the server!";
                sound = SoundEvents.UI_BUTTON_CLICK.value();
            }
            case SPAWN_DECOY -> {
                if (mc.level != null) {
                    for (int i = 0; i < 12; i++) {
                        mc.level.addParticle(ParticleTypes.POOF,
                                player.getX() + (RNG.nextDouble() - 0.5),
                                player.getY() + 0.8,
                                player.getZ() + (RNG.nextDouble() - 0.5), 0, 0.04, 0);
                    }
                }
                toast = "§b[LOCAL FX] 👻 Decoy smoke! (Full Decoy needs server mod)";
                sound = SoundEvents.ILLUSIONER_MIRROR_MOVE;
            }
            case FLIP_PREVIOUS -> {
                if (previousLocalForm != null && !previousLocalForm.sameFormAs(cur)) {
                    next = new MorphData(
                            previousLocalForm.mode(), previousLocalForm.blockState(), previousLocalForm.entityTypeId(),
                            previousLocalForm.rotationLocked(), previousLocalForm.lockedYaw(),
                            false, 0, 0, 0, previousLocalForm.variantIndex(), previousLocalForm.specialToggle(),
                            0, 0, cur.transitionEpoch() + 1, previousLocalForm.packId(), previousLocalForm.playerName(),
                            previousLocalForm.morphScale(), previousLocalForm.chimeraSpec(), 0, 0, 0);
                    toast = "§b[LOCAL] ↩ Flipped to previous form!";
                } else {
                    toast = "§7[LOCAL] No previous form yet!";
                    sound = SoundEvents.UI_BUTTON_CLICK.value();
                }
            }
            case EVOLVE_NEXT -> {
                toast = "§7[LOCAL] DNA Evolution requires VoxelShift on the server!";
                sound = SoundEvents.UI_BUTTON_CLICK.value();
            }
            case ACTIVATE_OVERDRIVE -> {
                toast = "§7[LOCAL] Morph Overdrive requires VoxelShift on the server!";
                sound = SoundEvents.UI_BUTTON_CLICK.value();
            }
            case CHAMELEON_CAMO -> {
                if (mc.level != null) {
                    BlockState under = mc.level.getBlockState(player.blockPosition().below());
                    if (!under.isAir()) {
                        applyLocalAction(MorphActionPayload.morphBlock(under, player.getYRot()));
                        return;
                    }
                }
                toast = "§7[LOCAL] No terrain block beneath feet!";
                sound = SoundEvents.UI_BUTTON_CLICK.value();
            }
            case ECHO_TOGGLE -> {
                toast = "§7[LOCAL] Morph Echo Replay requires VoxelShift on the server!";
                sound = SoundEvents.UI_BUTTON_CLICK.value();
            }
            case SET_BRUSH_DISGUISE -> {
                EntityDisguiseData d = EntityDisguiseData.decodeWire(payload.stringParam());
                setLocalBrushPreset(d);
                toast = "§b[LOCAL] 🎭 Disguise Ready: §f" + d.describe();
                sound = SoundEvents.AMETHYST_BLOCK_CHIME;
            }
            default -> {}
        }

        if (next != null) {
            if (!cur.sameFormAs(next)) {
                previousLocalForm = cur;
            }
            MorphManager.setClientState(player.getUUID(), next);
            VoxelSwarmAnimator.getOrUpdate(player.getUUID(), next);
            LocalPeerSync.broadcastLocalState(player.getUUID(), next, true);
        }
        if (toast != null) {
            player.sendOverlayMessage(Component.literal(toast));
        }
        if (sound != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.65F));
        }
    }
}
