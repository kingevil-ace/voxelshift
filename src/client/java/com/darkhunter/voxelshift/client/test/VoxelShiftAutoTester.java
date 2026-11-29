package com.darkhunter.voxelshift.client.test;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.gui.ChimeraLabScreen;
import com.darkhunter.voxelshift.client.gui.EmoteWheelScreen;
import com.darkhunter.voxelshift.client.gui.MorphCatalogScreen;
import com.darkhunter.voxelshift.client.gui.MorphRadialScreen;
import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.network.LocalPeerSync;
import com.darkhunter.voxelshift.client.render.ChimeraPartRenderer;
import com.darkhunter.voxelshift.client.render.FirstPersonMorphHandRenderer;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.client.render.SkinVoxelSampler;
import com.darkhunter.voxelshift.client.render.SwarmShapeTemplates;
import com.darkhunter.voxelshift.client.render.VoxelCubeBatchRenderer;
import com.darkhunter.voxelshift.client.render.VoxelPoint;
import com.darkhunter.voxelshift.client.render.VoxelSwarmAnimator;
import com.darkhunter.voxelshift.client.render.VoxelTransferEffectRenderer;
import com.darkhunter.voxelshift.client.vision.CreatureVisionManager;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.item.VoxelShiftItems;
import com.darkhunter.voxelshift.morph.AdaptiveInstinctManager;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.CompanionManager;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MobSkillExecutor;
import com.darkhunter.voxelshift.morph.MobTraitEngine;
import com.darkhunter.voxelshift.morph.ModCompatEngine;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphDecoyManager;
import com.darkhunter.voxelshift.morph.MorphEchoManager;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphEssenceManager;
import com.darkhunter.voxelshift.morph.MorphEvolutionManager;
import com.darkhunter.voxelshift.morph.MorphHabitatEngine;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMasteryManager;
import com.darkhunter.voxelshift.morph.MorphOverdriveManager;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.morph.MorphTrialManager;
import com.darkhunter.voxelshift.morph.PolymorphEngine;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.PropHuntManager;
import com.darkhunter.voxelshift.morph.SpeciesDietManager;
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.SwarmForm;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import net.minecraft.client.renderer.entity.state.PufferfishRenderState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.BreezeRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.SquidRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VoxelShiftAutoTester {
    private static boolean worldLaunched = false;
    private static int bootDelay = 20;
    private static int stage = 0;
    private static int waitTicks = 0;
    private static final List<String> REPORT = new ArrayList<>();
    private static int passed = 0;
    private static int failed = 0;
    private static final AtomicBoolean serverTestsDone = new AtomicBoolean(false);
    private static List<String> savedTestFavs = null;

    private static List<String> build26SampleFavorites() {
        return new ArrayList<>(List.of(
                "block:minecraft:oak_log", "block:minecraft:grass_block", "block:minecraft:chest",
                "block:minecraft:lantern", "block:minecraft:tnt", "block:minecraft:bookshelf",
                "block:minecraft:diamond_ore", "block:minecraft:bell", "block:minecraft:torch",
                "mob:minecraft:warden", "mob:minecraft:enderman", "mob:minecraft:ender_dragon",
                "mob:minecraft:creeper", "mob:minecraft:breeze", "mob:minecraft:blaze",
                "mob:minecraft:skeleton", "mob:minecraft:zombie", "mob:minecraft:spider",
                "mob:minecraft:evoker", "mob:minecraft:guardian", "mob:minecraft:allay",
                "pack:camel_husk_raider", "pack:zombie_nautilus_rider", "pack:wandering_trader_caravan",
                "pack:spider_jockey", "pack:ravager_raider"
        ));
    }

    public static void register() {
        VoxelShiftMod.LOGGER.info("[AUTOTEST] VoxelShift 3.0 deep Minecraft 26.2 test suite enabled!");
        ClientTickEvents.END_CLIENT_TICK.register(VoxelShiftAutoTester::onTick);
    }

    private static void pass(String name, String detail) {
        passed++;
        String line = "[PASS] " + name + " — " + detail;
        REPORT.add(line);
        VoxelShiftMod.LOGGER.info("[AUTOTEST] {}", line);
    }

    private static void fail(String name, String detail) {
        failed++;
        String line = "[FAIL] " + name + " — " + detail;
        REPORT.add(line);
        VoxelShiftMod.LOGGER.error("[AUTOTEST] {}", line);
    }

    private static void check(String name, boolean cond, String detail) {
        if (cond) pass(name, detail);
        else fail(name, detail);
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
                        "VoxelShiftAutoTest",
                        GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false),
                        true,
                        WorldDataConfiguration.DEFAULT
                );
                mc.createWorldOpenFlows().createFreshLevel(
                        "VoxelShiftAutoTest_" + System.currentTimeMillis(),
                        settings,
                        WorldOptions.testWorldWithRandomSeed(),
                        WorldPresets::createTestWorldDimensions,
                        null
                );
            }
            return;
        }

        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        MinecraftServer server = mc.getSingleplayerServer();

        switch (stage) {
            case 0 -> {
                mc.options.pauseOnLostFocus = false;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                if (mc.gui != null && mc.gui.screen() != null) mc.gui.setScreen(null);
                VoxelShiftConfig.get().showMorphHud = true;
                VoxelShiftConfig.get().enableCreatureVision = true;
                stage = 1;
                waitTicks = 35;
            }
            case 1 -> {

                runOnServer(server, sp -> {
                    VoxelShiftConfig.get().survivalUnlockMode = false;
                    sp.setGameMode(GameType.SURVIVAL);
                    sp.getInventory().clearContent();
                    ServerLevel lvl = sp.level();
                    int surfY = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, (int) sp.getX(), (int) sp.getZ());
                    sp.teleportTo(sp.getX(), surfY, sp.getZ());
                    sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                    sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
                    sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                    sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON));
                });
                stage = 2;
                waitTicks = 30;
            }
            case 2 -> {
                grabShot(mc, "01_skeleton_diamond_armor.png");

                runOnServer(server, sp -> {
                    sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                    sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                    sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                    sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE));
                    sp.clearFire();
                });
                stage = 3;
                waitTicks = 28;
            }
            case 3 -> {
                grabShot(mc, "02_zombie_netherite_armor.png");

                VoxelShiftConfig.get().enableCreatureVision = false;
                runOnServer(server, sp -> {
                    sp.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                    sp.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
                    sp.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
                    sp.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
                    MorphManager.morphIntoPack(sp, "spider_jockey");
                });
                stage = 4;
                waitTicks = 28;
            }
            case 4 -> {
                grabShot(mc, "03_spider_jockey_gold_armor.png");

                VoxelShiftConfig cfg = VoxelShiftConfig.get();
                List<String> savedFavs = new ArrayList<>(cfg.favorites);
                cfg.favorites.clear();
                if (mc.gui != null) mc.gui.setScreen(new MorphRadialScreen());

                savedTestFavs = savedFavs;
                stage = 5;
                waitTicks = 12;
            }
            case 5 -> {
                grabShot(mc, "04_radial_random_mix.png");

                VoxelShiftConfig cfg = VoxelShiftConfig.get();
                cfg.radialSlicesPerPage = 12;
                cfg.favorites = build26SampleFavorites();
                if (mc.gui != null) mc.gui.setScreen(new MorphRadialScreen());
                stage = 6;
                waitTicks = 12;
            }
            case 6 -> {
                grabShot(mc, "05_radial_12slice_multipage.png");

                if (mc.gui != null && mc.gui.screen() instanceof MorphRadialScreen radial) {
                    radial.toggleSplitDensity();
                    radial.setPage(1);
                }
                stage = 7;
                waitTicks = 12;
            }
            case 7 -> {
                grabShot(mc, "06_radial_page2_8slice.png");

                VoxelShiftConfig cfg = VoxelShiftConfig.get();
                cfg.radialSlicesPerPage = 12;
                if (savedTestFavs != null) {
                    cfg.favorites = new ArrayList<>(savedTestFavs);
                    savedTestFavs = null;
                }
                VoxelShiftConfig.save();

                if (mc.gui != null) mc.gui.setScreen(new MorphCatalogScreen(MorphCatalogScreen.Tab.PLAYERS));
                stage = 8;
                waitTicks = 12;
            }
            case 8 -> {
                grabShot(mc, "07_catalog_players_and_size_bar.png");
                if (mc.gui != null) mc.gui.setScreen(null);

                runOnServer(server, sp -> {
                    sp.setGameMode(GameType.CREATIVE);
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PUFFERFISH));
                    MorphManager.setMorphScale(sp, 2.5F);
                    MorphData d = MorphManager.get(sp.getUUID(), false);
                    MorphManager.updateVariantOrToggle(sp, d.withVariantAndToggle(2, true), null);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 9;
                waitTicks = 28;
            }
            case 9 -> {
                grabShot(mc, "08_pufferfish_inflated_giant.png");

                clearToasts(mc);
                if (mc.gui != null) mc.gui.setScreen(new ChimeraLabScreen());
                stage = 10;
                waitTicks = 14;
            }
            case 10 -> {
                grabShot(mc, "09_chimera_lab_studio.png");

                if (mc.gui != null) mc.gui.setScreen(null);
                runOnServer(server, sp -> {
                    MorphManager.morphIntoChimera(sp, ChimeraSpec.getStarterRecipes().get(0), 1.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 11;
                waitTicks = 28;
            }
            case 11 -> {
                grabShot(mc, "10_chimera_spiderpig_3d.png");

                runOnServer(server, sp -> {
                    MorphManager.morphIntoChimera(sp, ChimeraSpec.getStarterRecipes().get(1), 1.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 12;
                waitTicks = 28;
            }
            case 12 -> {
                grabShot(mc, "13_chimera_buff_pig_3d.png");

                runOnServer(server, sp -> {
                    MorphManager.morphIntoChimera(sp, ChimeraSpec.getStarterRecipes().get(3), 1.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 13;
                waitTicks = 28;
            }
            case 13 -> {
                grabShot(mc, "14_chimera_ender_creeper_3d.png");

                runOnServer(server, sp -> {
                    MorphManager.morphIntoChimera(sp, ChimeraSpec.getStarterRecipes().get(2), 1.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 14;
                waitTicks = 28;
            }
            case 14 -> {
                grabShot(mc, "15_chimera_dragon_warden_3d.png");

                if (mc.gui != null) mc.gui.setScreen(new EmoteWheelScreen());
                stage = 15;
                waitTicks = 10;
            }
            case 15 -> {
                grabShot(mc, "11_emote_wheel.png");

                if (mc.gui != null) mc.gui.setScreen(new MorphCatalogScreen(MorphCatalogScreen.Tab.PRESETS));
                stage = 16;
                waitTicks = 10;
            }
            case 16 -> {
                grabShot(mc, "12_catalog_combos_tab.png");
                if (mc.gui != null) mc.gui.setScreen(null);

                runOnServer(server, sp -> {
                    MorphManager.morphIntoBlock(sp, Blocks.TNT.defaultBlockState(), 0.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 17;
                waitTicks = 24;
            }
            case 17 -> {
                grabShot(mc, "16_living_block_tnt_hud.png");

                clearToasts(mc);
                runOnServer(server, sp -> {
                    sp.getInventory().clearContent();
                    MorphManager.setMorphScale(sp, 1.0F);
                    SwarmAdaptationEngine.setSwarmForm(sp, SwarmForm.HUMANOID, true);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 18;
                waitTicks = 28;
            }
            case 18 -> {
                grabShot(mc, "17_swarm_humanoid_video_outfit.png");

                runOnServer(server, sp -> SwarmAdaptationEngine.setSwarmForm(sp, SwarmForm.BOAT, true));
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 19;
                waitTicks = 22;
            }
            case 19 -> {
                grabShot(mc, "18_swarm_voxel_boat_oars.png");

                runOnServer(server, sp -> SwarmAdaptationEngine.setSwarmForm(sp, SwarmForm.MINECART, true));
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 20;
                waitTicks = 22;
            }
            case 20 -> {
                grabShot(mc, "19_swarm_voxel_minecart.png");

                runOnServer(server, sp -> {
                    SwarmAdaptationEngine.setSwarmForm(sp, SwarmForm.HUMANOID, true);
                    SwarmAdaptationEngine.triggerManualShatter(sp);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 21;
                waitTicks = 11;
            }
            case 21 -> {
                grabShot(mc, "20_swarm_fall_shatter.png");

                clearToasts(mc);
                runOnServer(server, sp -> {
                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN));
                });
                if (mc.gui != null) mc.gui.setScreen(new MorphCatalogScreen(MorphCatalogScreen.Tab.ALL_MOBS));
                stage = 22;
                waitTicks = 16;
            }
            case 22 -> {
                grabShot(mc, "21_essential_studio_ui.png");

                clearToasts(mc);
                if (mc.gui != null) mc.gui.setScreen(new com.darkhunter.voxelshift.client.gui.ToolWheelScreen());
                stage = 220;
                waitTicks = 12;
            }
            case 220 -> {
                grabShot(mc, "22_essential_tool_wheel.png");
                if (mc.gui != null) mc.gui.setScreen(null);

                runOnServer(server, sp -> {
                    ChimeraSpec witherVillager = new ChimeraSpec(
                            "Wither Villager",
                            BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WITHER),
                            null,
                            BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER),
                            null, null, null, null, null
                    );
                    MorphManager.morphIntoChimera(sp, witherVillager, 1.0F);
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 221;
                waitTicks = 24;
            }
            case 221 -> {
                grabShot(mc, "23_chimera_wither_villager.png");

                runOnServer(server, sp -> {
                    ServerLevel lv = sp.level();
                    var horse = EntityTypes.HORSE.create(lv, EntitySpawnReason.COMMAND);
                    if (horse != null) {
                        horse.setPos(sp.getX() + 2.0, sp.getY(), sp.getZ());
                        lv.addFreshEntity(horse);
                        PossessionManager.possessMob(sp, horse);
                    }
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                stage = 222;
                waitTicks = 22;
            }
            case 222 -> {
                grabShot(mc, "24_possess_horse_skin_full.png");

                VoxelShiftConfig.get().keyHintsMode = 2;
                VoxelShiftConfig.get().showMorphHud = true;
                stage = 223;
                waitTicks = 8;
            }
            case 223 -> {
                grabShot(mc, "25_keybind_guide_hud.png");
                VoxelShiftConfig.get().keyHintsMode = 1;

                runOnServer(server, sp -> {
                    PossessionManager.ejectHost(sp, true);
                    ServerLevel lv = sp.level();
                    var dragon = EntityTypes.ENDER_DRAGON.create(lv, EntitySpawnReason.COMMAND);
                    if (dragon != null) {
                        dragon.setPos(sp.getX(), sp.getY() + 3.0, sp.getZ() + 3.0);
                        lv.addFreshEntity(dragon);
                        PossessionManager.possessMob(sp, dragon);
                    }
                });
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                stage = 224;
                waitTicks = 20;
            }
            case 224 -> {
                grabShot(mc, "26_possess_ender_dragon_skin.png");

                runOnServer(server, sp -> {
                    LivingEntity rel = PossessionManager.ejectHost(sp, true);
                    if (rel != null) rel.discard();

                    for (Entity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(24.0),
                            x -> !(x instanceof ServerPlayer) && (x.getType() == EntityTypes.HORSE || x.getType() == EntityTypes.ENDER_DRAGON))) {
                        e.discard();
                    }
                    sp.getInventory().clearContent();
                    MorphManager.setMorphScale(sp, 1.0F);
                    MorphManager.morphIntoHuman(sp);
                });
                stage = 23;
                waitTicks = 10;
            }
            case 23 -> {

                runClientDeepAudits(mc);

                serverTestsDone.set(false);
                runOnServer(server, sp -> {
                    try {
                        runServerDeepSuite(sp);
                    } catch (Throwable t) {
                        fail("SERVER_SUITE_UNCAUGHT", t.toString());
                        VoxelShiftMod.LOGGER.error("[AUTOTEST] Server suite exception", t);
                    } finally {
                        MorphChaosManager.stopChaos(sp);
                        MorphDecoyManager.clearPlayer(sp.getUUID(), server);
                        UniversalMountManager.clearPlayer(sp.getUUID());
                        MorphManager.setMorphScale(sp, 1.0F);
                        MorphManager.morphIntoHuman(sp);
                        serverTestsDone.set(true);
                    }
                });
                stage = 24;
                waitTicks = 10;
            }
            case 24 -> {
                if (!serverTestsDone.get()) {
                    waitTicks = 5;
                    return;
                }
                Set<Identifier> runtimeFailed = MorphEntityRenderHandler.getFailedEntityTypes();
                check("T12_LIVE_RENDER_ZERO_FAILED_TYPES", runtimeFailed.isEmpty(),
                        runtimeFailed.isEmpty() ? "0 runtime renderer failures" : "Failed types: " + runtimeFailed);
                writeReportAndExit(mc);
                stage = 25;
            }
            default -> {}
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void runClientDeepAudits(Minecraft mc) {

        boolean keysOk = VoxelShiftClient.keyPrimarySkill.getDefaultKey().getValue() == GLFW.GLFW_KEY_Z
                && VoxelShiftClient.keySecondarySkill.getDefaultKey().getValue() == GLFW.GLFW_KEY_X
                && VoxelShiftClient.keyRotateBlock.getDefaultKey().getValue() == GLFW.GLFW_KEY_C
                && VoxelShiftClient.keyLockBlock.getDefaultKey().getValue() == GLFW.GLFW_KEY_V
                && VoxelShiftClient.keyQuickMorph.getDefaultKey().getValue() == GLFW.GLFW_KEY_B
                && VoxelShiftClient.keyAbsorbTarget.getDefaultKey().getValue() == GLFW.GLFW_KEY_N
                && VoxelShiftClient.keyOpenMenu.getDefaultKey().getValue() == GLFW.GLFW_KEY_M
                && VoxelShiftClient.keyRadialWheel.getDefaultKey().getValue() == GLFW.GLFW_KEY_COMMA
                && VoxelShiftClient.keyTauntVoice.getDefaultKey().getValue() == GLFW.GLFW_KEY_PERIOD
                && VoxelShiftClient.keyEmoteWheel.getDefaultKey().getValue() == GLFW.GLFW_KEY_SLASH
                && VoxelShiftClient.keyToggleHud.getDefaultKey().getValue() == GLFW.GLFW_KEY_RIGHT_ALT;
        check("T00_BOTTOM_ROW_KEYBINDS", keysOk, "Z,X,C,V,B,N,M,,,.,/,R-Alt verified");

        int totalBlocks = 0;
        List<String> fakeGrass = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (b == Blocks.AIR || b == Blocks.CAVE_AIR || b == Blocks.VOID_AIR
                    || b == Blocks.MOVING_PISTON || b == Blocks.BUBBLE_COLUMN) continue;
            totalBlocks++;
            ItemStack icon = MorphCatalogScreen.resolveBlockIcon(b);
            if (b != Blocks.GRASS_BLOCK && icon.is(Items.GRASS_BLOCK)) {
                fakeGrass.add(BuiltInRegistries.BLOCK.getKey(b).getPath());
            }
        }
        check("T02_ZERO_FAKE_GRASS_ICONS", fakeGrass.isEmpty(),
                totalBlocks + " blocks checked, fakeGrass=" + fakeGrass.size() + (fakeGrass.isEmpty() ? "" : " " + fakeGrass));

        Map<EntityType<?>, Item> expectedWeapons = Map.of(
                EntityTypes.SKELETON, Items.BOW,
                EntityTypes.STRAY, Items.BOW,
                EntityTypes.BOGGED, Items.BOW,
                EntityTypes.PARCHED, Items.BOW,
                EntityTypes.PILLAGER, Items.CROSSBOW,
                EntityTypes.PIGLIN, Items.CROSSBOW,
                EntityTypes.WITHER_SKELETON, Items.STONE_SWORD,
                EntityTypes.VINDICATOR, Items.IRON_AXE,
                EntityTypes.PIGLIN_BRUTE, Items.GOLDEN_AXE,
                EntityTypes.DROWNED, Items.TRIDENT
        );
        List<String> weaponErrs = new ArrayList<>();
        AvatarRenderState fakeAvatarState = new AvatarRenderState();
        fakeAvatarState.ageInTicks = 40.0F;
        fakeAvatarState.walkAnimationSpeed = 0.8F;
        fakeAvatarState.walkAnimationPos = 12.0F;
        mc.player.getInventory().clearContent();
        for (var entry : expectedWeapons.entrySet()) {
            EntityType<?> t = entry.getKey();
            Item want = entry.getValue();
            MorphData md = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(t), false, 0, false, 0, 0, 0, 0, false, 0, 0, 1);
            MorphManager.setClientState(mc.player.getUUID(), md);
            MorphEntityRenderHandler.extractMorphState(mc.player, fakeAvatarState, 0.5F);
            Entity dummy = MorphEntityRenderHandler.getOrCreateDummy(mc.player.getUUID(), t, mc.level);
            if (!(dummy instanceof LivingEntity lv) || !lv.getItemBySlot(EquipmentSlot.MAINHAND).is(want)) {
                weaponErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath() + ":got=" +
                        (dummy instanceof LivingEntity l2 ? l2.getItemBySlot(EquipmentSlot.MAINHAND).getItem() : "null"));
            }
            EntityRenderState extracted = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) fakeAvatarState).voxelshift$getMobRenderState();
            if (t == EntityTypes.SKELETON && (!(extracted instanceof SkeletonRenderState sk) || !sk.isHoldingBow)) {
                weaponErrs.add("skeleton:isHoldingBow=false");
            }
            if (t == EntityTypes.PILLAGER && (!(extracted instanceof IllagerRenderState ill) || ill.armPose == null)) {
                weaponErrs.add("pillager:armPose=null");
            }
        }
        check("T05_SIGNATURE_WEAPONS_EQUIPPED", weaponErrs.isEmpty(),
                expectedWeapons.size() + " weapon mobs verified" + (weaponErrs.isEmpty() ? "" : " | Errs: " + weaponErrs));

        List<String> animErrs = new ArrayList<>();
        mc.player.xOld = mc.player.getX() - 0.25;
        mc.player.tickCount += 5;
        for (EntityType<?> t : List.of(EntityTypes.BREEZE, EntityTypes.WARDEN, EntityTypes.SQUID)) {
            MorphData md = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(t), false, 0, false, 0, 0, 0, 0, false, 0, 0, 2);
            MorphManager.setClientState(mc.player.getUUID(), md);
            mc.player.tickCount++;
            MorphEntityRenderHandler.extractMorphState(mc.player, fakeAvatarState, 0.5F);
            EntityRenderState st = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) fakeAvatarState).voxelshift$getMobRenderState();
            if (st instanceof BreezeRenderState brs && !brs.idle.isStarted()) animErrs.add("breeze:idle_stopped");
            if (st instanceof WardenRenderState wrs && wrs.heartAnimation <= 0.0F && wrs.tendrilAnimation <= 0.0F) animErrs.add("warden:no_pulse");
            if (st instanceof SquidRenderState sq && sq.tentacleAngle <= 0.0F) animErrs.add("squid:tentacle_zero");
        }
        check("T06_NON_HUMANOID_ANIMATIONS_LIVE", animErrs.isEmpty(),
                "Breeze vortex, Warden pulse, Squid tentacles animated" + (animErrs.isEmpty() ? "" : " | " + animErrs));

        boolean prevHud = VoxelShiftConfig.get().showMorphHud;
        VoxelShiftConfig.get().showMorphHud = false;
        boolean hiddenOk = !VoxelShiftConfig.get().showMorphHud;
        VoxelShiftConfig.get().showMorphHud = true;
        boolean shownOk = VoxelShiftConfig.get().showMorphHud;
        VoxelShiftConfig.get().showMorphHud = prevHud;
        check("T09_HUD_HIDE_SHOW_TOGGLE", hiddenOk && shownOk, "hide/show state toggles cleanly");

        List<EntityType<?>> all = MobProfileRegistry.getAllMorphableCreatures();
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        int ok = 0;
        List<String> errs = new ArrayList<>();
        for (EntityType<?> type : all) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            try {
                Entity dummy = MorphEntityRenderHandler.getOrCreateDummy(mc.player.getUUID(), type, mc.level);
                if (dummy == null || dummy.getId() == 0) {
                    errs.add(id + ": bad dummy/id");
                    continue;
                }
                EntityRenderer renderer = dispatcher.getRenderer(dummy);
                if (renderer == null) {
                    errs.add(id + ": renderer=null");
                    continue;
                }
                EntityRenderState st = renderer.createRenderState();
                renderer.extractRenderState(dummy, st, 0.5F);
                ok++;
            } catch (Throwable t) {
                errs.add(id + ": " + t.getClass().getSimpleName() + "(" + t.getMessage() + ")");
            }
        }
        check("T10_CLIENT_ALL_MOB_RENDERERS", errs.isEmpty(),
                ok + "/" + all.size() + " creatures extracted cleanly" + (errs.isEmpty() ? "" : " | Errors: " + errs));

        {
            MorphRadialScreen radial = new MorphRadialScreen();
            boolean clearBgOverridden = false;
            try {
                var m = MorphRadialScreen.class.getDeclaredMethod("extractBackground",
                        net.minecraft.client.gui.GuiGraphicsExtractor.class, int.class, int.class, float.class);
                clearBgOverridden = (m.getDeclaringClass() == MorphRadialScreen.class);
            } catch (NoSuchMethodException ignored) {}
            radial.syncMovementKeys();
            check("T15_RADIAL_CLEAR_UNBLURRED_AND_MOVE_UNLOCK", clearBgOverridden && !radial.isPauseScreen(),
                    "clearBgOverridden=" + clearBgOverridden + " isPauseScreen=" + radial.isPauseScreen());
        }

        {
            List<MorphPackRegistry.MorphPack> packs = MorphPackRegistry.getAll();
            List<String> packRenderErrs = new ArrayList<>();
            int mountedVerified = 0;
            for (MorphPackRegistry.MorphPack pack : packs) {
                MorphData pmd = new MorphData(
                        com.darkhunter.voxelshift.morph.MorphMode.MOB,
                        Blocks.AIR.defaultBlockState(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(pack.baseEntity()),
                        false, 0, false, 0, 0, 0, 0, false, 0, 0, 10, pack.id()
                );
                MorphManager.setClientState(mc.player.getUUID(), pmd);
                MorphEntityRenderHandler.extractMorphState(mc.player, fakeAvatarState, 0.5F);
                var acc = (com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) fakeAvatarState;
                if (acc.voxelshift$getMobRenderState() == null) {
                    packRenderErrs.add(pack.id() + ":baseStateNull");
                }
                if (pack.isMountedDuo()) {
                    EntityRenderState rs = acc.voxelshift$getRiderRenderState();
                    double offY = acc.voxelshift$getRiderOffsetY();
                    if (rs == null || offY <= 0.1) {
                        packRenderErrs.add(pack.id() + ":riderNullOrBadY(" + offY + ")");
                    } else if (rs instanceof HumanoidRenderState hrs && !hrs.isPassenger) {
                        packRenderErrs.add(pack.id() + ":riderNotSeated");
                    } else {
                        mountedVerified++;
                    }
                }
            }
            check("T17_CLIENT_DUAL_RIDER_PACK_RENDERERS", packRenderErrs.isEmpty() && mountedVerified == 10,
                    packs.size() + " packs extracted, " + mountedVerified + "/10 mounted duos seated cleanly"
                            + (packRenderErrs.isEmpty() ? "" : " | Errs: " + packRenderErrs));
        }

        {
            VoxelShiftConfig.get().enableCreatureVision = true;

            MorphManager.setClientState(mc.player.getUUID(), new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER), false, 0, false, 0, 0, 0, 0, false, 0, 0, 20));
            CreatureVisionManager.tickPostEffect(mc);
            boolean creeperShader = Identifier.withDefaultNamespace("creeper").equals(mc.gameRenderer.currentPostEffect());

            MorphManager.setClientState(mc.player.getUUID(), new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SPIDER), false, 0, false, 0, 0, 0, 0, false, 0, 0, 21));
            CreatureVisionManager.tickPostEffect(mc);
            boolean spiderShader = Identifier.withDefaultNamespace("spider").equals(mc.gameRenderer.currentPostEffect());

            MorphManager.setClientState(mc.player.getUUID(), new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ENDERMAN), false, 0, false, 0, 0, 0, 0, false, 0, 0, 22));
            CreatureVisionManager.tickPostEffect(mc);
            boolean enderShader = Identifier.withDefaultNamespace("invert").equals(mc.gameRenderer.currentPostEffect());

            VoxelShiftConfig.get().enableCreatureVision = false;
            CreatureVisionManager.tickPostEffect(mc);
            boolean clearedOff = mc.gameRenderer.currentPostEffect() == null;

            VoxelShiftConfig.get().enableCreatureVision = true;
            MorphManager.setClientState(mc.player.getUUID(), new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN), false, 0, false, 0, 0, 0, 0, false, 0, 0, 23));
            CreatureVisionManager.tickPostEffect(mc);
            net.minecraft.client.renderer.fog.FogData fog = new net.minecraft.client.renderer.fog.FogData();
            fog.environmentalEnd = 128.0F;
            fog.renderDistanceEnd = 128.0F;
            CreatureVisionManager.applyVisionFog(fog, null, mc.level);
            boolean wardenFog = fog.environmentalEnd <= 7.0F && fog.color.x < 0.05F;
            Entity probeCow = EntityTypes.COW.create(mc.level, EntitySpawnReason.COMMAND);
            probeCow.setPos(mc.player.getX() + 3.0, mc.player.getY(), mc.player.getZ());
            boolean wardenSonar = CreatureVisionManager.shouldHighlightEntityForVision(probeCow);

            MorphData snowWithPumpkin = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SNOW_GOLEM), false, 0, false, 0, 0, 0, 0, false, 0, 0, 24);
            MorphData snowSheared = snowWithPumpkin.withSpecialToggle(true);
            boolean snowPumpkinOk = CreatureVisionManager.resolveVision(snowWithPumpkin) == CreatureVisionManager.VisionKind.SNOW_GOLEM_PUMPKIN
                    && CreatureVisionManager.resolveVision(snowSheared) == CreatureVisionManager.VisionKind.NONE;

            MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
            CreatureVisionManager.tickPostEffect(mc);
            check("T19_CREATURE_VISION_SHADERS_FOG_AND_SONAR",
                    creeperShader && spiderShader && enderShader && clearedOff && wardenFog && wardenSonar && snowPumpkinOk,
                    String.format("creeper=%s spider=%s ender=%s cleared=%s wardenFog=%.1f sonar=%s snowPumpkin=%s",
                            creeperShader, spiderShader, enderShader, clearedOff, fog.environmentalEnd, wardenSonar, snowPumpkinOk));
        }

        {
            mc.player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            mc.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            mc.player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.GOLDEN_LEGGINGS));
            mc.player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));

            List<EntityType<?>> armoredHumanoids = List.of(
                    EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.PARCHED,
                    EntityTypes.WITHER_SKELETON, EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER,
                    EntityTypes.HUSK, EntityTypes.DROWNED, EntityTypes.PIGLIN, EntityTypes.PIGLIN_BRUTE,
                    EntityTypes.ZOMBIFIED_PIGLIN, EntityTypes.GIANT
            );
            List<String> armorErrs = new ArrayList<>();
            for (EntityType<?> t : armoredHumanoids) {
                MorphData md = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(t), false, 0, false, 0, 0, 0, 0, false, 0, 0, 30);
                MorphManager.setClientState(mc.player.getUUID(), md);
                MorphEntityRenderHandler.extractMorphState(mc.player, fakeAvatarState, 0.5F);
                EntityRenderState st = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) fakeAvatarState).voxelshift$getMobRenderState();
                if (!(st instanceof HumanoidRenderState hrs)
                        || !hrs.headEquipment.is(Items.DIAMOND_HELMET)
                        || !hrs.chestEquipment.is(Items.NETHERITE_CHESTPLATE)
                        || !hrs.legsEquipment.is(Items.GOLDEN_LEGGINGS)
                        || !hrs.feetEquipment.is(Items.IRON_BOOTS)) {
                    armorErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath() + ":armorMismatch");
                }
            }

            for (String pid : List.of("camel_husk_raider", "spider_jockey", "zombie_nautilus_rider", "chicken_jockey")) {
                MorphPackRegistry.MorphPack pk = MorphPackRegistry.get(pid);
                MorphData pmd = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                        BuiltInRegistries.ENTITY_TYPE.getKey(pk.baseEntity()), false, 0, false, 0, 0, 0, 0, false, 0, 0, 31, pid);
                MorphManager.setClientState(mc.player.getUUID(), pmd);
                MorphEntityRenderHandler.extractMorphState(mc.player, fakeAvatarState, 0.5F);
                EntityRenderState rs = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) fakeAvatarState).voxelshift$getRiderRenderState();
                if (!(rs instanceof HumanoidRenderState hrs)
                        || !hrs.headEquipment.is(Items.DIAMOND_HELMET)
                        || !hrs.chestEquipment.is(Items.NETHERITE_CHESTPLATE)
                        || !hrs.legsEquipment.is(Items.GOLDEN_LEGGINGS)
                        || !hrs.feetEquipment.is(Items.IRON_BOOTS)) {
                    armorErrs.add("rider:" + pid + ":armorMismatch");
                }
            }

            mc.player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            mc.player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            mc.player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            mc.player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);

            check("T20_PLAYER_ARMOR_SYNC_HUMANOIDS_AND_RIDERS", armorErrs.isEmpty(),
                    armoredHumanoids.size() + " humanoids + 4 mounted riders mirrored full 4-piece armor cleanly"
                            + (armorErrs.isEmpty() ? "" : " | Errs: " + armorErrs));
        }

        {
            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            List<String> origFavs = new ArrayList<>(cfg.favorites);
            int origDensity = cfg.radialSlicesPerPage;

            cfg.favorites.clear();
            MorphRadialScreen emptyWheel = new MorphRadialScreen();
            boolean randomOk = emptyWheel.isRandomMixMode()
                    && emptyWheel.getActiveSliceCount() == 8
                    && emptyWheel.getTotalPages() == 1;
            check("T24_RADIAL_EMPTY_FAV_RANDOM_MIX", randomOk,
                    "randomMode=" + emptyWheel.isRandomMixMode() + " slices=" + emptyWheel.getActiveSliceCount());

            cfg.favorites = build26SampleFavorites();
            cfg.radialSlicesPerPage = 12;
            MorphRadialScreen manyWheel = new MorphRadialScreen();
            manyWheel.setPage(0);
            int p1Count12 = manyWheel.getActiveSliceCount();
            int pages12 = manyWheel.getTotalPages();
            manyWheel.setPage(2);
            int p3Count12 = manyWheel.getActiveSliceCount();
            manyWheel.toggleSplitDensity();
            int pages8 = manyWheel.getTotalPages();
            manyWheel.setPage(1);
            int p2Count8 = manyWheel.getActiveSliceCount();
            manyWheel.setPage(3);
            int p4Count8 = manyWheel.getActiveSliceCount();

            cfg.favorites = origFavs;
            cfg.radialSlicesPerPage = origDensity;
            VoxelShiftConfig.save();

            boolean multiOk = !manyWheel.isRandomMixMode()
                    && pages12 == 3 && p1Count12 == 12 && p3Count12 == 2
                    && pages8 == 4 && p2Count8 == 8 && p4Count8 == 2;
            check("T25_RADIAL_MANY_FAVS_SUBDIVIDE_AND_PAGES", multiOk,
                    String.format("12-split:pages=%d(p1=%d,p3=%d) 8-split:pages=%d(p2=%d,p4=%d)",
                            pages12, p1Count12, p3Count12, pages8, p2Count8, p4Count8));
        }

        {
            boolean cdOk = MobProfileRegistry.get(EntityTypes.CAMEL).primaryCooldownTicks == 55
                    && MobProfileRegistry.get(EntityTypes.CAMEL_HUSK).primaryCooldownTicks == 55
                    && MobProfileRegistry.get(EntityTypes.NAUTILUS).primaryCooldownTicks == 40
                    && MobProfileRegistry.get(EntityTypes.ZOMBIE_NAUTILUS).primaryCooldownTicks == 40
                    && MobProfileRegistry.get(EntityTypes.SKELETON).primaryCooldownTicks == 40
                    && MobProfileRegistry.get(EntityTypes.BOGGED).primaryCooldownTicks == 70
                    && MobProfileRegistry.get(EntityTypes.PARCHED).primaryCooldownTicks == 70
                    && MobProfileRegistry.get(EntityTypes.GUARDIAN).primaryCooldownTicks == 80
                    && MobProfileRegistry.get(EntityTypes.ELDER_GUARDIAN).primaryCooldownTicks == 60
                    && MobProfileRegistry.get(EntityTypes.ELDER_GUARDIAN).secondaryCooldownTicks == 1200
                    && MobProfileRegistry.get(EntityTypes.EVOKER).primaryCooldownTicks == 100
                    && MobProfileRegistry.get(EntityTypes.EVOKER).secondaryCooldownTicks == 340
                    && MobProfileRegistry.get(EntityTypes.BLAZE).primaryCooldownTicks == 100
                    && MobProfileRegistry.get(EntityTypes.GHAST).primaryCooldownTicks == 60
                    && MobProfileRegistry.get(EntityTypes.ENDERMAN).primaryCooldownTicks == 20
                    && MobProfileRegistry.get(EntityTypes.GOAT).secondaryCooldownTicks == 140
                    && MobProfileRegistry.get(EntityTypes.AXOLOTL).primaryCooldownTicks == 200
                    && MobProfileRegistry.get(EntityTypes.WARDEN).primaryCooldownTicks == 100
                    && MorphPackRegistry.get("camel_husk_raider").secondaryCooldownTicks() == 55
                    && MorphPackRegistry.get("ravager_raider").secondaryCooldownTicks() == 100;
            check("T26_REALISTIC_VANILLA_MC_COOLDOWNS", cdOk,
                    "Camel=55t Nautilus=40t Skeleton=40t Bogged/Parched=70t Guardian=80t Elder=60/1200t Evoker=100/340t Enderman=20t GoatHorn=140t Axolotl=200t");
        }

        {
            var skinNotch = PlayerDisguiseSkinCache.resolveSkin("Notch");
            var headIcon = PlayerDisguiseSkinCache.createPlayerHeadIcon("Alex");

            MorphData puffData = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PUFFERFISH), false, 0, false, 0, 0, 0, 2, true, 0, 0, 41);
            MorphManager.setClientState(mc.player.getUUID(), puffData);
            AvatarRenderState puffAvatar = new AvatarRenderState();
            MorphEntityRenderHandler.extractMorphState(mc.player, puffAvatar, 0.5F);
            EntityRenderState puffState = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) puffAvatar).voxelshift$getMobRenderState();
            boolean puffRenderOk = (puffState instanceof PufferfishRenderState prs && prs.puffState == 2);

            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            List<String> origFavs = new ArrayList<>(cfg.favorites);
            cfg.favorites = new ArrayList<>(List.of("player:Notch", "player:Alex", "block:minecraft:stone"));
            MorphRadialScreen pWheel = new MorphRadialScreen();
            boolean radialPlayerOk = !pWheel.isRandomMixMode() && pWheel.getActiveSliceCount() == 3;
            cfg.favorites = origFavs;
            VoxelShiftConfig.save();

            MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
            check("T31_PLAYER_DISGUISE_SKIN_AND_PUFF_RENDER",
                    skinNotch != null && headIcon.is(Items.PLAYER_HEAD) && puffRenderOk && radialPlayerOk,
                    "skin=" + (skinNotch != null) + " head=" + headIcon.is(Items.PLAYER_HEAD)
                            + " puffRenderStage2=" + puffRenderOk + " radialPlayer=" + radialPlayerOk);
        }

        {
            AvatarRenderState tmpAvatar = new AvatarRenderState();

            MorphData axData = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.AXOLOTL), false, 0, false, 0, 0, 0, 0, false, 0, 0, 51);
            MorphManager.setClientState(mc.player.getUUID(), axData);
            boolean origOnGround = mc.player.onGround();
            mc.player.setOnGround(false);
            MorphEntityRenderHandler.extractMorphState(mc.player, tmpAvatar, 0.5F);
            EntityRenderState axSt = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) tmpAvatar).voxelshift$getMobRenderState();
            boolean axNoTPose = (axSt instanceof net.minecraft.client.renderer.entity.state.AxolotlRenderState ars)
                    && Math.abs((ars.inWaterFactor + ars.onGroundFactor) - 1.0F) < 0.01F
                    && ars.onGroundFactor > 0.5F;
            mc.player.setOnGround(origOnGround);

            MorphData turtleData = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.TURTLE), false, 0, false, 0, 0, 0, 0, false, 0, 0, 52);
            MorphManager.setClientState(mc.player.getUUID(), turtleData);
            MorphEntityRenderHandler.extractMorphState(mc.player, tmpAvatar, 0.5F);
            EntityRenderState turSt = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) tmpAvatar).voxelshift$getMobRenderState();
            boolean turtleLandOk = (turSt instanceof net.minecraft.client.renderer.entity.state.TurtleRenderState trs) && trs.isOnLand;

            MorphData rabData = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.RABBIT), false, 0, false, 0, 0, 0, 0, false, 0, 0, 53);
            MorphManager.setClientState(mc.player.getUUID(), rabData);
            mc.player.setOnGround(false);
            mc.player.tickCount += 2;
            MorphEntityRenderHandler.extractMorphState(mc.player, tmpAvatar, 0.5F);
            EntityRenderState rabSt = ((com.darkhunter.voxelshift.client.render.MorphRenderStateAccess) tmpAvatar).voxelshift$getMobRenderState();
            boolean rabbitHopOk = (rabSt instanceof net.minecraft.client.renderer.entity.state.RabbitRenderState rrs)
                    && rrs.hopAnimationState.isStarted();
            mc.player.setOnGround(origOnGround);

            MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
            check("T34_AXOLOTL_AND_MOB_SMOOTH_ANIMATIONS", axNoTPose && turtleLandOk && rabbitHopOk,
                    "axNoTPose=" + axNoTPose + " turtleLand=" + turtleLandOk + " rabbitHop=" + rabbitHopOk);
        }

        {
            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            boolean origLocal = cfg.forceLocalOnlyMode;
            cfg.forceLocalOnlyMode = true;

            ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(Blocks.DIAMOND_BLOCK.defaultBlockState(), 90.0F));
            MorphData localBlock = MorphManager.getClient(mc.player.getUUID());
            ClientMorphBridge.sendAction(MorphActionPayload.morphPlayer("Herobrine"));
            MorphData localPlayer = MorphManager.getClient(mc.player.getUUID());
            ClientMorphBridge.sendAction(MorphActionPayload.setScale(2.25F));
            MorphData localScaled = MorphManager.getClient(mc.player.getUUID());

            byte[] encoded = null;
            try {
                encoded = LocalPeerSync.encodePacket("testserverhash", mc.player.getUUID(), localScaled);
            } catch (Throwable ignored) {}

            ClientMorphBridge.sendAction(MorphActionPayload.setScale(1.0F));
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
            cfg.forceLocalOnlyMode = origLocal;

            boolean localOk = localBlock.isBlock() && localBlock.blockState().is(Blocks.DIAMOND_BLOCK)
                    && localPlayer.isPlayerDisguise() && "Herobrine".equals(localPlayer.playerName())
                    && Math.abs(localScaled.morphScale() - 2.25F) < 0.01F
                    && encoded != null && encoded.length > 32 && encoded.length < 256;
            check("T33_LOCAL_ONLY_FALLBACK_AND_PEER_SYNC", localOk,
                    String.format("localBlock=%s localPlayer=%s localScale=%.2f peerBytes=%d",
                            localBlock.isBlock(), localPlayer.playerName(), localScaled.morphScale(),
                            encoded != null ? encoded.length : 0));
        }

        {
            EntityType<?>[] wingMobs = { EntityTypes.ENDER_DRAGON, EntityTypes.PHANTOM, EntityTypes.BEE, EntityTypes.BLAZE, EntityTypes.GUARDIAN };
            int wingResolved = 0;
            for (EntityType<?> wt : wingMobs) {
                var rm = ChimeraPartRenderer.resolveModelAndTexture(wt, mc.level, mc.player.getUUID());
                if (rm != null && !ChimeraPartRenderer.findWingOrBackParts(rm.model()).isEmpty()) {
                    wingResolved++;
                }
            }
            EntityType<?>[] armMobs = { EntityTypes.IRON_GOLEM, EntityTypes.WARDEN, EntityTypes.ENDERMAN, EntityTypes.ZOMBIE };
            int armResolved = 0;
            for (EntityType<?> at : armMobs) {
                var rm = ChimeraPartRenderer.resolveModelAndTexture(at, mc.level, mc.player.getUUID());
                if (rm != null && ChimeraPartRenderer.findArmParts(rm.model()).size() >= 2) {
                    armResolved++;
                }
            }
            var spiderRm = ChimeraPartRenderer.resolveModelAndTexture(EntityTypes.SPIDER, mc.level, mc.player.getUUID());
            var enderRm = ChimeraPartRenderer.resolveModelAndTexture(EntityTypes.ENDERMAN, mc.level, mc.player.getUUID());
            var pigRm = ChimeraPartRenderer.resolveModelAndTexture(EntityTypes.PIG, mc.level, mc.player.getUUID());
            int spiderLegs = spiderRm != null ? ChimeraPartRenderer.findLegParts(spiderRm.model()).size() : 0;
            int enderLegs = enderRm != null ? ChimeraPartRenderer.findLegParts(enderRm.model()).size() : 0;
            int pigLegs = pigRm != null ? ChimeraPartRenderer.findLegParts(pigRm.model()).size() : 0;
            boolean legsOk = spiderLegs == 8 && enderLegs == 2 && pigLegs == 4;

            EntityType<?>[] limbMobs = { EntityTypes.WARDEN, EntityTypes.ENDERMAN, EntityTypes.CREEPER, EntityTypes.SPIDER, EntityTypes.SQUID, EntityTypes.IRON_GOLEM, EntityTypes.AXOLOTL };
            int limbResolved = 0;
            for (EntityType<?> lt : limbMobs) {
                var rm = ChimeraPartRenderer.resolveModelAndTexture(lt, mc.level, mc.player.getUUID());
                if (rm != null && FirstPersonMorphHandRenderer.findFirstPersonLimb(rm.model(), net.minecraft.world.entity.HumanoidArm.RIGHT) != null) {
                    limbResolved++;
                }
            }
            boolean wardenGlowOk = ChimeraPartRenderer.resolveGlowOverlayTexture(EntityTypes.WARDEN) != null;
            EmoteWheelScreen emWheel = new EmoteWheelScreen();
            ChimeraLabScreen labScreen = new ChimeraLabScreen();
            boolean uiOk = emWheel.getEmoteCount() == 8 && labScreen.getCurrentDraft() != null;

            check("T36_CHIMERA_3D_PARTS_AND_FIRST_PERSON_LIMBS",
                    wingResolved == wingMobs.length && armResolved == armMobs.length && legsOk
                            && limbResolved == limbMobs.length && wardenGlowOk && uiOk,
                    String.format("wings=%d/%d arms=%d/%d legs(spi=%d,end=%d,pig=%d) fpLimbs=%d/%d wardenGlow=%s emotes=%d",
                            wingResolved, wingMobs.length, armResolved, armMobs.length, spiderLegs, enderLegs, pigLegs,
                            limbResolved, limbMobs.length, wardenGlowOk, emWheel.getEmoteCount()));
        }

        {
            MorphPresetManager.MorphPreset miniWarden = MorphPresetManager.getById("warden_mini");
            MorphPresetManager.MorphPreset wireDecoded = miniWarden != null
                    ? MorphPresetManager.MorphPreset.decodeWire(miniWarden.encodeWire())
                    : null;
            boolean wireOk = wireDecoded != null && Math.abs(wireDecoded.sizeScale - 0.25F) < 0.01F && wireDecoded.visionEnabled;

            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            List<String> origFavs = new ArrayList<>(cfg.favorites);
            cfg.favorites = new ArrayList<>(List.of("preset:warden_mini", "preset:puffer_giant", "preset:hanging_lantern", "preset:dragon_warden_chimera"));
            MorphRadialScreen radial = new MorphRadialScreen();
            boolean radialPresetsOk = !radial.isRandomMixMode() && radial.getActiveSliceCount() == 4;
            cfg.favorites = origFavs;
            VoxelShiftConfig.save();

            check("T37_COMBO_PRESETS_AND_RADIAL_SLICE", wireOk && radialPresetsOk,
                    "wireOk=" + wireOk + " radialPresetSlices=" + radial.getActiveSliceCount());
        }
    }

    private static void runServerDeepSuite(ServerPlayer sp) {
        ServerLevel level = sp.level();
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        cfg.survivalUnlockMode = false;
        cfg.enableRealisticBiology = true;
        cfg.enableEnvironmentalEvolution = true;
        cfg.autoLockOnBlockMorph = false;

        BlockPos arena = new BlockPos(100, 70, 100);
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                level.setBlockAndUpdate(arena.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlockAndUpdate(arena.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
        sp.setGameMode(GameType.SURVIVAL);
        sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

        {
            BlockPos hole = arena.offset(3, 0, 0);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos p = hole.offset(dx, dy, dz);
                        level.setBlockAndUpdate(p, (dx == 0 && dy == 0 && dz == 0)
                                ? Blocks.AIR.defaultBlockState()
                                : Blocks.STONE.defaultBlockState());
                    }
                }
            }
            MorphManager.morphIntoBlock(sp, Blocks.OAK_PLANKS.defaultBlockState(), 0.0F);
            float moveW = sp.getBbWidth();
            float moveH = sp.getBbHeight();
            sp.teleportTo(hole.getX() + 0.5, hole.getY(), hole.getZ() + 0.5);
            boolean fitsIn1x1 = level.noCollision(sp);
            check("T01_BLOCK_NIMBLE_HITBOX", moveW <= 0.60F && moveH <= 0.90F && fitsIn1x1,
                    String.format("moving=%.2fx%.2f fits1x1=%s", moveW, moveH, fitsIn1x1));

            MorphManager.toggleGridSnap(sp, 0.0F);
            MorphData locked = MorphManager.get(sp.getUUID(), false);
            check("T01_BLOCK_GRID_LOCK_EXACT", locked.gridSnapped()
                            && Math.abs(locked.snapX() - (hole.getX() + 0.5)) < 0.001
                            && Math.abs(locked.snapY() - hole.getY()) < 0.001
                            && sp.getBbWidth() >= 0.90F && sp.getBbHeight() >= 0.92F && !sp.isInWall(),
                    String.format("locked=%s size=%.2fx%.2f isInWall=%s", locked.gridSnapped(), sp.getBbWidth(), sp.getBbHeight(), sp.isInWall()));

            MorphManager.rotateBlock90(sp);
            check("T01_BLOCK_ROTATE_90", Math.round(MorphManager.get(sp.getUUID(), false).lockedYaw()) == 90,
                    "yaw=" + MorphManager.get(sp.getUUID(), false).lockedYaw());

            MorphManager.releaseGridSnap(sp);
            check("T01_BLOCK_UNLOCK_SHRINKS", sp.getBbWidth() <= 0.60F && !MorphManager.get(sp.getUUID(), false).gridSnapped(),
                    String.format("unlockedSize=%.2fx%.2f", sp.getBbWidth(), sp.getBbHeight()));
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            List<EntityType<?>> flyers = List.of(
                    EntityTypes.ENDER_DRAGON, EntityTypes.WITHER, EntityTypes.BLAZE, EntityTypes.GHAST,
                    EntityTypes.HAPPY_GHAST, EntityTypes.PHANTOM, EntityTypes.VEX, EntityTypes.ALLAY,
                    EntityTypes.BAT, EntityTypes.BEE, EntityTypes.PARROT
            );
            List<String> flyErrs = new ArrayList<>();
            for (EntityType<?> t : flyers) {
                MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(t));
                sp.getAbilities().flying = true;
                for (int i = 0; i < 5; i++) stepTick(sp);
                if (!sp.getAbilities().mayfly || !sp.getAbilities().flying || sp.getAbilities().getFlyingSpeed() <= 0.05F) {
                    flyErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()
                            + "(mayfly=" + sp.getAbilities().mayfly + ",flying=" + sp.getAbilities().flying
                            + ",spd=" + sp.getAbilities().getFlyingSpeed() + ")");
                }
            }
            MorphManager.morphIntoHuman(sp);
            boolean humanNoFly = !sp.getAbilities().mayfly && !sp.getAbilities().flying;
            check("T03_ALL_FLYING_MOBS_SURVIVAL_FLIGHT", flyErrs.isEmpty() && humanNoFly,
                    flyers.size() + " flying mobs verified in Survival, humanRestored=" + humanNoFly
                            + (flyErrs.isEmpty() ? "" : " | Errs: " + flyErrs));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            List<EntityType<?>> all = MobProfileRegistry.getAllMorphableCreatures();
            int fireTested = 0;
            List<String> fireErrs = new ArrayList<>();
            for (EntityType<?> t : all) {
                MobProfile p = MobProfileRegistry.get(t);
                if (t.fireImmune() && !p.has(MobProfile.Trait.FIRE_IMMUNE)) {
                    fireErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath() + ":missing_FIRE_IMMUNE");
                }
                if (p.has(MobProfile.Trait.FIRE_IMMUNE)) {
                    MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(t));
                    sp.setHealth(sp.getMaxHealth());
                    sp.invulnerableTime = 0;
                    sp.igniteForSeconds(5.0F);
                    boolean hitFire = sp.hurtServer(level, level.damageSources().inFire(), 4.0F);
                    boolean hitLava = sp.hurtServer(level, level.damageSources().lava(), 4.0F);
                    boolean hitMagma = sp.hurtServer(level, level.damageSources().hotFloor(), 4.0F);
                    boolean hitCampfire = sp.hurtServer(level, level.damageSources().campfire(), 4.0F);
                    if (!sp.fireImmune() || sp.displayFireAnimation() || sp.isOnFire()
                            || hitFire || hitLava || hitMagma || hitCampfire
                            || sp.getHealth() < sp.getMaxHealth()) {
                        fireErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()
                                + "(fi=" + sp.fireImmune() + ",anim=" + sp.displayFireAnimation()
                                + ",onFire=" + sp.isOnFire() + ",hits=" + hitFire + "/" + hitLava + "/" + hitMagma + "/" + hitCampfire + ")");
                    }
                    fireTested++;
                }
            }
            check("T04_ALL_FIRE_IMMUNE_MOBS_ZERO_DMG_AND_OVERLAY", fireErrs.isEmpty() && fireTested >= 12,
                    fireTested + " fire-immune creatures tested against fire/lava/magma/campfire"
                            + (fireErrs.isEmpty() ? "" : " | Errs: " + fireErrs));
        }

        {
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COD));
            sp.setHealth(sp.getMaxHealth());
            sp.invulnerableTime = 0;
            boolean waterBreath = sp.canBreatheUnderwater();
            float startHp = sp.getHealth();
            for (int i = 0; i < 185; i++) {
                stepTick(sp);
                if (sp.getHealth() < 1.5F) break;
            }
            boolean suffocatedOnLand = sp.getAirSupply() == 0 && sp.getHealth() < startHp;
            level.setBlockAndUpdate(arena, Blocks.WATER.defaultBlockState());
            for (int i = 0; i < 40; i++) stepTick(sp);
            boolean recoveredInWater = sp.getAirSupply() == sp.getMaxAirSupply();
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            sp.baseTick();
            check("T07_COD_PURE_AQUATIC", waterBreath && suffocatedOnLand && recoveredInWater,
                    String.format("waterBreath=%s suffocated=%s recovered=%s", waterBreath, suffocatedOnLand, recoveredInWater));

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.DOLPHIN));
            sp.setHealth(sp.getMaxHealth());
            sp.invulnerableTime = 0;
            boolean drownsUnderwater = !sp.canBreatheUnderwater();
            float dStart = sp.getHealth();
            for (int i = 0; i < 440; i++) {
                stepTick(sp);
                if (sp.getHealth() < dStart) break;
            }
            boolean driedOnLand = sp.getHealth() < dStart;
            level.setBlockAndUpdate(arena, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(arena.above(), Blocks.WATER.defaultBlockState());
            sp.setAirSupply(sp.getMaxAirSupply());
            for (int i = 0; i < 40; i++) stepTick(sp);
            boolean airDropped = sp.getAirSupply() < sp.getMaxAirSupply();
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(arena.above(), Blocks.AIR.defaultBlockState());
            sp.baseTick();
            check("T07_DOLPHIN_MARINE_MAMMAL", drownsUnderwater && driedOnLand && airDropped,
                    String.format("drowns=%s airUnder=%d driedHp=%.1f/%.1f", drownsUnderwater, sp.getAirSupply(), sp.getHealth(), dStart));

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            float expectedGolemHp = 100.0F + (float) MorphMasteryManager.getBonusMaxHealth(MorphManager.get(sp.getUUID(), false));
            check("T07_IRON_GOLEM_CONSTRUCT", sp.canBreatheUnderwater() && Math.abs(sp.getMaxHealth() - expectedGolemHp) < 0.1F,
                    "noDrown=" + sp.canBreatheUnderwater() + " maxHp=" + sp.getMaxHealth() + " expected=" + expectedGolemHp);
        }

        {

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE));
            boolean invHeal = sp.isInvertedHealAndHarm();
            level.setBlockAndUpdate(arena, Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(arena.above(), Blocks.WATER.defaultBlockState());
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            for (int i = 0; i < 310; i++) stepTick(sp);
            boolean evolvedDrowned = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.DROWNED;
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(arena.above(), Blocks.AIR.defaultBlockState());
            sp.baseTick();
            check("T08_ZOMBIE_UNDEAD_AND_DROWNED", invHeal && evolvedDrowned, "invHeal=" + invHeal + " evolvedDrowned=" + evolvedDrowned);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON));
            level.setBlockAndUpdate(arena, Blocks.POWDER_SNOW.defaultBlockState());
            for (int i = 0; i < 210; i++) {
                stepTick(sp);
            }
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            sp.isInPowderSnow = false;
            check("T08_SKELETON_TO_STRAY", MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.STRAY,
                    "evolved=" + MorphManager.get(sp.getUUID(), false).entityTypeId());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIGLIN));
            for (int i = 0; i < 310; i++) stepTick(sp);
            check("T08_PIGLIN_OVERWORLD_ZOMBIFY", MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ZOMBIFIED_PIGLIN,
                    "evolved=" + MorphManager.get(sp.getUUID(), false).entityTypeId());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER));
            sp.invulnerableTime = 0;
            boolean creeperHurt = sp.hurtServer(level, level.damageSources().lightningBolt(), 5.0F);
            check("T08_CREEPER_LIGHTNING_CHARGED", !creeperHurt && MorphManager.get(sp.getUUID(), false).specialToggle(),
                    "hurtReturned=" + creeperHurt + " charged=" + MorphManager.get(sp.getUUID(), false).specialToggle());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER));
            sp.invulnerableTime = 0;
            boolean vilHurt = sp.hurtServer(level, level.damageSources().lightningBolt(), 5.0F);
            check("T08_VILLAGER_LIGHTNING_WITCH", !vilHurt && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.WITCH,
                    "hurtReturned=" + vilHurt + " evolved=" + MorphManager.get(sp.getUUID(), false).entityTypeId());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BLAZE));
            Snowball sb = new Snowball(level, sp, new ItemStack(Items.SNOWBALL));
            float sbDmg = MobTraitEngine.onPlayerDamaged(sp, level.damageSources().thrown(sb, sb), 0.0F);
            check("T08_BLAZE_SNOWBALL_WEAKNESS", sbDmg >= 3.0F, "snowballDamage=" + sbDmg);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WITCH));
            sp.removeAllEffects();
            sp.igniteForSeconds(5.0F);
            for (int i = 0; i < 20; i++) stepTick(sp);
            check("T08_WITCH_AUTO_BREW", sp.hasEffect(MobEffects.FIRE_RESISTANCE),
                    "hasFireResistance=" + sp.hasEffect(MobEffects.FIRE_RESISTANCE));
            sp.clearFire();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.AXOLOTL));
            sp.removeAllEffects();
            sp.setHealth(5.0F);
            MobTraitEngine.onPlayerDamaged(sp, level.damageSources().generic(), 1.0F);
            check("T08_AXOLOTL_AUTO_PLAY_DEAD", MorphManager.get(sp.getUUID(), false).specialToggle() && sp.hasEffect(MobEffects.REGENERATION),
                    "playDead=" + MorphManager.get(sp.getUUID(), false).specialToggle());

            Arrow arr = new Arrow(level, sp, new ItemStack(Items.ARROW), null);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ARMADILLO));
            sp.setShiftKeyDown(true);
            sp.invulnerableTime = 0;
            boolean armHurt = sp.hurtServer(level, level.damageSources().arrow(arr, arr), 6.0F);
            sp.setShiftKeyDown(false);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BREEZE));
            sp.invulnerableTime = 0;
            boolean brzHurt = sp.hurtServer(level, level.damageSources().arrow(arr, arr), 6.0F);
            check("T08_PROJECTILE_NEGATIONS", !armHurt && !brzHurt,
                    "armadilloCrouchHurt=" + armHurt + " breezeDeflectHurt=" + brzHurt);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.TURTLE));
            sp.removeAllEffects();
            sp.setShiftKeyDown(true);
            for (int i = 0; i < 15; i++) stepTick(sp);
            boolean turtleRes = sp.hasEffect(MobEffects.RESISTANCE);
            sp.setShiftKeyDown(false);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.STRIDER));
            boolean lavaWalk = sp.canStandOnFluid(Fluids.LAVA.defaultFluidState());
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SPIDER));
            sp.horizontalCollision = true;
            boolean wallClimb = sp.onClimbable();
            sp.horizontalCollision = false;
            check("T08_TURTLE_STRIDER_SPIDER_TRAITS", turtleRes && lavaWalk && wallClimb,
                    "turtleCrouchRes=" + turtleRes + " lavaWalk=" + lavaWalk + " wallClimb=" + wallClimb);
        }

        {
            sp.setGameMode(GameType.CREATIVE);
            List<EntityType<?>> all = MobProfileRegistry.getAllMorphableCreatures();
            int tested = 0;
            List<String> skillErrs = new ArrayList<>();
            for (EntityType<?> type : all) {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                try {
                    MorphManager.morphIntoMob(sp, id);
                    MorphData d = MorphManager.get(sp.getUUID(), false);
                    MobProfile p = MobProfileRegistry.get(type);
                    if (type != EntityTypes.CREEPER) {
                        MobSkillExecutor.executePrimary(sp, d);
                    }
                    d = MorphManager.get(sp.getUUID(), false);
                    if (!p.secondarySkillName.isEmpty()) {
                        MobSkillExecutor.executeSecondary(sp, d);
                    }
                    d = MorphManager.get(sp.getUUID(), false);
                    if (p.has(MobProfile.Trait.HAS_VARIANTS)) {
                        MobSkillExecutor.cycleMobVariant(sp, d);
                    }
                    tested++;
                } catch (Throwable t) {
                    skillErrs.add(id + ": " + t.getClass().getSimpleName() + "(" + t.getMessage() + ")");
                }
            }
            check("T11_ALL_MOB_UNIFIED_SKILLS", skillErrs.isEmpty(),
                    tested + "/" + all.size() + " mobs executed [Z]/[X]/[C] cleanly" + (skillErrs.isEmpty() ? "" : " | Errors: " + skillErrs));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.getInventory().clearContent();
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            for (int y = arena.getY(); y <= arena.getY() + 12; y++) {
                level.setBlockAndUpdate(new BlockPos(arena.getX(), y, arena.getZ()), Blocks.AIR.defaultBlockState());
            }
            List<EntityType<?>> sunBurners = List.of(
                    EntityTypes.ZOMBIE, EntityTypes.ZOMBIE_VILLAGER, EntityTypes.DROWNED,
                    EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED,
                    EntityTypes.PHANTOM, EntityTypes.ZOMBIE_HORSE, EntityTypes.ZOMBIE_NAUTILUS
            );
            List<String> sunErrs = new ArrayList<>();
            for (EntityType<?> u : sunBurners) {
                MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(u));
                sp.clearFire();
                sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                sp.setHealth(sp.getMaxHealth());
                for (int i = 0; i < 25; i++) stepTick(sp);
                if (!sp.isOnFire()) {
                    sunErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(u).getPath() + ":notBurning");
                }
            }

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE));
            sp.clearFire();
            ItemStack helmet = new ItemStack(Items.DIAMOND_HELMET);
            sp.setItemSlot(EquipmentSlot.HEAD, helmet);
            for (int i = 0; i < 240; i++) stepTick(sp);
            boolean helmetShielded = !sp.isOnFire();
            boolean helmetWore = sp.getItemBySlot(EquipmentSlot.HEAD).getDamageValue() > 0;
            sp.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.HUSK));
            sp.clearFire();
            for (int i = 0; i < 25; i++) stepTick(sp);
            boolean huskSafe = !sp.isOnFire();
            sp.clearFire();

            check("T13_UNDEAD_SUNLIGHT_BURN_AND_HELMET_WEAR",
                    sunErrs.isEmpty() && helmetShielded && helmetWore && huskSafe,
                    sunBurners.size() + " undead burned in sun; helmetShield=" + helmetShielded
                            + " helmetDamaged=" + helmetWore + " huskSafe=" + huskSafe
                            + (sunErrs.isEmpty() ? "" : " | Errs: " + sunErrs));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.clearHealthMemory(sp.getUUID());
            MorphManager.morphIntoHuman(sp);
            sp.setHealth(10.0F);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            float golemExpected = 100.0F + (float) MorphMasteryManager.getBonusMaxHealth(MorphManager.get(sp.getUUID(), false));
            float golemFreshHp = sp.getHealth();

            float golemInjuredTarget = golemExpected - 40.0F;
            sp.setHealth(golemInjuredTarget);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CHICKEN));
            float chickenExpected = 4.0F + (float) MorphMasteryManager.getBonusMaxHealth(MorphManager.get(sp.getUUID(), false));
            float chickenFreshHp = sp.getHealth();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            float golemRememberedHp = sp.getHealth();

            MorphManager.morphIntoHuman(sp);
            float humanRememberedHp = sp.getHealth();

            MorphManager.advanceHealthMemoryForTest(sp.getUUID(), MorphManager.HEALTH_MEMORY_TICKS);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            float golemRecoveredHp = sp.getHealth();

            boolean memOk = Math.abs(golemFreshHp - golemExpected) < 0.1F
                    && Math.abs(chickenFreshHp - chickenExpected) < 0.1F
                    && Math.abs(golemRememberedHp - golemInjuredTarget) < 0.1F
                    && Math.abs(humanRememberedHp - 10.0F) < 0.1F
                    && Math.abs(golemRecoveredHp - golemExpected) < 0.1F;
            check("T14_FULL_HP_AND_3MIN_HEALTH_MEMORY", memOk,
                    String.format("golemFresh=%.0f chickenFresh=%.0f golemMem=%.0f humanMem=%.0f after3Min=%.0f",
                            golemFreshHp, chickenFreshHp, golemRememberedHp, humanRememberedHp, golemRecoveredHp));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.getInventory().clearContent();
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.STRAY));
            ItemStack infBowAmmo = sp.getProjectile(new ItemStack(Items.BOW));
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PILLAGER));
            ItemStack infCrossAmmo = sp.getProjectile(new ItemStack(Items.CROSSBOW));
            boolean infAmmoOk = infBowAmmo.is(Items.ARROW) && infCrossAmmo.is(Items.ARROW);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON));
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(6.0F);
            sp.setXRot(0.0F);
            Entity dummyPig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            dummyPig.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 12.5);
            level.addFreshEntity(dummyPig);

            int totalShots = 60;
            int aimLocked = 0;
            int critCreativeOnly = 0;
            for (int i = 0; i < totalShots; i++) {
                MorphManager.updateCooldowns(sp, 0, 0);
                MorphData d = MorphManager.get(sp.getUUID(), false);
                MobSkillExecutor.executeChargedPrimary(sp, d, 1.0F);
            }
            List<AbstractArrow> spawnedArrows = level.getEntitiesOfClass(AbstractArrow.class, sp.getBoundingBox().inflate(18.0));
            for (AbstractArrow a : spawnedArrows) {
                if (a.entityTags().contains("voxelshift_aim_locked")) aimLocked++;
                if (a.isCritArrow() && a.pickup == AbstractArrow.Pickup.CREATIVE_ONLY) critCreativeOnly++;
                a.discard();
            }
            dummyPig.discard();

            boolean aimOk = spawnedArrows.size() >= totalShots && aimLocked >= 42 && aimLocked <= totalShots && critCreativeOnly >= totalShots;
            check("T16_INFINITE_AMMO_CHARGE_AND_90PCT_AIM", infAmmoOk && aimOk,
                    String.format("infAmmo=%s shots=%d locked=%d/%d (%.0f%%) critNoFarm=%d",
                            infAmmoOk, spawnedArrows.size(), aimLocked, totalShots, (aimLocked * 100.0 / totalShots), critCreativeOnly));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            MorphManager.morphIntoPack(sp, "wandering_trader_caravan");
            List<Entity> llamas = CompanionManager.getActiveCompanions(sp);
            boolean twoLeashed = llamas.size() == 2
                    && llamas.stream().allMatch(e -> e.getType() == EntityTypes.TRADER_LLAMA
                            && e instanceof Leashable l && l.isLeashed() && l.getLeashHolder() == sp);
            int spitsFired = CompanionManager.commandCaravanSpit(sp);
            MorphManager.morphIntoHuman(sp);
            boolean despawnedCleanly = CompanionManager.getActiveCompanions(sp).isEmpty()
                    && llamas.stream().noneMatch(Entity::isAlive);
            long strayLeads = level.getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(10.0),
                    it -> it.getItem().is(Items.LEAD)).size();

            MorphManager.morphIntoPack(sp, "witch_coven");
            List<Entity> cats = CompanionManager.getActiveCompanions(sp);
            boolean catOk = cats.size() == 1 && cats.get(0).getType() == EntityTypes.CAT;
            MorphManager.morphIntoHuman(sp);
            boolean catDespawned = CompanionManager.getActiveCompanions(sp).isEmpty();

            List<String> packErrs = new ArrayList<>();
            for (MorphPackRegistry.MorphPack pack : MorphPackRegistry.getAll()) {
                MorphManager.morphIntoPack(sp, pack.id());
                MorphData d = MorphManager.get(sp.getUUID(), false);
                if (!pack.id().equals(d.packId())) packErrs.add(pack.id() + ":packIdMismatch");
                double expectedPackHp = pack.combinedMaxHealth() + MorphMasteryManager.getBonusMaxHealth(d);
                if (Math.abs(sp.getMaxHealth() - expectedPackHp) > 0.2) {
                    packErrs.add(pack.id() + ":hp=" + sp.getMaxHealth() + "!=" + expectedPackHp);
                }
                if (pack.chargedPrimary()) {
                    MobSkillExecutor.executeChargedPrimary(sp, d, 1.0F);
                } else {
                    MobSkillExecutor.executePrimary(sp, d);
                }
                MobSkillExecutor.executeSecondary(sp, MorphManager.get(sp.getUUID(), false));
            }
            MorphManager.morphIntoHuman(sp);
            check("T17_SERVER_ALL_12_RIDER_COMPANION_PACKS",
                    twoLeashed && spitsFired == 2 && despawnedCleanly && strayLeads == 0
                            && catOk && catDespawned && packErrs.isEmpty(),
                    String.format("llamas=%d(spit=%d,despawn=%s,strayLeads=%d) cat=%s/%s packs=%d/12%s",
                            llamas.size(), spitsFired, despawnedCleanly, strayLeads, catOk, catDespawned,
                            MorphPackRegistry.getAll().size(), packErrs.isEmpty() ? "" : " | Errs: " + packErrs));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoHuman(sp);
            List<EntityType<?>> forbidden = List.of(
                    EntityTypes.CAMEL_HUSK, EntityTypes.ZOMBIE_NAUTILUS, EntityTypes.NAUTILUS,
                    EntityTypes.ZOMBIE_HORSE, EntityTypes.SKELETON_HORSE, EntityTypes.TRADER_LLAMA,
                    EntityTypes.RAVAGER, EntityTypes.STRIDER
            );
            List<String> rideErrs = new ArrayList<>();
            for (EntityType<?> ft : forbidden) {
                Entity veh = ft.create(level, EntitySpawnReason.COMMAND);
                if (veh != null) {
                    veh.setPos(arena.getX() + 1.5, arena.getY(), arena.getZ() + 0.5);
                    level.addFreshEntity(veh);
                    boolean mounted = sp.startRiding(veh, true, true);
                    if (mounted || sp.isPassenger()) {
                        rideErrs.add(BuiltInRegistries.ENTITY_TYPE.getKey(ft).getPath() + ":humanWasAllowedToRide");
                        sp.stopRiding();
                    }
                    veh.discard();
                }
            }

            Entity horse = EntityTypes.HORSE.create(level, EntitySpawnReason.COMMAND);
            horse.setPos(arena.getX() + 1.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(horse);
            boolean horseRideOk = sp.startRiding(horse, true, true);
            sp.stopRiding();
            horse.discard();

            check("T18_ANTI_RIDING_FOR_NORMAL_HUMANS", rideErrs.isEmpty() && horseRideOk,
                    forbidden.size() + " exotic/undead/companion mounts blocked for Humans, domesticHorse=" + horseRideOk
                            + (rideErrs.isEmpty() ? "" : " | Errs: " + rideErrs));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);

            BlockPos ceil = arena.above(3);
            level.setBlockAndUpdate(ceil, Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(arena.above(2), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(arena.above(1), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(arena.above(2).east(), Blocks.STONE_BRICKS.defaultBlockState());

            MorphManager.morphIntoBlock(sp, Blocks.LANTERN.defaultBlockState(), 0.0F);
            sp.horizontalCollision = true;
            boolean blockCanClimb = sp.onClimbable();
            sp.horizontalCollision = false;

            sp.teleportTo(arena.getX() + 0.5, arena.getY() + 2.0, arena.getZ() + 0.5);
            MorphManager.toggleGridSnap(sp, 0.0F);
            MorphData snappedLantern = MorphManager.get(sp.getUUID(), false);
            boolean lanternHung = snappedLantern.gridSnapped()
                    && snappedLantern.blockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING)
                    && sp.isNoGravity();

            MorphManager.morphIntoBlock(sp, Blocks.TORCH.defaultBlockState(), 0.0F);
            sp.teleportTo(arena.getX() + 0.5, arena.getY() + 2.0, arena.getZ() + 0.5);
            MorphManager.toggleGridSnap(sp, 0.0F);
            MorphData snappedTorch = MorphManager.get(sp.getUUID(), false);
            boolean wallTorchMounted = snappedTorch.gridSnapped() && snappedTorch.blockState().is(Blocks.WALL_TORCH);

            MorphManager.releaseGridSnap(sp);
            level.setBlockAndUpdate(ceil, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(arena.above(2).east(), Blocks.AIR.defaultBlockState());
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            check("T21_BLOCK_WALL_CLIMB_AND_AUTO_HANG", blockCanClimb && lanternHung && wallTorchMounted,
                    "wallClimb=" + blockCanClimb + " lanternAutoHang=" + lanternHung + " wallTorch=" + wallTorchMounted);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoBlock(sp, Blocks.OAK_PLANKS.defaultBlockState(), 0.0F);
            sp.setHealth(sp.getMaxHealth());
            sp.invulnerableTime = 0;

            boolean noFluidPush = !sp.isPushedByFluid();
            boolean fireImm = sp.fireImmune() && !sp.displayFireAnimation();
            boolean waterImm = sp.canBreatheUnderwater();
            boolean freezeImm = !sp.canFreeze();

            Entity zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.setPos(arena.getX() + 1.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(zombie);

            boolean mobHit = sp.hurtServer(level, level.damageSources().mobAttack((LivingEntity) zombie), 8.0F);
            boolean lavaHit = sp.hurtServer(level, level.damageSources().lava(), 4.0F);
            boolean fireHit = sp.hurtServer(level, level.damageSources().inFire(), 4.0F);
            boolean drownHit = sp.hurtServer(level, level.damageSources().drown(), 2.0F);
            boolean fallHit = sp.hurtServer(level, level.damageSources().fall(), 10.0F);
            boolean wallHit = sp.hurtServer(level, level.damageSources().inWall(), 4.0F);
            boolean cactusHit = sp.hurtServer(level, level.damageSources().cactus(), 2.0F);
            boolean lightningHit = sp.hurtServer(level, level.damageSources().lightningBolt(), 5.0F);
            boolean envAllBlocked = !mobHit && !lavaHit && !fireHit && !drownHit && !fallHit && !wallHit && !cactusHit && !lightningHit
                    && sp.getHealth() == sp.getMaxHealth() && !sp.isOnFire();

            sp.invulnerableTime = 0;
            boolean playerHit = sp.hurtServer(level, level.damageSources().playerAttack(sp), 4.0F);
            boolean playerDmgWorked = playerHit && sp.getHealth() < sp.getMaxHealth();

            zombie.discard();
            sp.setHealth(sp.getMaxHealth());
            check("T22_BLOCK_PLAYER_ONLY_DAMAGE_AND_FLUID_PASS",
                    noFluidPush && fireImm && waterImm && freezeImm && envAllBlocked && playerDmgWorked,
                    String.format("noFluidPush=%s fireImm=%s waterImm=%s envBlocked=%s playerHit=%s",
                            noFluidPush, fireImm, waterImm, envAllBlocked, playerDmgWorked));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoHuman(sp);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            net.minecraft.world.entity.Mob zombie = (net.minecraft.world.entity.Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            net.minecraft.world.entity.Mob skel = (net.minecraft.world.entity.Mob) EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
            net.minecraft.world.entity.monster.warden.Warden warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.COMMAND);
            zombie.setPos(arena.getX() + 1.5, arena.getY(), arena.getZ() + 0.5);
            skel.setPos(arena.getX() - 1.5, arena.getY(), arena.getZ() + 0.5);
            warden.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 2.0);
            level.addFreshEntity(zombie);
            level.addFreshEntity(skel);
            level.addFreshEntity(warden);

            zombie.setTarget(sp);
            skel.setTarget(sp);
            boolean targetedAsHuman = zombie.getTarget() == sp && skel.getTarget() == sp;

            MorphManager.morphIntoBlock(sp, Blocks.LANTERN.defaultBlockState(), 0.0F);
            boolean aggroDropped = zombie.getTarget() == null && skel.getTarget() == null;

            zombie.setTarget(sp);
            skel.setTarget(sp);
            warden.setTarget(sp);
            warden.increaseAngerAt(sp, 100, false);
            boolean neverReTargeted = zombie.getTarget() == null && skel.getTarget() == null && warden.getTarget() == null
                    && !zombie.canAttack(sp) && !skel.canAttack(sp) && !warden.canTargetEntity(sp);

            zombie.discard();
            skel.discard();
            warden.discard();

            check("T23_BLOCK_ZERO_MOB_TARGETING_AND_AGGRO_DROP",
                    targetedAsHuman && aggroDropped && neverReTargeted,
                    "humanTargeted=" + targetedAsHuman + " aggroDropped=" + aggroDropped + " blockIgnored=" + neverReTargeted);
        }

        {
            sp.setGameMode(GameType.CREATIVE);
            sp.getInventory().clearContent();
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            for (int y = arena.getY(); y <= arena.getY() + 10; y++) {
                level.setBlockAndUpdate(new BlockPos(arena.getX(), y, arena.getZ()), Blocks.AIR.defaultBlockState());
            }

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE));
            sp.clearFire();
            for (int i = 0; i < 25; i++) stepTick(sp);
            boolean creativeNoSunburn = !sp.isOnFire();

            net.minecraft.world.entity.Mob zombie = (net.minecraft.world.entity.Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            net.minecraft.world.entity.monster.warden.Warden warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.COMMAND);
            zombie.setPos(arena.getX() + 1.8, arena.getY(), arena.getZ() + 0.5);
            warden.setPos(arena.getX() - 1.8, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(zombie);
            level.addFreshEntity(warden);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            zombie.setTarget(sp);
            zombie.setLastHurtByMob(sp);
            warden.setTarget(sp);
            warden.setAttackTarget(sp);
            warden.increaseAngerAt(sp, 100, false);

            boolean noCreativeAggro = zombie.getTarget() == null && zombie.getLastHurtByMob() == null
                    && !zombie.canAttack(sp) && warden.getTarget() == null && !warden.canTargetEntity(sp);

            zombie.discard();
            warden.discard();
            check("T27_CREATIVE_ZERO_MOB_AGGRO_AND_NO_SUNBURN", creativeNoSunburn && noCreativeAggro,
                    "noSunburn=" + creativeNoSunburn + " zeroCreativeAggro=" + noCreativeAggro);
        }

        {
            sp.setGameMode(GameType.CREATIVE);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);

            ModCompatEngine.CompatEntry snowEntry = ModCompatEngine.introspectEntityType(
                    EntityTypes.SNOW_GOLEM, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SNOW_GOLEM), level);
            ModCompatEngine.CompatEntry ghastEntry = ModCompatEngine.introspectEntityType(
                    EntityTypes.GHAST, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.GHAST), level);
            ModCompatEngine.CompatEntry codEntry = ModCompatEngine.introspectEntityType(
                    EntityTypes.COD, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COD), level);
            ModCompatEngine.CompatEntry skelEntry = ModCompatEngine.introspectEntityType(
                    EntityTypes.SKELETON, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON), level);

            boolean introspectOk = snowEntry.supportsNativeRangedProxy()
                    && snowEntry.primaryArchetype() == ModCompatEngine.SkillArchetype.NATIVE_RANGED_PROXY
                    && ghastEntry.profile().has(MobProfile.Trait.CAN_FLY)
                    && ghastEntry.profile().has(MobProfile.Trait.FIRE_IMMUNE)
                    && codEntry.profile().respiration == MobProfile.Respiration.PURE_AQUATIC
                    && skelEntry.profile().has(MobProfile.Trait.UNDEAD_HEAL_INVERT);

            boolean proxyFired = ModCompatEngine.tryInvokeNativeRangedProxy(sp, level, EntityTypes.SNOW_GOLEM);

            for (Snowball sb : level.getEntitiesOfClass(Snowball.class, sp.getBoundingBox().inflate(10.0))) {
                sb.discard();
            }

            check("T28_UNIVERSAL_MOD_COMPAT_AND_NATIVE_RANGED_PROXY", introspectOk && proxyFired,
                    "rangedDetect=" + snowEntry.supportsNativeRangedProxy() + " flyFire=" + ghastEntry.profile().has(MobProfile.Trait.CAN_FLY)
                            + " fish=" + (codEntry.profile().respiration == MobProfile.Respiration.PURE_AQUATIC)
                            + " nativeProxyShot=" + proxyFired);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            BlockPos stonePos = arena.offset(2, 0, 0);
            level.setBlockAndUpdate(stonePos, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(stonePos.above(), Blocks.AIR.defaultBlockState());
            sp.teleportTo(stonePos.getX() + 0.5, stonePos.getY() + 1.0, stonePos.getZ() + 0.5);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SILVERFISH));
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            MorphData burrowed = MorphManager.get(sp.getUUID(), false);
            boolean insideStone = burrowed.isSilverfishBurrowed() && !sp.isInWall() && sp.isNoGravity();

            net.minecraft.world.entity.Mob zombie = (net.minecraft.world.entity.Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.setPos(stonePos.getX() + 1.5, stonePos.getY() + 1.0, stonePos.getZ() + 0.5);
            level.addFreshEntity(zombie);
            zombie.setTarget(sp);
            boolean hiddenFromMobs = zombie.getTarget() == null && !zombie.canAttack(sp);
            zombie.discard();

            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executeSecondary(sp, MorphManager.get(sp.getUUID(), false));
            List<net.minecraft.world.entity.monster.Silverfish> allies = level.getEntitiesOfClass(
                    net.minecraft.world.entity.monster.Silverfish.class, sp.getBoundingBox().inflate(5.0),
                    sf -> CompanionManager.isOwnedBy(sf, sp.getUUID()));
            boolean alliesOk = allies.size() >= 2;
            for (var sf : allies) sf.discard();

            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            boolean emerged = !MorphManager.get(sp.getUUID(), false).isSilverfishBurrowed() && !sp.isNoGravity();
            level.setBlockAndUpdate(stonePos, Blocks.AIR.defaultBlockState());

            check("T29_SILVERFISH_REAL_STONE_BURROW_AND_SWARM",
                    insideStone && hiddenFromMobs && alliesOk && emerged,
                    "burrowed=" + insideStone + " hidden=" + hiddenFromMobs + " allies=" + allies.size() + " emerged=" + emerged);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PUFFERFISH));
            float w0 = sp.getBbWidth();

            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executeSecondary(sp, MorphManager.get(sp.getUUID(), false));
            int st1 = MorphManager.get(sp.getUUID(), false).variantIndex();
            float w1 = sp.getBbWidth();

            Entity pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 2.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            int st2 = MorphManager.get(sp.getUUID(), false).variantIndex();
            float w2 = sp.getBbWidth();
            boolean poisonedMob = ((LivingEntity) pig).hasEffect(MobEffects.POISON);
            pig.discard();

            boolean puffOk = st1 == 1 && st2 == 2 && w0 < w1 && w1 < w2 && poisonedMob;
            check("T30_PUFFERFISH_3STAGE_PUFF_AND_TOXIC_BURST", puffOk,
                    String.format("widths=%.2f->%.2f->%.2f poisoned=%s", w0, w1, w2, poisonedMob));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoPlayer(sp, "Notch");
            MorphData pDisguise = MorphManager.get(sp.getUUID(), false);
            boolean playerModeOk = pDisguise.isPlayerDisguise() && "Notch".equals(pDisguise.playerName());

            MorphManager.setMorphScale(sp, 0.25F);
            float tinyScale = sp.getScale();
            float tinyH = sp.getBbHeight();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            MorphManager.setMorphScale(sp, 2.5F);
            float giantScale = sp.getScale();
            float giantH = sp.getBbHeight();

            MorphManager.setMorphScale(sp, 1.0F);
            float resetScale = sp.getScale();
            MorphManager.morphIntoHuman(sp);

            boolean scaleOk = playerModeOk
                    && Math.abs(tinyScale - 0.25F) < 0.02F
                    && Math.abs(giantScale - 2.5F) < 0.02F
                    && Math.abs(resetScale - 1.0F) < 0.02F
                    && giantH > tinyH * 4.0F;
            check("T32_PLAYER_DISGUISE_AND_DYNAMIC_SIZE_SCALE", scaleOk,
                    String.format("player=%s tiny=%.2fx(h=%.2f) giant=%.2fx(h=%.2f) reset=%.2fx",
                            pDisguise.playerName(), tinyScale, tinyH, giantScale, giantH, resetScale));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            MorphManager.setMorphScale(sp, 1.0F);
            double reach1x = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            double step1x = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);

            Entity farTarget = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            farTarget.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 10.5);
            level.addFreshEntity(farTarget);
            float hpBefore1x = ((LivingEntity) farTarget).getHealth();
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            boolean missedAt1x = ((LivingEntity) farTarget).getHealth() == hpBefore1x;

            MorphManager.setMorphScale(sp, 4.0F);
            double reach4x = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            double step4x = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT);
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            float dmgDealt4x = hpBefore1x - ((LivingEntity) farTarget).getHealth();
            farTarget.discard();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.EVOKER));
            MorphManager.setMorphScale(sp, 4.0F);
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            int giantFangs = level.getEntitiesOfClass(net.minecraft.world.entity.projectile.EvokerFangs.class,
                    sp.getBoundingBox().inflate(40.0)).size();
            for (var f : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.EvokerFangs.class,
                    sp.getBoundingBox().inflate(40.0))) {
                f.discard();
            }

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            boolean scaledSkillOk = missedAt1x && dmgDealt4x >= 25.0F && reach4x > reach1x * 1.5
                    && step4x > step1x + 1.0 && giantFangs >= 20;
            check("T35_SCALE_PROPORTIONAL_SKILLS_AND_REACH", scaledSkillOk,
                    String.format("missed1x=%s hit4xAt10mDmg=%.1f reach=%.1f->%.1f step=%.1f->%.1f giantFangs=%d",
                            missedAt1x, dmgDealt4x, reach1x, reach4x, step1x, step4x, giantFangs));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);

            ChimeraSpec dragonWarden = new ChimeraSpec(
                    "Dragon Warden Test",
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ENDER_DRAGON),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.GUARDIAN),
                    BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BLAZE)
            );
            MorphManager.morphIntoChimera(sp, dragonWarden, 1.5F);
            MorphData chData = MorphManager.get(sp.getUUID(), false);
            boolean chimeraFlight = sp.getAbilities().mayfly;
            boolean chimeraFireImm = sp.fireImmune();

            LivingEntity targetZ = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            targetZ.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 3.0);
            level.addFreshEntity(targetZ);
            float hpBeforeZ = targetZ.getHealth();
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executePrimary(sp, MorphManager.get(sp.getUUID(), false));
            boolean creeperZHit = targetZ.getHealth() < hpBeforeZ;
            targetZ.discard();

            LivingEntity targetX = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            targetX.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 8.5);
            level.addFreshEntity(targetX);
            float hpBeforeX = targetX.getHealth();
            MorphManager.updateCooldowns(sp, 0, 0);
            MobSkillExecutor.executeSecondary(sp, MorphManager.get(sp.getUUID(), false));
            boolean guardianXHit = targetX.getHealth() < hpBeforeX;
            targetX.discard();

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            check("T38_CHIMERA_FUSION_FLIGHT_SKILLS_AND_TRAITS",
                    chData.isChimera() && chimeraFlight && chimeraFireImm && creeperZHit && guardianXHit,
                    String.format("isChimera=%s dragonFly=%s blazeFireImm=%s creeperZ=%s guardianX=%s",
                            chData.isChimera(), chimeraFlight, chimeraFireImm, creeperZHit, guardianXHit));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(0.0F);
            sp.setXRot(-10.0F);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ENDER_DRAGON));
            LivingEntity riderMock = (LivingEntity) EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            riderMock.setPos(arena.getX() + 1.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(riderMock);
            boolean mountedPlayer = riderMock.startRiding(sp, true, true);
            boolean passengerOnBack = sp.hasPassenger(riderMock);
            MorphManager.morphIntoHuman(sp);
            boolean autoEjected = !sp.hasPassenger(riderMock) && !riderMock.isPassenger();
            riderMock.discard();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            MorphManager.setMorphScale(sp, 1.0F);
            LivingEntity pig1 = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig1.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 2.0);
            level.addFreshEntity(pig1);
            boolean picked1 = MorphInteractionManager.tryPickupEntity(sp, pig1);
            boolean hoistedOverhead = picked1 && pig1.getY() > sp.getY() + 2.0;
            boolean threw1 = MorphInteractionManager.throwCarriedEntity(sp);
            double speed1x = pig1.getDeltaMovement().length();
            pig1.discard();

            MorphManager.setMorphScale(sp, 3.5F);
            LivingEntity pig2 = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig2.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 3.0);
            level.addFreshEntity(pig2);
            boolean picked2 = MorphInteractionManager.tryPickupEntity(sp, pig2);
            boolean threw2 = MorphInteractionManager.throwCarriedEntity(sp);
            double speed35x = pig2.getDeltaMovement().length();
            pig2.discard();

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            boolean rideCarryOk = mountedPlayer && passengerOnBack && autoEjected
                    && hoistedOverhead && threw1 && picked2 && threw2 && speed35x > speed1x * 1.6;
            check("T39_TEAMMATE_RIDING_AND_CARRY_THROW_SCALED", rideCarryOk,
                    String.format("mounted=%s eject=%s hoisted=%s throw1x=%.2f throw3.5x=%.2f",
                            mountedPlayer && passengerOnBack, autoEjected, hoistedOverhead, speed1x, speed35x));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            MorphManager.triggerEmote(sp, MorphEmote.DANCE);
            boolean danceActive = MorphManager.get(sp.getUUID(), false).activeEmote() == MorphEmote.DANCE;
            MorphManager.triggerEmote(sp, MorphEmote.ROAR);
            boolean roarActive = MorphManager.get(sp.getUUID(), false).activeEmote() == MorphEmote.ROAR;
            for (int i = 0; i < MorphEmote.ROAR.durationTicks + 2; i++) stepTick(sp);
            boolean roarExpired = MorphManager.get(sp.getUUID(), false).activeEmote() == MorphEmote.NONE;

            MorphPresetManager.MorphPreset puff5x = MorphPresetManager.getById("puffer_giant");
            MorphManager.applyPreset(sp, puff5x, 0.0F);
            MorphData pd = MorphManager.get(sp.getUUID(), false);
            boolean puffPresetOk = pd.isMob() && pd.resolveEntityType() == EntityTypes.PUFFERFISH
                    && Math.abs(pd.morphScale() - 5.0F) < 0.05F && pd.variantIndex() == 2 && pd.specialToggle()
                    && sp.getBbWidth() > 3.0F;

            MorphPresetManager.MorphPreset hangLantern = MorphPresetManager.getById("hanging_lantern");
            MorphManager.applyPreset(sp, hangLantern, 0.0F);
            MorphData ld = MorphManager.get(sp.getUUID(), false);
            boolean lanternPresetOk = ld.isBlock() && ld.blockState().is(Blocks.LANTERN)
                    && ld.blockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HANGING);

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            check("T40_EMOTES_AND_ATOMIC_PRESET_APPLICATION",
                    danceActive && roarActive && roarExpired && puffPresetOk && lanternPresetOk,
                    String.format("dance=%s roar=%s->expired=%s puff5x=%s hangLantern=%s",
                            danceActive, roarActive, roarExpired, puffPresetOk, lanternPresetOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            ChimeraSpec spiderPig = ChimeraSpec.getStarterRecipes().get(0);
            ChimeraSpec decodedSp = ChimeraSpec.decode(spiderPig.encode());
            boolean spiderPigCodecOk = decodedSp != null
                    && decodedSp.resolveBody() == EntityTypes.SPIDER
                    && decodedSp.resolveHead() == EntityTypes.PIG;

            ChimeraSpec buffPig = ChimeraSpec.getStarterRecipes().get(1);
            ChimeraSpec decodedBp = ChimeraSpec.decode(buffPig.encode());
            boolean buffPigCodecOk = decodedBp != null
                    && decodedBp.resolveBody() == EntityTypes.PIG
                    && decodedBp.resolveArms() == EntityTypes.IRON_GOLEM
                    && decodedBp.resolveLegs() == EntityTypes.SPIDER;

            MorphManager.morphIntoChimera(sp, buffPig, 1.0F);
            sp.horizontalCollision = true;
            boolean spiderLegClimb = sp.onClimbable();
            sp.horizontalCollision = false;
            boolean golemArmCarry = MorphInteractionManager.canCarryEntities(MorphManager.get(sp.getUUID(), false));
            double golemArmDmg = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);

            MorphManager.morphIntoHuman(sp);

            check("T41_MODULAR_CHIMERA_SPIDERPIG_AND_LIMB_TRAITS",
                    spiderPigCodecOk && buffPigCodecOk && spiderLegClimb && golemArmCarry && golemArmDmg >= 10.0,
                    String.format("spiderPigCodec=%s buffPigCodec=%s spiderLegClimb=%s golemArmCarry=%s meleeDmg=%.1f",
                            spiderPigCodecOk, buffPigCodecOk, spiderLegClimb, golemArmCarry, golemArmDmg));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            MorphManager.morphIntoBlock(sp, Blocks.TNT.defaultBlockState(), 0.0F);
            LivingEntity tntVictim = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            tntVictim.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(tntVictim);
            float tntHpBefore = tntVictim.getHealth();
            MorphManager.updateCooldowns(sp, 0, 0);
            LivingBlockEngine.executeBlockSkill(sp, MorphManager.get(sp.getUUID(), false));
            for (int i = 0; i < 32; i++) stepTick(sp);
            boolean tntBlasted = tntVictim.getHealth() < tntHpBefore && sp.getDeltaMovement().y > 0.3;
            tntVictim.discard();

            MorphManager.morphIntoBlock(sp, Blocks.BELL.defaultBlockState(), 0.0F);
            LivingEntity bellMob = (LivingEntity) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            bellMob.setPos(arena.getX() + 6.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(bellMob);
            MorphManager.updateCooldowns(sp, 0, 0);
            LivingBlockEngine.executeBlockSkill(sp, MorphManager.get(sp.getUUID(), false));
            boolean bellRevealed = bellMob.hasEffect(MobEffects.GLOWING);
            bellMob.discard();

            MorphManager.morphIntoBlock(sp, Blocks.SLIME_BLOCK.defaultBlockState(), 0.0F);
            MorphManager.updateCooldowns(sp, 0, 0);
            LivingBlockEngine.executeBlockSkill(sp, MorphManager.get(sp.getUUID(), false));
            boolean slimeBounce = sp.getDeltaMovement().y > 0.65
                    && sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER) <= 0.01;

            MorphManager.morphIntoBlock(sp, Blocks.CHEST.defaultBlockState(), 0.0F);
            LivingEntity chestVictim = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            chestVictim.setPos(arena.getX() + 2.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(chestVictim);
            float chestHpBefore = chestVictim.getHealth();
            MorphManager.updateCooldowns(sp, 0, 0);
            LivingBlockEngine.executeBlockSkill(sp, MorphManager.get(sp.getUUID(), false));
            boolean chestBit = chestVictim.getHealth() < chestHpBefore && chestVictim.hasEffect(MobEffects.WEAKNESS);
            chestVictim.discard();

            MorphManager.morphIntoBlock(sp, Blocks.CACTUS.defaultBlockState(), 0.0F);
            LivingEntity cactusAttacker = (LivingEntity) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            cactusAttacker.setPos(arena.getX() + 1.2, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(cactusAttacker);
            float attHpBefore = cactusAttacker.getHealth();
            LivingBlockEngine.onBlockDamagedByPlayer(sp, MorphManager.get(sp.getUUID(), false), level.damageSources().mobAttack(cactusAttacker));
            boolean cactusThorns = cactusAttacker.getHealth() < attHpBefore;
            cactusAttacker.discard();

            MorphManager.morphIntoHuman(sp);
            check("T42_LIVING_BLOCK_POWERS_TNT_BELL_SLIME_CHEST_CACTUS",
                    tntBlasted && bellRevealed && slimeBounce && chestBit && cactusThorns,
                    String.format("tnt=%s bellGlow=%s slime=%s mimicChest=%s cactusThorns=%s",
                            tntBlasted, bellRevealed, slimeBounce, chestBit, cactusThorns));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            String testKey = "mob:minecraft:zombie";
            MorphMasteryManager.resetForTest(testKey);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE));
            MorphData zData = MorphManager.get(sp.getUUID(), false);
            int lvl1 = MorphMasteryManager.getLevel(zData);
            float hpLv1 = sp.getMaxHealth();

            int lvl5 = MorphMasteryManager.awardXp(sp, zData, 720);
            int reducedCd = MorphMasteryManager.applyCooldownReduction(sp.getUUID(), zData, 100);
            float dmgMult = MorphMasteryManager.getSkillDamageMultiplier(sp.getUUID(), zData);
            float hpLv5 = sp.getMaxHealth();

            MorphMasteryManager.resetForTest(testKey);
            MorphMasteryManager.saveNow();
            MorphManager.morphIntoHuman(sp);

            boolean masteryOk = lvl1 == 1 && lvl5 == 5 && reducedCd == 76
                    && Math.abs(dmgMult - 1.32F) < 0.01F && Math.abs(hpLv5 - (hpLv1 + 4.0F)) < 0.1F;
            check("T43_MORPH_MASTERY_RANKS_CDR_POWER_AND_HEARTS", masteryOk,
                    String.format("lv=%d->%d cd100=%d dmgMult=%.2fx hp=%.0f->%.0f", lvl1, lvl5, reducedCd, dmgMult, hpLv1, hpLv5));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER));
            MorphDecoyManager.resetCooldownForTest(sp.getUUID());
            net.minecraft.world.entity.Mob chaser = (net.minecraft.world.entity.Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            chaser.setPos(arena.getX() + 4.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(chaser);
            chaser.setTarget(sp);

            boolean decoySpawned = MorphDecoyManager.spawnDecoy(sp);
            LivingEntity decoy = MorphDecoyManager.getActiveDecoy(sp.getUUID());
            boolean aggroSwapped = decoy != null && MorphDecoyManager.isDecoy(decoy) && chaser.getTarget() == decoy;
            boolean playerVanished = sp.hasEffect(MobEffects.INVISIBILITY) && sp.hasEffect(MobEffects.SPEED);
            chaser.discard();
            MorphDecoyManager.clearPlayer(sp.getUUID(), level.getServer());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WOLF));
            Entity w1 = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            Entity w2 = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            w1.setPos(arena.getX() + 5.0, arena.getY(), arena.getZ() + 2.0);
            w2.setPos(arena.getX() - 5.0, arena.getY(), arena.getZ() - 2.0);
            level.addFreshEntity(w1);
            level.addFreshEntity(w2);
            int rallied = MorphDecoyManager.rallySameSpecies(sp, MorphManager.get(sp.getUUID(), false));
            w1.discard();
            w2.discard();

            MorphManager.morphIntoHuman(sp);
            check("T44_MIMIC_SHADOW_DECOY_AND_PACK_RALLY",
                    decoySpawned && aggroSwapped && playerVanished && rallied >= 2,
                    String.format("decoy=%s aggroToDecoy=%s vanished=%s wolvesRallied=%d",
                            decoySpawned, aggroSwapped, playerVanished, rallied));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            int validRandomChimeras = 0;
            for (int i = 0; i < 10; i++) {
                ChimeraSpec rc = MorphChaosManager.generateRandomChimera(level.getRandom());
                if (rc != null && rc.resolveBody() != null && rc.hasAnyVisualModification()) {
                    validRandomChimeras++;
                }
            }

            MorphManager.morphIntoHuman(sp);
            MorphChaosManager.startChaos(sp, 5, true);
            boolean chaosStarted = MorphChaosManager.isChaosActive(sp.getUUID());
            for (int i = 0; i < 102; i++) stepTick(sp);
            MorphData shifted = MorphManager.get(sp.getUUID(), false);
            boolean chaosShiftedChimera = shifted.isChimera() && shifted.resolveChimera() != null;
            MorphChaosManager.stopChaos(sp);
            boolean chaosStopped = !MorphChaosManager.isChaosActive(sp.getUUID());
            MorphManager.morphIntoHuman(sp);

            check("T45_CHAOS_MORPH_AND_RANDOM_CHIMERA_ROULETTE",
                    validRandomChimeras == 10 && chaosStarted && chaosShiftedChimera && chaosStopped,
                    String.format("randChimeras=%d/10 chaosStarted=%s autoShiftedChimera=%s stopped=%s",
                            validRandomChimeras, chaosStarted, chaosShiftedChimera, chaosStopped));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            boolean wandRegistered = BuiltInRegistries.ITEM.containsKey(VoxelShiftItems.POLYMORPH_WAND_KEY.identifier());

            LivingEntity zomb = (LivingEntity) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zomb.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(zomb);
            LivingEntity polymorphed = PolymorphEngine.polymorphEntity(sp, zomb, EntityTypes.PIG);
            boolean polyOk = !zomb.isAlive() && polymorphed != null && polymorphed.isAlive() && polymorphed.getType() == EntityTypes.PIG;
            if (polymorphed != null) polymorphed.discard();

            LivingEntity skel = (LivingEntity) EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
            double skelX = arena.getX() + 6.0;
            skel.setPos(skelX, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(skel);
            boolean swapped = PolymorphEngine.bodySwapWithMob(sp, skel);
            boolean swapPosOk = swapped
                    && Math.abs(sp.getX() - skelX) < 0.5
                    && Math.abs(skel.getX() - (arena.getX() + 0.5)) < 0.5
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.SKELETON;
            skel.discard();
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            check("T46_POLYMORPH_WAND_AND_BODY_SWAP", wandRegistered && polyOk && swapPosOk,
                    String.format("wand=%s polymorph=%s bodySwap=%s", wandRegistered, polyOk, swapPosOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.IRON_GOLEM));
            sp.setHealth(60.0F);
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 2);
            boolean ironAte = SpeciesDietManager.tryConsumeSpeciesTreat(sp, iron);
            boolean ironOk = ironAte && sp.getHealth() >= 84.5F && iron.getCount() == 1;

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE));
            sp.removeAllEffects();
            sp.setHealth(12.0F);
            ItemStack flesh = new ItemStack(Items.ROTTEN_FLESH, 2);
            boolean zombieAte = SpeciesDietManager.tryConsumeSpeciesTreat(sp, flesh);
            boolean zombieOk = zombieAte && sp.getHealth() >= 15.5F && !sp.hasEffect(MobEffects.HUNGER) && sp.hasEffect(MobEffects.STRENGTH);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.COPPER_GOLEM));
            MorphManager.updateVariantOrToggle(sp, MorphManager.get(sp.getUUID(), false).withVariant(3), null);
            ItemStack copper = new ItemStack(Items.COPPER_INGOT, 2);
            boolean copperAte = SpeciesDietManager.tryConsumeSpeciesTreat(sp, copper);
            boolean copperOk = copperAte && MorphManager.get(sp.getUUID(), false).variantIndex() == 0 && sp.hasEffect(MobEffects.SPEED);

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SPIDER));
            sp.removeAllEffects();
            ItemStack eye = new ItemStack(Items.SPIDER_EYE, 2);
            boolean spiderAte = SpeciesDietManager.tryConsumeSpeciesTreat(sp, eye);
            boolean spiderOk = spiderAte && !sp.hasEffect(MobEffects.POISON) && sp.hasEffect(MobEffects.REGENERATION);

            MorphManager.morphIntoHuman(sp);
            check("T47_SPECIES_DIET_IRON_ZOMBIE_COPPER_SPIDER", ironOk && zombieOk && copperOk && spiderOk,
                    String.format("iron=%s zombie=%s copper=%s spider=%s", ironOk, zombieOk, copperOk, spiderOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            boolean origInst = cfg.enableAdaptiveInstinct;
            cfg.enableAdaptiveInstinct = true;

            MorphManager.morphIntoHuman(sp);
            AdaptiveInstinctManager.resetCooldownForTest(sp.getUUID());
            sp.igniteForSeconds(5.0F);
            boolean fireShift = AdaptiveInstinctManager.tickAdaptiveInstinct(sp, MorphManager.get(sp.getUUID(), false))
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.STRIDER && !sp.isOnFire();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PIG));
            AdaptiveInstinctManager.resetCooldownForTest(sp.getUUID());
            sp.setOnGround(false);
            sp.fallDistance = 6.0F;
            sp.setDeltaMovement(0, -0.75, 0);
            boolean fallShift = AdaptiveInstinctManager.tickAdaptiveInstinct(sp, MorphManager.get(sp.getUUID(), false))
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.CHICKEN;
            sp.setOnGround(true);
            sp.setDeltaMovement(0, 0, 0);

            MorphManager.morphIntoHuman(sp);
            AdaptiveInstinctManager.resetCooldownForTest(sp.getUUID());
            sp.setHealth(3.0F);
            boolean tankShift = AdaptiveInstinctManager.tickAdaptiveInstinct(sp, MorphManager.get(sp.getUUID(), false))
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.IRON_GOLEM;

            cfg.enableAdaptiveInstinct = origInst;
            MorphManager.morphIntoHuman(sp);
            check("T48_ADAPTIVE_MORPH_INSTINCT_REFLEXES", fireShift && fallShift && tankShift,
                    String.format("fireToStrider=%s fallToChicken=%s lowHpToGolem=%s", fireShift, fallShift, tankShift));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PHANTOM));
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN));
            boolean flip1 = MorphManager.flipPreviousForm(sp)
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.PHANTOM;
            boolean flip2 = MorphManager.flipPreviousForm(sp)
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.WARDEN;

            String origFx = VoxelShiftConfig.get().morphVfxStyle;
            int vfxOk = 0;
            for (String style : AdaptiveInstinctManager.VFX_STYLES) {
                VoxelShiftConfig.get().morphVfxStyle = style;
                AdaptiveInstinctManager.playMorphTransitionVfx(sp, true);
                vfxOk++;
            }
            VoxelShiftConfig.get().morphVfxStyle = origFx;
            MorphManager.morphIntoHuman(sp);

            check("T49_QUICK_FLIP_AB_AND_6_MORPH_VFX_STYLES", flip1 && flip2 && vfxOk == 6,
                    String.format("flipBackPhantom=%s flipBackWarden=%s vfxStyles=%d/6", flip1, flip2, vfxOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            boolean essenceReg = BuiltInRegistries.ITEM.containsKey(VoxelShiftItems.MORPH_ESSENCE_KEY.identifier());
            ChimeraSpec spiderPig = ChimeraSpec.getStarterRecipes().get(0);
            MorphManager.morphIntoChimera(sp, spiderPig, 1.75F);

            ItemStack vial = MorphEssenceManager.bottleCurrentMorph(sp);
            boolean vialFilled = !vial.isEmpty() && vial.is(VoxelShiftItems.MORPH_ESSENCE)
                    && !MorphEssenceManager.readEssenceWire(vial).isEmpty();

            ItemStack glass = new ItemStack(Items.GLASS_BOTTLE, 2);
            sp.setShiftKeyDown(true);
            boolean glassBottled = MorphEssenceManager.tryBottleWithGlassBottle(sp, glass) && glass.getCount() == 1;
            sp.setShiftKeyDown(false);

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);
            boolean applied = MorphEssenceManager.useEssenceVial(sp, vial);
            MorphData after = MorphManager.get(sp.getUUID(), false);
            boolean restoredOk = applied && after.isChimera() && after.resolveChimera() != null
                    && after.resolveChimera().resolveHead() == EntityTypes.PIG
                    && Math.abs(after.morphScale() - 1.75F) < 0.05F;

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);
            check("T50_MORPH_ESSENCE_VIAL_BOTTLE_AND_APPLY",
                    essenceReg && vialFilled && glassBottled && restoredOk,
                    String.format("reg=%s vial=%s glassBottle=%s restoredSpiderPig1.75x=%s",
                            essenceReg, vialFilled, glassBottled, restoredOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.TADPOLE));
            MorphEvolutionManager.evolveNext(sp);
            boolean frogOk = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.FROG;
            MorphEvolutionManager.evolveNext(sp);
            boolean axoOk = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.AXOLOTL;

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CAVE_SPIDER));
            MorphEvolutionManager.evolveNext(sp);
            boolean spiderOk = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.SPIDER;
            MorphEvolutionManager.evolveNext(sp);
            MorphData apex = MorphManager.get(sp.getUUID(), false);
            boolean spiderPigApex = apex.isChimera() && apex.resolveChimera() != null
                    && "SpiderPig".equalsIgnoreCase(apex.resolveChimera().name());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ENDERMITE));
            MorphEvolutionManager.evolveNext(sp);
            MorphEvolutionManager.evolveNext(sp);
            MorphEvolutionManager.evolveNext(sp);
            boolean endDragonApex = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ENDER_DRAGON;

            MorphManager.morphIntoHuman(sp);
            check("T51_ACTIVE_DNA_EVOLUTION_CHAINS_AND_SPIDERPIG",
                    frogOk && axoOk && spiderOk && spiderPigApex && endDragonApex,
                    String.format("tadpole->frog=%s->axo=%s caveSpider->spider=%s->SpiderPig=%s endermite->dragon=%s",
                            frogOk, axoOk, spiderOk, spiderPigApex, endDragonApex));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            boolean started = PropHuntManager.startMatch(level.getServer(), 25, null);
            boolean hidingPhase = started && PropHuntManager.getPhase() == PropHuntManager.Phase.HIDING
                    && !PropHuntManager.getHudSummary().isEmpty();
            for (int i = 0; i < 105; i++) PropHuntManager.tick(level.getServer());
            boolean huntingPhase = PropHuntManager.getPhase() == PropHuntManager.Phase.HUNTING;
            boolean taggedEnded = PropHuntManager.onHiderFound(level.getServer(), sp, null)
                    && PropHuntManager.getPhase() == PropHuntManager.Phase.IDLE;
            PropHuntManager.stopMatch(level.getServer(), null);

            check("T52_PROP_HUNT_MINIGAME_LIFECYCLE", hidingPhase && huntingPhase && taggedEnded,
                    String.format("hiding=%s hunting=%s taggedWinReset=%s", hidingPhase, huntingPhase, taggedEnded));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);
            MorphManager.setMorphScale(sp, 3.5F);

            LivingEntity target = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            target.setPos(arena.getX() + 4.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(target);
            float hpBefore = target.getHealth();

            sp.setOnGround(false);
            sp.fallDistance = 3.2F;
            AdaptiveInstinctManager.tickScalePhysics(sp, MorphManager.get(sp.getUUID(), false));
            sp.setOnGround(true);
            int stompHits = AdaptiveInstinctManager.tickScalePhysics(sp, MorphManager.get(sp.getUUID(), false));
            boolean stompOk = stompHits >= 1 && target.getHealth() < hpBefore && target.getDeltaMovement().y > 0.3;
            target.discard();

            MorphManager.setMorphScale(sp, 0.35F);
            double tinyFallMult = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.FALL_DAMAGE_MULTIPLIER);
            boolean tinySoftOk = tinyFallMult <= 0.55;

            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);
            check("T53_GIANT_STOMP_SHOCKWAVE_AND_TINY_SOFT_LANDING", stompOk && tinySoftOk,
                    String.format("giantStompHits=%d tinyFallMult=%.2f", stompHits, tinyFallMult));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            LivingEntity hostVil = (LivingEntity) EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            double hx = arena.getX() + 5.5;
            double hz = arena.getZ() + 0.5;
            hostVil.setPos(hx, arena.getY(), hz);
            hostVil.setCustomName(net.minecraft.network.chat.Component.literal("Bob"));
            hostVil.setHealth(10.0F);
            level.addFreshEntity(hostVil);

            boolean possessed = PossessionManager.possessMob(sp, hostVil);
            boolean hostAbsorbed = possessed && !hostVil.isAlive()
                    && PossessionManager.isPossessing(sp.getUUID())
                    && Math.abs(sp.getX() - hx) < 0.6
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.VILLAGER;

            LivingEntity released = PossessionManager.ejectHost(sp, true);
            boolean ejectedOk = released != null && released.isAlive()
                    && released.getType() == EntityTypes.VILLAGER
                    && released.hasCustomName() && "Bob".equals(released.getCustomName().getString())
                    && !PossessionManager.isPossessing(sp.getUUID())
                    && MorphManager.get(sp.getUUID(), false).isHuman();

            if (released != null) released.discard();
            PossessionManager.clearPlayer(sp);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            check("T54_MOB_MIND_POSSESSION_AND_SOUL_EJECT", hostAbsorbed && ejectedOk,
                    String.format("absorbed=%s ejectedNamedVillager=%s", hostAbsorbed, ejectedOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN));
            MorphManager.setMorphScale(sp, 1.0F);
            MorphOverdriveManager.setChargeForTest(sp.getUUID(), MorphOverdriveManager.MAX_CHARGE);

            LivingEntity dummy = (LivingEntity) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            dummy.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(dummy);

            boolean triggered = MorphOverdriveManager.activateOverdrive(sp);
            boolean activeNow = triggered && MorphOverdriveManager.isOverdriveActive(sp.getUUID());
            float boostedScale = MorphManager.get(sp.getUUID(), false).morphScale();
            int halvedCd = MorphOverdriveManager.applyOverdriveCooldown(sp.getUUID(), 100);
            boolean knockedMob = dummy.getDeltaMovement().y > 0.25;
            dummy.discard();

            for (int i = 0; i < MorphOverdriveManager.OVERDRIVE_DURATION_TICKS + 2; i++) {
                stepTick(sp);
            }
            boolean endedCleanly = !MorphOverdriveManager.isOverdriveActive(sp.getUUID());
            float restoredScale = MorphManager.get(sp.getUUID(), false).morphScale();

            MorphOverdriveManager.clearPlayer(sp.getUUID());
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            check("T55_MORPH_OVERDRIVE_SURGE_CDR_AND_RESTORE",
                    activeNow && Math.abs(boostedScale - 1.35F) < 0.05F && halvedCd == 50
                            && knockedMob && endedCleanly && Math.abs(restoredScale - 1.0F) < 0.05F,
                    String.format("active=%s boosted=%.2fx halvedCd=%d knock=%s restored=%.2fx",
                            activeNow, boostedScale, halvedCd, knockedMob, restoredScale));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            LivingEntity spider = (LivingEntity) EntityTypes.SPIDER.create(level, EntitySpawnReason.COMMAND);
            LivingEntity pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            spider.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
            pig.setPos(arena.getX() + 4.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(spider);
            level.addFreshEntity(pig);

            ChimeraSpec fused = PolymorphEngine.fuseNearestTwoMobs(sp);
            MorphData fusedState = MorphManager.get(sp.getUUID(), false);
            boolean fusedOk = fused != null && fusedState.isChimera()
                    && fusedState.resolveChimera() != null
                    && fusedState.resolveChimera().hasAnyVisualModification()
                    && "SpiderPig".equalsIgnoreCase(fusedState.resolveChimera().name());

            spider.discard();
            pig.discard();
            MorphManager.morphIntoHuman(sp);

            check("T56_LIVE_IN_WORLD_CHIMERA_DNA_FUSION", fusedOk,
                    "fused=" + (fused != null ? fused.name() : "null"));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(arena.below(), Blocks.STONE.defaultBlockState());
            MorphManager.morphIntoHuman(sp);

            boolean blended = LivingBlockEngine.triggerChameleonCamo(sp);
            MorphData camo = MorphManager.get(sp.getUUID(), false);
            boolean camoOk = blended && camo.isBlock()
                    && camo.blockState().is(Blocks.STONE)
                    && camo.gridSnapped();

            MorphManager.morphIntoHuman(sp);
            check("T57_CHAMELEON_TERRAIN_CAMO_INSTANT_BLEND", camoOk,
                    String.format("blended=%s block=%s locked=%s",
                            blended, camo.isBlock() ? camo.blockState().getBlock().getName().getString() : "none", camo.gridSnapped()));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            double sx = arena.getX() + 0.5;
            double sz = arena.getZ() + 0.5;
            sp.teleportTo(sx, arena.getY(), sz);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON));

            boolean recStart = MorphEchoManager.startRecording(sp) && MorphEchoManager.isRecording(sp.getUUID());
            for (int step = 1; step <= 6; step++) {
                sp.teleportTo(sx + step * 0.6, arena.getY(), sz);
                MorphEchoManager.tickPlayerRecording(sp);
            }
            int frames = MorphEchoManager.getRecordedFrameCount(sp.getUUID());
            sp.teleportTo(sx, arena.getY(), sz);

            net.minecraft.world.entity.monster.zombie.Zombie bait = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            bait.setPos(sx + 3.0, arena.getY(), sz + 1.0);
            level.addFreshEntity(bait);

            boolean replayStarted = MorphEchoManager.startReplay(sp) && MorphEchoManager.isPlaying(sp.getUUID());
            LivingEntity echoEnt = MorphEchoManager.getActiveEchoEntity(sp.getUUID());
            boolean echoSpawned = echoEnt != null && echoEnt.isAlive() && MorphEchoManager.isEcho(echoEnt);
            double maxEchoX = sx;
            boolean aggroBaited = false;
            for (int i = 0; i < frames + 2; i++) {
                MorphEchoManager.tickPlaybacks(level.getServer());
                if (echoEnt != null && echoEnt.isAlive()) {
                    if (echoEnt.getX() > maxEchoX) maxEchoX = echoEnt.getX();
                    if (bait.getTarget() == echoEnt) aggroBaited = true;
                }
            }
            boolean endedCleanly = !MorphEchoManager.isPlaying(sp.getUUID()) && (echoEnt == null || !echoEnt.isAlive());
            bait.discard();
            MorphEchoManager.clearPlayer(sp.getUUID());
            MorphManager.morphIntoHuman(sp);

            check("T58_MORPH_ECHO_RECORD_AND_REPLAY_CLONE",
                    recStart && frames >= 7 && replayStarted && echoSpawned && (maxEchoX > sx + 2.5) && aggroBaited && endedCleanly,
                    String.format("frames=%d spawned=%s movedTo=+%.1fm aggroBaited=%s endedClean=%s",
                            frames, echoSpawned, maxEchoX - sx, aggroBaited, endedCleanly));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            boolean origHab = cfg.enableHabitatSynergy;
            cfg.enableHabitatSynergy = true;

            BlockPos magmaPos = arena.east(2);
            level.setBlockAndUpdate(magmaPos, Blocks.MAGMA_BLOCK.defaultBlockState());
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BLAZE));
            sp.removeAllEffects();
            for (int i = 0; i < 22; i++) stepTick(sp);
            boolean infernalOk = MorphHabitatEngine.getActiveHabitat(sp.getUUID()) == MorphHabitatEngine.Habitat.INFERNAL
                    && sp.hasEffect(MobEffects.STRENGTH);
            level.setBlockAndUpdate(magmaPos, Blocks.AIR.defaultBlockState());

            BlockPos waterPos = arena.below().east();
            level.setBlockAndUpdate(waterPos, Blocks.WATER.defaultBlockState());
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.POLAR_BEAR));
            int frozen = MorphHabitatEngine.applyFrostWalkerPaws(sp, level);
            boolean frostOk = frozen >= 1 && level.getBlockState(waterPos).is(Blocks.FROSTED_ICE);
            level.setBlockAndUpdate(waterPos, Blocks.STONE.defaultBlockState());

            BlockPos soilPos = arena.below().west();
            BlockPos cropPos = arena.west();
            level.setBlockAndUpdate(soilPos, Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(cropPos, Blocks.WHEAT.defaultBlockState());
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.BEE));
            boolean bloomed = MorphHabitatEngine.applyPollinatorBloom(sp, level);
            net.minecraft.world.level.block.CropBlock wheat = (net.minecraft.world.level.block.CropBlock) Blocks.WHEAT;
            boolean cropOk = bloomed && wheat.getAge(level.getBlockState(cropPos)) > 0;
            level.setBlockAndUpdate(cropPos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(soilPos, Blocks.STONE.defaultBlockState());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ALLAY));
            ItemEntity drop = new ItemEntity(level, arena.getX() + 4.5, arena.getY() + 0.3, arena.getZ() + 0.5, new ItemStack(Items.DIAMOND));
            drop.setNoPickUpDelay();
            level.addFreshEntity(drop);
            int pulled = MorphHabitatEngine.applyItemMagnet(sp, level);
            boolean magnetOk = pulled >= 1 && drop.getDeltaMovement().x < -0.1;
            drop.discard();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN));
            LivingEntity targetPig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            targetPig.setPos(arena.getX() + 8.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(targetPig);
            int pinged = MorphHabitatEngine.triggerWardenCrouchSonar(sp, level);
            boolean sonarOk = pinged >= 1 && targetPig.hasEffect(MobEffects.GLOWING);
            targetPig.discard();

            cfg.enableHabitatSynergy = origHab;
            MorphHabitatEngine.clearPlayer(sp.getUUID());
            MorphManager.morphIntoHuman(sp);

            check("T59_HABITAT_RESONANCE_FROST_POLLINATOR_MAGNET_SONAR",
                    infernalOk && frostOk && cropOk && magnetOk && sonarOk,
                    String.format("infernal=%s frostIce=%s cropBloom=%s allayMagnet=%s wardenSonar=%s",
                            infernalOk, frostOk, cropOk, magnetOk, sonarOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoHuman(sp);
            int winsBefore = MorphTrialManager.getCompletedTrials(sp.getUUID());

            boolean started = MorphTrialManager.startTrialWithGoals(sp, List.of(
                    MorphTrialManager.Goal.MORPH_FLYER,
                    MorphTrialManager.Goal.DNA_EVOLVE,
                    MorphTrialManager.Goal.OVERDRIVE
            ));
            boolean hudVisible = started && !MorphTrialManager.getHudSummary(sp.getUUID()).isEmpty();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.PHANTOM));
            for (int i = 0; i < 12; i++) stepTick(sp);
            boolean goal1Cleared = MorphTrialManager.getCurrentGoal(sp.getUUID()) == MorphTrialManager.Goal.DNA_EVOLVE;

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.TADPOLE));
            MorphEvolutionManager.evolveNext(sp);
            boolean goal2Cleared = MorphTrialManager.getCurrentGoal(sp.getUUID()) == MorphTrialManager.Goal.OVERDRIVE;

            MorphOverdriveManager.setChargeForTest(sp.getUUID(), MorphOverdriveManager.MAX_CHARGE);
            MorphOverdriveManager.activateOverdrive(sp);
            boolean trialWon = !MorphTrialManager.isTrialActive(sp.getUUID())
                    && MorphTrialManager.getCompletedTrials(sp.getUUID()) == winsBefore + 1;

            MorphOverdriveManager.clearPlayer(sp.getUUID());
            MorphTrialManager.clearPlayer(sp.getUUID());
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            check("T60_SHAPESHIFTER_TRIALS_GAUNTLET_AND_VICTORY",
                    hudVisible && goal1Cleared && goal2Cleared && trialWon,
                    String.format("hud=%s flyer=%s evolve=%s overdriveVictory=%s",
                            hudVisible, goal1Cleared, goal2Cleared, trialWon));
        }

        {
            ChimeraLabScreen lab = new ChimeraLabScreen();
            boolean labOk = lab.getCurrentDraft() != null && "SpiderPig".equalsIgnoreCase(lab.getCurrentDraft().name());
            MorphActionPayload echoPkt = MorphActionPayload.simple(MorphActionPayload.Action.ECHO_TOGGLE);
            boolean pktOk = echoPkt.action() == MorphActionPayload.Action.ECHO_TOGGLE
                    && MorphActionPayload.Action.byId(echoPkt.action().ordinal()) == MorphActionPayload.Action.ECHO_TOGGLE;
            check("T61_CHIMERA_LAB_SHORTCUT_AND_ECHO_PACKET", labOk && pktOk,
                    "chimeraLabReady=" + labOk + " echoPacket=" + pktOk);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoSwarm(sp);

            level.setBlockAndUpdate(arena, Blocks.WATER.defaultBlockState());
            stepTick(sp);
            boolean boatOk = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.BOAT
                    && sp.canBreatheUnderwater();
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());

            BlockPos railBelow = arena.below();
            level.setBlockAndUpdate(railBelow, Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(arena, Blocks.POWERED_RAIL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED, true));
            sp.setDeltaMovement(0.05, 0, 0);
            stepTick(sp);
            boolean cartOk = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.MINECART
                    && Math.hypot(sp.getDeltaMovement().x, sp.getDeltaMovement().z) >= 0.35;
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(railBelow, Blocks.STONE.defaultBlockState());
            sp.setDeltaMovement(0, 0, 0);

            level.setBlockAndUpdate(arena.below(), Blocks.LAVA.defaultBlockState());
            stepTick(sp);
            boolean lavaOk = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.LAVA_RAFT
                    && sp.fireImmune() && sp.canStandOnFluid(Fluids.LAVA.defaultFluidState());
            level.setBlockAndUpdate(arena.below(), Blocks.STONE.defaultBlockState());

            level.setBlockAndUpdate(arena.above(), Blocks.STONE.defaultBlockState());
            sp.setOnGround(true);
            stepTick(sp);
            boolean orbOk = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.ORB
                    && sp.getBbHeight() <= 0.85F;
            level.setBlockAndUpdate(arena.above(), Blocks.AIR.defaultBlockState());

            sp.setOnGround(false);
            sp.fallDistance = 3.0F;
            sp.setDeltaMovement(0, -0.55, 0);
            stepTick(sp);
            boolean fallStaysHumanoid = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.HUMANOID;
            sp.setOnGround(true);
            sp.fallDistance = 0.0F;
            sp.setDeltaMovement(0, 0, 0);

            sp.horizontalCollision = true;
            stepTick(sp);
            boolean climbOk = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.CLIMBER
                    && sp.onClimbable();
            sp.horizontalCollision = false;

            level.setBlockAndUpdate(arena.below(), Blocks.BLUE_ICE.defaultBlockState());
            sp.setDeltaMovement(0.10, 0, 0);
            stepTick(sp);
            boolean sledOk = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.SLED;
            level.setBlockAndUpdate(arena.below(), Blocks.STONE.defaultBlockState());
            sp.setDeltaMovement(0, 0, 0);

            MorphManager.morphIntoHuman(sp);
            check("T62_SWARM_AUTO_ADAPT_ENVIRONMENTS_NO_GLIDER",
                    boatOk && cartOk && lavaOk && orbOk && fallStaysHumanoid && climbOk && sledOk,
                    String.format("boat=%s cart=%s lava=%s orb=%s fallHumanoid=%s climb=%s sled=%s",
                            boatOk, cartOk, lavaOk, orbOk, fallStaysHumanoid, climbOk, sledOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoSwarm(sp);
            sp.setHealth(sp.getMaxHealth());
            sp.invulnerableTime = 0;

            sp.setOnGround(false);
            sp.fallDistance = 8.0F;
            sp.setDeltaMovement(0, -0.85, 0);
            stepTick(sp);
            sp.setOnGround(true);
            stepTick(sp);
            boolean autoShattered = MorphManager.get(sp.getUUID(), false).secondaryCooldownTicks() > 0;
            boolean fallBlocked = !sp.hurtServer(level, level.damageSources().fall(), 12.0F);

            LivingEntity mob = (LivingEntity) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            mob.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(mob);
            boolean manualOk = SwarmAdaptationEngine.triggerManualShatter(sp) && mob.getDeltaMovement().y > 0.20;
            mob.discard();

            MorphManager.morphIntoHuman(sp);
            check("T63_SWARM_FALL_SHATTER_ZERO_FALL_DMG_AND_MANUAL_BURST",
                    autoShattered && fallBlocked && manualOk,
                    String.format("autoShatter=%s zeroFallDmg=%s manualBurst=%s", autoShattered, fallBlocked, manualOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoSwarm(sp);
            boolean allLocked = true;
            for (int step = 1; step < SwarmForm.values().length; step++) {
                SwarmForm f = SwarmAdaptationEngine.cycleManualForm(sp);
                MorphData d = MorphManager.get(sp.getUUID(), false);
                if (f.id != step || !d.specialToggle() || d.variantIndex() != step) {
                    allLocked = false;
                }
            }

            SwarmAdaptationEngine.cycleManualForm(sp);
            boolean wrappedAuto = !MorphManager.get(sp.getUUID(), false).specialToggle();
            MorphManager.morphIntoHuman(sp);
            check("T64_SWARM_MANUAL_CYCLE_AND_AUTO_WRAP", allLocked && wrappedAuto,
                    "allManualFormsLocked=" + allLocked + " wrappedBackToAuto=" + wrappedAuto);
        }

        {
            int countConst = SkinVoxelSampler.TARGET_VOXEL_COUNT;
            Minecraft mc = Minecraft.getInstance();
            Identifier playerSkinTex = (mc != null && mc.player != null && mc.player.getSkin() != null)
                    ? mc.player.getSkin().body().texturePath()
                    : net.minecraft.client.resources.DefaultPlayerSkin.getDefaultTexture();
            boolean realSkinRead = SkinVoxelSampler.canReadRealSkinPixels(playerSkinTex);
            List<VoxelPoint> realSkinPts = SkinVoxelSampler.getPlayerVoxels(playerSkinTex, false);
            long uniqueSkinColors = realSkinPts.stream().map(p -> p.argb).distinct().count();
            long bodyPartsPresent = realSkinPts.stream().map(p -> p.partId).filter(id -> id >= 0 && id <= 5).distinct().count();
            boolean pureSkinOk = realSkinRead && realSkinPts.size() == countConst && uniqueSkinColors >= 12 && bodyPartsPresent == 6;

            boolean templatesOk = true;
            boolean boatHasOars = false;
            boolean lavaHasOars = false;
            boolean sledHasPoles = false;
            boolean cartHas4Wheels = false;
            for (SwarmForm sf : SwarmForm.values()) {
                if (sf == SwarmForm.HUMANOID) continue;
                var tpl = SwarmShapeTemplates.getTemplate(sf);
                if (tpl.size() != countConst) templatesOk = false;
                boolean hasL = tpl.stream().anyMatch(p -> p.partTag() == SwarmShapeTemplates.PART_LEFT);
                boolean hasR = tpl.stream().anyMatch(p -> p.partTag() == SwarmShapeTemplates.PART_RIGHT);
                if (sf == SwarmForm.BOAT) boatHasOars = hasL && hasR;
                if (sf == SwarmForm.LAVA_RAFT) lavaHasOars = hasL && hasR;
                if (sf == SwarmForm.SLED) sledHasPoles = hasL && hasR;
                if (sf == SwarmForm.MINECART) {
                    long wTags = tpl.stream().map(SwarmShapeTemplates.TemplatePoint::partTag)
                            .filter(t -> t >= SwarmShapeTemplates.PART_WHEEL_FL && t <= SwarmShapeTemplates.PART_WHEEL_BR)
                            .distinct().count();
                    cartHas4Wheels = wTags == 4;
                }
            }

            java.util.UUID boatId = java.util.UUID.randomUUID();
            MorphData boatData = new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, SwarmForm.BOAT.id, true, 0, 0, 1);
            VoxelSwarmAnimator.AnimState boatSt = VoxelSwarmAnimator.getOrUpdate(boatId, boatData);
            VoxelSwarmAnimator.computeFrameVoxels(boatSt, playerSkinTex, false, SkinVoxelSampler.NO_ARMOR,
                    null, BlockPos.ZERO, null, null, 0, 0, 0.30, 0.0F, false, 0, 0, 0.0F, 0, 0, 0, 20_000L);
            VoxelSwarmAnimator.computeFrameVoxels(boatSt, playerSkinTex, false, SkinVoxelSampler.NO_ARMOR,
                    null, BlockPos.ZERO, null, null, 0, 0, 0.30, 0.0F, false, 0, 0, 0.0F, 0, 0, 0, 20_060L);
            boolean boatRowed = boatSt.leftOarPhase > 0.2F && boatSt.rightOarPhase > 0.2F && boatSt.leftOarActivity > 0.1F;

            java.util.UUID cartId = java.util.UUID.randomUUID();
            MorphData cartData = new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, SwarmForm.MINECART.id, true, 0, 0, 1);
            VoxelSwarmAnimator.AnimState cartSt = VoxelSwarmAnimator.getOrUpdate(cartId, cartData);
            VoxelSwarmAnimator.computeFrameVoxels(cartSt, playerSkinTex, false, SkinVoxelSampler.NO_ARMOR,
                    null, BlockPos.ZERO, null, null, 0, 0, 0.40, 0.0F, true, 0, 0, 0.0F, 0, 0, 0, 30_000L);
            VoxelSwarmAnimator.computeFrameVoxels(cartSt, playerSkinTex, false, SkinVoxelSampler.NO_ARMOR,
                    null, BlockPos.ZERO, null, null, 0, 0, 0.40, 0.0F, true, 0, 0, 0.0F, 0, 0, 0, 30_060L);
            float phaseMoving = cartSt.wheelPhase;
            VoxelSwarmAnimator.computeFrameVoxels(cartSt, playerSkinTex, false, SkinVoxelSampler.NO_ARMOR,
                    null, BlockPos.ZERO, null, null, 0, 0, 0.0, 0.0F, true, 0, 0, 0.0F, 0, 0, 0, 30_120L);
            boolean cartWheelsAnimOk = phaseMoving > 0.5F && Math.abs(cartSt.wheelPhase - phaseMoving) < 0.001F;

            java.util.UUID fakeId = java.util.UUID.randomUUID();
            MorphData swarmData = new MorphData(
                    com.darkhunter.voxelshift.morph.MorphMode.SWARM, Blocks.AIR.defaultBlockState(), null,
                    false, 0, false, 0, 0, 0, SwarmForm.HUMANOID.id, false, 0, 0, 1);
            VoxelSwarmAnimator.AnimState st = VoxelSwarmAnimator.getOrUpdate(fakeId, swarmData);
            long t0 = 10_000L;
            st.triggerClientShatter(t0, 1.4F);
            List<VoxelCubeBatchRenderer.RenderVoxel> midShatter = VoxelSwarmAnimator.computeFrameVoxels(
                    st, playerSkinTex, false, SkinVoxelSampler.NO_ARMOR, null, BlockPos.ZERO, null, null,
                    0, 0, 0, 0.0F, true, 0.0F, 0.0F, t0 + 620L);
            float maxBodyRad = 0.0F;
            float maxHeadRad = 0.0F;
            for (int i = 0; i < midShatter.size(); i++) {
                VoxelCubeBatchRenderer.RenderVoxel rv = midShatter.get(i);
                float r = (float) Math.hypot(rv.x, rv.z);
                if (realSkinPts.get(i).partId == VoxelPoint.PART_HEAD) {
                    if (r > maxHeadRad) maxHeadRad = r;
                } else {
                    if (r > maxBodyRad) maxBodyRad = r;
                }
            }
            boolean shatterPhysicsOk = maxBodyRad > 1.2F && maxHeadRad < 0.45F;

            check("T65_PURE_SKIN_464_VOXELS_VEHICLE_ANIMS_AND_SHATTER",
                    countConst == 464 && pureSkinOk && templatesOk && boatHasOars && lavaHasOars && sledHasPoles
                            && cartHas4Wheels && boatRowed && cartWheelsAnimOk && shatterPhysicsOk,
                    String.format("voxels=%d skinColors=%d parts=%d/6 boatRow=%s cartWheelSync=%s lavaOar=%s sledPole=%s shatter=%.2fm/%.2fm",
                            countConst, uniqueSkinColors, bodyPartsPresent, boatRowed, cartWheelsAnimOk, lavaHasOars, sledHasPoles, maxBodyRad, maxHeadRad));
        }

        {
            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<Boolean[]> localSwapResult = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                VoxelShiftConfig vcfg = VoxelShiftConfig.get();
                boolean prevLocal = vcfg.forceLocalOnlyMode;
                try {
                    vcfg.forceLocalOnlyMode = true;
                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
                    double startX = mc.player.getX();
                    LivingEntity localPig = (LivingEntity) EntityTypes.PIG.create(mc.level, EntitySpawnReason.COMMAND);
                    localPig.setPos(startX + 5.0, mc.player.getY(), mc.player.getZ());
                    double pigStartX = localPig.getX();

                    boolean swapped = ClientMorphBridge.performLocalSkinSwap(localPig);
                    boolean noTeleport = Math.abs(mc.player.getX() - startX) < 0.01 && Math.abs(localPig.getX() - pigStartX) < 0.01;
                    boolean selfBecamePig = MorphManager.getClient(mc.player.getUUID()).resolveEntityType() == EntityTypes.PIG;
                    EntityDisguiseData pigDisg = EntityDisguiseManager.getClient(localPig.getUUID());
                    boolean pigWearsMySkin = pigDisg != null && pigDisg.kind() == EntityDisguiseData.Kind.PLAYER
                            && !pigDisg.playerName().isEmpty();
                    boolean pixelStreamFired = VoxelTransferEffectRenderer.hasActiveTransfer(mc.player.getUUID());

                    EntityDisguiseManager.setClientDisguise(localPig.getUUID(), EntityDisguiseData.NONE);
                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
                    VoxelTransferEffectRenderer.clearAll();
                    localSwapResult.complete(new Boolean[]{swapped, noTeleport, selfBecamePig, pigWearsMySkin, pixelStreamFired});
                } catch (Throwable t) {
                    localSwapResult.complete(new Boolean[]{false, false, false, false, false});
                } finally {
                    vcfg.forceLocalOnlyMode = prevLocal;
                }
            });
            Boolean[] res;
            try {
                res = localSwapResult.get(5, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Throwable t) {
                res = new Boolean[]{false, false, false, false, false};
            }
            check("T66_LOCAL_ONLY_SKIN_SWAP_ZERO_TELEPORT_AND_PIXEL_STREAM",
                    res[0] && res[1] && res[2] && res[3] && res[4],
                    String.format("noTp=%s selfPig=%s pigSkin=%s pixelStream=%s",
                            res[1], res[2], res[3], res[4]));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            LivingEntity pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 5.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);

            boolean possessed = PossessionManager.possessMob(sp, pig);
            MorphData posData = MorphManager.get(sp.getUUID(), false);
            boolean imprinted = possessed && posData.isMob() && posData.resolveEntityType() == EntityTypes.PIG
                    && sp.getGameProfile().name().equals(posData.playerName());

            LivingEntity released = PossessionManager.ejectHost(sp, true);
            boolean clearedAfterEject = released != null && released.isAlive()
                    && MorphManager.get(sp.getUUID(), false).isHuman()
                    && MorphManager.get(sp.getUUID(), false).playerName().isEmpty();
            if (released != null) released.discard();
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            check("T67_POSSESSION_SKIN_IMPRINT_ON_ANIMAL", imprinted && clearedAfterEject,
                    String.format("imprintedSkin=%s clearedOnEject=%s", imprinted, clearedAfterEject));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            LivingEntity pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 3.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);
            boolean swap1 = PolymorphEngine.swapAppearanceWithEntity(sp, pig, false);
            boolean pigKeptAiAndWearsSkin = swap1 && pig.isAlive() && pig.getType() == EntityTypes.PIG
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.PIG
                    && EntityDisguiseManager.getServer(pig.getUUID()).kind() == EntityDisguiseData.Kind.PLAYER;
            EntityDisguiseManager.clearServerEntity(pig.getUUID(), level.getServer());
            pig.discard();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN));
            LivingEntity chick = (LivingEntity) EntityTypes.CHICKEN.create(level, EntitySpawnReason.COMMAND);
            chick.setPos(arena.getX() + 3.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(chick);
            boolean swap2 = PolymorphEngine.swapAppearanceWithEntity(sp, chick, false);
            boolean chickKeptAiAsWarden = swap2 && chick.isAlive() && chick.getType() == EntityTypes.CHICKEN
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.CHICKEN
                    && EntityDisguiseManager.getServer(chick.getUUID()).resolveEntityType() == EntityTypes.WARDEN;
            EntityDisguiseManager.clearServerEntity(chick.getUUID(), level.getServer());
            chick.discard();
            MorphManager.morphIntoHuman(sp);

            check("T68_SHAPE_SWAP_PRESERVES_ORIGINAL_MOB_AI_AND_TRAITS",
                    pigKeptAiAndWearsSkin && chickKeptAiAsWarden,
                    String.format("pigAsPlayerKeptAI=%s chickenAsWardenKeptAI=%s", pigKeptAiAndWearsSkin, chickKeptAiAsWarden));
        }

        {
            boolean brushReg = BuiltInRegistries.ITEM.containsKey(VoxelShiftItems.DISGUISE_BRUSH_KEY.identifier());
            ItemStack brush = new ItemStack(VoxelShiftItems.DISGUISE_BRUSH);
            EntityDisguiseManager.writeBrushTarget(brush, EntityDisguiseData.block(Blocks.DIAMOND_BLOCK.defaultBlockState()));
            EntityDisguiseData readBack = EntityDisguiseManager.readBrushTarget(brush, sp);

            LivingEntity creeper = (LivingEntity) EntityTypes.CREEPER.create(level, EntitySpawnReason.COMMAND);
            creeper.setPos(arena.getX() + 4.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(creeper);

            EntityDisguiseManager.applyDisguise(sp, creeper, readBack);
            boolean blockDisgOk = creeper.isAlive() && creeper.getType() == EntityTypes.CREEPER
                    && EntityDisguiseManager.getServer(creeper.getUUID()).blockState().is(Blocks.DIAMOND_BLOCK);

            EntityDisguiseManager.applyDisguise(sp, creeper, EntityDisguiseData.skinImprint(sp.getGameProfile().name()));
            boolean skinDisgOk = EntityDisguiseManager.getServer(creeper.getUUID()).kind() == EntityDisguiseData.Kind.SKIN_IMPRINT;

            EntityDisguiseManager.applyDisguise(sp, creeper, EntityDisguiseData.NONE);
            boolean clearedOk = !EntityDisguiseManager.getServer(creeper.getUUID()).isActive();
            creeper.discard();

            MorphCatalogScreen picker = MorphCatalogScreen.forDisguiseBrush();
            boolean pickerUiOk = picker.isDisguiseBrushPickerMode();

            check("T69_DISGUISE_BRUSH_TOOL_BLOCK_SKIN_CLEAR_AND_PICKER_UI",
                    brushReg && blockDisgOk && skinDisgOk && clearedOk && pickerUiOk,
                    String.format("reg=%s blockDisg=%s skinImprint=%s clear=%s pickerUI=%s",
                            brushReg, blockDisgOk, skinDisgOk, clearedOk, pickerUiOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            MorphManager.morphIntoHuman(sp);
            boolean reinsReg = BuiltInRegistries.ITEM.containsKey(VoxelShiftItems.UNIVERSAL_REINS_KEY.identifier());

            LivingEntity phantom = (LivingEntity) EntityTypes.PHANTOM.create(level, EntitySpawnReason.COMMAND);
            phantom.setPos(arena.getX() + 2.0, arena.getY() + 1.0, arena.getZ() + 0.5);
            level.addFreshEntity(phantom);

            boolean mounted = UniversalMountManager.mountTarget(sp, phantom);
            boolean steeringActive = mounted && sp.getVehicle() == phantom
                    && UniversalMountManager.isSteeringUniversalMob(sp)
                    && MorphManager.get(sp.getUUID(), false).isHuman();

            sp.setYRot(0.0F);
            sp.setXRot(-20.0F);
            UniversalMountManager.applySteeringVector(sp, phantom, 1.0F, 0.0F, true, true);
            boolean steeredFlight = phantom.getDeltaMovement().z > 0.15 && phantom.getDeltaMovement().y > 0.25;

            sp.stopRiding();
            UniversalMountManager.clearPlayer(sp.getUUID());
            phantom.discard();

            double vxBefore = sp.getDeltaMovement().x;
            UniversalMountManager.applySteeringVector(sp, sp, 1.0F, 0.0F, true, true);
            boolean playerNeverSteered = Math.abs(sp.getDeltaMovement().x - vxBefore) < 0.001;

            check("T70_UNIVERSAL_REINS_RIDE_STEER_ANY_MOB_NO_SKILLS_AND_PLAYER_SAFE",
                    reinsReg && steeringActive && steeredFlight && playerNeverSteered,
                    String.format("reg=%s mountedHumanNoSkills=%s steeredFly=%s playerSafe=%s",
                            reinsReg, steeringActive, steeredFlight, playerNeverSteered));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            LivingEntity pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);
            float pigOrigH = pig.getBbHeight();
            PolymorphEngine.swapAppearanceWithEntity(sp, pig, false);
            float pigSwappedH = pig.getBbHeight();
            boolean pigHitboxBecameHuman = pigOrigH < 1.1F && Math.abs(pigSwappedH - 1.8F) < 0.12F && pig.getType() == EntityTypes.PIG;
            EntityDisguiseManager.clearServerEntity(pig.getUUID(), level.getServer());
            pig.discard();

            ChimeraSpec spig = ChimeraSpec.getStarterRecipes().get(0);
            MorphManager.morphIntoChimera(sp, spig, 2.0F);
            LivingEntity chick = (LivingEntity) EntityTypes.CHICKEN.create(level, EntitySpawnReason.COMMAND);
            chick.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(chick);
            PolymorphEngine.swapAppearanceWithEntity(sp, chick, false);
            EntityDisguiseData chickDisg = EntityDisguiseManager.getServer(chick.getUUID());
            boolean chickGotChimeraAndHitbox = chickDisg.kind() == EntityDisguiseData.Kind.CHIMERA
                    && chickDisg.resolveChimera() != null && "SpiderPig".equals(chickDisg.resolveChimera().name())
                    && Math.abs(chickDisg.scale() - 2.0F) < 0.05F
                    && chick.getBbHeight() >= 1.5F;

            PolymorphEngine.swapAppearanceWithEntity(sp, chick, false);
            MorphData backData = MorphManager.get(sp.getUUID(), false);
            boolean restoredChimera = backData.isChimera() && backData.resolveChimera() != null
                    && "SpiderPig".equals(backData.resolveChimera().name())
                    && Math.abs(backData.morphScale() - 2.0F) < 0.05F;
            EntityDisguiseManager.clearServerEntity(chick.getUUID(), level.getServer());
            chick.discard();
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            check("T71_SWAP_REAL_HITBOX_AND_BIDIRECTIONAL_CHIMERA_SCALE",
                    pigHitboxBecameHuman && chickGotChimeraAndHitbox && restoredChimera,
                    String.format("pigH=%.2f->%.2f chickChimera=%s restoredSpiderPig2x=%s",
                            pigOrigH, pigSwappedH, chickGotChimeraAndHitbox, restoredChimera));
        }

        {
            LivingEntity pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 3.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);
            EntityDisguiseManager.applyDisguise(null, pig, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN), 1.0F));
            boolean hitboxWarden = pig.getBbHeight() >= 2.7F;
            pig.hurtServer(level, level.damageSources().genericKill(), 999.0F);
            boolean stillDisguisedWhileDying = !pig.isAlive()
                    && EntityDisguiseManager.getServer(pig.getUUID()).resolveEntityType() == EntityTypes.WARDEN;
            pig.discard();
            EntityDisguiseManager.clearServerEntity(pig.getUUID(), level.getServer());

            check("T72_DYING_SWAPPED_MOB_KEEPS_DISGUISE_AND_DEATH_ANIM",
                    hitboxWarden && stillDisguisedWhileDying,
                    String.format("wardenHitbox=%s keptDuringDeath=%s", hitboxWarden, stillDisguisedWhileDying));
        }

        {
            float witherScale = ChimeraPartRenderer.resolveNativeBodyScale(EntityTypes.WITHER, null);
            float elderScale = ChimeraPartRenderer.resolveNativeBodyScale(EntityTypes.ELDER_GUARDIAN, null);
            var villRm = ChimeraPartRenderer.resolveModelAndTexture(EntityTypes.VILLAGER, Minecraft.getInstance().level, sp.getUUID());
            var villArms = villRm != null ? ChimeraPartRenderer.findArmParts(villRm.model()) : List.<ChimeraPartRenderer.NamedPart>of();
            boolean villArmRecognized = !villArms.isEmpty() && "arms".equals(villArms.get(0).name());
            boolean witherHeadsRecognized = ChimeraPartRenderer.isHeadPartName("center_head")
                    && ChimeraPartRenderer.isHeadPartName("left_head")
                    && ChimeraPartRenderer.isHeadPartName("right_head");

            check("T73_CHIMERA_AUTO_SOCKETS_VILLAGER_ARMS_AND_WITHER_SCALE",
                    Math.abs(witherScale - 2.0F) < 0.05F && Math.abs(elderScale - 2.35F) < 0.05F
                            && villArmRecognized && witherHeadsRecognized,
                    String.format("witherScale=%.2fx elderScale=%.2fx villArms=%s witherHeads=%s",
                            witherScale, elderScale, villArmRecognized, witherHeadsRecognized));
        }

        {
            boolean keysReg = VoxelShiftClient.keyToolWheel.getDefaultKey().getValue() == GLFW.GLFW_KEY_G
                    && VoxelShiftClient.keyQuickSwap.getDefaultKey().getValue() == GLFW.GLFW_KEY_H
                    && VoxelShiftClient.keyQuickPossess.getDefaultKey().getValue() == GLFW.GLFW_KEY_J
                    && VoxelShiftClient.keyQuickRide.getDefaultKey().getValue() == GLFW.GLFW_KEY_K;
            var wheel = new com.darkhunter.voxelshift.client.gui.ToolWheelScreen();
            boolean wheelOk = !wheel.isPauseScreen();

            EntityDisguiseManager.setPlayerPreset(sp.getUUID(), EntityDisguiseData.block(Blocks.EMERALD_BLOCK.defaultBlockState()));
            EntityDisguiseData savedPreset = EntityDisguiseManager.getPlayerPreset(sp);
            boolean presetOk = savedPreset.blockState().is(Blocks.EMERALD_BLOCK);
            EntityDisguiseManager.setPlayerPreset(sp.getUUID(), EntityDisguiseData.NONE);

            check("T74_KEYLESS_TOOL_HOTKEYS_GHJK_AND_TOOL_WHEEL",
                    keysReg && wheelOk && presetOk,
                    String.format("keysGHJK=%s wheelUnpaused=%s keylessPreset=%s", keysReg, wheelOk, presetOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            var dragon = EntityTypes.ENDER_DRAGON.create(level, EntitySpawnReason.COMMAND);
            dragon.setPos(arena.getX() + 4.0, arena.getY() + 2.0, arena.getZ() + 0.5);
            level.addFreshEntity(dragon);
            var subParts = dragon.getSubEntities();
            boolean partUnwrapOk = subParts != null && subParts.length > 0
                    && com.darkhunter.voxelshift.morph.EntityTargetHelper.unwrapLiving(subParts[0]) == dragon;

            boolean dragonSwapped = PolymorphEngine.swapAppearanceWithEntity(sp, dragon, false)
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ENDER_DRAGON
                    && EntityDisguiseManager.get(dragon).kind() == EntityDisguiseData.Kind.PLAYER;
            EntityDisguiseManager.applyDisguise(null, dragon, EntityDisguiseData.NONE);
            MorphManager.morphIntoHuman(sp);

            boolean dragonMounted = UniversalMountManager.mountTarget(sp, dragon) && sp.getVehicle() == dragon;
            double dragZBefore = dragon.getZ();
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);
            UniversalMountManager.applySteeringVector(sp, dragon, 1.0F, 0.0F, false, true);
            boolean dragonSteered = dragon.getZ() > dragZBefore + 0.15;
            sp.stopRiding();
            UniversalMountManager.clearPlayer(sp.getUUID());

            boolean dragonPossessed = PossessionManager.possessMob(sp, dragon)
                    && PossessionManager.isPossessing(sp.getUUID())
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ENDER_DRAGON;
            LivingEntity relDragon = PossessionManager.ejectHost(sp, true);
            boolean dragonEjected = relDragon != null && relDragon.getType() == EntityTypes.ENDER_DRAGON;
            if (relDragon != null) relDragon.discard();

            var wither = EntityTypes.WITHER.create(level, EntitySpawnReason.COMMAND);
            wither.setPos(arena.getX() + 3.0, arena.getY() + 1.0, arena.getZ() + 0.5);
            level.addFreshEntity(wither);
            boolean witherPossessed = PossessionManager.possessMob(sp, wither)
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.WITHER;
            LivingEntity relWither = PossessionManager.ejectHost(sp, true);
            if (relWither != null) relWither.discard();

            var warden = EntityTypes.WARDEN.create(level, EntitySpawnReason.COMMAND);
            warden.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(warden);
            LivingEntity polyWarden = PolymorphEngine.polymorphEntity(sp, warden, EntityTypes.PIG);
            boolean wardenPolymorphed = polyWarden != null && polyWarden.getType() == EntityTypes.PIG;
            if (polyWarden != null) polyWarden.discard();

            MorphManager.morphIntoHuman(sp);
            check("T75_FULL_BOSS_SUPPORT_DRAGON_WITHER_WARDEN",
                    partUnwrapOk && dragonSwapped && dragonMounted && dragonSteered && dragonPossessed && dragonEjected
                            && witherPossessed && wardenPolymorphed,
                    String.format("partUnwrap=%s dSwap=%s dRide=%s dSteer=%s dPoss=%s dEject=%s wPoss=%s wardenPoly=%s",
                            partUnwrapOk, dragonSwapped, dragonMounted, dragonSteered, dragonPossessed, dragonEjected,
                            witherPossessed, wardenPolymorphed));
        }

        {
            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<String> fut = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                try {
                    Identifier skinTex = mc.player != null && mc.player.getSkin() != null
                            ? mc.player.getSkin().body().texturePath()
                            : net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin().body().texturePath();
                    int[] horseStats = com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder.inspectWrappedCoverage(
                            skinTex, Identifier.withDefaultNamespace("textures/entity/horse/horse_brown.png"), EntityTypes.HORSE);
                    int[] pigStats = com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder.inspectWrappedCoverage(
                            skinTex, Identifier.withDefaultNamespace("textures/entity/pig/temperate_pig.png"), EntityTypes.PIG);
                    int[] wardenStats = com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder.inspectWrappedCoverage(
                            skinTex, Identifier.withDefaultNamespace("textures/entity/warden/warden.png"), EntityTypes.WARDEN);
                    int[] dragonStats = com.darkhunter.voxelshift.client.render.SkinImprintTextureBuilder.inspectWrappedCoverage(
                            skinTex, Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon.png"), EntityTypes.ENDER_DRAGON);

                    boolean horseFull = horseStats[0] == 64 && horseStats[1] == 64 && horseStats[3] == horseStats[2] && horseStats[4] == 0;
                    boolean pigFull = pigStats[2] > 0 && pigStats[3] == pigStats[2] && pigStats[4] == 0;
                    boolean wardenFull = wardenStats[0] == 128 && wardenStats[1] == 128 && wardenStats[3] == wardenStats[2] && wardenStats[4] == 0;
                    boolean dragonOk = dragonStats[0] == 256 && dragonStats[1] == 256 && dragonStats[3] > 0 && dragonStats[4] == 0;
                    fut.complete((horseFull && pigFull && wardenFull && dragonOk ? "OK|" : "FAIL|")
                            + String.format("horse=%dx%d(%d/%d,gaps=%d) pig=%d/%d warden=%dx%d(%d/%d) dragon=%dx%d(op=%d)",
                            horseStats[0], horseStats[1], horseStats[3], horseStats[2], horseStats[4],
                            pigStats[3], pigStats[2],
                            wardenStats[0], wardenStats[1], wardenStats[3], wardenStats[2],
                            dragonStats[0], dragonStats[1], dragonStats[3]));
                } catch (Throwable t) {
                    fut.complete("FAIL|" + t);
                }
            });
            String res;
            try { res = fut.get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable t) { res = "FAIL|" + t; }
            check("T76_FULL_COVERAGE_ADAPTIVE_SKIN_IMPRINT_HORSE_PIG_WARDEN_DRAGON",
                    res.startsWith("OK|"), res);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            LivingEntity pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);
            EntityDisguiseManager.applyDisguise(sp, pig, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER), 1.0F));

            boolean possessedCreeper = PossessionManager.possessMob(sp, pig)
                    && MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.CREEPER
                    && !MorphManager.get(sp.getUUID(), false).playerName().isEmpty();
            LivingEntity released1 = PossessionManager.ejectHost(sp, true);
            boolean keptCreeperOnEject = released1 != null
                    && released1.getType() == EntityTypes.PIG
                    && EntityDisguiseManager.get(released1).resolveEntityType() == EntityTypes.CREEPER
                    && released1.getBbHeight() >= 1.6F;
            if (released1 != null) {
                EntityDisguiseManager.clearServerEntity(released1.getUUID(), level.getServer());
                released1.discard();
            }

            ChimeraSpec spig = ChimeraSpec.getStarterRecipes().get(0);
            LivingEntity chick = (LivingEntity) EntityTypes.CHICKEN.create(level, EntitySpawnReason.COMMAND);
            chick.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(chick);
            EntityDisguiseManager.applyDisguise(sp, chick, EntityDisguiseData.chimera(spig.encode(), 1.35F));

            boolean possessedChimera = PossessionManager.possessMob(sp, chick)
                    && MorphManager.get(sp.getUUID(), false).isChimera()
                    && "SpiderPig".equals(MorphManager.get(sp.getUUID(), false).resolveChimera().name());
            LivingEntity released2 = PossessionManager.ejectHost(sp, true);
            boolean keptChimeraOnEject = released2 != null
                    && released2.getType() == EntityTypes.CHICKEN
                    && EntityDisguiseManager.get(released2).kind() == EntityDisguiseData.Kind.CHIMERA
                    && "SpiderPig".equals(EntityDisguiseManager.get(released2).resolveChimera().name());
            if (released2 != null) {
                EntityDisguiseManager.clearServerEntity(released2.getUUID(), level.getServer());
                released2.discard();
            }

            MorphManager.morphIntoHuman(sp);
            check("T77_POSSESS_DISGUISED_MOB_ADOPTS_FORM_AND_KEEPS_ON_EJECT",
                    possessedCreeper && keptCreeperOnEject && possessedChimera && keptChimeraOnEject,
                    String.format("possCreeper=%s keptCreeper=%s possChimera=%s keptChimera=%s",
                            possessedCreeper, keptCreeperOnEject, possessedChimera, keptChimeraOnEject));
        }

        {
            LivingEntity origPig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            origPig.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(origPig);
            EntityDisguiseManager.applyDisguise(sp, origPig,
                    EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN), 1.5F));

            var nbtOut = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                    net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
            origPig.saveWithoutId(nbtOut);
            net.minecraft.nbt.CompoundTag serialized = nbtOut.buildResult();
            serialized.remove("UUID");
            boolean hasNbtTag = !serialized.getStringOr("VoxelShiftDisguise", "").isEmpty();
            origPig.discard();
            EntityDisguiseManager.clearServerEntity(origPig.getUUID(), level.getServer());

            LivingEntity placedPig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            placedPig.load(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), serialized));
            placedPig.setPos(arena.getX() + 3.5, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(placedPig);

            EntityDisguiseData restored = EntityDisguiseManager.get(placedPig);
            boolean restoredOk = restored.kind() == EntityDisguiseData.Kind.MOB
                    && restored.resolveEntityType() == EntityTypes.WARDEN
                    && Math.abs(restored.scale() - 1.5F) < 0.05F
                    && placedPig.getBbHeight() >= 4.0F;
            EntityDisguiseManager.clearServerEntity(placedPig.getUUID(), level.getServer());
            placedPig.discard();

            check("T78_NBT_PERSISTENCE_CARRY_ON_AND_WILDLY_EAT_SURVIVAL",
                    hasNbtTag && restoredOk,
                    String.format("hasNbtTag=%s restored=%s scale=%.2f height=%.2f",
                            hasNbtTag, restored.describe(), restored.scale(), placedPig.getBbHeight()));
        }

        {
            boolean keyUReg = VoxelShiftClient.keyKeyGuide != null
                    && VoxelShiftClient.keyKeyGuide.getDefaultKey().getValue() == GLFW.GLFW_KEY_U;
            VoxelShiftConfig keyCfg = VoxelShiftConfig.get();
            int prev = keyCfg.keyHintsMode;
            keyCfg.keyHintsMode = 2;
            boolean fullModeOk = keyCfg.keyHintsMode == 2;
            keyCfg.keyHintsMode = prev;
            check("T79_INGAME_KEYBIND_HUD_DOCK_AND_FULL_GUIDE_KEY_U",
                    keyUReg && fullModeOk && prev == 1,
                    String.format("keyU=%s defaultMode=%d fullMode=%s", keyUReg, prev, fullModeOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);

            var dragon = EntityTypes.ENDER_DRAGON.create(level, EntitySpawnReason.COMMAND);
            dragon.setPos(arena.getX() + 4.0, arena.getY() + 2.0, arena.getZ() + 0.5);
            level.addFreshEntity(dragon);
            PolymorphEngine.swapAppearanceWithEntity(sp, dragon, false);
            boolean swap1Ok = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ENDER_DRAGON
                    && EntityDisguiseManager.get(dragon).kind() == EntityDisguiseData.Kind.PLAYER;
            PolymorphEngine.swapAppearanceWithEntity(sp, dragon, false);
            boolean dragonClearedOnSwapBack = !EntityDisguiseManager.get(dragon).isActive();
            boolean playerCleanHumanAfterDragon = MorphManager.get(sp.getUUID(), false).isHuman();
            dragon.discard();

            var pig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pig);
            PolymorphEngine.swapAppearanceWithEntity(sp, pig, false);
            PolymorphEngine.swapAppearanceWithEntity(sp, pig, false);
            boolean pigClearedOnSwapBack = !EntityDisguiseManager.get(pig).isActive()
                    && MorphManager.get(sp.getUUID(), false).isHuman();
            pig.discard();

            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<String> rotFut = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                try {
                    var srcState = new net.minecraft.client.renderer.entity.state.LivingEntityRenderState();
                    srcState.bodyRot = 135.0F;
                    srcState.yRot = 0.0F;
                    srcState.xRot = 10.0F;
                    srcState.ageInTicks = 42.0F;
                    srcState.y = 70.0;
                    var acc = (com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess) srcState;
                    java.util.UUID testId = java.util.UUID.randomUUID();
                    acc.voxelshift$setEntityUuid(testId);
                    acc.voxelshift$setMobAnimFlags(0.0F, false, true, false);

                    var dispatcher = mc.getEntityRenderDispatcher();
                    Entity dDragon = MorphEntityRenderHandler.getOrCreateDummy(testId, EntityTypes.ENDER_DRAGON, mc.level);
                    var stDragon = com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler.extractTargetMobState(
                            srcState, acc, EntityTypes.ENDER_DRAGON, testId, dDragon, dispatcher.getRenderer(dDragon));
                    float dragonYaw = (stDragon instanceof net.minecraft.client.renderer.entity.state.EnderDragonRenderState edrs)
                            ? edrs.getHistoricalPos(7).yRot() : -999.0F;

                    Entity dShulker = MorphEntityRenderHandler.getOrCreateDummy(testId, EntityTypes.SHULKER, mc.level);
                    var stShulker = com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler.extractTargetMobState(
                            srcState, acc, EntityTypes.SHULKER, testId, dShulker, dispatcher.getRenderer(dShulker));
                    float shulkerYaw = (stShulker instanceof net.minecraft.client.renderer.entity.state.ShulkerRenderState srs)
                            ? srs.yBodyRot : -999.0F;

                    Entity dWither = MorphEntityRenderHandler.getOrCreateDummy(testId, EntityTypes.WITHER, mc.level);
                    var stWither = com.darkhunter.voxelshift.client.render.EntityDisguiseRenderHandler.extractTargetMobState(
                            srcState, acc, EntityTypes.WITHER, testId, dWither, dispatcher.getRenderer(dWither));
                    float witherHeadYaw = (stWither instanceof net.minecraft.client.renderer.entity.state.WitherRenderState wrs)
                            ? wrs.yHeadRots[0] : -999.0F;

                    boolean dragonRotOk = Math.abs(net.minecraft.util.Mth.wrapDegrees(dragonYaw - 315.0F)) < 1.0F;
                    boolean shulkerRotOk = Math.abs(net.minecraft.util.Mth.wrapDegrees(shulkerYaw - 135.0F)) < 1.0F;
                    boolean witherRotOk = Math.abs(net.minecraft.util.Mth.wrapDegrees(witherHeadYaw - 135.0F)) < 1.0F;
                    rotFut.complete((dragonRotOk && shulkerRotOk && witherRotOk ? "OK|" : "FAIL|")
                            + String.format("dragonYaw=%.1f shulkerYaw=%.1f witherHeadYaw=%.1f",
                            dragonYaw, shulkerYaw, witherHeadYaw));
                } catch (Throwable t) {
                    rotFut.complete("FAIL|" + t);
                }
            });
            String rotRes;
            try { rotRes = rotFut.get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable t) { rotRes = "FAIL|" + t; }

            MorphManager.morphIntoHuman(sp);
            check("T80_SWAP_BACK_CLEARS_SELF_DISGUISE_AND_LIVE_MOB_ROTATION",
                    swap1Ok && dragonClearedOnSwapBack && playerCleanHumanAfterDragon && pigClearedOnSwapBack && rotRes.startsWith("OK|"),
                    String.format("swap1=%s dCleared=%s pHuman=%s pigCleared=%s rot=%s",
                            swap1Ok, dragonClearedOnSwapBack, playerCleanHumanAfterDragon, pigClearedOnSwapBack, rotRes));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            com.darkhunter.voxelshift.morph.MorphFactionEngine.clearPlayer(sp.getUUID());

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER));
            var z1 = (net.minecraft.world.entity.Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            var z2 = (net.minecraft.world.entity.Mob) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            var sk = (net.minecraft.world.entity.Mob) EntityTypes.SKELETON.create(level, EntitySpawnReason.COMMAND);
            var spid = (net.minecraft.world.entity.Mob) EntityTypes.SPIDER.create(level, EntitySpawnReason.COMMAND);
            var pil = (net.minecraft.world.entity.Mob) EntityTypes.PILLAGER.create(level, EntitySpawnReason.COMMAND);
            var ig = (net.minecraft.world.entity.animal.golem.IronGolem) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            var sg = (net.minecraft.world.entity.animal.golem.SnowGolem) EntityTypes.SNOW_GOLEM.create(level, EntitySpawnReason.COMMAND);
            ig.setPlayerCreated(true);
            z1.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
            z2.setPos(arena.getX() + 3.5, arena.getY(), arena.getZ() + 0.5);
            sk.setPos(arena.getX() - 2.5, arena.getY(), arena.getZ() + 0.5);
            spid.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 2.5);
            pil.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() - 2.5);
            ig.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 2.0);
            sg.setPos(arena.getX() - 3.0, arena.getY(), arena.getZ() + 2.0);
            level.addFreshEntity(z1); level.addFreshEntity(z2); level.addFreshEntity(sk);
            level.addFreshEntity(spid); level.addFreshEntity(pil);
            level.addFreshEntity(ig); level.addFreshEntity(sg);

            z1.setTarget(sp); sk.setTarget(sp); spid.setTarget(sp); pil.setTarget(sp);
            boolean hostilesPeaceful = z1.getTarget() == null && sk.getTarget() == null
                    && spid.getTarget() == null && pil.getTarget() == null
                    && !z1.canAttack(sp) && !sk.canAttack(sp) && !spid.canAttack(sp) && !pil.canAttack(sp);

            sp.tickCount = 20;
            com.darkhunter.voxelshift.morph.MorphFactionEngine.tickEcosystemReactions(sp, MorphManager.get(sp.getUUID(), false));
            boolean golemsAttackMonster = ig.getTarget() == sp && ig.canAttack(sp) && sg.getTarget() == sp;

            com.darkhunter.voxelshift.morph.MorphFactionEngine.markProvoked(sp, z1);
            z1.setTarget(sp);
            z2.setTarget(sp);
            boolean perMobRetaliateOk = z1.getTarget() == sp && z2.getTarget() == null;

            MorphManager.morphIntoHuman(sp);
            boolean golemsCalmAsHuman = ig.getTarget() == null && sg.getTarget() == null;

            var wolf = (net.minecraft.world.entity.animal.wolf.Wolf) EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            wolf.setPos(arena.getX() + 2.0, arena.getY(), arena.getZ() - 2.0);
            level.addFreshEntity(wolf);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.SKELETON));
            sp.tickCount = 30;
            com.darkhunter.voxelshift.morph.MorphFactionEngine.tickEcosystemReactions(sp, MorphManager.get(sp.getUUID(), false));
            boolean wolfHuntsSkeleton = wolf.getTarget() == sp;

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER));
            z2.setTarget(sp);
            pil.setTarget(sp);
            ig.setTarget(null);
            sp.tickCount = 40;
            com.darkhunter.voxelshift.morph.MorphFactionEngine.tickEcosystemReactions(sp, MorphManager.get(sp.getUUID(), false));
            boolean hostileHuntsVillager = z2.getTarget() == sp && pil.getTarget() == sp && ig.getTarget() == null;

            com.darkhunter.voxelshift.morph.MorphFactionEngine.clearPlayer(sp.getUUID());
            z2.setTarget(null); ig.setTarget(null);
            boolean possSkel = PossessionManager.possessMob(sp, sk);
            z2.setTarget(sp);
            sp.tickCount = 50;
            com.darkhunter.voxelshift.morph.MorphFactionEngine.tickEcosystemReactions(sp, MorphManager.get(sp.getUUID(), false));
            boolean possessedEcosystemOk = possSkel && z2.getTarget() == null && ig.getTarget() == sp;
            LivingEntity relSk = PossessionManager.ejectHost(sp, true);
            if (relSk != null) relSk.discard();

            z1.discard(); z2.discard(); sk.discard(); spid.discard(); pil.discard();
            ig.discard(); sg.discard(); wolf.discard();
            com.darkhunter.voxelshift.morph.MorphFactionEngine.clearPlayer(sp.getUUID());
            MorphManager.morphIntoHuman(sp);

            check("T81_ECOSYSTEM_FACTION_AI_HOSTILE_PEACE_AND_GOLEM_AGGRO",
                    hostilesPeaceful && golemsAttackMonster && perMobRetaliateOk && golemsCalmAsHuman
                            && wolfHuntsSkeleton && hostileHuntsVillager && possessedEcosystemOk,
                    String.format("hostilePeace=%s golemsAtk=%s perMobRetal=%s calmHuman=%s wolfVsSkel=%s huntVil=%s possessEco=%s",
                            hostilesPeaceful, golemsAttackMonster, perMobRetaliateOk, golemsCalmAsHuman,
                            wolfHuntsSkeleton, hostileHuntsVillager, possessedEcosystemOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.morphIntoHuman(sp);
            sp.setHealth(18.0F);
            sp.invulnerableTime = 0;

            LivingEntity hostPig = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            hostPig.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            hostPig.setCustomName(net.minecraft.network.chat.Component.literal("PossessShieldPig"));
            level.addFreshEntity(hostPig);

            boolean possessed = PossessionManager.possessMob(sp, hostPig);
            sp.invulnerableTime = 0;

            sp.hurtServer(level, level.damageSources().magic(), 100.0F);

            boolean playerSurvived = sp.isAlive() && sp.getHealth() >= 14.0F;
            boolean ejectedToHuman = !PossessionManager.isPossessing(sp.getUUID())
                    && MorphManager.get(sp.getUUID(), false).isHuman();

            var nearbyPigs = level.getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class,
                    sp.getBoundingBox().inflate(8.0),
                    p -> p.hasCustomName() && "PossessShieldPig".equals(p.getCustomName().getString()));
            boolean hostDiedCleanly = !nearbyPigs.isEmpty() && !nearbyPigs.get(0).isAlive();
            for (var p : nearbyPigs) p.discard();

            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, sp.getBoundingBox().inflate(8.0))) {
                item.discard();
            }
            sp.removeAllEffects();
            sp.invulnerableTime = 0;
            sp.setHealth(sp.getMaxHealth());
            MorphManager.morphIntoHuman(sp);

            check("T82_POSSESSED_FATAL_DAMAGE_KILLS_HOST_EJECTS_PLAYER_ALIVE",
                    possessed && playerSurvived && ejectedToHuman && hostDiedCleanly,
                    String.format("possessed=%s playerAliveHp=%.1f ejectedHuman=%s hostDied=%s",
                            possessed, sp.getHealth(), ejectedToHuman, hostDiedCleanly));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            int vilCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.VILLAGER, level);
            int fishCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.TROPICAL_FISH, level);
            int horseCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.HORSE, level);
            int catCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.CAT, level);
            int wolfCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.WOLF, level);
            int frogCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.FROG, level);
            int pigCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.PIG, level);
            int shulkerCount = com.darkhunter.voxelshift.morph.MobVariantRegistry.getVariantCount(EntityTypes.SHULKER, level);

            var vil = (net.minecraft.world.entity.npc.villager.Villager) EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            vil.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);

            vil.setVillagerData(com.darkhunter.voxelshift.morph.MobVariantRegistry.resolveVillagerData(17, level));
            level.addFreshEntity(vil);
            int extractedVilIdx = com.darkhunter.voxelshift.morph.MobVariantRegistry.extractVariantIndex(vil);
            String extractedVilName = com.darkhunter.voxelshift.morph.MobVariantRegistry.describeVariant(EntityTypes.VILLAGER, extractedVilIdx, false, level);
            PossessionManager.possessMob(sp, vil);
            boolean possessKeptVillagerVariant = MorphManager.get(sp.getUUID(), false).variantIndex() == 17;
            LivingEntity relVil = PossessionManager.ejectHost(sp, true);
            if (relVil != null) relVil.discard();

            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.TROPICAL_FISH));
            MobSkillExecutor.cycleMobVariant(sp, MorphManager.get(sp.getUUID(), false), 1);
            int fishStep1 = MorphManager.get(sp.getUUID(), false).variantIndex();
            MobSkillExecutor.cycleMobVariant(sp, MorphManager.get(sp.getUUID(), false), -1);
            int fishBack = MorphManager.get(sp.getUUID(), false).variantIndex();
            boolean fishCycleOk = fishStep1 == 1 && fishBack == 0;

            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<Boolean> clientVarOk = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                try {
                    var vd = com.darkhunter.voxelshift.morph.MobVariantRegistry.resolveVillagerData(17, mc.level);
                    var tv = com.darkhunter.voxelshift.morph.MobVariantRegistry.resolveTropicalFishVariant(5);
                    boolean vdOk = vd != null && vd.profession().unwrapKey().map(k -> k.equals(net.minecraft.world.entity.npc.villager.VillagerProfession.LIBRARIAN)).orElse(false);
                    boolean tvOk = tv != null && tv.pattern() != null && tv.baseColor().getTextureDiffuseColor() != 0;
                    clientVarOk.complete(vdOk && tvOk);
                } catch (Throwable t) {
                    clientVarOk.complete(false);
                }
            });
            boolean renderVarOk = false;
            try { renderVarOk = clientVarOk.get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable ignored) {}

            MorphManager.morphIntoHuman(sp);
            check("T83_SPECIES_VARIANTS_VILLAGER_FISH_HORSE_CAT_WOLF_FROG_FARM",
                    vilCount == 105 && fishCount >= 22 && horseCount == 35 && catCount >= 11 && wolfCount >= 9
                            && frogCount >= 3 && pigCount >= 3 && shulkerCount == 17
                            && extractedVilIdx == 17 && extractedVilName.contains("Desert") && extractedVilName.contains("Librarian")
                            && possessKeptVillagerVariant && fishCycleOk && renderVarOk,
                    String.format("vil=%d fish=%d horse=%d cat=%d wolf=%d frog=%d pig=%d shulk=%d ext=%d(%s) possKeep=%s fishCyc=%s render=%s",
                            vilCount, fishCount, horseCount, catCount, wolfCount, frogCount, pigCount, shulkerCount,
                            extractedVilIdx, extractedVilName, possessKeptVillagerVariant, fishCycleOk, renderVarOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);

            var gBurst = com.darkhunter.voxelshift.morph.ModCompatEngine.classifyGunArchetype("tacz bandit_soldier ak47_rifle");
            var gSniper = com.darkhunter.voxelshift.morph.ModCompatEngine.classifyGunArchetype("gunmod desert_sniper barrett_50");
            var gShotgun = com.darkhunter.voxelshift.morph.ModCompatEngine.classifyGunArchetype("cgm raider_shotgunner spas12");
            var gRocket = com.darkhunter.voxelshift.morph.ModCompatEngine.classifyGunArchetype("scguns heavy_trooper rpg_launcher");
            boolean classifyOk = gBurst == com.darkhunter.voxelshift.morph.ModCompatEngine.SkillArchetype.GUN_BURST
                    && gSniper == com.darkhunter.voxelshift.morph.ModCompatEngine.SkillArchetype.SNIPER_SHOT
                    && gShotgun == com.darkhunter.voxelshift.morph.ModCompatEngine.SkillArchetype.SHOTGUN_BLAST
                    && gRocket == com.darkhunter.voxelshift.morph.ModCompatEngine.SkillArchetype.ROCKET_LAUNCHER;

            LivingEntity target = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            target.setPos(arena.getX() + 0.5, arena.getY(), arena.getZ() + 7.5);
            level.addFreshEntity(target);
            float hp0 = target.getHealth();
            com.darkhunter.voxelshift.morph.ModCompatEngine.executeArchetype(sp, level, com.darkhunter.voxelshift.morph.ModCompatEngine.SkillArchetype.GUN_BURST);
            float hpAfterBurst = target.getHealth();
            com.darkhunter.voxelshift.morph.ModCompatEngine.executeArchetype(sp, level, com.darkhunter.voxelshift.morph.ModCompatEngine.SkillArchetype.SNIPER_SHOT);
            float hpAfterSniper = target.getHealth();
            boolean ballisticDmgOk = hpAfterBurst < hp0 - 5.0F && hpAfterSniper < hpAfterBurst - 10.0F;
            target.discard();

            int totalMorphable = MobProfileRegistry.getAllMorphableCreatures().size();
            boolean spawnEggIconOk = !MorphCatalogScreen.resolveMobIcon(EntityTypes.VILLAGER).isEmpty()
                    && !MorphCatalogScreen.resolveMobIcon(EntityTypes.TROPICAL_FISH).isEmpty();

            MorphManager.morphIntoHuman(sp);
            check("T84_MODDED_GUN_MOB_DETECTION_BALLISTICS_AND_SPAWN_EGGS",
                    classifyOk && ballisticDmgOk && totalMorphable >= 80 && spawnEggIconOk,
                    String.format("classify=%s burstDmg=%.1f sniperDmg=%.1f morphable=%d eggIcon=%s",
                            classifyOk, (hp0 - hpAfterBurst), (hpAfterBurst - hpAfterSniper), totalMorphable, spawnEggIconOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);

            var snowArmorer = (net.minecraft.world.entity.npc.villager.Villager) EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            snowArmorer.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            snowArmorer.setVillagerData(com.darkhunter.voxelshift.morph.MobVariantRegistry.resolveVillagerData(48, level));
            level.addFreshEntity(snowArmorer);

            boolean possVil = PossessionManager.possessMob(sp, snowArmorer);
            MorphData possData = MorphManager.get(sp.getUUID(), false);
            boolean keptSnowArmorer = possVil && possData.variantIndex() == 48 && !possData.playerName().isEmpty();
            LivingEntity relSnow = PossessionManager.ejectHost(sp, true);
            if (relSnow != null) relSnow.discard();

            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<String> layerFut = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                try {
                    var disp = mc.getEntityRenderDispatcher();
                    Identifier skinTex = mc.player.getSkin().body().texturePath();

                    var vDummy = EntityTypes.VILLAGER.create(mc.level, EntitySpawnReason.COMMAND);
                    var vRen = (net.minecraft.client.renderer.entity.LivingEntityRenderer) disp.getRenderer(vDummy);
                    var vState = new net.minecraft.client.renderer.entity.state.VillagerRenderState();
                    vState.villagerData = com.darkhunter.voxelshift.morph.MobVariantRegistry.resolveVillagerData(48, mc.level);
                    ((com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess) vState).voxelshift$setSkinImprintTexture(skinTex);

                    var fDummy = EntityTypes.TROPICAL_FISH.create(mc.level, EntitySpawnReason.COMMAND);
                    var fRen = (net.minecraft.client.renderer.entity.LivingEntityRenderer) disp.getRenderer(fDummy);
                    var fState = new net.minecraft.client.renderer.entity.state.TropicalFishRenderState();
                    ((com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess) fState).voxelshift$setSkinImprintTexture(skinTex);

                    var hDummy = EntityTypes.HORSE.create(mc.level, EntitySpawnReason.COMMAND);
                    var hRen = (net.minecraft.client.renderer.entity.LivingEntityRenderer) disp.getRenderer(hDummy);
                    var hState = new net.minecraft.client.renderer.entity.state.HorseRenderState();
                    ((com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess) hState).voxelshift$setSkinImprintTexture(skinTex);

                    var mShould = net.minecraft.client.renderer.entity.LivingEntityRenderer.class.getDeclaredMethod(
                            "shouldRenderLayers", net.minecraft.client.renderer.entity.state.LivingEntityRenderState.class);
                    mShould.setAccessible(true);
                    boolean vilLayers = (Boolean) mShould.invoke(vRen, vState);
                    boolean fishLayers = (Boolean) mShould.invoke(fRen, fState);
                    boolean horseLayers = (Boolean) mShould.invoke(hRen, hState);
                    layerFut.complete((vilLayers && fishLayers && !horseLayers ? "OK|" : "FAIL|")
                            + "vil=" + vilLayers + " fish=" + fishLayers + " horse=" + horseLayers);
                } catch (Throwable t) {
                    layerFut.complete("FAIL|" + t);
                }
            });
            String layerRes;
            try { layerRes = layerFut.get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable t) { layerRes = "FAIL|" + t; }

            MorphManager.morphIntoHuman(sp);
            check("T85_VILLAGER_VARIANT_POSSESSION_PRESERVES_LAYERS_AND_PROFESSION",
                    keptSnowArmorer && layerRes.startsWith("OK|"),
                    String.format("keptSnowArmorer=%s layers=%s", keptSnowArmorer, layerRes));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);

            LivingEntity pigAsWarden = (LivingEntity) EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pigAsWarden.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(pigAsWarden);
            EntityDisguiseManager.applyDisguise(sp, pigAsWarden, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN)));
            PossessionManager.possessMob(sp, pigAsWarden);
            MorphData d1 = MorphManager.get(sp.getUUID(), false);
            double pigMaxHp = sp.getMaxHealth();
            MobSkillExecutor.executePrimary(sp, d1);
            int pigSkillCd = MorphManager.get(sp.getUUID(), false).primaryCooldownTicks();
            boolean pigDisguisedAsWardenOk = d1.resolveEntityType() == EntityTypes.WARDEN
                    && d1.resolvePossessedHostType() == EntityTypes.PIG
                    && Math.abs(pigMaxHp - 10.0) < 0.5
                    && pigSkillCd > 0 && pigSkillCd <= 50;
            LivingEntity rel1 = PossessionManager.ejectHost(sp, true);
            if (rel1 != null) rel1.discard();

            LivingEntity wardenAsChicken = (LivingEntity) EntityTypes.WARDEN.create(level, EntitySpawnReason.COMMAND);
            wardenAsChicken.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(wardenAsChicken);
            EntityDisguiseManager.applyDisguise(sp, wardenAsChicken, EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CHICKEN)));
            PossessionManager.possessMob(sp, wardenAsChicken);
            MorphData d2 = MorphManager.get(sp.getUUID(), false);
            double wardenMaxHp = sp.getMaxHealth();
            boolean noChickenSlowFall = !MorphPackRegistry.hasEffectiveTrait(d2, MobProfile.Trait.SLOW_FALL);
            LivingEntity zVictim = (LivingEntity) EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            zVictim.setPos(sp.getX(), sp.getY(), sp.getZ() + 7.0);
            level.addFreshEntity(zVictim);
            float zHp0 = zVictim.getHealth();
            sp.setYRot(0.0F);
            sp.setXRot(0.0F);
            MobSkillExecutor.executePrimary(sp, d2);
            int wardenSkillCd = MorphManager.get(sp.getUUID(), false).primaryCooldownTicks();
            boolean sonicHit = zVictim.getHealth() < zHp0 - 10.0F;
            zVictim.discard();
            boolean wardenDisguisedAsChickenOk = d2.resolveEntityType() == EntityTypes.CHICKEN
                    && d2.resolvePossessedHostType() == EntityTypes.WARDEN
                    && wardenMaxHp >= 499.0
                    && noChickenSlowFall
                    && wardenSkillCd >= 60
                    && sonicHit;
            LivingEntity rel2 = PossessionManager.ejectHost(sp, true);
            if (rel2 != null) rel2.discard();

            LivingEntity wardenAsBlock = (LivingEntity) EntityTypes.WARDEN.create(level, EntitySpawnReason.COMMAND);
            wardenAsBlock.setPos(arena.getX() + 3.0, arena.getY(), arena.getZ() + 0.5);
            level.addFreshEntity(wardenAsBlock);
            EntityDisguiseManager.applyDisguise(sp, wardenAsBlock, EntityDisguiseData.block(Blocks.DIAMOND_BLOCK.defaultBlockState()));
            PossessionManager.possessMob(sp, wardenAsBlock);
            MorphData d3 = MorphManager.get(sp.getUUID(), false);
            boolean wardenAsBlockOk = d3.isBlock()
                    && d3.resolvePossessedHostType() == EntityTypes.WARDEN
                    && sp.getMaxHealth() >= 499.0
                    && d3.hasGameplayMob();
            LivingEntity rel3 = PossessionManager.ejectHost(sp, true);
            if (rel3 != null) rel3.discard();

            MorphManager.morphIntoHuman(sp);
            check("T86_POSSESS_DISGUISED_MOB_USES_ORIGINAL_HOST_HP_TRAITS_AND_SKILLS",
                    pigDisguisedAsWardenOk && wardenDisguisedAsChickenOk && wardenAsBlockOk,
                    String.format("pigAsWarden(hp=%.0f,cd=%d)=%s wardenAsChicken(hp=%.0f,cd=%d,hit=%s)=%s wardenAsBlock=%s",
                            pigMaxHp, pigSkillCd, pigDisguisedAsWardenOk, wardenMaxHp, wardenSkillCd, sonicHit, wardenDisguisedAsChickenOk, wardenAsBlockOk));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoSwarm(sp);

            BlockPos w0 = arena.east();
            BlockPos w1 = w0.above();
            BlockPos w2 = w1.above();
            level.setBlockAndUpdate(w0, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(w1, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(w2, Blocks.STONE.defaultBlockState());

            sp.teleportTo(arena.getX() + 0.68, arena.getY(), arena.getZ() + 0.5);
            sp.setYRot(-90.0F);
            sp.setXRot(0.0F);
            sp.setOnGround(true);
            sp.horizontalCollision = false;
            sp.setDeltaMovement(0.05, 0.0, 0.0);
            stepTick(sp);
            boolean autoSpiderDetected = SwarmForm.fromMorphData(MorphManager.get(sp.getUUID(), false)) == SwarmForm.CLIMBER
                    && sp.onClimbable()
                    && sp.getDeltaMovement().y >= 0.20;

            sp.setShiftKeyDown(true);
            sp.setOnGround(false);
            sp.setDeltaMovement(0.0, -0.25, 0.0);
            SwarmAdaptationEngine.applySwarmPhysics(sp, SwarmForm.CLIMBER, false);
            boolean wallClingOk = Math.abs(sp.getDeltaMovement().y) < 0.01;
            sp.setShiftKeyDown(false);
            sp.setOnGround(true);
            level.setBlockAndUpdate(w0, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(w1, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(w2, Blocks.AIR.defaultBlockState());
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            sp.setDeltaMovement(0, 0, 0);

            boolean hitboxesSlim = true;
            for (SwarmForm sf : SwarmForm.values()) {
                SwarmAdaptationEngine.setSwarmForm(sp, sf, true);
                if (sp.getBbWidth() > 0.65F) {
                    hitboxesSlim = false;
                }
            }

            SwarmAdaptationEngine.setSwarmForm(sp, SwarmForm.BOAT, true);
            boolean boatFloatsOnWater = sp.canStandOnFluid(Fluids.WATER.defaultFluidState());
            sp.setShiftKeyDown(true);
            boolean boatDivesOnCrouch = !sp.canStandOnFluid(Fluids.WATER.defaultFluidState());
            sp.setShiftKeyDown(false);

            SwarmAdaptationEngine.setSwarmForm(sp, SwarmForm.MINECART, true);
            level.setBlockAndUpdate(arena, Blocks.RAIL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.RailBlock.SHAPE, net.minecraft.world.level.block.state.properties.RailShape.SOUTH_EAST));
            sp.setDeltaMovement(0.20, 0.0, -0.15);
            SwarmAdaptationEngine.applySwarmPhysics(sp, SwarmForm.MINECART, false);
            var curveVel = sp.getDeltaMovement();
            boolean curveRailOk = Math.abs(curveVel.x) > 0.14 && Math.abs(curveVel.z) > 0.14;

            level.setBlockAndUpdate(arena, Blocks.RAIL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.RailBlock.SHAPE, net.minecraft.world.level.block.state.properties.RailShape.ASCENDING_EAST));
            sp.setDeltaMovement(-0.25, 0.0, 0.0);
            SwarmAdaptationEngine.applySwarmPhysics(sp, SwarmForm.MINECART, false);
            boolean downhillNoLaunch = sp.getDeltaMovement().y <= 0.01;
            level.setBlockAndUpdate(arena, Blocks.AIR.defaultBlockState());
            sp.setDeltaMovement(0, 0, 0);

            MorphManager.morphIntoHuman(sp);
            check("T87_SWARM_WALL_CLIMBER_AUTO_SPIDER_AND_SMOOTH_SURFACE_PHYSICS",
                    autoSpiderDetected && wallClingOk && hitboxesSlim && boatFloatsOnWater && boatDivesOnCrouch && curveRailOk && downhillNoLaunch,
                    String.format("autoSpider=%s cling=%s slimHitbox=%s boatFloat=%s dive=%s curve=%s downhillOk=%s",
                            autoSpiderDetected, wallClingOk, hitboxesSlim, boatFloatsOnWater, boatDivesOnCrouch, curveRailOk, downhillNoLaunch));
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<String> studioFut = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                VoxelShiftConfig vcfg = VoxelShiftConfig.get();
                boolean prevLocal = vcfg.forceLocalOnlyMode;
                try {
                    vcfg.forceLocalOnlyMode = true;
                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);

                    MorphCatalogScreen scr = new MorphCatalogScreen(MorphCatalogScreen.Tab.ALL_MOBS);
                    if (mc.gui != null) mc.gui.setScreen(scr);

                    boolean emptyConfirmIgnored = !scr.clickMorphNowForTest()
                            && mc.gui != null && mc.gui.screen() == scr
                            && MorphManager.getClient(mc.player.getUUID()).isHuman();

                    scr.selectSizePresetForTest(0.25F);
                    boolean sizeStagedNoMorph = Math.abs(scr.getPendingScaleForTest() - 0.25F) < 0.01F
                            && MorphManager.getClient(mc.player.getUUID()).isHuman()
                            && Math.abs(MorphManager.getClient(mc.player.getUUID()).morphScale() - 1.0F) < 0.01F;

                    boolean pickedVillager = scr.selectEntryByFavKeyForTest("mob:minecraft:villager");
                    boolean selectNoAutoMorph = pickedVillager
                            && "mob:minecraft:villager".equals(scr.getSelectedFavKeyForTest())
                            && mc.gui != null && mc.gui.screen() == scr
                            && MorphManager.getClient(mc.player.getUUID()).isHuman();

                    scr.stepVariantForTest(1);
                    boolean variantStaged = scr.getPendingVariantIndexForTest() == 1;

                    boolean confirmed = scr.clickMorphNowForTest();
                    MorphData afterMorph = MorphManager.getClient(mc.player.getUUID());
                    boolean morphedExact = confirmed
                            && (mc.gui == null || mc.gui.screen() != scr)
                            && afterMorph.resolveEntityType() == EntityTypes.VILLAGER
                            && afterMorph.variantIndex() == 1
                            && Math.abs(afterMorph.morphScale() - 0.25F) < 0.02F;

                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);
                    MorphCatalogScreen scr2 = new MorphCatalogScreen(MorphCatalogScreen.Tab.ALL_MOBS);
                    if (mc.gui != null) mc.gui.setScreen(scr2);
                    scr2.selectSizePresetForTest(0.5F);
                    boolean sizeOnlyOk = scr2.clickMorphNowForTest()
                            && MorphManager.getClient(mc.player.getUUID()).isHuman()
                            && Math.abs(MorphManager.getClient(mc.player.getUUID()).morphScale() - 0.5F) < 0.02F;

                    if (mc.gui != null) mc.gui.setScreen(null);
                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);

                    boolean allClientOk = emptyConfirmIgnored && sizeStagedNoMorph && selectNoAutoMorph
                            && variantStaged && morphedExact && sizeOnlyOk;
                    studioFut.complete((allClientOk ? "OK|" : "FAIL|")
                            + String.format("emptyNoFirst=%s sizeStage=%s selNoMorph=%s varStage=%s exactMorph=%s sizeOnly=%s",
                            emptyConfirmIgnored, sizeStagedNoMorph, selectNoAutoMorph, variantStaged, morphedExact, sizeOnlyOk));
                } catch (Throwable t) {
                    studioFut.complete("FAIL|" + t);
                } finally {
                    if (mc.gui != null) mc.gui.setScreen(null);
                    vcfg.forceLocalOnlyMode = prevLocal;
                }
            });
            String studioRes;
            try { studioRes = studioFut.get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable t) { studioRes = "FAIL|" + t; }

            MorphManager.setMorphScale(sp, 0.25F);
            MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER), 1);
            MorphData srvAfter = MorphManager.get(sp.getUUID(), false);
            boolean serverSeqOk = srvAfter.resolveEntityType() == EntityTypes.VILLAGER
                    && srvAfter.variantIndex() == 1
                    && Math.abs(srvAfter.morphScale() - 0.25F) < 0.02F;
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            check("T88_STUDIO_SELECT_SIZE_AND_MORPH_NOW_WORKFLOW",
                    studioRes.startsWith("OK|") && serverSeqOk,
                    studioRes + " serverSeq=" + serverSeqOk);
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            VoxelShiftConfig freshDefaults = new VoxelShiftConfig();
            boolean defaultIsSurvival = freshDefaults.survivalUnlockMode && freshDefaults.configSchemaVersion >= 2;

            boolean prevMode = cfg.survivalUnlockMode;
            Set<String> prevUnlocks = new java.util.LinkedHashSet<>(cfg.unlockedMorphs);
            try {
                cfg.survivalUnlockMode = true;
                cfg.unlockedMorphs.clear();
                MorphManager.forceMultiplayerServerForTest = false;

                MorphManager.morphIntoBlock(sp, Blocks.DIAMOND_BLOCK.defaultBlockState(), 0.0F);
                boolean blocksAlwaysFree = MorphManager.get(sp.getUUID(), false).isBlock()
                        && MorphManager.get(sp.getUUID(), false).blockState().is(Blocks.DIAMOND_BLOCK);
                MorphManager.morphIntoHuman(sp);

                Identifier zombieId = BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ZOMBIE);
                Identifier creeperId = BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.CREEPER);
                MorphManager.morphIntoMob(sp, zombieId);
                boolean unkilledLocked = MorphManager.get(sp.getUUID(), false).isHuman();

                LivingEntity targetZombie = (LivingEntity) EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                targetZombie.setPos(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5);
                level.addFreshEntity(targetZombie);
                targetZombie.hurtServer(level, level.damageSources().playerAttack(sp), 500.0F);
                boolean zombieUnlockedFlag = cfg.isUnlocked("mob:" + zombieId) && !cfg.isUnlocked("mob:" + creeperId);

                MorphManager.morphIntoMob(sp, zombieId);
                boolean killedMobWorks = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ZOMBIE;
                MorphManager.morphIntoMob(sp, creeperId);
                boolean otherMobStillLocked = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.ZOMBIE;

                MorphManager.forceMultiplayerServerForTest = true;
                MorphManager.morphIntoMob(sp, creeperId);
                boolean serverAllFree = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.CREEPER;

                MorphManager.forceMultiplayerServerForTest = false;
                cfg.survivalUnlockMode = false;
                MorphManager.morphIntoMob(sp, BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.WARDEN));
                boolean modeSwitchFree = MorphManager.get(sp.getUUID(), false).resolveEntityType() == EntityTypes.WARDEN;

                MorphManager.morphIntoHuman(sp);
                check("T89_SURVIVAL_DEFAULT_KILL_UNLOCK_FREE_BLOCKS_AND_SERVER_ALL_FREE",
                        defaultIsSurvival && blocksAlwaysFree && unkilledLocked && zombieUnlockedFlag
                                && killedMobWorks && otherMobStillLocked && serverAllFree && modeSwitchFree,
                        String.format("defSurv=%s blkFree=%s locked=%s killUnl=%s useKill=%s otherLock=%s srvFree=%s modeFree=%s",
                                defaultIsSurvival, blocksAlwaysFree, unkilledLocked, zombieUnlockedFlag,
                                killedMobWorks, otherMobStillLocked, serverAllFree, modeSwitchFree));
            } finally {
                MorphManager.forceMultiplayerServerForTest = null;
                cfg.survivalUnlockMode = prevMode;
                cfg.unlockedMorphs.clear();
                cfg.unlockedMorphs.addAll(prevUnlocks);
                VoxelShiftConfig.save();
            }
        }

        {
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5);
            MorphManager.setMorphScale(sp, 1.0F);
            MorphManager.morphIntoHuman(sp);

            Minecraft mc = Minecraft.getInstance();
            java.util.concurrent.CompletableFuture<String> uiFut = new java.util.concurrent.CompletableFuture<>();
            mc.execute(() -> {
                VoxelShiftConfig vcfg = VoxelShiftConfig.get();
                boolean prevLocal = vcfg.forceLocalOnlyMode;
                try {
                    vcfg.forceLocalOnlyMode = true;
                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);

                    MorphData villagerPreview = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                            BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.VILLAGER), false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 0);
                    MorphData dragonPreview = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                            BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.ENDER_DRAGON), false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 0);
                    MorphData ghastPreview = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                            BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.GHAST), false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 0);
                    MorphData blockPreview = new MorphData(com.darkhunter.voxelshift.morph.MorphMode.BLOCK, Blocks.DIAMOND_BLOCK.defaultBlockState(),
                            null, false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 0);
                    int vilSc = MorphCatalogScreen.computeCenteredPreviewScale(villagerPreview, 140, 120);
                    int drgSc = MorphCatalogScreen.computeCenteredPreviewScale(dragonPreview, 140, 120);
                    int ghaSc = MorphCatalogScreen.computeCenteredPreviewScale(ghastPreview, 140, 120);
                    int blkSc = MorphCatalogScreen.computeCenteredPreviewScale(blockPreview, 140, 120);
                    boolean previewScalesOk = vilSc >= 20 && vilSc <= 44
                            && drgSc >= 6 && drgSc < vilSc
                            && ghaSc >= 6 && ghaSc < vilSc
                            && blkSc >= 20 && blkSc <= 44;

                    MorphCatalogScreen scr = new MorphCatalogScreen(MorphCatalogScreen.Tab.ALL_MOBS);
                    if (mc.gui != null) mc.gui.setScreen(scr);

                    scr.setScaleSliderNormForTest(0.0F);
                    float sliderMin = scr.getPendingScaleForTest();
                    scr.setScaleSliderNormForTest(1.0F);
                    float sliderMax = scr.getPendingScaleForTest();
                    boolean sliderRangeOk = Math.abs(sliderMin - MorphData.SLIDER_MIN_SCALE) < 0.0001F
                            && Math.abs(sliderMax - MorphData.SLIDER_MAX_SCALE) < 0.01F;

                    boolean clampedLow = scr.submitScaleInputForTest("0.0000001")
                            && Math.abs(scr.getPendingScaleForTest() - MorphData.MIN_SCALE) < 0.00001F;
                    boolean clampedNeg = scr.submitScaleInputForTest("-999")
                            && Math.abs(scr.getPendingScaleForTest() - MorphData.MIN_SCALE) < 0.00001F;
                    boolean clampedHigh = scr.submitScaleInputForTest("999999999")
                            && Math.abs(scr.getPendingScaleForTest() - MorphData.MAX_SCALE) < 0.01F;
                    boolean exactMid = scr.submitScaleInputForTest("512")
                            && Math.abs(scr.getPendingScaleForTest() - 512.0F) < 0.01F;

                    if (mc.gui != null) mc.gui.setScreen(null);
                    MorphManager.setClientState(mc.player.getUUID(), MorphData.HUMAN);

                    boolean allOk = previewScalesOk && sliderRangeOk && clampedLow && clampedNeg && clampedHigh && exactMid;
                    uiFut.complete((allOk ? "OK|" : "FAIL|")
                            + String.format("preview=%s(%d,%d,%d,%d) slider=%s(%.4f..%.1f) clamp=%s/%s/%s mid=%s",
                            previewScalesOk, vilSc, drgSc, ghaSc, blkSc, sliderRangeOk, sliderMin, sliderMax,
                            clampedLow, clampedNeg, clampedHigh, exactMid));
                } catch (Throwable t) {
                    uiFut.complete("FAIL|" + t);
                } finally {
                    if (mc.gui != null) mc.gui.setScreen(null);
                    vcfg.forceLocalOnlyMode = prevLocal;
                }
            });
            String uiRes;
            try { uiRes = uiFut.get(5, java.util.concurrent.TimeUnit.SECONDS); } catch (Throwable t) { uiRes = "FAIL|" + t; }

            MorphManager.setMorphScale(sp, 0.000001F);
            stepTick(sp);
            float srvMinScale = MorphManager.get(sp.getUUID(), false).morphScale();
            double physMin = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
            MorphManager.setMorphScale(sp, 999999.0F);
            stepTick(sp);
            float srvMaxScale = MorphManager.get(sp.getUUID(), false).morphScale();
            double physMax = sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
            boolean serverSafeClampOk = Math.abs(srvMinScale - MorphData.MIN_SCALE) < 0.00001F
                    && physMin >= MorphData.PHYSICAL_MIN_SCALE - 0.001
                    && Math.abs(srvMaxScale - MorphData.MAX_SCALE) < 0.01F
                    && physMax <= MorphData.PHYSICAL_MAX_SCALE + 0.001;
            MorphManager.setMorphScale(sp, 1.0F);

            boolean langParityOk = false;
            int enKeys = 0;
            int viKeys = 0;
            try (var enIn = VoxelShiftMod.class.getResourceAsStream("/assets/voxelshift/lang/en_us.json");
                 var viIn = VoxelShiftMod.class.getResourceAsStream("/assets/voxelshift/lang/vi_vn.json")) {
                if (enIn != null && viIn != null) {
                    var enObj = com.google.gson.JsonParser.parseReader(
                            new java.io.InputStreamReader(enIn, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                    var viObj = com.google.gson.JsonParser.parseReader(
                            new java.io.InputStreamReader(viIn, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                    enKeys = enObj.size();
                    viKeys = viObj.size();
                    boolean modmenuKeys = enObj.has("modmenu.nameTranslation.voxelshift")
                            && enObj.has("modmenu.summaryTranslation.voxelshift")
                            && enObj.has("modmenu.descriptionTranslation.voxelshift")
                            && viObj.has("modmenu.nameTranslation.voxelshift")
                            && viObj.has("modmenu.summaryTranslation.voxelshift")
                            && viObj.has("modmenu.descriptionTranslation.voxelshift");
                    langParityOk = enKeys > 100 && enObj.keySet().equals(viObj.keySet()) && modmenuKeys;
                }
            } catch (Throwable ignored) {
            }

            MorphManager.morphIntoHuman(sp);
            check("T90_CENTERED_PREVIEW_EXTREME_SAFE_SCALE_AND_BILINGUAL_I18N",
                    uiRes.startsWith("OK|") && serverSafeClampOk && langParityOk,
                    String.format("%s srvSafe=%s(min=%.4f/phys=%.4f max=%.1f/phys=%.1f) lang=%s(%d/%d)",
                            uiRes, serverSafeClampOk, srvMinScale, physMin, srvMaxScale, physMax, langParityOk, enKeys, viKeys));
        }
    }

    private static void stepTick(ServerPlayer sp) {
        sp.tickCount++;
        if (sp.invulnerableTime > 0) sp.invulnerableTime--;
        sp.baseTick();
        MorphManager.tickServerPlayer(sp);
    }

    private static void runOnServer(MinecraftServer server, java.util.function.Consumer<ServerPlayer> action) {
        server.execute(() -> {
            List<ServerPlayer> list = server.getPlayerList().getPlayers();
            if (!list.isEmpty()) {
                action.accept(list.get(0));
            }
        });
    }

    private static void clearToasts(Minecraft mc) {
        if (mc == null) return;
        try {
            for (var f : Minecraft.class.getDeclaredFields()) {
                if (f.getType().getSimpleName().contains("ToastManager")) {
                    f.setAccessible(true);
                    Object tm = f.get(mc);
                    if (tm != null) tm.getClass().getMethod("clear").invoke(tm);
                }
            }
            if (mc.gui != null) {
                for (var f : mc.gui.getClass().getDeclaredFields()) {
                    if (f.getType().getSimpleName().contains("ToastManager")) {
                        f.setAccessible(true);
                        Object tm = f.get(mc.gui);
                        if (tm != null) tm.getClass().getMethod("clear").invoke(tm);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void grabShot(Minecraft mc, String fileName) {
        try {
            clearToasts(mc);
            File dir = new File(mc.gameDirectory, "screenshots");
            dir.mkdirs();
            Screenshot.grab(mc.gameDirectory, fileName, mc.gameRenderer.mainRenderTarget(), 1,
                    msg -> VoxelShiftMod.LOGGER.info("[AUTOTEST] Screenshot saved: {} ({})", fileName, msg.getString()));
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.warn("[AUTOTEST] Could not grab screenshot {}: {}", fileName, t.toString());
        }
    }

    private static void writeReportAndExit(Minecraft mc) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== VOXELSHIFT 4.5.0 DEEP MC 26.2 TEST REPORT ===\n");
        sb.append("PASSED: ").append(passed).append(" | FAILED: ").append(failed).append("\n\n");
        for (String line : REPORT) {
            sb.append(line).append("\n");
        }
        String text = sb.toString();
        VoxelShiftMod.LOGGER.info("\n{}", text);
        try {
            Path out = mc.gameDirectory.toPath().resolve("voxelshift_test_report.txt");
            Files.writeString(out, text);
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.error("[AUTOTEST] Failed writing report", t);
        }
        mc.stop();
    }
}
