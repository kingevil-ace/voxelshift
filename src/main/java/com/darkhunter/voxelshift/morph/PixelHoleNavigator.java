package com.darkhunter.voxelshift.morph;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.function.BiPredicate;

public final class PixelHoleNavigator {
    private static volatile BiPredicate<BlockState, BlockPos> clientHoleScanner = null;

    public static void setClientHoleScanner(BiPredicate<BlockState, BlockPos> scanner) {
        clientHoleScanner = scanner;
    }

    public static boolean canPhasePixelHoles(Player player) {
        if (player == null || MorphManager.isClientPhysicsSuppressed(player)) {
            return false;
        }
        MorphData cur = MorphManager.get(player);
        if (cur.mode() == MorphMode.SWARM) {
            return true;
        }
        return cur.hasCustomScale() && cur.morphScale() <= 0.25F;
    }

    public static boolean canPhaseThrough(Player player, BlockState state, BlockGetter level, BlockPos pos, boolean descending) {
        if (state == null || state.isAir() || !canPhasePixelHoles(player)) {
            return false;
        }
        if (pos != null && pos.getY() < Mth.floor(player.getY() + 0.05) && !descending && !player.isShiftKeyDown()) {
            return false;
        }
        return hasPixelHoles(state, level, pos);
    }

    public static boolean isPerforatedBarrier(BlockState state, BlockGetter level, BlockPos pos) {
        if (state == null || state.isAir() || level == null || pos == null) {
            return false;
        }
        if (state.getBlock() instanceof DoorBlock && state.hasProperty(DoorBlock.OPEN) && state.getValue(DoorBlock.OPEN)) {
            return false;
        }
        if (state.getBlock() instanceof FenceGateBlock && state.hasProperty(FenceGateBlock.OPEN) && state.getValue(FenceGateBlock.OPEN)) {
            return false;
        }
        if (state.getCollisionShape(level, pos, CollisionContext.empty()).isEmpty()) {
            return false;
        }
        return hasPixelHoles(state, level, pos);
    }

    public static boolean hasPixelHoles(BlockState state, BlockGetter level, BlockPos pos) {
        if (state == null || state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (isExcludedSolidTransparent(state)) {
            return false;
        }
        if (checkSingleBlockHoles(state, pos)) {
            return true;
        }
        if (state.getBlock() instanceof DoorBlock && level != null && pos != null && state.hasProperty(DoorBlock.HALF)) {
            BlockPos partnerPos = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
            BlockState partner = level.getBlockState(partnerPos);
            if (partner.getBlock() == state.getBlock() && checkSingleBlockHoles(partner, partnerPos)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isExcludedSolidTransparent(BlockState state) {
        Block b = state.getBlock();
        String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
        return path.contains("glass")
                || path.contains("ice")
                || path.contains("barrier")
                || path.contains("bedrock")
                || path.contains("portal")
                || path.contains("slime_block")
                || path.contains("honey_block");
    }

    private static boolean checkSingleBlockHoles(BlockState state, BlockPos pos) {
        BiPredicate<BlockState, BlockPos> scanner = clientHoleScanner;
        if (scanner != null) {
            try {
                return scanner.test(state, pos);
            } catch (Throwable ignored) {
            }
        }
        return hasVanillaPixelHolesFallback(state);
    }

    public static boolean hasVanillaPixelHolesFallback(BlockState state) {
        if (state == null || state.isAir() || !state.getFluidState().isEmpty() || isExcludedSolidTransparent(state)) {
            return false;
        }
        Block block = state.getBlock();
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (block instanceof DoorBlock) {
            return path.equals("oak_door")
                    || path.equals("jungle_door")
                    || path.equals("acacia_door")
                    || path.equals("mangrove_door")
                    || path.equals("cherry_door")
                    || path.equals("bamboo_door")
                    || path.equals("iron_door")
                    || path.contains("copper_door");
        }
        if (block instanceof TrapDoorBlock) {
            return path.equals("oak_trapdoor")
                    || path.equals("jungle_trapdoor")
                    || path.equals("acacia_trapdoor")
                    || path.equals("mangrove_trapdoor")
                    || path.equals("cherry_trapdoor")
                    || path.equals("bamboo_trapdoor")
                    || path.equals("crimson_trapdoor")
                    || path.equals("warped_trapdoor")
                    || path.equals("iron_trapdoor")
                    || path.contains("copper_trapdoor");
        }
        if (block instanceof IronBarsBlock
                || block instanceof FenceBlock
                || block instanceof FenceGateBlock
                || block instanceof LeavesBlock
                || block instanceof ScaffoldingBlock) {
            return true;
        }
        return path.contains("grate")
                || path.contains("bars")
                || path.contains("spawner")
                || path.contains("mangrove_roots")
                || path.contains("chain")
                || path.contains("lattice")
                || path.contains("trellis")
                || path.equals("vault");
    }
}
