package com.darkhunter.voxelshift.client;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.gui.ChimeraLabScreen;
import com.darkhunter.voxelshift.client.gui.EmoteWheelScreen;
import com.darkhunter.voxelshift.client.gui.MorphCatalogScreen;
import com.darkhunter.voxelshift.client.gui.MorphHudOverlay;
import com.darkhunter.voxelshift.client.gui.MorphRadialScreen;
import com.darkhunter.voxelshift.client.gui.ToolWheelScreen;
import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.network.LocalPeerSync;
import com.darkhunter.voxelshift.client.render.BlockVoxelSampler;
import com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler;
import com.darkhunter.voxelshift.client.render.MobVoxelSampler;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder;
import com.darkhunter.voxelshift.client.render.SkinVoxelSampler;
import com.darkhunter.voxelshift.client.render.VoxelSwarmAnimator;
import com.darkhunter.voxelshift.client.render.VoxelTransferEffectRenderer;
import com.darkhunter.voxelshift.client.vision.CreatureVisionManager;
import com.darkhunter.voxelshift.client.vision.CreatureVisionOverlay;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.item.VoxelShiftItems;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.EntityTargetHelper;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.network.EntityDisguiseSyncPayload;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import com.darkhunter.voxelshift.network.MorphSyncPayload;
import com.darkhunter.voxelshift.network.VoxelTransferEffectPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class VoxelShiftClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(VoxelShiftMod.id("controls"));

    public static KeyMapping keyPrimarySkill;
    public static KeyMapping keySecondarySkill;
    public static KeyMapping keyRotateBlock;
    public static KeyMapping keyLockBlock;
    public static KeyMapping keyQuickMorph;
    public static KeyMapping keyAbsorbTarget;
    public static KeyMapping keyOpenMenu;
    public static KeyMapping keyRadialWheel;
    public static KeyMapping keyTauntVoice;
    public static KeyMapping keyEmoteWheel;
    public static KeyMapping keyToggleHud;

    public static KeyMapping keyToolWheel;
    public static KeyMapping keyQuickSwap;
    public static KeyMapping keyQuickPossess;
    public static KeyMapping keyQuickRide;
    public static KeyMapping keyKeyGuide;

    private boolean sentUnlockOnJump = false;
    private int airJumpHoldTicks = 0;

    private static int skillChargeTicks = 0;
    private static boolean chargingSkill = false;

    public static boolean isChargingSkill() {
        return chargingSkill && skillChargeTicks > 0;
    }

    public static float getChargeProgress() {
        return Mth.clamp(skillChargeTicks / 20.0F, 0.0F, 1.0F);
    }

    public static int getChargeTicks() {
        return skillChargeTicks;
    }

    @Override
    public void onInitializeClient() {
        keyPrimarySkill = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.primary_skill", GLFW.GLFW_KEY_Z, CATEGORY));
        keySecondarySkill = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.secondary_skill", GLFW.GLFW_KEY_X, CATEGORY));
        keyRotateBlock = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.rotate_block", GLFW.GLFW_KEY_C, CATEGORY));
        keyLockBlock = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.lock_rotation", GLFW.GLFW_KEY_V, CATEGORY));
        keyQuickMorph = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.quick_morph", GLFW.GLFW_KEY_B, CATEGORY));
        keyAbsorbTarget = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.absorb_target", GLFW.GLFW_KEY_N, CATEGORY));
        keyOpenMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.open_menu", GLFW.GLFW_KEY_M, CATEGORY));
        keyRadialWheel = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.radial_wheel", GLFW.GLFW_KEY_COMMA, CATEGORY));
        keyTauntVoice = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.taunt_voice", GLFW.GLFW_KEY_PERIOD, CATEGORY));
        keyEmoteWheel = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.emote_wheel", GLFW.GLFW_KEY_SLASH, CATEGORY));
        keyToggleHud = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.toggle_hud", GLFW.GLFW_KEY_RIGHT_ALT, CATEGORY));
        keyToolWheel = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.tool_wheel", GLFW.GLFW_KEY_G, CATEGORY));
        keyQuickSwap = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.quick_swap", GLFW.GLFW_KEY_H, CATEGORY));
        keyQuickPossess = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.quick_possess", GLFW.GLFW_KEY_J, CATEGORY));
        keyQuickRide = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.quick_ride", GLFW.GLFW_KEY_K, CATEGORY));
        keyKeyGuide = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.voxelshift.key_guide", GLFW.GLFW_KEY_U, CATEGORY));

        ClientPlayNetworking.registerGlobalReceiver(MorphSyncPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> {
                MorphManager.setClientState(payload.playerUuid(), payload.data());
                VoxelSwarmAnimator.getOrUpdate(payload.playerUuid(), payload.data());
                if (context.client().level != null) {
                    Entity entity = context.client().level.getPlayerByUUID(payload.playerUuid());
                    if (entity != null) {
                        entity.refreshDimensions();
                    }

                    if (context.client().player != null && payload.playerUuid().equals(context.client().player.getUUID())) {
                        Player lp = context.client().player;
                        if (!lp.isCreative() && !lp.isSpectator()) {
                            boolean canFly = MorphPackRegistry.hasEffectiveTrait(payload.data(), MobProfile.Trait.CAN_FLY);
                            if (canFly) {
                                EntityType<?> flySrc = payload.data().isChimera() && payload.data().resolveChimera() != null && payload.data().resolveChimera().resolveWings() != null
                                        ? payload.data().resolveChimera().resolveWings()
                                        : payload.data().resolveEntityType();
                                lp.getAbilities().mayfly = true;
                                lp.getAbilities().setFlyingSpeed(MorphManager.resolveFlightSpeed(flySrc));
                            }
                        }
                    }
                }
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(EntityDisguiseSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    EntityDisguiseManager.setClientDisguise(payload.entityUuid(), payload.disguise());
                    if (context.client().level != null) {
                        for (Entity ent : context.client().level.entitiesForRendering()) {
                            if (ent != null && payload.entityUuid().equals(ent.getUUID())) {
                                ent.refreshDimensions();
                                break;
                            }
                        }
                    }
                }));

        ClientPlayNetworking.registerGlobalReceiver(VoxelTransferEffectPayload.TYPE, (payload, context) ->
                context.client().execute(() -> VoxelTransferEffectRenderer.onPayload(payload)));

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (world.isClientSide() && hand == InteractionHand.MAIN_HAND) {
                ItemStack held = player.getItemInHand(hand);
                Minecraft mc = Minecraft.getInstance();
                if (held.is(VoxelShiftItems.DISGUISE_BRUSH) && !player.isShiftKeyDown() && mc.player == player) {
                    LivingEntity hitMob = EntityTargetHelper.findLookTarget(player, EntityTargetHelper.DEFAULT_TOOL_RANGE, false);
                    if (hitMob == null) {
                        if (mc.gui != null) mc.gui.setScreen(MorphCatalogScreen.forDisguiseBrush());
                        return InteractionResult.SUCCESS;
                    }
                }
            }
            return InteractionResult.PASS;
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            LivingEntity target = EntityTargetHelper.unwrapLiving(entity);
            if (world.isClientSide() && hand == InteractionHand.MAIN_HAND && ClientMorphBridge.isLocalMode()
                    && target != null) {
                ItemStack held = player.getItemInHand(hand);
                if (held.is(VoxelShiftItems.POLYMORPH_WAND)) {
                    ClientMorphBridge.performLocalSkinSwap(target);
                    return InteractionResult.SUCCESS;
                }
                if (held.is(VoxelShiftItems.DISGUISE_BRUSH) && !(target instanceof Player)) {
                    if (player.isShiftKeyDown()) {
                        EntityDisguiseManager.setClientDisguise(target.getUUID(), EntityDisguiseData.NONE);
                        player.sendOverlayMessage(Component.literal("§7[LOCAL] 🎭 Cleared disguise on " + target.getName().getString()));
                    } else {
                        EntityDisguiseData preset = ClientMorphBridge.getLocalBrushPreset();
                        if (!preset.isActive()) {
                            preset = EntityDisguiseData.fromPlayerMorph(MorphManager.getClient(player.getUUID()), player.getGameProfile().name());
                        }
                        EntityDisguiseManager.setClientDisguise(target.getUUID(), preset);
                        player.sendOverlayMessage(Component.literal("§b[LOCAL] 🎭 Disguised " + target.getName().getString() + " → " + preset.describe()));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ClientMorphBridge.resetSessionFlags();
            LocalPeerSync.startForCurrentServer(client);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            LocalPeerSync.stop();
            ClientMorphBridge.resetSessionFlags();
            CreatureVisionManager.onDisconnect();
            MorphManager.clearClientStates();
            EntityDisguiseManager.clearClientDisguises();
            EntityDisguiseRenderHandler.clearCache();
            VoxelSwarmAnimator.clearAll();
            VoxelTransferEffectRenderer.clearAll();
            MorphEntityRenderHandler.clearCache();
            PlayerDisguiseSkinCache.clearCache();
            SkinImprintTextureBuilder.clearCache();
            SkinVoxelSampler.clearCache();
            BlockVoxelSampler.clearCache();
            MobVoxelSampler.clearCache();
        });

        HudElementRegistry.addFirst(VoxelShiftMod.id("creature_vision"), CreatureVisionOverlay::render);
        HudElementRegistry.addLast(VoxelShiftMod.id("morph_hud"), MorphHudOverlay::render);
        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);

        if ("1".equals(System.getenv("VOXELSHIFT_AUTOTEST"))) {
            com.darkhunter.voxelshift.client.test.VoxelShiftAutoTester.register();
        }
    }

    private void onClientTick(Minecraft client) {
        CreatureVisionManager.tickPostEffect(client);
        ClientMorphBridge.tickLocalMode(client);
        if (client.player == null || client.level == null) return;

        MorphData cur = MorphManager.getClient(client.player.getUUID());
        boolean localOnly = ClientMorphBridge.isLocalMode();

        if (!localOnly && cur.mode() == MorphMode.SWARM) {
            SwarmAdaptationEngine.tickClientPhysics(client.player, cur);
        } else if (!localOnly && cur.hasGameplayMob()) {
            com.darkhunter.voxelshift.morph.MobTraitEngine.tickClientMovement(client.player, cur);
        }

        if (!localOnly && cur.gridSnapped() && (cur.isBlock() || cur.mode() == MorphMode.CUBE || cur.isSilverfishBurrowed())) {
            if (client.options.keyJump.isDown()) {
                if (!sentUnlockOnJump) {
                    sentUnlockOnJump = true;
                    ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.RELEASE_GRID_SNAP));
                }
            } else {
                sentUnlockOnJump = false;
                client.player.setDeltaMovement(0, 0, 0);
                client.player.setPos(cur.snapX(), cur.snapY(), cur.snapZ());
            }
        } else {
            sentUnlockOnJump = false;
        }

        if (!localOnly && MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.CAN_FLY)) {
            if (!client.player.isCreative() && !client.player.isSpectator()) {
                EntityType<?> flySrc = cur.hasPossessedHost()
                        ? cur.resolvePossessedHostType()
                        : (cur.isChimera() && cur.resolveChimera() != null && cur.resolveChimera().resolveWings() != null
                        ? cur.resolveChimera().resolveWings()
                        : cur.resolveEntityType());
                client.player.getAbilities().mayfly = true;
                client.player.getAbilities().setFlyingSpeed(MorphManager.resolveFlightSpeed(flySrc));
            }
            if (!client.player.onGround() && !client.player.isInWater() && !client.player.getAbilities().flying
                    && client.options.keyJump.isDown()) {
                airJumpHoldTicks++;
                if (airJumpHoldTicks >= 4) {
                    client.player.getAbilities().flying = true;
                    client.player.onUpdateAbilities();
                    airJumpHoldTicks = 0;
                }
            } else {
                airJumpHoldTicks = 0;
            }
        } else {
            airJumpHoldTicks = 0;
        }

        while (keyOpenMenu.consumeClick()) {
            if (client.gui != null) {
                client.gui.setScreen(client.player.isShiftKeyDown() ? new ChimeraLabScreen() : new MorphCatalogScreen());
            }
        }

        while (keyRadialWheel.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.RANDOM_CHIMERA));
            } else if (client.gui != null) {
                client.gui.setScreen(new MorphRadialScreen());
            }
        }

        while (keyQuickMorph.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                handleQuickMorph(client);
            } else {
                handleToggleCreatureVision(client);
            }
        }

        while (keyAbsorbTarget.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.FLIP_PREVIOUS));
            } else {
                handleAbsorbTarget(client);
            }
        }

        while (keyLockBlock.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.withYaw(
                        MorphActionPayload.Action.TOGGLE_ROTATION_LOCK, client.player.getYRot()));
            } else {
                ClientMorphBridge.sendAction(MorphActionPayload.withYaw(
                        MorphActionPayload.Action.TOGGLE_GRID_SNAP, client.player.getYRot()));
            }
        }

        while (keyRotateBlock.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.EVOLVE_NEXT));
            } else {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.ROTATE_OR_VARIANT));
            }
        }

        boolean isChargeable = cur.hasGameplayMob()
                && MorphPackRegistry.hasEffectiveTrait(cur, MobProfile.Trait.CHARGED_WEAPON_SKILL);
        boolean noScreenOpen = client.gui == null || client.gui.screen() == null;
        if (noScreenOpen && client.player.isShiftKeyDown() && keyPrimarySkill.consumeClick()) {
            chargingSkill = false;
            skillChargeTicks = 0;
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.ACTIVATE_OVERDRIVE));
        } else if (isChargeable) {
            if (noScreenOpen && keyPrimarySkill.isDown() && cur.primaryCooldownTicks() <= 0) {
                while (keyPrimarySkill.consumeClick()) {

                }
                chargingSkill = true;
                skillChargeTicks = Math.min(25, skillChargeTicks + 1);
                if (skillChargeTicks == 1) {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CROSSBOW_LOADING_START.value(), 1.15F, 0.45F));
                } else if (skillChargeTicks == 20) {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.55F, 0.40F));
                }
            } else if (chargingSkill) {
                float power = Mth.clamp(skillChargeTicks / 20.0F, 0.25F, 1.0F);
                chargingSkill = false;
                skillChargeTicks = 0;
                ClientMorphBridge.sendAction(MorphActionPayload.releaseCharge(power));
            } else {
                while (keyPrimarySkill.consumeClick()) {
                    ClientMorphBridge.sendAction(MorphActionPayload.releaseCharge(0.35F));
                }
            }
        } else {
            chargingSkill = false;
            skillChargeTicks = 0;
            while (keyPrimarySkill.consumeClick()) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.PRIMARY_SKILL));
            }
        }

        while (keySecondarySkill.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.carryOrThrow(0));
            } else {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.SECONDARY_SKILL));
            }
        }

        while (keyTauntVoice.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.SPAWN_DECOY));
            } else {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.TAUNT_VOICE));
            }
        }

        while (keyEmoteWheel.consumeClick()) {
            if (client.player.isShiftKeyDown()) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.ECHO_TOGGLE));
            } else if (client.gui != null) {
                client.gui.setScreen(new EmoteWheelScreen());
            }
        }

        while (keyToggleHud.consumeClick()) {
            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            cfg.showMorphHud = !cfg.showMorphHud;
            VoxelShiftConfig.save();
            client.player.sendOverlayMessage(Component.literal(
                    cfg.showMorphHud ? "§a✦ Morph HUD: Visible" : "§7✦ Morph HUD: Hidden §8([R-Alt] to show)"));
        }

        while (keyToolWheel.consumeClick()) {
            if (client.gui != null) {
                client.gui.setScreen(client.player.isShiftKeyDown()
                        ? MorphCatalogScreen.forDisguiseBrush()
                        : new ToolWheelScreen());
            }
        }
        while (keyQuickSwap.consumeClick()) {
            ClientMorphBridge.triggerToolAction(
                    client.player.isShiftKeyDown()
                            ? MorphActionPayload.Action.TOOL_BODY_SWAP
                            : MorphActionPayload.Action.TOOL_SHAPE_SWAP,
                    "");
        }
        while (keyQuickPossess.consumeClick()) {
            ClientMorphBridge.triggerToolAction(
                    client.player.isShiftKeyDown()
                            ? MorphActionPayload.Action.TOOL_DISGUISE_MOB
                            : MorphActionPayload.Action.TOOL_POSSESS_OR_EJECT,
                    "");
        }
        while (keyQuickRide.consumeClick()) {
            ClientMorphBridge.triggerToolAction(
                    client.player.isShiftKeyDown()
                            ? MorphActionPayload.Action.TOOL_FUSE_MOB
                            : MorphActionPayload.Action.TOOL_UNIVERSAL_RIDE,
                    "");
        }
        while (keyKeyGuide.consumeClick()) {
            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            cfg.keyHintsMode = (cfg.keyHintsMode + 1) % 3;
            if (!cfg.showMorphHud && cfg.keyHintsMode > 0) {
                cfg.showMorphHud = true;
            }
            VoxelShiftConfig.save();
            String msg = switch (cfg.keyHintsMode) {
                case 2 -> "§b⌨ Keybind Guide: §fFULL ON-SCREEN §7([U] to hide)";
                case 1 -> "§a⌨ Keybind Guide: §fCOMPACT LIVE §7([U] for full list)";
                default -> "§7⌨ Keybind Guide: §8HIDDEN §7([U] to show)";
            };
            client.player.sendOverlayMessage(Component.literal(msg));
        }
    }

    private void handleToggleCreatureVision(Minecraft client) {
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        cfg.enableCreatureVision = !cfg.enableCreatureVision;
        VoxelShiftConfig.save();
        CreatureVisionManager.tickPostEffect(client);

        MorphData current = MorphManager.getClient(client.player.getUUID());
        CreatureVisionManager.VisionKind kind = CreatureVisionManager.resolveVision(current);
        client.getSoundManager().play(SimpleSoundInstance.forUI(
                SoundEvents.UI_BUTTON_CLICK.value(), cfg.enableCreatureVision ? 1.35F : 0.85F, 0.55F));

        if (!cfg.enableCreatureVision) {
            client.player.sendOverlayMessage(Component.literal("§7👁 Creature Vision: OFF §8([B] to enable)"));
        } else if (kind != CreatureVisionManager.VisionKind.NONE) {
            client.player.sendOverlayMessage(Component.literal("§b👁 Creature Vision: §aON §7(" + kind.displayName + ")"));
        } else {
            client.player.sendOverlayMessage(Component.literal("§b👁 Creature Vision: §aON §7(morph into a creature to experience its sight!)"));
        }
    }

    private void handleQuickMorph(Minecraft client) {
        MorphData current = MorphManager.getClient(client.player.getUUID());
        ItemStack held = client.player.getMainHandItem();

        if (!held.isEmpty() && held.getItem() instanceof BlockItem blockItem) {
            BlockState heldState = blockItem.getBlock().defaultBlockState();
            if (!current.isBlock() || current.blockState().getBlock() != blockItem.getBlock()) {
                ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(heldState, client.player.getYRot()));
                return;
            }
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
            return;
        }

        EntityType<?> eggType = resolveSpawnEggEntityType(held);
        if (eggType != null && eggType != EntityTypes.PLAYER) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(eggType);
            if (!current.isMob() || !id.equals(current.entityTypeId())) {
                ClientMorphBridge.sendAction(MorphActionPayload.morphMob(id));
                return;
            }
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
            return;
        }

        if (!current.isHuman()) {
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
            return;
        }

        tryAbsorbLookTarget(client);
    }

    private static EntityType<?> resolveSpawnEggEntityType(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (stack.getItem() instanceof SpawnEggItem) {
            EntityType<?> t = SpawnEggItem.getType(stack);
            if (t != null) return t;
        }

        try {
            var ed = stack.get(net.minecraft.core.component.DataComponents.ENTITY_DATA);
            if (ed != null && ed.type() instanceof EntityType<?> t) {
                return t;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void handleAbsorbTarget(Minecraft client) {
        if (tryAbsorbLookTarget(client)) return;

        ItemStack held = client.player.getMainHandItem();
        if (held.getItem() instanceof BlockItem blockItem) {
            ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(blockItem.getBlock().defaultBlockState(), client.player.getYRot()));
            return;
        }
        EntityType<?> eggType = resolveSpawnEggEntityType(held);
        if (eggType != null && eggType != EntityTypes.PLAYER) {
            ClientMorphBridge.sendAction(MorphActionPayload.morphMob(BuiltInRegistries.ENTITY_TYPE.getKey(eggType)));
            return;
        }
        client.player.sendOverlayMessage(Component.literal("§7Look at any Block, Creature, or Player to absorb!"));
    }

    private boolean tryAbsorbLookTarget(Minecraft client) {
        if (client.player == null || client.level == null) return false;
        Vec3 eye = client.player.getEyePosition(1.0F);
        Vec3 look = client.player.getViewVector(1.0F);

        LivingEntity targetEnt = EntityTargetHelper.findLookTarget(client.player, EntityTargetHelper.DEFAULT_TOOL_RANGE, true);
        if (targetEnt != null) {
            if (targetEnt instanceof Player other) {
                MorphData od = MorphManager.getClient(other.getUUID());
                if (od.isBlock()) {
                    ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(od.blockState(), client.player.getYRot()));
                    return true;
                } else if (od.isChimera() && od.resolveChimera() != null) {
                    ClientMorphBridge.sendAction(MorphActionPayload.morphChimera(od.resolveChimera(), od.morphScale()));
                    return true;
                } else if (od.isPack()) {
                    ClientMorphBridge.sendAction(MorphActionPayload.morphPack(od.packId()));
                    return true;
                } else if (od.isMob()) {
                    ClientMorphBridge.sendAction(MorphActionPayload.morphMob(od.entityTypeId()));
                    return true;
                } else if (od.isPlayerDisguise()) {
                    ClientMorphBridge.sendAction(MorphActionPayload.morphPlayer(od.playerName()));
                    return true;
                } else {
                    ClientMorphBridge.sendAction(MorphActionPayload.morphPlayer(other.getScoreboardName()));
                    return true;
                }
            } else if (targetEnt.getType() != EntityTypes.PLAYER) {

                EntityDisguiseData dis = EntityDisguiseManager.getClient(targetEnt.getUUID());
                if (dis != null && dis.isActive() && dis.kind() != EntityDisguiseData.Kind.SKIN_IMPRINT) {
                    switch (dis.kind()) {
                        case CHIMERA -> {
                            if (dis.resolveChimera() != null) {
                                ClientMorphBridge.sendAction(MorphActionPayload.morphChimera(dis.resolveChimera(), dis.scale()));
                                return true;
                            }
                        }
                        case BLOCK -> {
                            ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(dis.blockState(), client.player.getYRot()));
                            return true;
                        }
                        case PLAYER -> {
                            ClientMorphBridge.sendAction(MorphActionPayload.morphPlayer(dis.playerName()));
                            return true;
                        }
                        case MOB -> {
                            if (dis.entityTypeId() != null) {
                                ClientMorphBridge.sendAction(MorphActionPayload.morphMob(dis.entityTypeId()));
                                return true;
                            }
                        }
                        default -> {}
                    }
                }
                com.darkhunter.voxelshift.morph.ModCompatEngine.recordObservedMobEquipment(targetEnt);
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(targetEnt.getType());
                int worldVariant = com.darkhunter.voxelshift.morph.MobVariantRegistry.extractVariantIndex(targetEnt);
                ClientMorphBridge.sendAction(MorphActionPayload.morphMob(id, worldVariant));
                return true;
            }
        }

        Vec3 blockEnd = eye.add(look.scale(16.0));
        BlockHitResult blockHit = client.level.clip(new ClipContext(
                eye, blockEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            BlockState state = client.level.getBlockState(blockHit.getBlockPos());
            if (!state.isAir()) {
                ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(state, client.player.getYRot()));
                return true;
            }
        }
        return false;
    }
}
