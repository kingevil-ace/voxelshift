package com.darkhunter.voxelshift;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.command.VoxelShiftCommands;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.AdaptiveInstinctManager;
import com.darkhunter.voxelshift.morph.BoundWeaponManager;
import com.darkhunter.voxelshift.morph.CompanionManager;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseHolder;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.EntityTargetHelper;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MobSkillExecutor;
import com.darkhunter.voxelshift.morph.ModCompatEngine;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphDecoyManager;
import com.darkhunter.voxelshift.morph.MorphEchoManager;
import com.darkhunter.voxelshift.morph.MorphFactionEngine;
import com.darkhunter.voxelshift.morph.MorphHabitatEngine;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMasteryManager;
import com.darkhunter.voxelshift.morph.MorphOverdriveManager;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.morph.MorphTradingManager;
import com.darkhunter.voxelshift.morph.MorphTrialManager;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.PropHuntManager;
import com.darkhunter.voxelshift.morph.SpeciesDietManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import com.darkhunter.voxelshift.network.EntityDisguiseSyncPayload;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import com.darkhunter.voxelshift.network.MorphSyncPayload;
import com.darkhunter.voxelshift.network.VoxelShiftNetworking;
import com.darkhunter.voxelshift.network.VoxelTransferEffectPayload;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@Mod(VoxelShiftMod.MOD_ID)
public class VoxelShiftMod {
    public static final String MOD_ID = "voxelshift";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public VoxelShiftMod(IEventBus modBus) {
        VoxelShiftPlatform.initCommon(
                FMLPaths.CONFIGDIR::get,
                (p, pkt) -> PacketDistributor.sendToPlayer(p, pkt),
                null
        );

        VoxelShiftConfig.load();
        MorphPresetManager.load();
        MorphMasteryManager.load();
        ModCompatEngine.loadOptionalOverrides();
        MobProfileRegistry.init();
        MorphPackRegistry.init();

        modBus.addListener(this::onRegisterPayloads);
        if (FMLEnvironment.dist.isClient()) {
            VoxelShiftClient.registerNeoForge(modBus);
        }

        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(this::onRegisterCommands);
        bus.addListener(this::onEntityJoin);
        bus.addListener(this::onEntityLeave);
        bus.addListener(this::onEntityInteract);
        bus.addListener(this::onAttackEntity);
        bus.addListener(this::onRightClickItem);
        bus.addListener(this::onLeftClickBlock);
        bus.addListener(this::onLivingDeath);
        bus.addListener(this::onServerTick);
        bus.addListener(this::onPlayerLogin);
        bus.addListener(this::onPlayerLogout);
        bus.addListener(this::onStartTracking);
        bus.addListener(this::onPlayerClone);
        bus.addListener(this::onPlayerRespawn);

        LOGGER.info("VoxelShift 4.8.0 (NeoForge) by DarkHunter initialized ({} creatures, {} rider packs, {} presets).",
                MobProfileRegistry.getAllMorphableCreatures().size(),
                MorphPackRegistry.getAll().size(),
                MorphPresetManager.getAll().size());
    }

