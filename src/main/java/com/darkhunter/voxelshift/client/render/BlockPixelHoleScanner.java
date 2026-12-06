package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.client.mixin.SpriteContentsAccessor;
import com.darkhunter.voxelshift.morph.PixelHoleNavigator;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BlockPixelHoleScanner {

    public static final class HoleInfo {
        public static final HoleInfo NONE = new HoleInfo(false, new float[0], new float[0], 0);

        public final boolean hasHoles;
        public final float[] holeU;
        public final float[] holeV;
        public final int count;

        public HoleInfo(boolean hasHoles, float[] holeU, float[] holeV, int count) {
            this.hasHoles = hasHoles;
            this.holeU = holeU;
            this.holeV = holeV;
            this.count = count;
        }
    }

    private static final Map<Long, HoleInfo> CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        CACHE.clear();
    }

    public static boolean hasTransparentPixelHoles(BlockState state, BlockPos pos) {
        Direction.Axis axis = inferNaturalNormalAxis(state);
        return getHoleInfo(state, null, pos, axis).hasHoles;
    }

    public static HoleInfo getHoleInfo(BlockState state) {
        return getHoleInfo(state, null, null, inferNaturalNormalAxis(state));
    }

    private static Direction.Axis inferNaturalNormalAxis(BlockState state) {
        if (state == null) return Direction.Axis.Z;
        if (state.getBlock() instanceof FenceGateBlock && state.hasProperty(DoorBlock.FACING)) {
            Direction f = state.getValue(DoorBlock.FACING);
            return (f == Direction.NORTH || f == Direction.SOUTH) ? Direction.Axis.Z : Direction.Axis.X;
        }
        if (state.getBlock() instanceof CrossCollisionBlock) {
            boolean ew = (state.hasProperty(CrossCollisionBlock.EAST) && state.getValue(CrossCollisionBlock.EAST))
                    || (state.hasProperty(CrossCollisionBlock.WEST) && state.getValue(CrossCollisionBlock.WEST));
            boolean ns = (state.hasProperty(CrossCollisionBlock.NORTH) && state.getValue(CrossCollisionBlock.NORTH))
                    || (state.hasProperty(CrossCollisionBlock.SOUTH) && state.getValue(CrossCollisionBlock.SOUTH));
            if (ns && !ew) return Direction.Axis.X;
        }
        return Direction.Axis.Z;
    }

    public static HoleInfo getHoleInfo(BlockState state, BlockGetter level, BlockPos pos, Direction.Axis normalAxis) {
        if (state == null || state.isAir() || !state.getFluidState().isEmpty()
                || PixelHoleNavigator.isExcludedSolidTransparent(state)) {
            return HoleInfo.NONE;
        }
        Direction.Axis useAxis = normalAxis != null ? normalAxis : inferNaturalNormalAxis(state);
        long key = ((long) Block.getId(state) << 3) | (useAxis.ordinal() & 7L);
        HoleInfo cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (CACHE.size() > 4096) {
            CACHE.clear();
        }
        HoleInfo scanned = scanState(state, level, pos, useAxis);
        if (scanned != null) {
            CACHE.put(key, scanned);
            return scanned;
        }
        if (PixelHoleNavigator.hasVanillaPixelHolesFallback(state)) {
            return buildGenericGridHoles();
        }
        return HoleInfo.NONE;
    }

    private static HoleInfo scanState(BlockState state, BlockGetter level, BlockPos pos, Direction.Axis normalAxis) {
        Block block = state.getBlock();

        if (block instanceof FenceBlock) {
            return scanBoxesPassThroughHoles(buildFenceVisualBoxes(state), normalAxis, 0.032, true, state);
        }
        if (block instanceof FenceGateBlock) {
            return scanBoxesPassThroughHoles(buildFenceGateVisualBoxes(state), normalAxis, 0.028, false, state);
        }

        HoleInfo texHoles = scanTextureAlphaHoles(state);
        if (texHoles != null && texHoles.hasHoles) {
            return texHoles;
        }

        if (level != null && pos != null) {
            HoleInfo geom = scanGeometryPassThroughHoles(state, level, pos, normalAxis);
            if (geom != null && geom.hasHoles) {
                return geom;
            }
        }

        return texHoles != null ? texHoles : HoleInfo.NONE;
    }

    private static List<AABB> buildFenceVisualBoxes(BlockState state) {
        List<AABB> boxes = new ArrayList<>(6);
        boxes.add(new AABB(6.0 / 16.0, 0.0, 6.0 / 16.0, 10.0 / 16.0, 1.0, 10.0 / 16.0));
        if (state.hasProperty(CrossCollisionBlock.EAST) && state.getValue(CrossCollisionBlock.EAST)) {
            boxes.add(new AABB(0.5, 6.0 / 16.0, 7.0 / 16.0, 1.0, 9.0 / 16.0, 9.0 / 16.0));
            boxes.add(new AABB(0.5, 12.0 / 16.0, 7.0 / 16.0, 1.0, 15.0 / 16.0, 9.0 / 16.0));
        }
        if (state.hasProperty(CrossCollisionBlock.WEST) && state.getValue(CrossCollisionBlock.WEST)) {
            boxes.add(new AABB(0.0, 6.0 / 16.0, 7.0 / 16.0, 0.5, 9.0 / 16.0, 9.0 / 16.0));
            boxes.add(new AABB(0.0, 12.0 / 16.0, 7.0 / 16.0, 0.5, 15.0 / 16.0, 9.0 / 16.0));
        }
        if (state.hasProperty(CrossCollisionBlock.SOUTH) && state.getValue(CrossCollisionBlock.SOUTH)) {
            boxes.add(new AABB(7.0 / 16.0, 6.0 / 16.0, 0.5, 9.0 / 16.0, 9.0 / 16.0, 1.0));
            boxes.add(new AABB(7.0 / 16.0, 12.0 / 16.0, 0.5, 9.0 / 16.0, 15.0 / 16.0, 1.0));
        }
        if (state.hasProperty(CrossCollisionBlock.NORTH) && state.getValue(CrossCollisionBlock.NORTH)) {
            boxes.add(new AABB(7.0 / 16.0, 6.0 / 16.0, 0.0, 9.0 / 16.0, 9.0 / 16.0, 0.5));
            boxes.add(new AABB(7.0 / 16.0, 12.0 / 16.0, 0.0, 9.0 / 16.0, 15.0 / 16.0, 0.5));
        }
        return boxes;
    }

    private static List<AABB> buildFenceGateVisualBoxes(BlockState state) {
        List<AABB> boxes = new ArrayList<>(6);
        Direction f = state.hasProperty(DoorBlock.FACING) ? state.getValue(DoorBlock.FACING) : Direction.NORTH;
        boolean alongX = (f == Direction.NORTH || f == Direction.SOUTH);
        if (alongX) {
            boxes.add(new AABB(0.0, 5.0 / 16.0, 7.0 / 16.0, 2.0 / 16.0, 1.0, 9.0 / 16.0));
            boxes.add(new AABB(14.0 / 16.0, 5.0 / 16.0, 7.0 / 16.0, 1.0, 1.0, 9.0 / 16.0));
            boxes.add(new AABB(6.0 / 16.0, 6.0 / 16.0, 7.0 / 16.0, 10.0 / 16.0, 15.0 / 16.0, 9.0 / 16.0));
            boxes.add(new AABB(0.0, 6.0 / 16.0, 7.0 / 16.0, 1.0, 9.0 / 16.0, 9.0 / 16.0));
            boxes.add(new AABB(0.0, 12.0 / 16.0, 7.0 / 16.0, 1.0, 15.0 / 16.0, 9.0 / 16.0));
        } else {
            boxes.add(new AABB(7.0 / 16.0, 5.0 / 16.0, 0.0, 9.0 / 16.0, 1.0, 2.0 / 16.0));
            boxes.add(new AABB(7.0 / 16.0, 5.0 / 16.0, 14.0 / 16.0, 9.0 / 16.0, 1.0, 1.0));
            boxes.add(new AABB(7.0 / 16.0, 6.0 / 16.0, 6.0 / 16.0, 9.0 / 16.0, 15.0 / 16.0, 10.0 / 16.0));
            boxes.add(new AABB(7.0 / 16.0, 6.0 / 16.0, 0.0, 9.0 / 16.0, 9.0 / 16.0, 1.0));
            boxes.add(new AABB(7.0 / 16.0, 12.0 / 16.0, 0.0, 9.0 / 16.0, 15.0 / 16.0, 1.0));
        }
        return boxes;
    }

    private static HoleInfo scanBoxesPassThroughHoles(
            List<AABB> boxes, Direction.Axis normalAxis, double pad, boolean restrictToFenceRails, BlockState state
    ) {
        List<Float> uList = new ArrayList<>(128);
        List<Float> vList = new ArrayList<>(128);
        int grid = 16;

        boolean hasNegRail = false;
        boolean hasPosRail = false;
        if (restrictToFenceRails && state != null) {
            if (normalAxis == Direction.Axis.Z) {
                hasNegRail = state.hasProperty(CrossCollisionBlock.WEST) && state.getValue(CrossCollisionBlock.WEST);
                hasPosRail = state.hasProperty(CrossCollisionBlock.EAST) && state.getValue(CrossCollisionBlock.EAST);
            } else if (normalAxis == Direction.Axis.X) {
                hasNegRail = state.hasProperty(CrossCollisionBlock.NORTH) && state.getValue(CrossCollisionBlock.NORTH);
                hasPosRail = state.hasProperty(CrossCollisionBlock.SOUTH) && state.getValue(CrossCollisionBlock.SOUTH);
            }
        }
        boolean anyRail = hasNegRail || hasPosRail;

        for (int gv = 1; gv < grid - 1; gv++) {
            double v = (gv + 0.5) / grid;
            if (restrictToFenceRails && v > 0.74) continue;
            for (int gu = 1; gu < grid - 1; gu++) {
                double u = (gu + 0.5) / grid;
                if (restrictToFenceRails && anyRail) {
                    if (u < 0.5 && !hasNegRail) continue;
                    if (u > 0.5 && !hasPosRail) continue;
                }
                if (isTunnelClear(boxes, normalAxis, u, v, pad)) {
                    uList.add((float) u);
                    vList.add((float) v);
                }
            }
        }
        if (uList.size() < 2) {
            return HoleInfo.NONE;
        }
        return packHolePoints(uList, vList, 96);
    }

    private static HoleInfo scanGeometryPassThroughHoles(BlockState state, BlockGetter level, BlockPos pos, Direction.Axis normalAxis) {
        try {
            VoxelShape shape = (level != null && pos != null)
                    ? state.getShape(level, pos)
                    : state.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (shape.isEmpty()) return HoleInfo.NONE;
            List<AABB> boxes = shape.toAabbs();
            if (boxes.isEmpty()) return HoleInfo.NONE;

            boolean isFullCube = boxes.size() == 1
                    && boxes.get(0).minX <= 0.01 && boxes.get(0).maxX >= 0.99
                    && boxes.get(0).minY <= 0.01 && boxes.get(0).maxY >= 0.99
                    && boxes.get(0).minZ <= 0.01 && boxes.get(0).maxZ >= 0.99;
            if (isFullCube) return HoleInfo.NONE;

            return scanBoxesPassThroughHoles(boxes, normalAxis, 0.040, false, state);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isTunnelClear(List<AABB> boxes, Direction.Axis normalAxis, double u, double v, double pad) {
        double[] samples = {0.20, 0.35, 0.50, 0.65, 0.80};
        for (double t : samples) {
            double x, y, z;
            if (normalAxis == Direction.Axis.Z) {
                x = u;
                y = v;
                z = t;
            } else if (normalAxis == Direction.Axis.X) {
                x = t;
                y = v;
                z = u;
            } else {
                x = u;
                y = t;
                z = v;
            }
            for (AABB b : boxes) {
                if (x >= b.minX - pad && x <= b.maxX + pad
                        && y >= b.minY - pad && y <= b.maxY + pad
                        && z >= b.minZ - pad && z <= b.maxZ + pad) {
                    return false;
                }
            }
        }
        return true;
    }

    private static HoleInfo scanTextureAlphaHoles(BlockState state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getModelManager() == null) {
            return null;
        }
        TextureAtlasSprite sprite = resolvePrimarySprite(mc, state);
        if (sprite == null || sprite.contents() == null) {
            return null;
        }
        NativeImage img;
        try {
            img = ((SpriteContentsAccessor) (Object) sprite.contents()).voxelshift$getOriginalImage();
        } catch (Throwable t) {
            return null;
        }
        if (img == null) {
            return null;
        }
        int w = Math.max(1, sprite.contents().width());
        int rawH = Math.max(1, sprite.contents().height());
        int h = (rawH >= w && rawH % w == 0) ? w : rawH;

        boolean[][] transp = new boolean[h][w];
        int transparentCount = 0;
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                int argb = img.getPixel(px, py);
                int alpha = (argb >>> 24) & 0xFF;
                if (alpha < 64) {
                    transp[py][px] = true;
                    transparentCount++;
                }
            }
        }

        if (transparentCount < 2) {
            return HoleInfo.NONE;
        }

        boolean flipU = state.getBlock() instanceof DoorBlock
                && state.hasProperty(DoorBlock.HINGE)
                && state.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT;

        List<Float> innerU = new ArrayList<>(64);
        List<Float> innerV = new ArrayList<>(64);
        List<Float> allU = new ArrayList<>(64);
        List<Float> allV = new ArrayList<>(64);

        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                if (!transp[py][px]) continue;
                float u = (px + 0.5F) / w;
                if (flipU) u = 1.0F - u;
                float v = 1.0F - (py + 0.5F) / h;
                allU.add(u);
                allV.add(v);

                boolean interior = px > 0 && px < w - 1 && py > 0 && py < h - 1
                        && transp[py][px - 1] && transp[py][px + 1]
                        && transp[py - 1][px] && transp[py + 1][px];
                if (interior) {
                    innerU.add(u);
                    innerV.add(v);
                }
            }
        }

        if (innerU.size() >= 4) {
            return packHolePoints(innerU, innerV, 64);
        }
        return packHolePoints(allU, allV, 64);
    }

    private static HoleInfo packHolePoints(List<Float> uList, List<Float> vList, int maxCap) {
        int maxKeep = Math.min(maxCap, uList.size());
        float[] hu = new float[maxKeep];
        float[] hv = new float[maxKeep];
        for (int i = 0; i < maxKeep; i++) {
            int srcIdx = (int) (((long) i * uList.size()) / maxKeep);
            hu[i] = uList.get(srcIdx);
            hv[i] = vList.get(srcIdx);
        }
        return new HoleInfo(true, hu, hv, maxKeep);
    }

    private static TextureAtlasSprite resolvePrimarySprite(Minecraft mc, BlockState state) {
        try {
            BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(state);
            if (model == null) return null;

            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(42L), parts);

            Direction[] preferred = (state.getBlock() instanceof TrapDoorBlock)
                    ? new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}
                    : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};

            TextureAtlasSprite fallback = null;
            for (BlockStateModelPart part : parts) {
                for (Direction d : preferred) {
                    List<BakedQuad> quads = part.getQuads(d);
                    if (quads != null && !quads.isEmpty()) {
                        TextureAtlasSprite sp = quads.get(0).materialInfo().sprite();
                        if (sp != null) {
                            if (state.getBlock() instanceof DoorBlock && sp.contents().name().getPath().contains("door")) {
                                return sp;
                            }
                            if (fallback == null) fallback = sp;
                        }
                    }
                }
                List<BakedQuad> general = part.getQuads(null);
                if (general != null && !general.isEmpty()) {
                    for (BakedQuad q : general) {
                        TextureAtlasSprite sp = q.materialInfo().sprite();
                        if (sp != null) {
                            if (state.getBlock() instanceof DoorBlock && sp.contents().name().getPath().contains("door")) {
                                return sp;
                            }
                            if (fallback == null) fallback = sp;
                        }
                    }
                }
            }
            if (fallback != null) {
                return fallback;
            }
            if (model.particleMaterial() != null) {
                return model.particleMaterial().sprite();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static HoleInfo buildGenericGridHoles() {
        float[] u = {0.25F, 0.50F, 0.75F, 0.25F, 0.50F, 0.75F, 0.25F, 0.50F, 0.75F};
        float[] v = {0.25F, 0.25F, 0.25F, 0.50F, 0.50F, 0.50F, 0.75F, 0.75F, 0.75F};
        return new HoleInfo(true, u, v, u.length);
    }
}
