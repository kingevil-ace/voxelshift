package com.darkhunter.voxelshift.client.test;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.gui.MorphCatalogScreen;
import com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler;
import com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.ThirdPersonCameraController;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.BoundWeaponManager;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobTraitEngine;
import com.darkhunter.voxelshift.morph.MobVariantRegistry;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphTradingManager;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import com.darkhunter.voxelshift.morph.PolymorphEngine;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.SwarmForm;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.AxolotlRenderState;
import net.minecraft.client.renderer.entity.state.BreezeRenderState;
import net.minecraft.client.renderer.entity.state.CreakingRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.entity.state.TurtleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class VoxelShift471DeepTester {
    private static boolean worldLaunched = false;
    private static int bootDelay = 20;
    private static int stage = 0;
    private static int waitTicks = 0;
    private static final List<String> REPORT = new ArrayList<>();
    private static int passed = 0;
    private static int failed = 0;
    private static BlockPos arenaOrigin = new BlockPos(0, 80, 0);

    public static void register() {
        VoxelShiftMod.LOGGER.info("[TEST471] VoxelShift 4.7.1 expanded deep test suite enabled!");
        ClientTickEvents.END_CLIENT_TICK.register(VoxelShift471DeepTester::onTick);
    }

    private static void check(String name, boolean cond, String detail) {
        if (cond) {
            passed++;
            String line = "[PASS] " + name + " — " + detail;
            REPORT.add(line);
            VoxelShiftMod.LOGGER.info("[TEST471] {}", line);
        } else {
            failed++;
            String line = "[FAIL] " + name + " — " + detail;
            REPORT.add(line);
            VoxelShiftMod.LOGGER.error("[TEST471] {}", line);
        }
    }

    private static void runOnServer(MinecraftServer server, java.util.function.Consumer<ServerPlayer> action) {
        server.execute(() -> {
            List<ServerPlayer> list = server.getPlayerList().getPlayers();
            if (!list.isEmpty()) {
                try {
                    action.accept(list.get(0));
                } catch (Throwable t) {
                    failed++;
                    String line = "[FAIL] SERVER_STAGE_EXCEPTION — " + t;
                    REPORT.add(line);
                    VoxelShiftMod.LOGGER.error("[TEST471] Stage exception", t);
                }
            }
        });
    }

    private static void grabShot(Minecraft mc, String fileName) {
        try {
            File dir = new File(mc.gameDirectory, "screenshots");
            dir.mkdirs();
            Screenshot.grab(mc.gameDirectory, fileName, mc.gameRenderer.mainRenderTarget(), 1,
                    msg -> VoxelShiftMod.LOGGER.info("[TEST471] Shot: {}", fileName));
        } catch (Throwable ignored) {
        }
    }

    private static MorphData mobData(EntityType<?> type, float scale) {
        return new MorphData(
                MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                BuiltInRegistries.ENTITY_TYPE.getKey(type),
                false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 1,
                "", "", scale
        );
    }

    private static void onTick(Minecraft mc) {
        if (!worldLaunched) {
            if (mc.level == null && mc.gui != null && mc.gui.screen() != null) {
                if (bootDelay > 0) {
                    bootDelay--;
                    return;
                }
                worldLaunched = true;
                mc.options.pauseOnLostFocus = false;
                mc.options.onboardAccessibility = false;
                LevelSettings settings = new LevelSettings(
                        "VoxelShift471Deep",
                        GameType.SURVIVAL,
                        new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false),
                        true,
                        WorldDataConfiguration.DEFAULT
                );
                mc.createWorldOpenFlows().createFreshLevel(
                        "VoxelShift471Deep_" + System.currentTimeMillis(),
                        settings,
                        WorldOptions.testWorldWithRandomSeed(),
                        WorldPresets::createTestWorldDimensions,
                        null
                );
            }
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        MinecraftServer server = mc.getSingleplayerServer();
        switch (stage) {
            case 0 -> {
                mc.options.pauseOnLostFocus = false;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (mc.gui != null) mc.gui.setScreen(null);
                VoxelShiftConfig cfg = VoxelShiftConfig.get();
                cfg.survivalUnlockMode = false;
                cfg.thirdPersonCamDistance = -1.0F;
                cfg.thirdPersonFov = -1.0F;
                cfg.disableSwarmDoorCameraZoom = true;
                VoxelShiftConfig.save();

                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    sp.setGameMode(GameType.SURVIVAL);
                    int surfY = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, 0, 0);
                    arenaOrigin = new BlockPos(0, Math.max(70, surfY + 2), 0);
                    for (int dx = -16; dx <= 16; dx++) {
                        for (int dz = -16; dz <= 16; dz++) {
                            lvl.setBlock(arenaOrigin.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                            for (int dy = 0; dy <= 14; dy++) {
                                lvl.setBlock(arenaOrigin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                    }
                    sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                    sp.setYRot(0.0F);
                    sp.setXRot(10.0F);
                    MorphManager.morphIntoHuman(sp);
                    MorphManager.setMorphScale(sp, 1.0F);
                });
                stage = 1;
                waitTicks = 25;
            }
            case 1 -> {
                runCameraAndFovClientTests(mc);
                if (mc.gui != null) mc.gui.setScreen(new MorphCatalogScreen(MorphCatalogScreen.Tab.ALL_MOBS));
                stage = 2;
                waitTicks = 12;
            }
            case 2 -> {
                grabShot(mc, "471_01_studio_camera_fov_controls.png");
                if (mc.gui != null) mc.gui.setScreen(null);
                runOnServer(server, sp -> {
                    MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM), 0);
                    MorphManager.setMorphScale(sp, 4.0F);
                    double camAttr = sp.getAttributeValue(Attributes.CAMERA_DISTANCE);
                    check("C01_NO_DOUBLE_SCALE_CAMERA_ATTR", camAttr <= 6.5,
                            String.format(Locale.US, "4x Iron Golem CAMERA_DISTANCE attr=%.2f (expected <=6.5)", camAttr));
                    sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                    sp.setYRot(180.0F);
                    sp.setXRot(12.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 3;
                waitTicks = 20;
            }
            case 3 -> {
                grabShot(mc, "471_02_giant_4x_golem_camera_fit.png");
                runOnServer(server, sp -> {
                    MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CHICKEN), 0);
                    MorphManager.setMorphScale(sp, 0.25F);
                    sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                    sp.setYRot(180.0F);
                    sp.setXRot(14.0F);
                });
                stage = 4;
                waitTicks = 18;
            }
            case 4 -> {
                grabShot(mc, "471_03_tiny_025x_camera_fit.png");
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoSwarm(sp);
                    BlockPos doorPos = arenaOrigin.offset(0, 0, -4);
                    BlockState oakLower = Blocks.OAK_DOOR.defaultBlockState()
                            .setValue(DoorBlock.FACING, Direction.SOUTH)
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
                            .setValue(DoorBlock.OPEN, false);
                    BlockState oakUpper = oakLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
                    lvl.setBlock(doorPos, oakLower, 3);
                    lvl.setBlock(doorPos.above(), oakUpper, 3);

                    sp.teleportTo(doorPos.getX() + 0.5, doorPos.getY(), doorPos.getZ() - 0.35);
                    sp.setYRot(180.0F);
                    sp.setXRot(8.0F);
                });
                stage = 5;
                waitTicks = 20;
            }
            case 5 -> {
                runDoorAndObstacleCameraTests(mc);
                grabShot(mc, "471_04_swarm_door_no_cam_zoom.png");
                runOnServer(server, sp -> {
                    runPossessedAndDisguisedLocomotionServerSuite(sp);
                    runNpcAndMountLocomotionServerSuite(sp);
                    runTradingVariantsAndEdgeCasesServerSuite(sp);

                    ServerLevel lvl = sp.level();
                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoHuman(sp);
                    var golem = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
                    if (golem != null) {
                        golem.setPos(arenaOrigin.getX() + 3.0, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                        lvl.addFreshEntity(golem);
                        EntityDisguiseManager.applyDisguise(sp, golem, EntityDisguiseData.mob(
                                BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SLIME)));
                        PossessionManager.possessMob(sp, golem);
                        sp.setYRot(180.0F);
                        sp.setXRot(12.0F);
                    }
                });
                stage = 6;
                waitTicks = 20;
            }
            case 6 -> {
                runDisguisedRenderAndUiClientTests(mc);
                grabShot(mc, "471_05_possessed_golem_as_slime.png");
                runOnServer(server, sp -> {
                    LivingEntity rel = PossessionManager.ejectHost(sp, true);
                    if (rel != null) rel.discard();
                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoHuman(sp);
                });
                ThirdPersonCameraController.resetCameraDistanceToDefault();
                ThirdPersonCameraController.resetThirdPersonFovToDefault();
                writeReportAndExit(mc);
                stage = 99;
            }
            default -> {}
        }
    }

    private static void runCameraAndFovClientTests(Minecraft mc) {
        float d025 = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, MorphData.HUMAN.withScale(0.25F));
        float d050 = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, MorphData.HUMAN.withScale(0.50F));
        float d100 = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, MorphData.HUMAN.withScale(1.00F));
        float d200 = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, MorphData.HUMAN.withScale(2.00F));
        float d400 = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, MorphData.HUMAN.withScale(4.00F));
        float d160 = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, MorphData.HUMAN.withScale(16.0F));
        boolean scalePropOk = Math.abs(d025 - 1.0F) < 0.05F
                && Math.abs(d050 - 2.0F) < 0.05F
                && Math.abs(d100 - 4.0F) < 0.05F
                && Math.abs(d200 - 8.0F) < 0.05F
                && Math.abs(d400 - 16.0F) < 0.05F
                && d160 <= 96.0F && d400 < d160;
        check("C02_AUTO_CAM_DIST_PROPORTIONAL_SCALES", scalePropOk,
                String.format(Locale.US, "0.25x=%.2f 0.5x=%.2f 1x=%.2f 2x=%.2f 4x=%.2f 16x=%.2f",
                        d025, d050, d100, d200, d400, d160));

        float dSilv = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, mobData(EntityTypes.SILVERFISH, 1.0F));
        float dChik = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, mobData(EntityTypes.CHICKEN, 1.0F));
        float dPig = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, mobData(EntityTypes.PIG, 1.0F));
        float dGolem = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, mobData(EntityTypes.IRON_GOLEM, 1.0F));
        float dGhast = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, mobData(EntityTypes.GHAST, 1.0F));
        float dDrag = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, mobData(EntityTypes.ENDER_DRAGON, 1.0F));
        boolean mobSizeOk = dSilv < dChik && dChik < dPig && dPig < d100 && d100 < dGolem && dGolem < dGhast && dGhast <= dDrag;
        check("C03_AUTO_CAM_DIST_MATCHES_MOB_SIZE", mobSizeOk,
                String.format(Locale.US, "silv=%.2f chick=%.2f pig=%.2f human=%.2f golem=%.2f ghast=%.2f dragon=%.2f",
                        dSilv, dChik, dPig, d100, dGolem, dGhast, dDrag));

        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        cfg.thirdPersonCamDistance = 12.5F;
        MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN.withScale(0.25F));
        float customOverride = ThirdPersonCameraController.resolveDesiredThirdPersonDistance(mc.player, 4.0F);
        ThirdPersonCameraController.resetCameraDistanceToDefault();
        float afterReset025 = ThirdPersonCameraController.resolveDesiredThirdPersonDistance(mc.player, 4.0F);
        MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN.withScale(4.0F));
        float afterReset400 = ThirdPersonCameraController.resolveDesiredThirdPersonDistance(mc.player, 4.0F);
        MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
        boolean camSliderOk = Math.abs(customOverride - 12.5F) < 0.05F
                && Math.abs(afterReset025 - 1.0F) < 0.05F
                && Math.abs(afterReset400 - 16.0F) < 0.05F;
        check("C04_CUSTOM_CAM_SLIDER_AND_RESET_FOR_SIZE", camSliderOk,
                String.format(Locale.US, "custom=%.1f reset025=%.2f reset4x=%.2f", customOverride, afterReset025, afterReset400));

        cfg.thirdPersonFov = 100.0F;
        float thirdFovNormal = ThirdPersonCameraController.resolveThirdPersonFov(true, false, 70.0F, 70.0F);
        float thirdFovSprint = ThirdPersonCameraController.resolveThirdPersonFov(true, false, 77.0F, 70.0F);
        float firstFovUntouched = ThirdPersonCameraController.resolveThirdPersonFov(false, false, 70.0F, 70.0F);
        ThirdPersonCameraController.resetThirdPersonFovToDefault();
        float thirdFovReset = ThirdPersonCameraController.resolveThirdPersonFov(true, false, 70.0F, 70.0F);
        boolean fovOk = Math.abs(thirdFovNormal - 100.0F) < 0.1F
                && Math.abs(thirdFovSprint - 110.0F) < 0.2F
                && Math.abs(firstFovUntouched - 70.0F) < 0.1F
                && Math.abs(thirdFovReset - 70.0F) < 0.1F;
        check("C05_CUSTOM_3RD_FOV_SLIDER_AND_RESET", fovOk,
                String.format(Locale.US, "3rd=%.1f sprint=%.1f 1st=%.1f reset=%.1f",
                        thirdFovNormal, thirdFovSprint, firstFovUntouched, thirdFovReset));

        MorphData swarmBoat = new MorphData(MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                false, 0, false, 0, 0, 0, SwarmForm.BOAT.id, true, 0, 0, 1);
        MorphData swarmSqueeze = new MorphData(MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                false, 0, false, 0, 0, 0, SwarmForm.BLOCK_SQUEEZE.id, true, 0, 0, 1);
        float dBoat = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, swarmBoat);
        float dSqueeze = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, swarmSqueeze);
        check("C10_SWARM_VEHICLE_CAM_FLOOR_SMOOTH", dBoat >= 2.75F && dSqueeze >= 2.30F,
                String.format(Locale.US, "boat=%.2f squeeze=%.2f", dBoat, dSqueeze));
    }

    private static void runDoorAndObstacleCameraTests(Minecraft mc) {
        BlockPos doorPos = arenaOrigin.offset(0, 0, -4);
        Vec3 camOrigin = new Vec3(doorPos.getX() + 0.5, doorPos.getY() + 1.5, doorPos.getZ() - 0.5);
        Vector3f lookNorth = new Vector3f(0.0F, 0.0F, -1.0F);

        float vanillaZoomHit = ThirdPersonCameraController.computeMaxZoom(mc.level, mc.player, camOrigin, lookNorth, 4.0F, false);
        float swarmZoomIgnore = ThirdPersonCameraController.computeMaxZoom(mc.level, mc.player, camOrigin, lookNorth, 4.0F, true);
        check("C06_SWARM_DOOR_NO_CAMERA_ZOOM", vanillaZoomHit < 1.5F && swarmZoomIgnore > 3.8F,
                String.format(Locale.US, "vanillaZoom=%.2fm swarmNoZoom=%.2fm", vanillaZoomHit, swarmZoomIgnore));

        BlockPos testPos = arenaOrigin.offset(6, 1, -4);
        Vec3 testOrigin = new Vec3(testPos.getX() + 0.5, testPos.getY() + 0.5, testPos.getZ() - 0.5);
        BlockState[] perforated = {
                BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("copper_grate")).defaultBlockState(),
                Blocks.IRON_BARS.defaultBlockState(),
                Blocks.CRIMSON_FENCE.defaultBlockState(),
                Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, Direction.SOUTH),
                Blocks.OAK_LEAVES.defaultBlockState()
        };
        int passedBlocks = 0;
        ServerLevel srvLvl = mc.getSingleplayerServer().overworld();
        for (BlockState bs : perforated) {
            srvLvl.setBlock(testPos, bs, 3);
            mc.level.setBlock(testPos, bs, 3);
            float z = ThirdPersonCameraController.computeMaxZoom(mc.level, mc.player, testOrigin, lookNorth, 4.0F, true);
            if (z > 3.8F) passedBlocks++;
        }
        check("C07_SWARM_GRATE_BARS_FENCE_TRAPDOOR_LEAVES_NO_CAM_ZOOM", passedBlocks == perforated.length,
                "passed=" + passedBlocks + "/" + perforated.length);

        srvLvl.setBlock(testPos, Blocks.STONE.defaultBlockState(), 3);
        mc.level.setBlock(testPos, Blocks.STONE.defaultBlockState(), 3);
        float stoneZoom = ThirdPersonCameraController.computeMaxZoom(mc.level, mc.player, testOrigin, lookNorth, 4.0F, true);

        BlockState spruceLower = Blocks.SPRUCE_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
                .setValue(DoorBlock.OPEN, false);
        BlockState spruceUpper = spruceLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        srvLvl.setBlock(testPos.below(), spruceLower, 3);
        srvLvl.setBlock(testPos, spruceUpper, 3);
        mc.level.setBlock(testPos.below(), spruceLower, 3);
        mc.level.setBlock(testPos, spruceUpper, 3);
        float spruceZoom = ThirdPersonCameraController.computeMaxZoom(mc.level, mc.player, testOrigin, lookNorth, 4.0F, true);

        srvLvl.setBlock(testPos, Blocks.AIR.defaultBlockState(), 3);
        srvLvl.setBlock(testPos.below(), Blocks.AIR.defaultBlockState(), 3);
        mc.level.setBlock(testPos, Blocks.AIR.defaultBlockState(), 3);
        mc.level.setBlock(testPos.below(), Blocks.AIR.defaultBlockState(), 3);
        check("C08_SWARM_SOLID_STONE_AND_SPRUCE_DOOR_STILL_BLOCK_CAM", stoneZoom < 1.2F && spruceZoom < 1.5F,
                String.format(Locale.US, "stoneZoom=%.2fm spruceDoorZoom=%.2fm", stoneZoom, spruceZoom));

        MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN.withScale(0.15F));
        boolean tinyPhases = PixelHoleNavigator.canPhasePixelHoles(mc.player);
        float tinyDoorZoom = ThirdPersonCameraController.computeMaxZoom(mc.level, mc.player, camOrigin, lookNorth, 4.0F, tinyPhases);
        MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
        check("C09_TINY_SCALE_DOOR_NO_CAM_ZOOM", tinyPhases && tinyDoorZoom > 3.8F,
                String.format(Locale.US, "tinyPhases=%s zoom=%.2fm", tinyPhases, tinyDoorZoom));
    }

    private static void runPossessedAndDisguisedLocomotionServerSuite(ServerPlayer sp) {
        ServerLevel lvl = sp.level();
        sp.setGameMode(GameType.SURVIVAL);
        MorphManager.setMorphScale(sp, 1.0F);
        MorphManager.morphIntoHuman(sp);

        var golem = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        golem.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(golem);
        EntityDisguiseManager.applyDisguise(sp, golem, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SLIME)));
        PossessionManager.possessMob(sp, golem);
        MorphData gsData = MorphManager.get(sp.getUUID(), false);
        double golemHp = sp.getMaxHealth();
        sp.setOnGround(true);
        sp.setDeltaMovement(0.18, 0.0, 0.0);
        sp.tickCount += 12;
        MobTraitEngine.tickClientMovement(sp, gsData);
        double gsHopY = sp.getDeltaMovement().y;
        LivingEntity rel1 = PossessionManager.ejectHost(sp, true);
        if (rel1 != null) rel1.discard();
        check("L01_POSSESS_GOLEM_AS_SLIME_HOPS_AND_KEEPS_GOLEM_HP",
                gsData.resolveLocomotionEntityType() == EntityTypes.SLIME && gsHopY >= 0.44 && Math.abs(golemHp - 100.0) < 1.0,
                String.format(Locale.US, "loco=%s hopY=%.2f hp=%.1f", gsData.resolveLocomotionEntityType(), gsHopY, golemHp));

        EntityType<?>[] hopBodies = { EntityTypes.MAGMA_CUBE, EntityTypes.FROG, EntityTypes.RABBIT };
        double[] minHop = { 0.44, 0.40, 0.34 };
        int hopPassed = 0;
        for (int i = 0; i < hopBodies.length; i++) {
            var g = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
            g.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
            lvl.addFreshEntity(g);
            EntityDisguiseManager.applyDisguise(sp, g, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(hopBodies[i])));
            PossessionManager.possessMob(sp, g);
            sp.setOnGround(true);
            sp.setDeltaMovement(0.18, 0.0, 0.0);
            sp.tickCount += 12;
            MobTraitEngine.tickClientMovement(sp, MorphManager.get(sp.getUUID(), false));
            if (sp.getDeltaMovement().y >= minHop[i]) hopPassed++;
            LivingEntity rel = PossessionManager.ejectHost(sp, true);
            if (rel != null) rel.discard();
        }
        check("L02_POSSESS_GOLEM_AS_MAGMA_CUBE_FROG_RABBIT_HOP", hopPassed == 3, "hopBodiesPassed=" + hopPassed + "/3");

        var slime = EntityTypes.SLIME.create(lvl, EntitySpawnReason.COMMAND);
        slime.setSize(2, true);
        slime.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(slime);
        EntityDisguiseManager.applyDisguise(sp, slime, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COW)));
        PossessionManager.possessMob(sp, slime);
        MorphData scData = MorphManager.get(sp.getUUID(), false);
        sp.setOnGround(true);
        sp.setDeltaMovement(0.18, 0.0, 0.0);
        sp.tickCount += 12;
        MobTraitEngine.tickClientMovement(sp, scData);
        double scHopY = sp.getDeltaMovement().y;
        LivingEntity rel3 = PossessionManager.ejectHost(sp, true);
        if (rel3 != null) rel3.discard();
        check("L03_POSSESS_SLIME_AS_COW_NO_HOP_WALKS",
                scData.resolveLocomotionEntityType() == EntityTypes.COW && scHopY <= 0.01,
                String.format(Locale.US, "loco=%s hopY=%.2f", scData.resolveLocomotionEntityType(), scHopY));

        var gSpider = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        gSpider.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(gSpider);
        EntityDisguiseManager.applyDisguise(sp, gSpider, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SPIDER)));
        PossessionManager.possessMob(sp, gSpider);
        sp.horizontalCollision = true;
        boolean golemAsSpiderClimbs = sp.onClimbable() && Math.abs(sp.getMaxHealth() - 100.0) < 1.0;
        sp.horizontalCollision = false;
        LivingEntity rel4 = PossessionManager.ejectHost(sp, true);
        if (rel4 != null) rel4.discard();
        check("L04_POSSESS_GOLEM_AS_SPIDER_CLIMBS_WALLS", golemAsSpiderClimbs, "climbs=" + golemAsSpiderClimbs);

        var spPig = EntityTypes.SPIDER.create(lvl, EntitySpawnReason.COMMAND);
        spPig.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(spPig);
        EntityDisguiseManager.applyDisguise(sp, spPig, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIG)));
        PossessionManager.possessMob(sp, spPig);
        sp.horizontalCollision = true;
        boolean spiderAsPigBlocked = !sp.onClimbable();
        sp.horizontalCollision = false;
        LivingEntity rel5 = PossessionManager.ejectHost(sp, true);
        if (rel5 != null) rel5.discard();
        check("L05_POSSESS_SPIDER_AS_PIG_CANNOT_CLIMB", spiderAsPigBlocked, "climbBlocked=" + spiderAsPigBlocked);

        var gBee = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        gBee.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(gBee);
        EntityDisguiseManager.applyDisguise(sp, gBee, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BEE)));
        PossessionManager.possessMob(sp, gBee);
        boolean golemAsBeeFlies = sp.getAbilities().mayfly;
        LivingEntity rel6a = PossessionManager.ejectHost(sp, true);
        if (rel6a != null) rel6a.discard();

        var beePig = EntityTypes.BEE.create(lvl, EntitySpawnReason.COMMAND);
        beePig.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(beePig);
        EntityDisguiseManager.applyDisguise(sp, beePig, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIG)));
        PossessionManager.possessMob(sp, beePig);
        boolean beeAsPigGrounded = !sp.getAbilities().mayfly;
        LivingEntity rel6b = PossessionManager.ejectHost(sp, true);
        if (rel6b != null) rel6b.discard();
        check("L06_POSSESS_GOLEM_AS_BEE_FLIES_AND_BEE_AS_PIG_GROUNDED",
                golemAsBeeFlies && beeAsPigGrounded,
                "golemAsBeeFly=" + golemAsBeeFlies + " beeAsPigGrounded=" + beeAsPigGrounded);

        var gStrider = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        gStrider.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(gStrider);
        EntityDisguiseManager.applyDisguise(sp, gStrider, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.STRIDER)));
        PossessionManager.possessMob(sp, gStrider);
        boolean lavaWalk = sp.canStandOnFluid(Fluids.LAVA.defaultFluidState());
        LivingEntity rel7a = PossessionManager.ejectHost(sp, true);
        if (rel7a != null) rel7a.discard();

        var gDolphin = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        gDolphin.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(gDolphin);
        EntityDisguiseManager.applyDisguise(sp, gDolphin, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.DOLPHIN)));
        PossessionManager.possessMob(sp, gDolphin);
        boolean fastSwim = MorphPackRegistry.hasLocomotionTrait(MorphManager.get(sp.getUUID(), false), MobProfile.Trait.FAST_SWIM);
        LivingEntity rel7b = PossessionManager.ejectHost(sp, true);
        if (rel7b != null) rel7b.discard();
        check("L07_POSSESS_GOLEM_AS_STRIDER_LAVA_AND_DOLPHIN_SWIM",
                lavaWalk && fastSwim, "lavaWalk=" + lavaWalk + " fastSwim=" + fastSwim);

        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER), 0);
        MorphManager.setMorphScale(sp, 2.5F);
        var gSmall = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        gSmall.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
        lvl.addFreshEntity(gSmall);
        EntityDisguiseManager.applyDisguise(sp, gSmall, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SLIME), 0.5F));
        PossessionManager.possessMob(sp, gSmall);
        float whileScale = MorphManager.get(sp.getUUID(), false).morphScale();
        LivingEntity rel8 = PossessionManager.ejectHost(sp, true);
        if (rel8 != null) rel8.discard();
        MorphData restored = MorphManager.get(sp.getUUID(), false);
        boolean scaleRestoreOk = Math.abs(whileScale - 0.5F) < 0.05F
                && restored.resolveEntityType() == EntityTypes.CREEPER
                && Math.abs(restored.morphScale() - 2.5F) < 0.05F;
        MorphManager.setMorphScale(sp, 1.0F);
        MorphManager.morphIntoHuman(sp);
        check("L08_POSSESS_SCALED_MOB_RESTORES_EXACT_SCALE_AND_MORPH", scaleRestoreOk,
                String.format(Locale.US, "while=%.2f restored=%s(%.2f)", whileScale, restored.entityTypeId(), restored.morphScale()));
    }

    private static void runNpcAndMountLocomotionServerSuite(ServerPlayer sp) {
        ServerLevel lvl = sp.level();

        var rabbit = EntityTypes.RABBIT.create(lvl, EntitySpawnReason.COMMAND);
        rabbit.setPos(arenaOrigin.getX() + 5.0, arenaOrigin.getY(), arenaOrigin.getZ() + 4.0);
        lvl.addFreshEntity(rabbit);
        EntityDisguiseManager.applyDisguise(sp, rabbit, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COW)));
        boolean rabSup = EntityDisguiseManager.shouldSuppressNativeHop(rabbit);
        double rx0 = rabbit.getX(), rz0 = rabbit.getZ(), maxRabVy = 0.0;
        rabbit.setOnGround(true);
        rabbit.jumpFromGround();
        maxRabVy = Math.max(maxRabVy, rabbit.getDeltaMovement().y);
        for (int t = 0; t < 20; t++) {
            EntityDisguiseManager.tickDisguisedMobs(lvl);
            rabbit.setPos(rabbit.getX() + rabbit.getDeltaMovement().x, rabbit.getY(), rabbit.getZ() + rabbit.getDeltaMovement().z);
            rabbit.jumpFromGround();
            maxRabVy = Math.max(maxRabVy, rabbit.getDeltaMovement().y);
        }
        double rabWalk = Math.hypot(rabbit.getX() - rx0, rabbit.getZ() - rz0);
        rabbit.discard();
        check("N01_NPC_RABBIT_DISGUISED_AS_COW_NO_HOP_AND_WALKS", rabSup && maxRabVy <= 0.12 && rabWalk > 0.25,
                String.format(Locale.US, "sup=%s maxVy=%.2f walked=%.2f", rabSup, maxRabVy, rabWalk));

        var frog = EntityTypes.FROG.create(lvl, EntitySpawnReason.COMMAND);
        frog.setPos(arenaOrigin.getX() + 5.0, arenaOrigin.getY(), arenaOrigin.getZ() + 5.0);
        lvl.addFreshEntity(frog);
        EntityDisguiseManager.applyDisguise(sp, frog, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER)));
        boolean frogSup = EntityDisguiseManager.shouldSuppressNativeHop(frog);
        frog.setDeltaMovement(Vec3.ZERO);
        frog.setOnGround(true);
        frog.jumpFromGround();
        double frogVy = frog.getDeltaMovement().y;
        frog.discard();
        check("N02_NPC_FROG_DISGUISED_AS_VILLAGER_NO_HOP", frogSup && frogVy <= 0.01,
                String.format(Locale.US, "sup=%s vy=%.2f", frogSup, frogVy));

        var pig = EntityTypes.PIG.create(lvl, EntitySpawnReason.COMMAND);
        pig.setPos(arenaOrigin.getX() - 4.0, arenaOrigin.getY() + 3.0, arenaOrigin.getZ() + 4.0);
        pig.setYRot(0.0F);
        pig.setOldPosAndRot();
        pig.setOnGround(false);
        lvl.addFreshEntity(pig);
        EntityDisguiseManager.applyDisguise(sp, pig, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BEE)));
        double px0 = pig.getX(), pz0 = pig.getZ();
        for (int t = 0; t < 15; t++) {
            EntityDisguiseManager.tickDisguisedMobs(lvl);
            pig.setPos(pig.getX() + pig.getDeltaMovement().x, pig.getY() + pig.getDeltaMovement().y, pig.getZ() + pig.getDeltaMovement().z);
        }
        double pigFlyHoriz = Math.hypot(pig.getX() - px0, pig.getZ() - pz0);
        boolean pigAirborne = pig.getY() >= arenaOrigin.getY() + 1.5;
        pig.discard();
        check("N03_NPC_PIG_DISGUISED_AS_BEE_FLIES_FORWARD", pigFlyHoriz > 0.25 && pigAirborne,
                String.format(Locale.US, "horiz=%.2f y=%.2f", pigFlyHoriz, pig.getY()));

        var bee = EntityTypes.BEE.create(lvl, EntitySpawnReason.COMMAND);
        bee.setPos(arenaOrigin.getX() - 6.0, arenaOrigin.getY() + 8.0, arenaOrigin.getZ() + 4.0);
        bee.setOnGround(false);
        bee.fallDistance = 12.0F;
        lvl.addFreshEntity(bee);
        EntityDisguiseManager.applyDisguise(sp, bee, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIG)));
        EntityDisguiseManager.tickDisguisedMobs(lvl);
        boolean beeSafeFall = !bee.isNoGravity() && bee.getDeltaMovement().y <= -0.14 && bee.fallDistance == 0.0F;
        bee.discard();
        check("N04_NPC_BEE_DISGUISED_AS_PIG_GROUNDS_SAFELY", beeSafeFall,
                String.format(Locale.US, "noGrav=%s vy=%.2f fall=%.1f", bee.isNoGravity(), bee.getDeltaMovement().y, bee.fallDistance));

        var gSlime = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
        gSlime.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 4.0);
        gSlime.setOnGround(true);
        lvl.addFreshEntity(gSlime);
        EntityDisguiseManager.applyDisguise(sp, gSlime, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SLIME)));
        UniversalMountManager.applySteeringVector(sp, gSlime, 1.0F, 0.0F, false, false);
        double rideGolemSlimeVy = gSlime.getDeltaMovement().y;
        gSlime.discard();

        var sCow = EntityTypes.SLIME.create(lvl, EntitySpawnReason.COMMAND);
        sCow.setSize(2, true);
        sCow.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 4.0);
        sCow.setOnGround(true);
        lvl.addFreshEntity(sCow);
        EntityDisguiseManager.applyDisguise(sp, sCow, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COW)));
        UniversalMountManager.applySteeringVector(sp, sCow, 1.0F, 0.0F, false, false);
        double rideSlimeCowVy = sCow.getDeltaMovement().y;
        sCow.discard();
        check("N05_RIDE_DISGUISED_GOLEM_AS_SLIME_HOPS_AND_SLIME_AS_COW_WALKS",
                rideGolemSlimeVy >= 0.40 && rideSlimeCowVy <= 0.05,
                String.format(Locale.US, "golemAsSlimeVy=%.2f slimeAsCowVy=%.2f", rideGolemSlimeVy, rideSlimeCowVy));

        var pigPh = EntityTypes.PIG.create(lvl, EntitySpawnReason.COMMAND);
        pigPh.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY() + 2.0, arenaOrigin.getZ() + 4.0);
        lvl.addFreshEntity(pigPh);
        EntityDisguiseManager.applyDisguise(sp, pigPh, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PHANTOM)));
        sp.setYRot(0.0F);
        sp.setXRot(-20.0F);
        UniversalMountManager.applySteeringVector(sp, pigPh, 1.0F, 0.0F, true, true);
        double ridePigPhantomVy = pigPh.getDeltaMovement().y;
        pigPh.discard();

        var phCow = EntityTypes.PHANTOM.create(lvl, EntitySpawnReason.COMMAND);
        phCow.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 4.0);
        phCow.setOnGround(true);
        lvl.addFreshEntity(phCow);
        EntityDisguiseManager.applyDisguise(sp, phCow, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COW)));
        UniversalMountManager.applySteeringVector(sp, phCow, 1.0F, 0.0F, false, false);
        double ridePhantomCowVy = phCow.getDeltaMovement().y;
        phCow.discard();
        check("N06_RIDE_DISGUISED_PIG_AS_PHANTOM_FLIES_AND_PHANTOM_AS_COW_GROUNDED",
                ridePigPhantomVy >= 0.25 && ridePhantomCowVy <= 0.05,
                String.format(Locale.US, "pigAsPhantomVy=%.2f phantomAsCowVy=%.2f", ridePigPhantomVy, ridePhantomCowVy));
    }

    private static void runTradingVariantsAndEdgeCasesServerSuite(ServerPlayer sp) {
        ServerLevel lvl = sp.level();
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        boolean prevSurv = cfg.survivalUnlockMode;
        var prevUnlocks = new java.util.LinkedHashSet<>(cfg.unlockedMorphs);
        try {
            cfg.survivalUnlockMode = true;
            cfg.unlockedMorphs.clear();
            var babyZ = EntityTypes.ZOMBIE.create(lvl, EntitySpawnReason.COMMAND);
            babyZ.setBaby(true);
            babyZ.setPos(arenaOrigin.getX() + 2.0, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
            lvl.addFreshEntity(babyZ);
            babyZ.hurtServer(lvl, lvl.damageSources().playerAttack(sp), 500.0F);
            boolean unlockedZombie = cfg.isUnlocked("mob:minecraft:zombie");
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE), 0);
            float adultH = sp.getBbHeight();
            int babyVar = MobVariantRegistry.withBabyFlag(0, true);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE), babyVar);
            float babyH = sp.getBbHeight();
            check("E03_BABY_MOB_UNLOCK_SYNCS_ADULT_AND_BABY_HITBOX",
                    unlockedZombie && babyH < adultH * 0.65F && babyH > 0.5F,
                    String.format(Locale.US, "unlocked=%s adultH=%.2f babyH=%.2f", unlockedZombie, adultH, babyH));
        } finally {
            cfg.survivalUnlockMode = prevSurv;
            cfg.unlockedMorphs.clear();
            cfg.unlockedMorphs.addAll(prevUnlocks);
        }

        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER), 17);
        boolean vilTradable = MorphTradingManager.isTradableVillagerMorph(MorphManager.get(sp.getUUID(), false));
        boolean openedTrade = MorphTradingManager.tryOpenVillagerTrade(sp, sp);
        sp.closeContainer();
        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIGLIN), 0);
        boolean piglinMorph = MorphTradingManager.isPiglinMorph(MorphManager.get(sp.getUUID(), false));
        boolean bartered = MorphTradingManager.tryHandBarterPiglin(sp, sp, new ItemStack(Items.GOLD_INGOT));
        for (ItemEntity ie : lvl.getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(6.0))) ie.discard();
        check("E04_VILLAGER_SELF_TRADE_AND_PIGLIN_SELF_BARTER",
                vilTradable && openedTrade && piglinMorph && bartered,
                "vilTradable=" + vilTradable + " trade=" + openedTrade + " piglin=" + piglinMorph + " barter=" + bartered);

        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIG), 0);
        boolean needsSaddle = MorphInteractionManager.requiresSaddleToRide(MorphManager.get(sp.getUUID(), false));
        boolean unsaddled = !MorphInteractionManager.isSaddledMount(MorphManager.get(sp.getUUID(), false));
        boolean appliedSaddle = MorphInteractionManager.tryApplySaddle(sp, sp, new ItemStack(Items.SADDLE));
        boolean nowSaddled = MorphInteractionManager.isSaddledMount(MorphManager.get(sp.getUUID(), false));
        boolean carrotLure = MorphInteractionManager.isLureStickFor(EntityTypes.PIG, new ItemStack(Items.CARROT_ON_A_STICK));
        boolean fungusLure = MorphInteractionManager.isLureStickFor(EntityTypes.STRIDER, new ItemStack(Items.WARPED_FUNGUS_ON_A_STICK));
        check("E05_CARROT_STICK_STEERING_AND_SADDLE_REQUIREMENT",
                needsSaddle && unsaddled && appliedSaddle && nowSaddled && carrotLure && fungusLure,
                "req=" + needsSaddle + " applied=" + appliedSaddle + " saddled=" + nowSaddled + " lures=" + carrotLure + "/" + fungusLure);

        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREAKING), 0);
        MorphManager.setMorphScale(sp, 0.001F);
        float tinyH = sp.getBbHeight();
        MorphManager.setMorphScale(sp, 4.0F);
        float giantH = sp.getBbHeight();
        MorphManager.setMorphScale(sp, 1.0F);
        check("E06_CREAKING_SCALE_TINY_TO_GIANT_HITBOX", tinyH < 0.35F && giantH > 8.0F,
                String.format(Locale.US, "tinyH=%.3f giantH=%.2f", tinyH, giantH));

        sp.getInventory().clearContent();
        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON), 0);
        boolean hasBoundBow = BoundWeaponManager.isBoundWeapon(sp.getMainHandItem());
        MorphManager.morphIntoMobForced(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COW), 0);
        boolean strippedOnCow = !BoundWeaponManager.isBoundWeapon(sp.getMainHandItem());
        MorphManager.morphIntoHuman(sp);
        check("E07_BOUND_WEAPON_SYNC_AND_CLEANUP", hasBoundBow && strippedOnCow,
                "hasBoundBow=" + hasBoundBow + " strippedOnCow=" + strippedOnCow);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void runDisguisedRenderAndUiClientTests(Minecraft mc) {
        EntityRenderDispatcher disp = mc.getEntityRenderDispatcher();
        LivingEntityRenderState src = new LivingEntityRenderState();
        src.ageInTicks = 40.0F;
        src.walkAnimationSpeed = 0.6F;
        src.walkAnimationPos = 8.0F;
        src.isInWater = false;
        EntityDisguiseStateAccess acc = (EntityDisguiseStateAccess) src;
        acc.voxelshift$setEntityUuid(UUID.randomUUID());
        acc.voxelshift$setMobAnimFlags(0.0F, false, false, false);

        EntityType<?>[] types = {
                EntityTypes.AXOLOTL, EntityTypes.TURTLE, EntityTypes.CREAKING, EntityTypes.BREEZE, EntityTypes.SLIME
        };
        boolean axOk = false, turOk = false, crkOk = false, brzOk = false, slmOk = false;
        for (EntityType<?> t : types) {
            Entity dummy = MorphEntityRenderHandler.getOrCreateDummy(UUID.randomUUID(), t, mc.level);
            EntityRenderer ren = disp.getRenderer(dummy);
            EntityRenderState st = EntityDisguiseRenderHandler.extractTargetMobState(src, acc, t, UUID.randomUUID(), dummy, ren);
            if (st instanceof AxolotlRenderState a) axOk = a.onGroundFactor > 0.9F && a.inWaterFactor < 0.1F;
            if (st instanceof TurtleRenderState tr) turOk = tr.isOnLand;
            if (st instanceof CreakingRenderState c) crkOk = c.canMove && c.eyesGlowing;
            if (st instanceof BreezeRenderState b) brzOk = b.idle.isStarted();
            if (st instanceof SlimeRenderState s) slmOk = s.size == 2;
        }
        check("E01_DISGUISED_AXOLOTL_TURTLE_CREAKING_BREEZE_SLIME_RENDER",
                axOk && turOk && crkOk && brzOk && slmOk,
                "ax=" + axOk + " tur=" + turOk + " crk=" + crkOk + " brz=" + brzOk + " slm=" + slmOk);

        var chicken = (LivingEntity) EntityTypes.CHICKEN.create(mc.level, EntitySpawnReason.COMMAND);
        EntityDisguiseManager.setClientDisguise(chicken.getUUID(),
                EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM), 1.0F));
        LivingEntityRenderState cSt = new LivingEntityRenderState();
        cSt.shadowRadius = 0.3F;
        EntityDisguiseRenderHandler.extractForMob(chicken, cSt, 0.5F);
        float chickAsGolemShadow = cSt.shadowRadius;
        EntityDisguiseManager.setClientDisguise(chicken.getUUID(), EntityDisguiseData.NONE);

        var golem = (LivingEntity) EntityTypes.IRON_GOLEM.create(mc.level, EntitySpawnReason.COMMAND);
        EntityDisguiseManager.setClientDisguise(golem.getUUID(),
                EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CHICKEN), 1.0F));
        LivingEntityRenderState gSt = new LivingEntityRenderState();
        gSt.shadowRadius = 0.7F;
        EntityDisguiseRenderHandler.extractForMob(golem, gSt, 0.5F);
        float golemAsChickShadow = gSt.shadowRadius;
        EntityDisguiseManager.setClientDisguise(golem.getUUID(), EntityDisguiseData.NONE);

        check("E02_DISGUISED_SHADOW_RADIUS_MATCHES_BODY",
                chickAsGolemShadow >= 0.65F && golemAsChickShadow <= 0.25F,
                String.format(Locale.US, "chickAsGolem=%.2f golemAsChick=%.2f", chickAsGolemShadow, golemAsChickShadow));

        boolean langParity = false;
        int enCount = 0, viCount = 0;
        try (var enIn = VoxelShiftMod.class.getResourceAsStream("/assets/voxelshift/lang/en_us.json");
             var viIn = VoxelShiftMod.class.getResourceAsStream("/assets/voxelshift/lang/vi_vn.json")) {
            if (enIn != null && viIn != null) {
                var enObj = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(enIn, StandardCharsets.UTF_8)).getAsJsonObject();
                var viObj = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(viIn, StandardCharsets.UTF_8)).getAsJsonObject();
                enCount = enObj.size();
                viCount = viObj.size();
                langParity = enObj.keySet().equals(viObj.keySet()) && enObj.has("voxelshift.ui.cam_auto") && enObj.has("voxelshift.ui.fov_auto");
            }
        } catch (Throwable ignored) {
        }
        MorphData crkAnim = mobData(EntityTypes.CREAKING, 4.0F);
        MorphManager.setClientState(mc.player.getUUID(), crkAnim);
        AvatarRenderState avSt = new AvatarRenderState();
        avSt.walkAnimationSpeed = 0.6F;
        avSt.ageInTicks = 40.0F;
        MorphEntityRenderHandler.extractMorphState(mc.player, avSt, 0.5F);
        EntityRenderState extractedCrk = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) avSt).voxelshift$getMobRenderState();
        boolean crkAnimOk = (extractedCrk instanceof CreakingRenderState crs) && crs.canMove;
        MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
        check("E08_LANG_PARITY_AND_CREAKING_4X_ANIM", langParity && crkAnimOk,
                "lang=" + langParity + "(" + enCount + "/" + viCount + ") creaking4xMove=" + crkAnimOk);
    }

    private static void writeReportAndExit(Minecraft mc) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== VOXELSHIFT 4.7.1 EXPANDED DEEP TEST REPORT ===\n");
        sb.append("PASSED: ").append(passed).append(" | FAILED: ").append(failed).append("\n\n");
        for (String line : REPORT) sb.append(line).append("\n");
        VoxelShiftMod.LOGGER.info("\n{}", sb);
        try {
            Path out = mc.gameDirectory.toPath().resolve("voxelshift_471_deep_report.txt");
            Files.writeString(out, sb.toString());
        } catch (Throwable ignored) {
        }
        mc.stop();
    }
}
