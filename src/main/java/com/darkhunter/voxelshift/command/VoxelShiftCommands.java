package com.darkhunter.voxelshift.command;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.item.VoxelShiftItems;
import com.darkhunter.voxelshift.morph.AdaptiveInstinctManager;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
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
import com.darkhunter.voxelshift.morph.SwarmAdaptationEngine;
import com.darkhunter.voxelshift.morph.SwarmForm;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class VoxelShiftCommands {

    private static final SuggestionProvider<CommandSourceStack> MOB_SUGGESTIONS = (ctx, builder) -> {
        List<String> names = MobProfileRegistry.getAllMorphableCreatures().stream()
                .map(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString())
                .toList();
        return SharedSuggestionProvider.suggest(names, builder);
    };

    private static final SuggestionProvider<CommandSourceStack> PACK_SUGGESTIONS = (ctx, builder) -> {
        List<String> names = MorphPackRegistry.getAll().stream()
                .map(MorphPackRegistry.MorphPack::id)
                .toList();
        return SharedSuggestionProvider.suggest(names, builder);
    };

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        registerRoot(dispatcher, buildContext, "voxelshift");
        registerRoot(dispatcher, buildContext, "vs");
    }

    private static void registerRoot(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext, String root) {
        dispatcher.register(Commands.literal(root)
                .then(Commands.literal("human").executes(ctx -> {
                    MorphManager.morphIntoHuman(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("trade").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (!com.darkhunter.voxelshift.morph.MorphTradingManager.tryOpenVillagerTrade(p, p)) {
                        p.sendOverlayMessage(Component.translatable("voxelshift.msg.trade_need_profession"));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("unmorph").executes(ctx -> {
                    MorphManager.morphIntoHuman(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("swarm")
                        .executes(ctx -> {
                            MorphManager.morphIntoSwarm(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("auto").executes(ctx -> {
                            SwarmAdaptationEngine.setSwarmForm(ctx.getSource().getPlayerOrException(), null, false);
                            return 1;
                        }))
                        .then(Commands.literal("shatter").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            if (MorphManager.get(p.getUUID(), false).mode() != com.darkhunter.voxelshift.morph.MorphMode.SWARM) {
                                MorphManager.morphIntoSwarm(p);
                            }
                            SwarmAdaptationEngine.triggerManualShatter(p);
                            return 1;
                        }))
                        .then(Commands.argument("form", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(SwarmForm.values()).map(f -> f.key).toList(), b))
                                .executes(ctx -> {
                                    SwarmForm f = SwarmForm.byKey(StringArgumentType.getString(ctx, "form"));
                                    if (f == null) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown swarm form (boat, minecart, orb, climber, lava_raft, sled, humanoid)."));
                                        return 0;
                                    }
                                    SwarmAdaptationEngine.setSwarmForm(ctx.getSource().getPlayerOrException(), f, true);
                                    return 1;
                                })))
                .then(Commands.literal("cube").executes(ctx -> {
                    MorphManager.morphIntoCube(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("random")
                        .executes(ctx -> {
                            MorphManager.morphRandom(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("chimera").executes(ctx -> {
                            MorphChaosManager.morphRandomChimera(ctx.getSource().getPlayerOrException());
                            return 1;
                        })))
                .then(Commands.literal("chaos")
                        .executes(ctx -> {
                            MorphChaosManager.toggleChaos(ctx.getSource().getPlayerOrException(), 30, false);
                            return 1;
                        })
                        .then(Commands.literal("off").executes(ctx -> {
                            MorphChaosManager.stopChaos(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("chimera")
                                .executes(ctx -> {
                                    MorphChaosManager.startChaos(ctx.getSource().getPlayerOrException(), 30, true);
                                    return 1;
                                })
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 300)).executes(ctx -> {
                                    MorphChaosManager.startChaos(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "seconds"), true);
                                    return 1;
                                })))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(5, 300)).executes(ctx -> {
                            MorphChaosManager.startChaos(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "seconds"), false);
                            return 1;
                        })))
                .then(Commands.literal("decoy").executes(ctx -> {
                    MorphDecoyManager.spawnDecoy(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("mastery").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    MorphData cur = MorphManager.get(p.getUUID(), false);
                    int lvl = MorphMasteryManager.getLevel(cur);
                    int xp = MorphMasteryManager.getXp(cur);
                    int nextXp = MorphMasteryManager.getNextThreshold(lvl);
                    StringBuilder sb = new StringBuilder();
                    if (!cur.isHuman()) {
                        sb.append("§6★ Current Form Mastery: §eLv.").append(lvl).append(" ")
                                .append(MorphMasteryManager.getRankName(lvl))
                                .append(" §7(").append(xp).append("/").append(nextXp).append(" XP)\n");
                    }
                    var top = MorphMasteryManager.getTopForms(5);
                    sb.append("§bTop Mastered Forms: ");
                    if (top.isEmpty()) {
                        sb.append("§7None yet — play & use skills while morphed!");
                    } else {
                        for (int i = 0; i < top.size(); i++) {
                            if (i > 0) sb.append("§8, ");
                            var e = top.get(i);
                            int tl = MorphMasteryManager.getLevelForXp(e.getValue());
                            String shortName = e.getKey().contains(":") ? e.getKey().substring(e.getKey().lastIndexOf(':') + 1) : e.getKey();
                            sb.append("§f").append(shortName).append(" §6★").append(tl);
                        }
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
                    return 1;
                }))
                .then(Commands.literal("taunt").executes(ctx -> {
                    MorphManager.triggerTauntOrVoice(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("items").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    p.getInventory().add(new ItemStack(VoxelShiftItems.VOXEL_SIPHON));
                    p.getInventory().add(new ItemStack(VoxelShiftItems.HIDE_ANCHOR));
                    p.getInventory().add(new ItemStack(VoxelShiftItems.MIMIC_MIRROR));
                    p.getInventory().add(new ItemStack(VoxelShiftItems.POLYMORPH_WAND));
                    p.getInventory().add(new ItemStack(VoxelShiftItems.MORPH_ESSENCE));
                    p.getInventory().add(new ItemStack(VoxelShiftItems.DISGUISE_BRUSH));
                    p.getInventory().add(new ItemStack(VoxelShiftItems.UNIVERSAL_REINS));
                    ctx.getSource().sendSuccess(() -> Component.literal("§bGiven all 7 VoxelShift Tools (incl. §eDisguise Brush §b& §aUniversal Reins§b)!"), false);
                    return 1;
                }))
                .then(Commands.literal("bottle").executes(ctx -> {
                    MorphEssenceManager.bottleCurrentMorph(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("possess").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var eye = p.getEyePosition();
                    var look = p.getLookAngle();
                    var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                            p, eye, eye.add(look.scale(24.0)), p.getBoundingBox().expandTowards(look.scale(24.0)).inflate(1.2),
                            e -> e instanceof net.minecraft.world.entity.LivingEntity && e != p && !e.isSpectator(), 24.0 * 24.0);
                    if (hit != null && hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity lv) {
                        PossessionManager.possessMob(p, lv);
                        return 1;
                    }
                    ctx.getSource().sendFailure(Component.literal("Look at a living mob within 24 blocks to Possess!"));
                    return 0;
                }))
                .then(Commands.literal("eject").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (PossessionManager.ejectHost(p, true) == null) {
                        ctx.getSource().sendFailure(Component.literal("You are not currently possessing a mob."));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("overdrive").executes(ctx -> {
                    MorphOverdriveManager.activateOverdrive(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("fuse").executes(ctx -> {
                    PolymorphEngine.fuseNearestTwoMobs(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("chameleon").executes(ctx -> {
                    LivingBlockEngine.triggerChameleonCamo(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("echo")
                        .executes(ctx -> {
                            MorphEchoManager.toggleSmartEcho(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("rec").executes(ctx -> {
                            MorphEchoManager.startRecording(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("play").executes(ctx -> {
                            MorphEchoManager.startReplay(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("stop").executes(ctx -> {
                            MorphEchoManager.stopAllForPlayer(ctx.getSource().getPlayerOrException());
                            return 1;
                        })))
                .then(Commands.literal("habitat")
                        .executes(ctx -> {
                            VoxelShiftConfig cfg = VoxelShiftConfig.get();
                            cfg.enableHabitatSynergy = !cfg.enableHabitatSynergy;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal(cfg.enableHabitatSynergy
                                    ? "§a✦ Habitat Synergies & Species World Passives: ON"
                                    : "§7Habitat Synergies & Species World Passives: OFF"), false);
                            return 1;
                        })
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().enableHabitatSynergy = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§a✦ Habitat Synergies: ON"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().enableHabitatSynergy = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Habitat Synergies: OFF"), false);
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            MorphHabitatEngine.Habitat hab = MorphHabitatEngine.getActiveHabitat(p.getUUID());
                            String msg = hab == MorphHabitatEngine.Habitat.NONE
                                    ? "§7No active habitat resonance right now."
                                    : ("§bActive Habitat: " + hab.icon + " §f" + hab.displayName);
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return 1;
                        })))
                .then(Commands.literal("trial")
                        .executes(ctx -> {
                            MorphTrialManager.startTrial(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("start").executes(ctx -> {
                            MorphTrialManager.startTrial(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("skip").executes(ctx -> {
                            if (!MorphTrialManager.skipCurrentGoal(ctx.getSource().getPlayerOrException())) {
                                ctx.getSource().sendFailure(Component.literal("No active Shapeshifter Trial."));
                                return 0;
                            }
                            return 1;
                        }))
                        .then(Commands.literal("stop").executes(ctx -> {
                            MorphTrialManager.stopTrial(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            String hud = MorphTrialManager.getHudSummary(p.getUUID());
                            String msg = hud.isEmpty()
                                    ? ("§7No active trial. Completed: §e" + MorphTrialManager.getCompletedTrials(p.getUUID()) + " §7— run /vs trial start!")
                                    : (hud + " §8(Total Wins: " + MorphTrialManager.getCompletedTrials(p.getUUID()) + ")");
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return 1;
                        })))
                .then(Commands.literal("prophunt")
                        .then(Commands.literal("start")
                                .executes(ctx -> {
                                    PropHuntManager.startMatch(ctx.getSource().getServer(), 180, null);
                                    return 1;
                                })
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(20, 900)).executes(ctx -> {
                                    PropHuntManager.startMatch(ctx.getSource().getServer(), IntegerArgumentType.getInteger(ctx, "seconds"), null);
                                    return 1;
                                })))
                        .then(Commands.literal("stop").executes(ctx -> {
                            PropHuntManager.stopMatch(ctx.getSource().getServer(), "§7Prop Hunt stopped by admin.");
                            return 1;
                        }))
                        .then(Commands.literal("status").executes(ctx -> {
                            String msg = PropHuntManager.isRunning()
                                    ? ("§bProp Hunt: " + PropHuntManager.getHudSummary())
                                    : "§7Prop Hunt is idle. Start with /vs prophunt start [seconds]";
                            ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
                            return 1;
                        })))
                .then(Commands.literal("prev").executes(ctx -> {
                    MorphManager.flipPreviousForm(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("instinct")
                        .executes(ctx -> {
                            VoxelShiftConfig cfg = VoxelShiftConfig.get();
                            cfg.enableAdaptiveInstinct = !cfg.enableAdaptiveInstinct;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal(cfg.enableAdaptiveInstinct
                                    ? "§a✦ Adaptive Morph Instinct: ON (Auto-saves from Fall/Lava/Drown/Low-HP!)"
                                    : "§7Adaptive Morph Instinct: OFF"), false);
                            return 1;
                        })
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().enableAdaptiveInstinct = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§a✦ Adaptive Morph Instinct: ON"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().enableAdaptiveInstinct = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Adaptive Morph Instinct: OFF"), false);
                            return 1;
                        })))
                .then(Commands.literal("fx")
                        .then(Commands.argument("style", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(AdaptiveInstinctManager.VFX_STYLES, b))
                                .executes(ctx -> {
                                    String raw = StringArgumentType.getString(ctx, "style").toLowerCase(java.util.Locale.ROOT);
                                    if (!AdaptiveInstinctManager.VFX_STYLES.contains(raw)) {
                                        ctx.getSource().sendFailure(Component.literal("Valid styles: " + AdaptiveInstinctManager.VFX_STYLES));
                                        return 0;
                                    }
                                    VoxelShiftConfig.get().morphVfxStyle = raw;
                                    VoxelShiftConfig.save();
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    AdaptiveInstinctManager.playMorphTransitionVfx(p, true);
                                    ctx.getSource().sendSuccess(() -> Component.literal("§d✦ Morph VFX Style set to: §b" + raw), false);
                                    return 1;
                                })))
                .then(Commands.literal("swap").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var lv = raycastLiving(p, 24.0);
                    if (lv != null) {
                        PolymorphEngine.bodySwapWithMob(p, lv);
                        return 1;
                    }
                    ctx.getSource().sendFailure(Component.literal("Look at a living mob or player within 24 blocks to Swap!"));
                    return 0;
                }))
                .then(Commands.literal("swapskin").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var lv = raycastLiving(p, 24.0);
                    if (lv != null) {
                        PolymorphEngine.swapAppearanceWithEntity(p, lv, false);
                        return 1;
                    }
                    ctx.getSource().sendFailure(Component.literal("Look at a living mob or player within 24 blocks to Shape-Swap!"));
                    return 0;
                }))
                .then(Commands.literal("ride").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    var lv = raycastLiving(p, 16.0);
                    if (lv != null) {
                        UniversalMountManager.mountTarget(p, lv);
                        return 1;
                    }
                    ctx.getSource().sendFailure(Component.literal("Look at any Mob or Player within 16 blocks to Ride!"));
                    return 0;
                }))
                .then(Commands.literal("disguise")
                        .then(Commands.literal("clear").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var lv = raycastLiving(p, 24.0);
                            if (lv != null && !(lv instanceof ServerPlayer)) {
                                EntityDisguiseManager.applyDisguise(p, lv, EntityDisguiseData.NONE);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("Look at a living mob within 24 blocks!"));
                            return 0;
                        }))
                        .then(Commands.literal("mob")
                                .then(Commands.argument("entity", StringArgumentType.word())
                                        .suggests(MOB_SUGGESTIONS)
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            Identifier id = parseId(StringArgumentType.getString(ctx, "entity"));
                                            var lv = raycastLiving(p, 24.0);
                                            if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id) && lv != null && !(lv instanceof ServerPlayer)) {
                                                EntityDisguiseManager.applyDisguise(p, lv, EntityDisguiseData.mob(id));
                                                return 1;
                                            }
                                            ctx.getSource().sendFailure(Component.literal("Look at a mob and specify a valid target creature."));
                                            return 0;
                                        })))
                        .then(Commands.literal("block")
                                .then(Commands.argument("block", BlockStateArgument.block(buildContext))
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            BlockInput bi = BlockStateArgument.getBlock(ctx, "block");
                                            var lv = raycastLiving(p, 24.0);
                                            if (lv != null && !(lv instanceof ServerPlayer)) {
                                                EntityDisguiseManager.applyDisguise(p, lv, EntityDisguiseData.block(bi.getState()));
                                                return 1;
                                            }
                                            ctx.getSource().sendFailure(Component.literal("Look at a mob within 24 blocks!"));
                                            return 0;
                                        })))
                        .then(Commands.literal("player")
                                .then(Commands.argument("username", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                                            String name = StringArgumentType.getString(ctx, "username");
                                            var lv = raycastLiving(p, 24.0);
                                            if (lv != null && !(lv instanceof ServerPlayer)) {
                                                EntityDisguiseManager.applyDisguise(p, lv, EntityDisguiseData.player(name));
                                                return 1;
                                            }
                                            ctx.getSource().sendFailure(Component.literal("Look at a mob within 24 blocks!"));
                                            return 0;
                                        })))
                        .then(Commands.literal("skin").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var lv = raycastLiving(p, 24.0);
                            if (lv != null && !(lv instanceof ServerPlayer)) {
                                EntityDisguiseManager.applyDisguise(p, lv, EntityDisguiseData.skinImprint(p.getGameProfile().name()));
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("Look at a mob within 24 blocks to imprint your skin!"));
                            return 0;
                        })))
                .then(Commands.literal("polymorph")
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            var eye = p.getEyePosition();
                            var look = p.getLookAngle();
                            var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                                    p, eye, eye.add(look.scale(24.0)), p.getBoundingBox().expandTowards(look.scale(24.0)).inflate(1.2),
                                    e -> e instanceof net.minecraft.world.entity.LivingEntity && e != p && !e.isSpectator(), 24.0 * 24.0);
                            if (hit != null && hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity lv) {
                                PolymorphEngine.polymorphEntity(p, lv, null);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.literal("Look at a living creature within 24 blocks to Polymorph!"));
                            return 0;
                        })
                        .then(Commands.argument("entity", StringArgumentType.word())
                                .suggests(MOB_SUGGESTIONS)
                                .executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    Identifier id = parseId(StringArgumentType.getString(ctx, "entity"));
                                    if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown creature."));
                                        return 0;
                                    }
                                    var eye = p.getEyePosition();
                                    var look = p.getLookAngle();
                                    var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                                            p, eye, eye.add(look.scale(24.0)), p.getBoundingBox().expandTowards(look.scale(24.0)).inflate(1.2),
                                            e -> e instanceof net.minecraft.world.entity.LivingEntity && e != p && !e.isSpectator(), 24.0 * 24.0);
                                    if (hit != null && hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity lv) {
                                        PolymorphEngine.polymorphEntity(p, lv, BuiltInRegistries.ENTITY_TYPE.getValue(id));
                                        return 1;
                                    }
                                    ctx.getSource().sendFailure(Component.literal("Look at a living creature within 24 blocks!"));
                                    return 0;
                                })))
                .then(Commands.literal("mode")
                        .then(Commands.literal("sandbox").executes(ctx -> {
                            VoxelShiftConfig.get().survivalUnlockMode = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.translatable("voxelshift.msg.mode_creative"), false);
                            return 1;
                        }))
                        .then(Commands.literal("creative").executes(ctx -> {
                            VoxelShiftConfig.get().survivalUnlockMode = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.translatable("voxelshift.msg.mode_creative"), false);
                            return 1;
                        }))
                        .then(Commands.literal("survival").executes(ctx -> {
                            VoxelShiftConfig.get().survivalUnlockMode = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.translatable("voxelshift.msg.mode_survival"), false);
                            return 1;
                        })))
                .then(Commands.literal("f3")
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().spoofF3DebugScreen = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§aAnti-F3 Hide & Seek Spoofing: ON"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().spoofF3DebugScreen = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Anti-F3 Hide & Seek Spoofing: OFF"), false);
                            return 1;
                        })))
                .then(Commands.literal("biology")
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().enableRealisticBiology = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§aRealistic Species Biology (Respiration / Weaknesses): ON"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().enableRealisticBiology = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Realistic Species Biology: OFF"), false);
                            return 1;
                        })))
                .then(Commands.literal("evolve")
                        .executes(ctx -> {
                            MorphEvolutionManager.evolveNext(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().enableEnvironmentalEvolution = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§aEnvironmental Evolutions (Zombie→Drowned, Lightning, etc.): ON"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().enableEnvironmentalEvolution = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Environmental Evolutions: OFF"), false);
                            return 1;
                        })))
                .then(Commands.literal("hud")
                        .executes(ctx -> {
                            VoxelShiftConfig cfg = VoxelShiftConfig.get();
                            cfg.showMorphHud = !cfg.showMorphHud;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal(cfg.showMorphHud ? "§aMorph HUD: VISIBLE" : "§7Morph HUD: HIDDEN"), false);
                            return 1;
                        })
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().showMorphHud = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§aMorph HUD: VISIBLE"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().showMorphHud = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Morph HUD: HIDDEN"), false);
                            return 1;
                        })))
                .then(Commands.literal("vision")
                        .executes(ctx -> {
                            VoxelShiftConfig cfg = VoxelShiftConfig.get();
                            cfg.enableCreatureVision = !cfg.enableCreatureVision;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal(cfg.enableCreatureVision ? "§bCreature Vision [B]: ON" : "§7Creature Vision [B]: OFF"), false);
                            return 1;
                        })
                        .then(Commands.literal("on").executes(ctx -> {
                            VoxelShiftConfig.get().enableCreatureVision = true;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§bCreature Vision [B]: ON"), false);
                            return 1;
                        }))
                        .then(Commands.literal("off").executes(ctx -> {
                            VoxelShiftConfig.get().enableCreatureVision = false;
                            VoxelShiftConfig.save();
                            ctx.getSource().sendSuccess(() -> Component.literal("§7Creature Vision [B]: OFF"), false);
                            return 1;
                        })))
                .then(Commands.literal("fav")
                        .then(Commands.literal("clear").executes(ctx -> {
                            VoxelShiftConfig.get().clearFavorites();
                            ctx.getSource().sendSuccess(() -> Component.literal("§e★ Favorites cleared — Quick Wheel [,] now shows Random Mix combos!"), false);
                            return 1;
                        })))
                .then(Commands.literal("variant").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    MorphData cur = MorphManager.get(player.getUUID(), false);
                    if (cur.isMob()) {
                        com.darkhunter.voxelshift.morph.MobSkillExecutor.cycleMobVariant(player, cur);
                    } else {
                        MorphManager.rotateBlock90(player);
                    }
                    return 1;
                }))
                .then(Commands.literal("block")
                        .then(Commands.argument("block", BlockStateArgument.block(buildContext))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    BlockInput input = BlockStateArgument.getBlock(ctx, "block");
                                    MorphManager.morphIntoBlock(player, input.getState(), player.getYRot());
                                    return 1;
                                })))
                .then(Commands.literal("mob")
                        .then(Commands.argument("entity", StringArgumentType.greedyString())
                                .suggests(MOB_SUGGESTIONS)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String raw = StringArgumentType.getString(ctx, "entity").trim();
                                    Identifier id = raw.contains(":")
                                            ? Identifier.tryParse(raw)
                                            : Identifier.withDefaultNamespace(raw);
                                    if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown creature: " + raw));
                                        return 0;
                                    }
                                    MorphManager.morphIntoMob(player, id);
                                    return 1;
                                })))
                .then(Commands.literal("pack")
                        .then(Commands.argument("pack_id", StringArgumentType.word())
                                .suggests(PACK_SUGGESTIONS)
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String packId = StringArgumentType.getString(ctx, "pack_id").trim();
                                    MorphManager.morphIntoPack(player, packId);
                                    return 1;
                                })))
                .then(Commands.literal("player")
                        .then(Commands.argument("username", StringArgumentType.word())
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    String username = StringArgumentType.getString(ctx, "username").trim();
                                    MorphManager.morphIntoPlayer(player, username);
                                    return 1;
                                })))
                .then(Commands.literal("size")
                        .then(Commands.literal("reset").executes(ctx -> {
                            MorphManager.setMorphScale(ctx.getSource().getPlayerOrException(), 1.0F);
                            return 1;
                        }))
                        .then(Commands.argument("scale", FloatArgumentType.floatArg())
                                .executes(ctx -> {
                                    float scale = FloatArgumentType.getFloat(ctx, "scale");
                                    MorphManager.setMorphScale(ctx.getSource().getPlayerOrException(), scale);
                                    return 1;
                                })))
                .then(Commands.literal("scale")
                        .then(Commands.literal("reset").executes(ctx -> {
                            MorphManager.setMorphScale(ctx.getSource().getPlayerOrException(), 1.0F);
                            return 1;
                        }))
                        .then(Commands.argument("scale", FloatArgumentType.floatArg())
                                .executes(ctx -> {
                                    float scale = FloatArgumentType.getFloat(ctx, "scale");
                                    MorphManager.setMorphScale(ctx.getSource().getPlayerOrException(), scale);
                                    return 1;
                                })))
                .then(Commands.literal("compat").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            com.darkhunter.voxelshift.morph.ModCompatEngine.describeCompatSummary(player.level())
                    ), false);
                    return 1;
                }))
                .then(Commands.literal("emote")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(MorphEmote.values()).map(e -> e.key).toList(), b))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    MorphEmote em = MorphEmote.byKey(StringArgumentType.getString(ctx, "name"));
                                    MorphManager.triggerEmote(player, em);
                                    return 1;
                                })))
                .then(Commands.literal("carry").executes(ctx -> {
                    MorphInteractionManager.handleCarryOrThrow(ctx.getSource().getPlayerOrException(), null);
                    return 1;
                }))
                .then(Commands.literal("throw").executes(ctx -> {
                    MorphInteractionManager.throwCarriedEntity(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("chimera")
                        .then(Commands.argument("body", StringArgumentType.word()).suggests(MOB_SUGGESTIONS)
                                .then(Commands.argument("wings", StringArgumentType.word()).suggests(MOB_SUGGESTIONS)
                                        .then(Commands.argument("skill_z", StringArgumentType.word()).suggests(MOB_SUGGESTIONS)
                                                .executes(ctx -> {
                                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                                    Identifier b = parseId(StringArgumentType.getString(ctx, "body"));
                                                    Identifier w = parseOptionalId(StringArgumentType.getString(ctx, "wings"));
                                                    Identifier z = parseOptionalId(StringArgumentType.getString(ctx, "skill_z"));
                                                    ChimeraSpec spec = new ChimeraSpec("", b, w, null, z, null, null);
                                                    MorphManager.morphIntoChimera(p, spec, MorphManager.get(p.getUUID(), false).morphScale());
                                                    return 1;
                                                })))))
                .then(Commands.literal("preset")
                        .then(Commands.literal("list").executes(ctx -> {
                            List<MorphPresetManager.MorphPreset> all = MorphPresetManager.getAll();
                            StringBuilder sb = new StringBuilder("§b★ Combo Presets (" + all.size() + "): ");
                            for (int i = 0; i < all.size(); i++) {
                                if (i > 0) sb.append("§8, ");
                                sb.append("§f").append(all.get(i).name);
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
                            return 1;
                        }))
                        .then(Commands.literal("save")
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    String name = StringArgumentType.getString(ctx, "name");
                                    MorphData cur = MorphManager.get(p.getUUID(), false);
                                    MorphPresetManager.MorphPreset saved = MorphPresetManager.saveOrUpdate(
                                            MorphPresetManager.captureFromCurrent(cur, VoxelShiftConfig.get().enableCreatureVision, name));
                                    if (saved != null) {
                                        VoxelShiftConfig.get().toggleFavorite(saved.favKey());
                                        ctx.getSource().sendSuccess(() -> Component.literal("§a★ Saved Combo Preset: §f" + saved.name + " §7(" + saved.describeSummary() + ")"), false);
                                    }
                                    return 1;
                                })))
                        .then(Commands.literal("load")
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    MorphPresetManager.MorphPreset found = MorphPresetManager.findByNameOrId(StringArgumentType.getString(ctx, "name"));
                                    if (found == null) {
                                        ctx.getSource().sendFailure(Component.literal("Unknown preset."));
                                        return 0;
                                    }
                                    MorphManager.applyPreset(p, found, p.getYRot());
                                    return 1;
                                })))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
                                    String q = StringArgumentType.getString(ctx, "name");
                                    if (MorphPresetManager.delete(q)) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("§eDeleted preset: " + q), false);
                                        return 1;
                                    }
                                    ctx.getSource().sendFailure(Component.literal("Preset not found: " + q));
                                    return 0;
                                }))))
                .then(Commands.literal("lock").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    MorphManager.toggleGridSnap(player, player.getYRot());
                    return 1;
                }))
                .then(Commands.literal("snap").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    MorphManager.toggleGridSnap(player, player.getYRot());
                    return 1;
                }))
                .then(Commands.literal("rotate")
                        .executes(ctx -> {
                            MorphManager.rotateBlock90(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.argument("degrees", FloatArgumentType.floatArg(0.0F, 360.0F))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    float deg = FloatArgumentType.getFloat(ctx, "degrees");
                                    MorphData cur = MorphManager.get(player.getUUID(), false);
                                    if (!cur.isBlock()) {
                                        ctx.getSource().sendFailure(Component.literal("Morph into a block first."));
                                        return 0;
                                    }
                                    MorphData next = cur.withRotationLock(true, deg);
                                    MorphManager.setRawServerState(player.getUUID(), next);
                                    MorphManager.syncToTrackingAndSelf(player, next);
                                    player.sendOverlayMessage(Component.literal("§a🔒 Rotation Locked (" + Math.round(deg) + "°)"));
                                    return 1;
                                })))
                .then(Commands.literal("info").executes(ctx -> {
                    int blockCount = BuiltInRegistries.BLOCK.size();
                    int mobCount = MobProfileRegistry.getAllMorphableCreatures().size();
                    VoxelShiftConfig cfg = VoxelShiftConfig.get();
                    String mode = cfg.survivalUnlockMode ? "Survival Unlock" : "Sandbox";
                    String bio = cfg.enableRealisticBiology ? "Bio:ON" : "Bio:OFF";
                    String evo = cfg.enableEnvironmentalEvolution ? "Evolve:ON" : "Evolve:OFF";
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "§b§lVoxelShift 4.0 §7by §eDarkHunter §8| §f" + blockCount + " Blocks §8• §f" + mobCount + " Mobs §8• §d" + MorphPackRegistry.getAll().size() + " Packs §8• §a" + MorphPresetManager.getAll().size() + " Combos §8| §a" + mode + " §7(" + bio + ", " + evo + ")"
                    ), false);
                    return 1;
                }))
        );
    }

    private static net.minecraft.world.entity.LivingEntity raycastLiving(ServerPlayer p, double dist) {
        var eye = p.getEyePosition();
        var look = p.getLookAngle();
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                p, eye, eye.add(look.scale(dist)), p.getBoundingBox().expandTowards(look.scale(dist)).inflate(1.2),
                e -> e instanceof net.minecraft.world.entity.LivingEntity && e != p && !e.isSpectator(), dist * dist);
        return (hit != null && hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity lv) ? lv : null;
    }

    private static Identifier parseId(String raw) {
        String s = raw == null ? "" : raw.trim();
        return s.contains(":") ? Identifier.tryParse(s) : Identifier.withDefaultNamespace(s);
    }

    private static Identifier parseOptionalId(String raw) {
        if (raw == null || raw.isBlank() || "none".equalsIgnoreCase(raw.trim()) || "-".equals(raw.trim())) {
            return null;
        }
        return parseId(raw);
    }
}
