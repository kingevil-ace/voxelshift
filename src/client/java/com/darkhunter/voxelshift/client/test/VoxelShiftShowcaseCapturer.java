package com.darkhunter.voxelshift.client.test;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.gui.ChimeraLabScreen;
import com.darkhunter.voxelshift.client.gui.MorphCatalogScreen;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.io.File;
import java.util.List;
import java.util.Locale;

public final class VoxelShiftShowcaseCapturer {
    private static boolean worldLaunched = false;
    private static int bootDelay = 20;
    private static int stage = 0;
    private static int waitTicks = 0;
    private static int clipFrame = 0;
    private static BlockPos origin = new BlockPos(0, 80, 0);

    public static void register() {
        VoxelShiftMod.LOGGER.info("[SHOWCASE] VoxelShift 4.8.0 live showcase capturer enabled!");
        ClientTickEvents.END_CLIENT_TICK.register(VoxelShiftShowcaseCapturer::onTick);
    }

    private static Identifier idOf(EntityType<?> t) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(t);
    }

    private static ChimeraSpec makeHeroChimera() {
        return new ChimeraSpec(
                "Apex Dragon-Warden",
                idOf(EntityTypes.WARDEN),
                idOf(EntityTypes.BLAZE),
                idOf(EntityTypes.IRON_GOLEM),
                idOf(EntityTypes.WARDEN),
                idOf(EntityTypes.ENDER_DRAGON),
                idOf(EntityTypes.WARDEN),
                idOf(EntityTypes.ENDER_DRAGON),
                idOf(EntityTypes.IRON_GOLEM)
        );
    }

    private static void grab(Minecraft mc, String fileName) {
        try {
            File dir = new File(mc.gameDirectory, "screenshots");
            dir.mkdirs();
            Screenshot.grab(mc.gameDirectory, fileName, mc.gameRenderer.mainRenderTarget(), 1,
                    msg -> VoxelShiftMod.LOGGER.info("[SHOWCASE] Saved {}", fileName));
        } catch (Throwable ignored) {
        }
    }

    private static void runServer(MinecraftServer server, java.util.function.Consumer<ServerPlayer> fn) {
        server.execute(() -> {
            List<ServerPlayer> ps = server.getPlayerList().getPlayers();
            if (!ps.isEmpty()) {
                try {
                    fn.accept(ps.get(0));
                } catch (Throwable t) {
                    VoxelShiftMod.LOGGER.error("[SHOWCASE] Server error", t);
                }
            }
        });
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
                        "VoxelShiftShowcase",
                        GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false),
                        true,
                        WorldDataConfiguration.DEFAULT
                );
                mc.createWorldOpenFlows().createFreshLevel(
                        "VoxelShiftShowcase_" + System.currentTimeMillis(),
                        settings,
                        WorldOptions.testWorldWithRandomSeed(),
                        WorldPresets::createTestWorldDimensions,
                        null
                );
            }
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (stage == 0 && mc.gui != null && mc.gui.screen() != null) return;
        try {
            mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
        } catch (Throwable ignored) {
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        MinecraftServer server = mc.getSingleplayerServer();
        switch (stage) {
            case 0 -> {
                VoxelShiftConfig cfg = VoxelShiftConfig.get();
                cfg.thirdPersonCamDistance = -1.0F;
                cfg.thirdPersonFov = -1.0F;
                cfg.showMorphHud = true;
                runServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    origin = sp.blockPosition();
                    for (int dx = -12; dx <= 12; dx++) {
                        for (int dz = -12; dz <= 12; dz++) {
                            lvl.setBlock(origin.offset(dx, -1, dz), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                            for (int dy = 0; dy <= 8; dy++) {
                                lvl.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                            }
                        }
                    }
                    for (int dx = -5; dx <= 5; dx++) {
                        lvl.setBlock(origin.offset(dx, -1, 4), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                        lvl.setBlock(origin.offset(dx, 0, 4), Blocks.POWERED_RAIL.defaultBlockState(), 3);
                    }
                    for (int dy = 0; dy <= 3; dy++) {
                        lvl.setBlock(origin.offset(-3, dy, 6), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
                        lvl.setBlock(origin.offset(3, dy, 6), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
                    }
                    for (int dx = -3; dx <= 3; dx++) {
                        lvl.setBlock(origin.offset(dx, 4, 6), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
                    }
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dy = 0; dy <= 3; dy++) {
                            if (dx == 0 && dy <= 1) continue;
                            lvl.setBlock(origin.offset(dx, dy, 6), Blocks.IRON_BARS.defaultBlockState(), 3);
                        }
                    }
                    lvl.setBlock(origin.offset(0, 0, 6), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
                    lvl.setBlock(origin.offset(0, 1, 6), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);

                    for (int dx = 5; dx <= 9; dx++) {
                        for (int dz = -3; dz <= 3; dz++) {
                            lvl.setBlock(origin.offset(dx, -1, dz), Blocks.WATER.defaultBlockState(), 3);
                        }
                    }
                    for (int dx = -4; dx <= -2; dx++) {
                        for (int dy = 0; dy <= 3; dy++) {
                            for (int dz = -6; dz <= -4; dz++) {
                                lvl.setBlock(origin.offset(dx, dy, dz), Blocks.STONE_BRICKS.defaultBlockState(), 3);
                            }
                        }
                    }

                    sp.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
                    sp.setYRot(180.0F);
                    sp.setXRot(8.0F);
                    MorphManager.morphIntoSwarm(sp);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                waitTicks = 28;
                stage = 1;
            }
            case 1 -> {
                grab(mc, "vs_01_quantum_matrix_hero.png");
                runServer(server, sp -> {
                    sp.teleportTo(origin.getX() - 3.0, origin.getY(), origin.getZ() + 1.5);
                    sp.setYRot(180.0F);
                    sp.setXRot(4.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                clipFrame = 0;
                waitTicks = 14;
                stage = 2;
            }
            case 2 -> {
                if (clipFrame == 6) {
                    runServer(server, SwarmAdaptationEngine::fireVoxelAccelerator);
                }
                grab(mc, String.format(Locale.US, "vs_clip1_f%02d.png", clipFrame));
                clipFrame++;
                if (clipFrame >= 16) {
                    runServer(server, sp -> {
                        sp.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
                        sp.setYRot(180.0F);
                        sp.setXRot(8.0F);
                        MorphManager.morphIntoChimeraForced(sp, makeHeroChimera(), 1.35F);
                    });
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    waitTicks = 28;
                    stage = 3;
                } else {
                    waitTicks = 2;
                }
            }
            case 3 -> {
                grab(mc, "vs_04_chimera_live_action.png");
                mc.gui.setScreen(new ChimeraLabScreen(makeHeroChimera()));
                waitTicks = 14;
                stage = 4;
            }
            case 4 -> {
                grab(mc, "vs_02_chimera_lab.png");
                mc.gui.setScreen(new MorphCatalogScreen());
                waitTicks = 14;
                stage = 5;
            }
            case 5 -> {
                grab(mc, "vs_03_morph_studio_compact.png");
                mc.gui.setScreen(null);
                runServer(server, sp -> {
                    ServerLevel lvl = sp.level();
                    MorphManager.morphIntoMobForced(sp, idOf(EntityTypes.IRON_GOLEM), 0);
                    MorphManager.setMorphScale(sp, 3.2F);
                    sp.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() - 1.0);
                    sp.setYRot(0.0F);
                    sp.setXRot(12.0F);

                    var golemSlime = EntityTypes.IRON_GOLEM.create(lvl, EntitySpawnReason.COMMAND);
                    if (golemSlime != null) {
                        golemSlime.setPos(origin.getX() + 2.8, origin.getY(), origin.getZ() + 1.8);
                        golemSlime.setNoAi(true);
                        lvl.addFreshEntity(golemSlime);
                        EntityDisguiseManager.applyDisguise(sp, golemSlime, EntityDisguiseData.mob(idOf(EntityTypes.SLIME), 1.0F));
                    }
                    var vil = EntityTypes.VILLAGER.create(lvl, EntitySpawnReason.COMMAND);
                    if (vil != null) {
                        vil.setPos(origin.getX() - 2.4, origin.getY(), origin.getZ() + 1.5);
                        vil.setNoAi(true);
                        lvl.addFreshEntity(vil);
                    }
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                waitTicks = 26;
                stage = 6;
            }
            case 6 -> {
                grab(mc, "vs_05_giant_scale_and_disguise.png");
                runServer(server, sp -> {
                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoSwarm(sp);
                    sp.teleportTo(origin.getX() + 7.0, origin.getY(), origin.getZ() + 0.5);
                    sp.setYRot(0.0F);
                    sp.setXRot(12.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                clipFrame = 0;
                waitTicks = 20;
                stage = 7;
            }
            case 7 -> {
                grab(mc, String.format(Locale.US, "vs_clip2_f%02d.png", clipFrame));
                clipFrame++;
                if (clipFrame >= 12) {
                    waitTicks = 12;
                    stage = 8;
                } else {
                    waitTicks = 2;
                }
            }
            case 8 -> {
                VoxelShiftMod.LOGGER.info("[SHOWCASE] ALL SHOWCASE SHOTS & CLIP FRAMES CAPTURED!");
                mc.stop();
                stage = 9;
            }
        }
    }
}
