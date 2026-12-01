package com.darkhunter.voxelshift.client.test;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.render.BlockPixelHoleScanner;
import com.darkhunter.voxelshift.client.render.SkinVoxelSampler;
import com.darkhunter.voxelshift.client.render.VoxelSwarmAnimator;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.AdaptiveInstinctManager;
import com.darkhunter.voxelshift.morph.BoundWeaponManager;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.SwarmForm;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class VoxelShift47Tester {
    private static boolean worldLaunched = false;
    private static int bootDelay = 20;
    private static int stage = 0;
    private static int waitTicks = 0;
    private static final List<String> REPORT = new ArrayList<>();
    private static int passed = 0;
    private static int failed = 0;
    private static BlockPos arenaOrigin = new BlockPos(0, 100, 0);
    private static SkeletonHorse testHorse = null;
    private static Zombie testTargetZombie = null;

    public static void register() {
        VoxelShiftMod.LOGGER.info("[TEST47] VoxelShift 4.7.0 focused feature test suite enabled!");
        ClientTickEvents.END_CLIENT_TICK.register(VoxelShift47Tester::onTick);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) passed++;
        else failed++;
        String line = (ok ? "[PASS] " : "[FAIL] ") + name + " — " + detail;
        REPORT.add(line);
        if (ok) VoxelShiftMod.LOGGER.info("[TEST47] {}", line);
        else VoxelShiftMod.LOGGER.error("[TEST47] {}", line);
    }

    private static void runOnServer(MinecraftServer server, java.util.function.Consumer<ServerPlayer> fn) {
        server.execute(() -> {
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (!players.isEmpty()) fn.accept(players.get(0));
        });
    }

    private static void grabShot(Minecraft mc, String fileName) {
        try {
            File dir = new File(mc.gameDirectory, "screenshots");
            dir.mkdirs();
            Screenshot.grab(mc.gameDirectory, fileName, mc.gameRenderer.mainRenderTarget(), 1,
                    msg -> VoxelShiftMod.LOGGER.info("[TEST47] Shot: {}", fileName));
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.warn("[TEST47] Shot error {}: {}", fileName, t.toString());
        }
    }

    private static void clearArea(ServerLevel lvl, BlockPos origin) {
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                lvl.setBlock(origin.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                lvl.setBlock(origin.offset(dx, -2, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 0; dy <= 10; dy++) {
                    lvl.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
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
                        "VoxelShift47Test",
                        GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false),
                        true,
                        WorldDataConfiguration.DEFAULT
                );
                mc.createWorldOpenFlows().createFreshLevel(
                        "VoxelShift47Test_" + System.currentTimeMillis(),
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
                if (mc.gui != null && mc.gui.screen() != null) mc.gui.setScreen(null);
                VoxelShiftConfig.get().survivalUnlockMode = false;
                VoxelShiftConfig.get().showMorphHud = true;
                VoxelShiftConfig.get().enableCreatureVision = false;

                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    arenaOrigin = new BlockPos(0, 110, 0);
                    clearArea(lvl, arenaOrigin);
                    sp.setGameMode(GameType.SURVIVAL);
                    sp.getInventory().clearContent();
                    sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                    sp.setYRot(0.0F);
                    sp.setXRot(0.0F);

                    long customItems = BuiltInRegistries.ITEM.keySet().stream()
                            .filter(id -> VoxelShiftMod.MOD_ID.equals(id.getNamespace())).count();
                    check("T01_NO_CUSTOM_MOD_ITEMS", customItems == 0, "voxelshift items in registry=" + customItems);
                    check("T02_SWARM_DENSITY_1280", SkinVoxelSampler.TARGET_VOXEL_COUNT == 1280,
                            "TARGET_VOXEL_COUNT=" + SkinVoxelSampler.TARGET_VOXEL_COUNT);

                    MorphManager.morphIntoSwarm(sp);
                });
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                stage = 1;
                waitTicks = 34;
            }
            case 1 -> {
                boolean syncedSurvival = VoxelShiftConfig.get().survivalUnlockMode;
                check("T17_MODE_AUTO_SYNC_ON_SURVIVAL", syncedSurvival, "survivalUnlockMode auto-synced=" + syncedSurvival);
                VoxelShiftConfig.get().survivalUnlockMode = false;
                grabShot(mc, "47_01_swarm_first_person.png");
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 2;
                waitTicks = 12;
            }
            case 2 -> {
                grabShot(mc, "47_02_swarm_skin_density.png");
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    BlockPos f1 = arenaOrigin.offset(-1, 0, 3);
                    BlockPos f2 = arenaOrigin.offset(0, 0, 3);
                    BlockPos f3 = arenaOrigin.offset(1, 0, 3);
                    BlockState fenceE = Blocks.CRIMSON_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true);
                    BlockState fenceEW = Blocks.CRIMSON_FENCE.defaultBlockState().setValue(FenceBlock.EAST, true).setValue(FenceBlock.WEST, true);
                    BlockState fenceW = Blocks.CRIMSON_FENCE.defaultBlockState().setValue(FenceBlock.WEST, true);
                    lvl.setBlock(f1, fenceE, 3);
                    lvl.setBlock(f2, fenceEW, 3);
                    lvl.setBlock(f3, fenceW, 3);

                    sp.teleportTo(f2.getX() + 0.12, f2.getY(), f2.getZ() + 0.48);
                    sp.setYRot(-25.0F);
                    sp.setXRot(18.0F);

                    var fenceCol = lvl.getBlockState(f2).getCollisionShape(lvl, f2, CollisionContext.of(sp));
                    check("T03_SWARM_FENCE_PHASE", fenceCol.isEmpty(), "crimson fence collision empty for Swarm=" + fenceCol.isEmpty());
                });
                stage = 3;
                waitTicks = 18;
            }
            case 3 -> {
                grabShot(mc, "47_03_swarm_crimson_fence.png");
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    BlockPos oakPos = arenaOrigin.offset(4, 0, 3);
                    BlockPos sprucePos = arenaOrigin.offset(6, 0, 3);
                    BlockState oakLower = Blocks.OAK_DOOR.defaultBlockState()
                            .setValue(DoorBlock.FACING, Direction.SOUTH)
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
                    BlockState oakUpper = oakLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
                    lvl.setBlock(oakPos, oakLower, 3);
                    lvl.setBlock(oakPos.above(), oakUpper, 3);

                    BlockState spruceLower = Blocks.SPRUCE_DOOR.defaultBlockState()
                            .setValue(DoorBlock.FACING, Direction.SOUTH)
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
                    BlockState spruceUpper = spruceLower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
                    lvl.setBlock(sprucePos, spruceLower, 3);
                    lvl.setBlock(sprucePos.above(), spruceUpper, 3);

                    boolean oakPhaseSwarm = lvl.getBlockState(oakPos).getCollisionShape(lvl, oakPos, CollisionContext.of(sp)).isEmpty()
                            && lvl.getBlockState(oakPos.above()).getCollisionShape(lvl, oakPos.above(), CollisionContext.of(sp)).isEmpty();
                    boolean spruceSolid = !lvl.getBlockState(sprucePos).getCollisionShape(lvl, sprucePos, CollisionContext.of(sp)).isEmpty();
                    var oakTopHoles = BlockPixelHoleScanner.getHoleInfo(oakUpper, lvl, oakPos.above(), Direction.Axis.Z);
                    var spruceTopHoles = BlockPixelHoleScanner.getHoleInfo(spruceUpper, lvl, sprucePos.above(), Direction.Axis.Z);

                    check("T04_OAK_DOOR_VS_SPRUCE_DOOR_HOLES",
                            oakPhaseSwarm && spruceSolid && oakTopHoles.hasHoles && !spruceTopHoles.hasHoles,
                            String.format("oakPhase=%s(holes=%d) spruceSolid=%s(holes=%d)",
                                    oakPhaseSwarm, oakTopHoles.count, spruceSolid, spruceTopHoles.count));

                    sp.teleportTo(oakPos.getX() + 0.5, oakPos.getY(), oakPos.getZ() + 0.14);
                    sp.setYRot(0.0F);
                    sp.setXRot(8.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 4;
                waitTicks = 18;
            }
            case 4 -> {
                grabShot(mc, "47_04_swarm_oak_door.png");
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    BlockPos oakPos = arenaOrigin.offset(4, 0, 3);
                    MorphManager.morphIntoHuman(sp);
                    MorphManager.setMorphScale(sp, 0.12F);
                    boolean tinyCanPhaseOak = lvl.getBlockState(oakPos).getCollisionShape(lvl, oakPos, CollisionContext.of(sp)).isEmpty();
                    check("T05_TINY_SCALE_OAK_DOOR_PHASE", tinyCanPhaseOak, "scale=0.12x oak door empty=" + tinyCanPhaseOak);

                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoSwarm(sp);

                    BlockPos gratePos = arenaOrigin.offset(-5, 0, 3);
                    BlockState grateState = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("copper_grate")).defaultBlockState();
                    lvl.setBlock(gratePos, grateState, 3);
                    lvl.setBlock(gratePos.above(), grateState, 3);
                    boolean gratePhase = lvl.getBlockState(gratePos).getCollisionShape(lvl, gratePos, CollisionContext.of(sp)).isEmpty();
                    check("T06_COPPER_GRATE_PHASE", gratePhase, "copper grate empty=" + gratePhase);
                    sp.teleportTo(gratePos.getX() + 0.5, gratePos.getY(), gratePos.getZ() + 0.5);
                    sp.setYRot(-30.0F);
                    sp.setXRot(14.0F);
                });
                stage = 5;
                waitTicks = 18;
            }
            case 5 -> {
                grabShot(mc, "47_05_swarm_copper_grate.png");
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    BlockPos pool = arenaOrigin.offset(-6, 0, -6);
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            lvl.setBlock(pool.offset(dx, -1, dz), Blocks.WATER.defaultBlockState(), 3);
                            lvl.setBlock(pool.offset(dx, -2, dz), Blocks.WATER.defaultBlockState(), 3);
                            lvl.setBlock(pool.offset(dx, -3, dz), Blocks.STONE.defaultBlockState(), 3);
                        }
                    }
                    sp.teleportTo(pool.getX() + 0.5, pool.getY() + 0.05, pool.getZ() + 0.5);
                    sp.setShiftKeyDown(true);
                    for (int t = 0; t < 6; t++) SwarmAdaptationEngine.tickServer(sp, MorphManager.get(sp));
                    MorphData md = MorphManager.get(sp);
                    SwarmForm sf = SwarmForm.fromMorphData(md);
                    boolean standsOnWaterWhileShifting = sp.canStandOnFluid(net.minecraft.world.level.material.Fluids.WATER.defaultFluidState());
                    check("T07_SWARM_BOAT_NO_SHIFT_DIVE",
                            sf == SwarmForm.BOAT && standsOnWaterWhileShifting,
                            "form=" + sf + " canStandOnWaterWhileShift=" + standsOnWaterWhileShifting);
                    sp.setShiftKeyDown(false);
                    sp.setYRot(-35.0F);
                    sp.setXRot(20.0F);
                });
                stage = 6;
                waitTicks = 22;
            }
            case 6 -> {
                grabShot(mc, "47_06_swarm_boat.png");
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    BlockPos tunnel = arenaOrigin.offset(6, 0, -6);
                    lvl.setBlock(tunnel.above(), Blocks.STONE.defaultBlockState(), 3);
                    sp.teleportTo(tunnel.getX() + 0.5, tunnel.getY(), tunnel.getZ() + 0.5);
                    for (int t = 0; t < 6; t++) SwarmAdaptationEngine.tickServer(sp, MorphManager.get(sp));
                    SwarmForm squeezeForm = SwarmForm.fromMorphData(MorphManager.get(sp));
                    check("T08_SWARM_1BLOCK_SQUEEZE", squeezeForm == SwarmForm.BLOCK_SQUEEZE, "1-block ceiling form=" + squeezeForm);

                    BlockPos wall = arenaOrigin.offset(0, 0, -8);
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dy = 0; dy <= 2; dy++) {
                            lvl.setBlock(wall.offset(dx, dy, 0), Blocks.STONE.defaultBlockState(), 3);
                        }
                    }
                    sp.teleportTo(wall.getX() + 0.5, wall.getY(), wall.getZ() + 4.5);
                    sp.setYRot(180.0F);
                    sp.setXRot(0.0F);
                    for (int t = 0; t < 4; t++) SwarmAdaptationEngine.tickServer(sp, MorphManager.get(sp));
                    SwarmAdaptationEngine.fireVoxelAccelerator(sp);
                    boolean carvedStone = lvl.getBlockState(wall.above()).isAir() || lvl.getBlockState(wall).isAir();
                    check("T09_SWARM_PARTICLE_ACCELERATOR", carvedStone, "wall center carved=" + carvedStone);

                    float hpBefore = sp.getHealth();
                    sp.hurtServer(lvl, lvl.damageSources().fall(), 5.0F);
                    boolean tookFallDmg = sp.getHealth() < hpBefore;
                    sp.setHealth(sp.getMaxHealth());
                    check("T10_SWARM_REAL_FALL_DAMAGE", tookFallDmg, "hpBefore=" + hpBefore + " tookFall=" + tookFallDmg);
                });
                stage = 7;
                waitTicks = 12;
            }
            case 7 -> {
                grabShot(mc, "47_07_swarm_accelerator_carved.png");
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    sp.getInventory().clearContent();
                    sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                    testTargetZombie = EntityTypes.ZOMBIE.create(lvl, EntitySpawnReason.COMMAND);
                    if (testTargetZombie != null) {
                        testTargetZombie.setNoAi(true);
                        testTargetZombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
                        testTargetZombie.setPos(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() - 5.5);
                        lvl.addFreshEntity(testTargetZombie);
                    }
                    sp.setYRot(180.0F);
                    sp.setXRot(-2.0F);
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON));
                    BoundWeaponManager.syncBoundWeapon(sp, MorphManager.get(sp));
                    ItemStack main = sp.getMainHandItem();
                    boolean hasBoundBow = BoundWeaponManager.isBoundWeapon(main);
                    sp.drop(false);
                    boolean stillHasBow = BoundWeaponManager.isBoundWeapon(sp.getMainHandItem());
                    check("T11_BOUND_UNDROPPABLE_BOW", hasBoundBow && stillHasBow,
                            "hasBound=" + hasBoundBow + " stillHeld=" + stillHasBow);
                });
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                stage = 8;
                waitTicks = 28;
            }
            case 8 -> {
                grabShot(mc, "47_08_skeleton_trajectory.png");
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    if (testTargetZombie != null) {
                        testTargetZombie.discard();
                        testTargetZombie = null;
                    }
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COD));
                    sp.setHealth(sp.getMaxHealth());
                    AdaptiveInstinctManager.tickAdaptiveInstinct(sp, MorphManager.get(sp));
                    boolean stayedCod = BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COD).equals(MorphManager.get(sp).entityTypeId());
                    check("T12_FISH_NO_IRON_GOLEM_BUG", stayedCod, "cod stayed cod=" + stayedCod + " actual=" + MorphManager.get(sp).entityTypeId());

                    boolean bowCleared = !BoundWeaponManager.isBoundWeapon(sp.getMainHandItem());
                    check("T13_BOUND_WEAPON_CLEARED_ON_CHANGE", bowCleared, "bound bow cleared=" + bowCleared);

                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SLIME));
                    sp.setOnGround(true);
                    sp.setDeltaMovement(0.22, 0.0, 0.0);
                    com.darkhunter.voxelshift.morph.MobTraitEngine.tickClientMovement(sp, MorphManager.get(sp));
                    boolean slimeHopped = sp.getDeltaMovement().y > 0.25;
                    check("T14_SLIME_AUTO_HOP", slimeHopped, "slime velY=" + String.format("%.2f", sp.getDeltaMovement().y));

                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER));
                    testHorse = EntityTypes.SKELETON_HORSE.create(lvl, EntitySpawnReason.COMMAND);
                    if (testHorse != null) {
                        testHorse.setPos(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 2.0);
                        lvl.addFreshEntity(testHorse);
                        PossessionManager.possessMob(sp, testHorse);
                    }
                    sp.setYRot(-35.0F);
                    sp.setXRot(12.0F);
                });
                stage = 9;
                waitTicks = 30;
            }
            case 9 -> {
                grabShot(mc, "47_09_skeleton_horse_imprint.png");
                runOnServer(server, sp -> {
                    PossessionManager.ejectHost(sp, true);
                    Identifier restored = MorphManager.get(sp).entityTypeId();
                    boolean restoredCreeper = BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER).equals(restored);
                    check("T15_POSSESSION_RESTORES_PREV_MORPH", restoredCreeper, "restored=" + restored);
                    if (testHorse != null) {
                        testHorse.discard();
                        testHorse = null;
                    }

                    MorphManager.morphIntoBlock(sp, Blocks.LAVA.defaultBlockState(), 0.0F);
                    var lavaInfo = LivingBlockEngine.describeSkill(Blocks.LAVA.defaultBlockState());
                    LivingBlockEngine.executeBlockSkill(sp, MorphManager.get(sp));
                    boolean lavaSkill = lavaInfo != null && !lavaInfo.name().isEmpty();
                    check("T16_ANIMATED_LAVA_MORPH_AND_SKILL", lavaSkill, "lava skill=" + (lavaInfo != null ? lavaInfo.name() : "null"));
                    sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 0.5);
                    sp.setYRot(180.0F);
                    sp.setXRot(14.0F);
                });
                stage = 10;
                waitTicks = 30;
            }
            case 10 -> {
                grabShot(mc, "47_10_lava_block_morph.png");
                runOnServer(server, sp -> {
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ILLUSIONER));
                    sp.setYRot(0.0F);
                    sp.setXRot(8.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 11;
                waitTicks = 30;
            }
            case 11 -> {
                grabShot(mc, "47_11_illusioner_idle.png");
                runOnServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    var slime = EntityTypes.SLIME.create(lvl, EntitySpawnReason.COMMAND);
                    if (slime != null) {
                        slime.setSize(2, true);
                        slime.setPos(arenaOrigin.getX() + 2.5, arenaOrigin.getY(), arenaOrigin.getZ() + 2.5);
                        lvl.addFreshEntity(slime);
                        com.darkhunter.voxelshift.morph.EntityDisguiseManager.applyDisguise(
                                sp, slime, com.darkhunter.voxelshift.morph.EntityDisguiseData.mob(
                                        BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COW)));
                        boolean sup = com.darkhunter.voxelshift.morph.EntityDisguiseManager.shouldSuppressNativeHop(slime);
                        double sx0 = slime.getX(), sz0 = slime.getZ();
                        double maxVy = 0.0;
                        slime.setOnGround(true);
                        slime.jumpFromGround();
                        maxVy = Math.max(maxVy, slime.getDeltaMovement().y);
                        for (int t = 0; t < 25; t++) {
                            com.darkhunter.voxelshift.morph.EntityDisguiseManager.tickDisguisedMobs(lvl);
                            slime.setPos(slime.getX() + slime.getDeltaMovement().x, slime.getY(), slime.getZ() + slime.getDeltaMovement().z);
                            slime.jumpFromGround();
                            maxVy = Math.max(maxVy, slime.getDeltaMovement().y);
                        }
                        double walked = Math.hypot(slime.getX() - sx0, slime.getZ() - sz0);
                        check("T18_SLIME_DISGUISED_AS_COW_NO_HOP", sup && maxVy <= 0.12 && walked > 0.25,
                                String.format("suppress=%s maxVy=%.2f walked=%.2f", sup, maxVy, walked));
                        slime.discard();
                    }

                    MorphManager.morphIntoHuman(sp);
                    MorphManager.setMorphScale(sp, 4.5F);
                    var golem = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
                    if (golem != null) {
                        golem.setPos(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() - 4.5);
                        golem.setNoAi(true);
                        lvl.addFreshEntity(golem);
                        com.darkhunter.voxelshift.morph.PolymorphEngine.swapAppearanceWithEntity(sp, golem, true);
                        var gd = com.darkhunter.voxelshift.morph.EntityDisguiseManager.get(golem);
                        boolean carriedScale = gd.isActive() && Math.abs(gd.scale() - 4.5F) < 0.05F
                                && golem.getBbHeight() > 6.0F && golem.getMaxHealth() > 140.0F;
                        boolean playerResetToOne = Math.abs(MorphManager.get(sp).morphScale() - 1.0F) < 0.05F;
                        com.darkhunter.voxelshift.morph.PolymorphEngine.swapAppearanceWithEntity(sp, golem, false);
                        boolean playerGotScaleBack = Math.abs(MorphManager.get(sp).morphScale() - 4.5F) < 0.05F;
                        check("T19_BIG_SCALE_BODY_SWAP_CARRIES_SCALE",
                                carriedScale && playerResetToOne && playerGotScaleBack,
                                String.format("golemScale=%.2f golemH=%.2f golemHp=%.1f backScale=%.2f",
                                        gd.scale(), golem.getBbHeight(), golem.getMaxHealth(), MorphManager.get(sp).morphScale()));

                        MorphManager.setMorphScale(sp, 3.0F);
                        MorphManager.morphIntoHuman(sp);
                        com.darkhunter.voxelshift.morph.PolymorphEngine.swapAppearanceWithEntity(sp, golem, false);
                        golem.setAggressive(true);
                        golem.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() - 5.5);
                        golem.setYRot(0.0F);
                        golem.yBodyRot = 0.0F;
                        golem.setYHeadRot(0.0F);
                        sp.teleportTo(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 2.5);
                        sp.setYRot(180.0F);
                        sp.setXRot(-10.0F);
                        sp.connection.teleport(arenaOrigin.getX() + 0.5, arenaOrigin.getY(), arenaOrigin.getZ() + 2.5, 180.0F, -10.0F);
                        check("T20_PLAYER_DISGUISE_SCALE_AND_ARMS_READY",
                                Math.abs(com.darkhunter.voxelshift.morph.EntityDisguiseManager.get(golem).scale() - 3.0F) < 0.05F,
                                "golem disguised scale=" + com.darkhunter.voxelshift.morph.EntityDisguiseManager.get(golem).scale());
                    }
                });
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                stage = 12;
                waitTicks = 22;
            }
            case 12 -> {
                var scr = com.darkhunter.voxelshift.client.gui.MorphCatalogScreen.forTargetMobTransform(999, "Slime");
                check("T21_DIRECT_TARGET_TRANSFORM_SCREEN", scr != null && scr.isDisguiseBrushPickerMode(),
                        "forTargetMobTransform ready=" + (scr != null));
                grabShot(mc, "47_12_giant_golem_player_disguise_arms.png");
                writeReportAndExit(mc);
                stage = 99;
            }
            default -> {}
        }
    }

    private static void writeReportAndExit(Minecraft mc) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== VOXELSHIFT 4.7.1 FOCUSED FEATURE TEST REPORT ===\n");
        sb.append("PASSED: ").append(passed).append(" | FAILED: ").append(failed).append("\n\n");
        for (String line : REPORT) sb.append(line).append("\n");
        VoxelShiftMod.LOGGER.info("\n{}", sb);
        try {
            Path out = mc.gameDirectory.toPath().resolve("voxelshift_47_report.txt");
            Files.writeString(out, sb.toString());
        } catch (Throwable ignored) {
        }
        mc.stop();
    }
}