    private void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("1").optional();
        reg.playToServer(MorphActionPayload.TYPE, MorphActionPayload.CODEC, (payload, ctx) -> {
            if (ctx.player() instanceof ServerPlayer sp) {
                ctx.enqueueWork(() -> VoxelShiftNetworking.handleAction(sp, payload));
            }
        });
        reg.playToClient(MorphSyncPayload.TYPE, MorphSyncPayload.CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> VoxelShiftClient.handleMorphSync(payload)));
        reg.playToClient(EntityDisguiseSyncPayload.TYPE, EntityDisguiseSyncPayload.CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> VoxelShiftClient.handleDisguiseSync(payload)));
        reg.playToClient(VoxelTransferEffectPayload.TYPE, VoxelTransferEffectPayload.CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> VoxelShiftClient.handleTransferEffect(payload)));
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        VoxelShiftCommands.register(event.getDispatcher(), event.getBuildContext());
    }

    private void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();
        if (entity instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer shooter) {
            MobSkillExecutor.onPlayerAnyProjectileSpawned(shooter, proj);
        }
        if (entity instanceof LivingEntity lv && !(lv instanceof ServerPlayer) && lv instanceof EntityDisguiseHolder holder) {
            EntityDisguiseData saved = holder.voxelshift$getSavedDisguise();
            if (saved != null && saved.isActive()) {
                EntityDisguiseManager.restoreFromNbt(lv, saved);
            }
        }
    }

    private void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Entity entity = event.getEntity();
        if (entity != null && !(entity instanceof ServerPlayer) && event.getLevel() instanceof ServerLevel sl) {
            EntityDisguiseManager.clearServerEntity(entity.getUUID(), sl.getServer());
        }
    }

    private void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Entity entity = event.getTarget();
        if (entity == null) return;

        MorphData selfData = MorphManager.get(sp.getUUID(), false);
        var heldTool = sp.getMainHandItem();
        if (selfData.isHuman() && MorphPackRegistry.isHumanForbiddenMount(entity)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (MorphInteractionManager.isCarrying(sp.getUUID()) && MorphInteractionManager.throwCarriedEntity(sp)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        LivingEntity unwrappedTarget = EntityTargetHelper.unwrapLiving(entity);
        if (sp.isShiftKeyDown() && sp.getMainHandItem().isEmpty()
                && unwrappedTarget != null && MorphInteractionManager.canCarryEntities(selfData)
                && MorphInteractionManager.tryPickupEntity(sp, unwrappedTarget)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!sp.isShiftKeyDown() && entity instanceof ServerPlayer targetPlayer) {
            if (MorphTradingManager.tryHandBarterPiglin(sp, targetPlayer, heldTool)
                    || MorphTradingManager.tryOpenVillagerTrade(sp, targetPlayer)
                    || MorphInteractionManager.tryInteractWithMorphedPlayer(sp, targetPlayer, heldTool)
                    || MorphInteractionManager.tryApplySaddle(sp, targetPlayer, heldTool)
                    || MorphInteractionManager.tryMountMorphedPlayer(sp, targetPlayer)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    private void onAttackEntity(AttackEntityEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Entity entity = event.getTarget();
        if (MorphInteractionManager.isCarrying(sp.getUUID())) {
            MorphInteractionManager.throwCarriedEntity(sp);
            event.setCanceled(true);
            return;
        }
        if (PropHuntManager.getPhase() == PropHuntManager.Phase.HUNTING
                && PropHuntManager.isSeeker(sp.getUUID())
                && entity instanceof ServerPlayer hider
                && PropHuntManager.isHider(hider.getUUID())) {
            PropHuntManager.onHiderFound(sp.level().getServer(), hider, sp);
            event.setCanceled(true);
        }
    }

    private void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        InteractionHand hand = event.getHand();
        var held = sp.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND && MorphInteractionManager.isCarrying(sp.getUUID())) {
            MorphInteractionManager.throwCarriedEntity(sp);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (MorphInteractionManager.tryBoostMountWithStick(sp, held)
                || (hand == InteractionHand.MAIN_HAND && MorphInteractionManager.tryApplySaddle(sp, sp, held))
                || (hand == InteractionHand.MAIN_HAND && sp.isShiftKeyDown()
                && (held.isEmpty() || held.is(Items.EMERALD))
                && MorphTradingManager.tryOpenVillagerTrade(sp, sp))
                || SpeciesDietManager.tryConsumeSpeciesTreat(sp, held)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() || !VoxelShiftConfig.get().enableBlockAttackRedirect) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (event.getFace() == null) return;
        BlockPos adjacent = event.getPos().relative(event.getFace());
        AABB check = new AABB(adjacent).inflate(0.12);
        List<ServerPlayer> hidden = event.getLevel().getEntitiesOfClass(ServerPlayer.class, check,
                p -> p != sp && p.isAlive() && !p.isSpectator() && MorphManager.get(p.getUUID(), false).isBlock());
        if (!hidden.isEmpty()) {
            sp.attack(hidden.get(0));
            event.setCanceled(true);
        }
    }

    private void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        if (entity instanceof ServerPlayer sp) {
            if (PossessionManager.handlePossessedFatalDamage(sp, event.getSource())) {
                event.setCanceled(true);
                return;
            }
            BoundWeaponManager.stripAllBoundWeapons(sp);
        }
        if (MorphDecoyManager.isDecoy(entity) || MorphEchoManager.isEcho(entity)) return;
        ModCompatEngine.recordObservedMobEquipment(entity);
        ServerPlayer killer = null;
        if (event.getSource().getEntity() instanceof ServerPlayer sp1) {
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
    }

    private void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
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
    }

    private void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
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
    }

    private void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        MinecraftServer server = player.level().getServer();
        player.setNoGravity(false);
        if (!player.getPassengers().isEmpty()) player.ejectPassengers();
        MorphInteractionManager.dropCarried(player);
        BoundWeaponManager.stripAllBoundWeapons(player);
        MorphInteractionManager.clearPlayer(player.getUUID());
        MorphTradingManager.clearPlayer(player.getUUID());
        if (server != null) MorphDecoyManager.clearPlayer(player.getUUID(), server);
        MorphChaosManager.clearPlayer(player.getUUID());
        LivingBlockEngine.clearPlayer(player.getUUID());
        AdaptiveInstinctManager.clearPlayer(player.getUUID());
        PossessionManager.clearPlayer(player);
        MorphOverdriveManager.clearPlayer(player.getUUID());
        MorphEchoManager.clearPlayer(player.getUUID());
        MorphHabitatEngine.clearPlayer(player.getUUID());
        MorphTrialManager.clearPlayer(player.getUUID());
        SwarmAdaptationEngine.clearPlayer(player.getUUID());
        UniversalMountManager.clearPlayer(player.getUUID());
        if (server != null) CompanionManager.despawnCompanions(player.getUUID(), server);
        MorphManager.clearServerPlayer(player.getUUID());
    }

    private void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Entity tracked = event.getTarget();
        if (tracked instanceof ServerPlayer target) {
            MorphData data = MorphManager.get(target.getUUID(), false);
            if (!data.isDefaultHuman()) {
                VoxelShiftPlatform.sendToClient(player, new MorphSyncPayload(target.getUUID(), data));
            }
        } else if (tracked instanceof LivingEntity living) {
            EntityDisguiseData d = EntityDisguiseManager.getServer(living.getUUID());
            if ((d == null || !d.isActive()) && living instanceof EntityDisguiseHolder holder) {
                d = holder.voxelshift$getSavedDisguise();
            }
            if (d != null && d.isActive()) {
                EntityDisguiseManager.restoreFromNbt(living, d);
                VoxelShiftPlatform.sendToClient(player, new EntityDisguiseSyncPayload(living.getUUID(), d));
            }
        }
    }

    private void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getOriginal() instanceof ServerPlayer oldPlayer) || !(event.getEntity() instanceof ServerPlayer newPlayer)) return;
        MorphData prev = MorphManager.get(oldPlayer.getUUID(), false);
        if (event.isWasDeath()) {
            MinecraftServer srv = oldPlayer.level().getServer();
            if (srv != null) CompanionManager.despawnCompanions(oldPlayer.getUUID(), srv);
            PossessionManager.clearPlayer(oldPlayer);
            MorphOverdriveManager.clearPlayer(oldPlayer.getUUID());
            MorphFactionEngine.clearPlayer(oldPlayer.getUUID());
            MorphManager.clearHealthMemory(oldPlayer.getUUID());
            MorphManager.setRawServerState(newPlayer.getUUID(), MorphData.HUMAN);
        } else if (!prev.isHuman()) {
            MorphManager.setRawServerState(newPlayer.getUUID(), prev);
        }
    }

    private void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer newPlayer)) return;
        MorphData cur = MorphManager.get(newPlayer.getUUID(), false);
        if (!cur.isHuman()) {
            MorphManager.applyAttributesAndFlight(newPlayer, MorphData.HUMAN, cur, false);
            newPlayer.refreshDimensions();
            CompanionManager.syncCompanionsForMorph(newPlayer, cur);
        }
        MorphManager.syncToTrackingAndSelf(newPlayer, cur);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
