package com.darkhunter.voxelshift.command;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.network.MorphActionIds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.ServerPlayerEntity;

public final class VoxelShiftCommands {
    public static void register(CommandDispatcher<CommandSource> dispatcher) {
        dispatcher.register(Commands.literal("vs")
                .then(Commands.literal("unmorph").executes(ctx -> {
                    ServerPlayerEntity sp = ctx.getSource().getPlayerOrException();
                    MorphManager.applyMorph(sp, MorphData.HUMAN, true);
                    return 1;
                }))
                .then(Commands.literal("random").executes(ctx -> {
                    ServerPlayerEntity sp = ctx.getSource().getPlayerOrException();
                    MorphManager.handleAction(sp, MorphActionIds.RANDOM_MORPH, "", 0.0F, false);
                    return 1;
                }))
                .then(Commands.literal("baby").executes(ctx -> {
                    ServerPlayerEntity sp = ctx.getSource().getPlayerOrException();
                    MorphManager.handleAction(sp, MorphActionIds.TOGGLE_BABY, "", 0.0F, false);
                    return 1;
                }))
                .then(Commands.literal("scale")
                        .then(Commands.argument("value", FloatArgumentType.floatArg(MorphData.MIN_SCALE, MorphData.MAX_SCALE))
                                .executes(ctx -> {
                                    ServerPlayerEntity sp = ctx.getSource().getPlayerOrException();
                                    float v = FloatArgumentType.getFloat(ctx, "value");
                                    MorphManager.handleAction(sp, MorphActionIds.SET_SCALE, "", v, false);
                                    return 1;
                                })))
                .then(Commands.literal("morph")
                        .then(Commands.argument("entity", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    ServerPlayerEntity sp = ctx.getSource().getPlayerOrException();
                                    String raw = StringArgumentType.getString(ctx, "entity").trim();
                                    if (!raw.contains(":")) raw = "minecraft:" + raw;
                                    ResourceLocation id = ResourceLocation.tryParse(raw);
                                    if (id == null || !Registry.ENTITY_TYPE.containsKey(id)) {
                                        ctx.getSource().sendFailure(new StringTextComponent("Unknown entity: " + raw));
                                        return 0;
                                    }
                                    MorphData cur = MorphManager.getServer(sp.getUUID());
                                    MorphManager.applyMorph(sp, new MorphData(id.toString(), cur.scale(), cur.baby(), 0), true);
                                    return 1;
                                }))));
    }
}
