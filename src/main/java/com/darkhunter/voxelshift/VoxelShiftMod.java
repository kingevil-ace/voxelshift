package com.darkhunter.voxelshift;

import com.darkhunter.voxelshift.command.VoxelShiftCommands;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.AdaptiveInstinctManager;
import com.darkhunter.voxelshift.morph.CompanionManager;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseHolder;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.EntityTargetHelper;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MobSkillExecutor;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphDecoyManager;
import com.darkhunter.voxelshift.morph.MorphEchoManager;
import com.darkhunter.voxelshift.morph.MorphHabitatEngine;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMasteryManager;
import com.darkhunter.voxelshift.morph.MorphOverdriveManager;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.morph.MorphTrialManager;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.PropHuntManager;
import com.darkhunter.voxelshift.morph.SpeciesDietManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import com.darkhunter.voxelshift.network.EntityDisguiseSyncPayload;
import com.darkhunter.voxelshift.network.MorphSyncPayload;
import com.darkhunter.voxelshift.network.VoxelShiftNetworking;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.AABB;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class VoxelShiftMod implements ModInitializer {
    public static final String MOD_ID = "voxelshift";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        VoxelShiftPlatform.initCommon(
                () -> FabricLoader.getInstance().getConfigDir(),
                VoxelShiftNetworking::sendToClient,
                PlayerLookup::tracking
        );
        VoxelShiftConfig.load();
        MorphPresetManager.load();
        MorphMasteryManager.load();
        com.darkhunter.voxelshift.morph.ModCompatEngine.loadOptionalOverrides();
        MobProfileRegistry.init();
        MorphPackRegistry.init();
        VoxelShiftNetworking.registerPayloads();
        VoxelShiftNetworking.registerServerReceivers();

        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof net.minecraft.world.entity.projectile.Projectile proj
                    && proj.getOwner() instanceof ServerPlayer shooter) {
                MobSkillExecutor.onPlayerAnyProjectileSpawned(shooter, proj);
            }
            if (entity instanceof LivingEntity lv && !(lv instanceof ServerPlayer) && lv instanceof EntityDisguiseHolder holder) {
                EntityDisguiseData saved = holder.voxelshift$getSavedDisguise();
                if (saved != null && saved.isActive()) {
                    EntityDisguiseManager.restoreFromNbt(lv, saved);
                }
            }
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() || entity == null || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;

            MorphData selfData = MorphManager.get(sp.getUUID(), false);
            var heldTool = sp.getMainHandItem();
            if (selfData.isHuman() && MorphPackRegistry.isHumanForbiddenMount(entity)) {
                return InteractionResult.FAIL;
            }

            if (MorphInteractionManager.isCarrying(sp.getUUID())) {
                if (MorphInteractionManager.throwCarriedEntity(sp)) {
                    return InteractionResult.SUCCESS;
                }
            }

            LivingEntity unwrappedTarget = EntityTargetHelper.unwrapLiving(entity);
            if (sp.isShiftKeyDown() && sp.getMainHandItem().isEmpty()
                    && unwrappedTarget != null && MorphInteractionManager.canCarryEntities(selfData)) {
                if (MorphInteractionManager.tryPickupEntity(sp, unwrappedTarget)) {
                    return InteractionResult.SUCCESS;
                }
            }

            if (!sp.isShiftKeyDown() && entity instanceof ServerPlayer targetPlayer) {
                if (com.darkhunter.voxelshift.morph.MorphTradingManager.tryHandBarterPiglin(sp, targetPlayer, heldTool)) {
                    return InteractionResult.SUCCESS;
                }
                if (com.darkhunter.voxelshift.morph.MorphTradingManager.tryOpenVillagerTrade(sp, targetPlayer)) {
                    return InteractionResult.SUCCESS;
                }
                if (MorphInteractionManager.tryInteractWithMorphedPlayer(sp, targetPlayer, heldTool)) {
                    return InteractionResult.SUCCESS;
                }
                if (MorphInteractionManager.tryApplySaddle(sp, targetPlayer, heldTool)) {
                    return InteractionResult.SUCCESS;
                }
                if (MorphInteractionManager.tryMountMorphedPlayer(sp, targetPlayer)) {
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide() && player instanceof ServerPlayer sp) {
                if (MorphInteractionManager.isCarrying(sp.getUUID())) {
                    MorphInteractionManager.throwCarriedEntity(sp);
                    return InteractionResult.SUCCESS;
                }
                if (PropHuntManager.getPhase() == PropHuntManager.Phase.HUNTING
                        && PropHuntManager.isSeeker(sp.getUUID())
                        && entity instanceof ServerPlayer hider
                        && PropHuntManager.isHider(hider.getUUID())) {
                    PropHuntManager.onHiderFound(sp.level().getServer(), hider, sp);
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            var held = player.getItemInHand(hand);
            if (!world.isClientSide() && player instanceof ServerPlayer sp) {
                if (hand == InteractionHand.MAIN_HAND && MorphInteractionManager.isCarrying(sp.getUUID())) {
                    MorphInteractionManager.throwCarriedEntity(sp);
                    return InteractionResultHolder.success(held);
                }
                if (MorphInteractionManager.tryBoostMountWithStick(sp, held)) {
                    return InteractionResultHolder.success(held);
                }
                if (hand == InteractionHand.MAIN_HAND && MorphInteractionManager.tryApplySaddle(sp, sp, held)) {
                    return InteractionResultHolder.success(held);
                }
                if (hand == InteractionHand.MAIN_HAND && sp.isShiftKeyDown()
                        && (held.isEmpty() || held.is(net.minecraft.world.item.Items.EMERALD))
                        && com.darkhunter.voxelshift.morph.MorphTradingManager.tryOpenVillagerTrade(sp, sp)) {
                    return InteractionResultHolder.success(held);
                }
                if (SpeciesDietManager.tryConsumeSpeciesTreat(sp, held)) {
                    return InteractionResultHolder.success(held);
                }
            }
            return InteractionResultHolder.pass(held);
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, env) ->
                VoxelShiftCommands.register(dispatcher, buildContext));

        AttackBlockCallback.EVENT.register((attacker, world, hand, pos, direction) -> {
            if (world.isClientSide() || !VoxelShiftConfig.get().enableBlockAttackRedirect) {
                return InteractionResult.PASS;
            }
            if (!(attacker instanceof ServerPlayer sp)) return InteractionResult.PASS;

            BlockPos adjacent = pos.relative(direction);
            AABB check = new AABB(adjacent).inflate(0.12);
            List<ServerPlayer> hidden = world.getEntitiesOfClass(ServerPlayer.class, check,
                    p -> p != sp && p.isAlive() && !p.isSpectator() && MorphManager.get(p.getUUID(), false).isBlock());
            if (!hidden.isEmpty()) {
                sp.attack(hidden.get(0));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity != null && !(entity instanceof ServerPlayer)) {
                EntityDisguiseManager.clearServerEntity(entity.getUUID(), world.getServer());
            }
        });

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (entity instanceof ServerPlayer sp) {
                if (PossessionManager.handlePossessedFatalDamage(sp, damageSource)) {
                    return false;
                }
                com.darkhunter.voxelshift.morph.BoundWeaponManager.stripAllBoundWeapons(sp);
            }
            return true;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (MorphDecoyManager.isDecoy(entity) || MorphEchoManager.isEcho(entity)) return;
            com.darkhunter.voxelshift.morph.ModCompatEngine.recordObservedMobEquipment(entity);
            ServerPlayer killer = null;
            if (damageSource.getEntity() instanceof ServerPlayer sp1) {
                killer = sp1;
            } else if (entity.getKillCredit() instanceof ServerPlayer sp2) {
                killer = sp2;
            }
            if (killer != null && entity.getType() != EntityType.PLAYER) {
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                MorphManager.unlockForPlayer(killer, "mob:" + id, entity.getType().getDescription().getString());
                MorphData killerMorph = MorphManager.get(killer.getUUID(), false);
                if (!killerMorph.isHuman()) {
                    int xp = entity.getMaxHealth() >= 100.0F ? 60 : 25;
                    MorphMasteryManager.awardXp(killer, killerMorph, xp);
                    MorphOverdriveManager.addCharge(killer, entity.getMaxHealth() >= 100.0F ? 60 : 28);
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                MorphManager.tickServerPlayer(player);
            }
            for (ServerLevel level : server.getAllLevels()) {
                MorphInteractionManager.tickThrownEntities(level);
                EntityDisguiseManager.tickDisguisedMobs(level);
            }
            MorphDecoyManager.tickDecoys(server);
            MorphEchoManager.tickPlaybacks(server);
            PropHuntManager.tick(server);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            server.execute(() -> {
                MorphData restored = MorphManager.get(player.getUUID(), false);
                if (!restored.isDefaultHuman()) {
                    MorphManager.applyAttributesAndFlight(player, MorphData.HUMAN, restored, false);
                    player.refreshDimensions();
                    CompanionManager.syncCompanionsForMorph(player, restored);
                }
                MorphManager.syncAllToJoiningPlayer(player);
                MorphManager.syncToTrackingAndSelf(player, restored);
                EntityDisguiseManager.syncAllToJoiningPlayer(player);
            });
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            handler.player.setNoGravity(false);
            if (!handler.player.getPassengers().isEmpty()) {
                handler.player.ejectPassengers();
            }
            MorphInteractionManager.dropCarried(handler.player);
            com.darkhunter.voxelshift.morph.BoundWeaponManager.stripAllBoundWeapons(handler.player);
            MorphInteractionManager.clearPlayer(handler.player.getUUID());
            com.darkhunter.voxelshift.morph.MorphTradingManager.clearPlayer(handler.player.getUUID());
            MorphDecoyManager.clearPlayer(handler.player.getUUID(), server);
            MorphChaosManager.clearPlayer(handler.player.getUUID());
            LivingBlockEngine.clearPlayer(handler.player.getUUID());
            AdaptiveInstinctManager.clearPlayer(handler.player.getUUID());
            PossessionManager.clearPlayer(handler.player);
            MorphOverdriveManager.clearPlayer(handler.player.getUUID());
            MorphEchoManager.clearPlayer(handler.player.getUUID());
            MorphHabitatEngine.clearPlayer(handler.player.getUUID());
            MorphTrialManager.clearPlayer(handler.player.getUUID());
            SwarmAdaptationEngine.clearPlayer(handler.player.getUUID());
            UniversalMountManager.clearPlayer(handler.player.getUUID());
            CompanionManager.despawnCompanions(handler.player.getUUID(), server);
            MorphManager.clearServerPlayer(handler.player.getUUID());
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, player) -> {
            if (trackedEntity instanceof ServerPlayer target) {
                MorphData data = MorphManager.get(target.getUUID(), false);
                if (!data.isDefaultHuman()) {
                    VoxelShiftNetworking.sendToClient(player, new MorphSyncPayload(target.getUUID(), data));
                }
            } else if (trackedEntity instanceof LivingEntity living) {
                EntityDisguiseData d = EntityDisguiseManager.getServer(living.getUUID());
                if ((d == null || !d.isActive()) && living instanceof EntityDisguiseHolder holder) {
                    d = holder.voxelshift$getSavedDisguise();
                }
                if (d != null && d.isActive()) {
                    EntityDisguiseManager.restoreFromNbt(living, d);
                    VoxelShiftNetworking.sendToClient(player, new EntityDisguiseSyncPayload(living.getUUID(), d));
                }
            }
        });

        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            MorphData prev = MorphManager.get(oldPlayer.getUUID(), false);
            if (!alive) {
                CompanionManager.despawnCompanions(oldPlayer.getUUID(), oldPlayer.level().getServer());
                PossessionManager.clearPlayer(oldPlayer);
                MorphOverdriveManager.clearPlayer(oldPlayer.getUUID());
                com.darkhunter.voxelshift.morph.MorphFactionEngine.clearPlayer(oldPlayer.getUUID());
                MorphManager.clearHealthMemory(oldPlayer.getUUID());
                MorphManager.setRawServerState(newPlayer.getUUID(), MorphData.HUMAN);
            } else if (!prev.isHuman()) {
                MorphManager.setRawServerState(newPlayer.getUUID(), prev);
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            MorphData cur = MorphManager.get(newPlayer.getUUID(), false);
            if (!cur.isHuman()) {
                MorphManager.applyAttributesAndFlight(newPlayer, MorphData.HUMAN, cur, false);
                newPlayer.refreshDimensions();
                CompanionManager.syncCompanionsForMorph(newPlayer, cur);
            }
            MorphManager.syncToTrackingAndSelf(newPlayer, cur);
        });

        LOGGER.info("VoxelShift 4.8.0 by DarkHunter initialized ({} creatures, {} rider packs, {} presets).",
                MobProfileRegistry.getAllMorphableCreatures().size(),
                MorphPackRegistry.getAll().size(),
                MorphPresetManager.getAll().size());
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
