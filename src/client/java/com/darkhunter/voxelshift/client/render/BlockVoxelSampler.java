package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.client.mixin.SpriteContentsAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BlockVoxelSampler {
    private static final Map<Long, List<VoxelPoint>> CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        CACHE.clear();
    }

    public static List<VoxelPoint> getBlockVoxels(BlockState state, ClientLevel level, BlockPos pos) {
        if (state == null || state.isAir()) {
            return SkinVoxelSampler.normalizeCount(List.of(), SkinVoxelSampler.TARGET_VOXEL_COUNT);
        }

        int stateId = Block.getId(state);
        long biomeHash = (pos != null) ? (((pos.getX() >> 4) * 31L) ^ ((pos.getZ() >> 4) * 97L)) : 0L;
        long key = ((long) stateId << 20) ^ (biomeHash & 0xFFFFFL);
        if (CACHE.size() > 512) CACHE.clear();
        return CACHE.computeIfAbsent(key, k -> sampleBlock(state, level, pos));
    }

    private static List<VoxelPoint> sampleBlock(BlockState state, ClientLevel level, BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();

        float x0 = -0.47F, y0 = 0.03F, z0 = -0.47F;
        float x1 = 0.47F, y1 = 0.97F, z1 = 0.47F;
        try {
            if (level != null && pos != null) {
                VoxelShape shape = state.getShape(level, pos);
                if (!shape.isEmpty()) {
                    AABB b = shape.bounds();
                    x0 = (float) b.minX - 0.5F + 0.03F;
                    x1 = (float) b.maxX - 0.5F - 0.03F;
                    y0 = (float) b.minY + 0.03F;
                    y1 = (float) b.maxY - 0.03F;
                    z0 = (float) b.minZ - 0.5F + 0.03F;
                    z1 = (float) b.maxZ - 0.5F - 0.03F;
                    if (x1 <= x0) { x0 = -0.25F; x1 = 0.25F; }
                    if (y1 <= y0) { y0 = 0.03F; y1 = 0.25F; }
                    if (z1 <= z0) { z0 = -0.25F; z1 = 0.25F; }
                }
            }
        } catch (Throwable ignored) {
        }

        TextureAtlasSprite[] faceSprites = new TextureAtlasSprite[6];
        int[] faceTints = new int[]{0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF};
        TextureAtlasSprite fallbackSprite = null;

        try {
            BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(state);
            if (model != null) {
                if (model.particleMaterial() != null) {
                    fallbackSprite = model.particleMaterial().sprite();
                }
                List<BlockStateModelPart> parts = new ArrayList<>();
                model.collectParts(RandomSource.create(42L), parts);
                Direction[] dirs = Direction.values();
                for (BlockStateModelPart part : parts) {
                    for (Direction dir : dirs) {
                        int idx = dir.ordinal();
                        if (faceSprites[idx] != null) continue;
                        List<BakedQuad> quads = part.getQuads(dir);
                        if (quads != null && !quads.isEmpty()) {

                            BakedQuad chosen = quads.get(0);
                            if (dir == Direction.UP && quads.size() > 1) {
                                chosen = quads.get(quads.size() - 1);
                            }
                            faceSprites[idx] = chosen.materialInfo().sprite();
                            if (chosen.materialInfo().isTinted()) {
                                faceTints[idx] = resolveTint(mc, state, level, pos, chosen.materialInfo().tintIndex());
                            }
                        }
                    }

                    List<BakedQuad> general = part.getQuads(null);
                    if (general != null) {
                        for (BakedQuad q : general) {
                            int idx = q.direction() != null ? q.direction().ordinal() : 1;
                            if (faceSprites[idx] == null) {
                                faceSprites[idx] = q.materialInfo().sprite();
                                if (q.materialInfo().isTinted()) {
                                    faceTints[idx] = resolveTint(mc, state, level, pos, q.materialInfo().tintIndex());
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        int mapFallbackRgb = 0xFF888888;
        try {
            int col = state.getMapColor(level, pos != null ? pos : BlockPos.ZERO).col;
            if (col != 0) mapFallbackRgb = 0xFF000000 | (col & 0x00FFFFFF);
        } catch (Throwable ignored) {
        }

        List<float[]> coords = SkinVoxelSampler.generateCubeShellCoords(SkinVoxelSampler.TARGET_VOXEL_COUNT, x0, y0, z0, x1, y1, z1);
        List<VoxelPoint> points = new ArrayList<>(coords.size());
        float spanX = Math.max(0.05F, x1 - x0);
        float spanY = Math.max(0.05F, y1 - y0);
        float spanZ = Math.max(0.05F, z1 - z0);

        for (float[] c : coords) {
            float px = c[0], py = c[1], pz = c[2];
            int faceIdx = (int) c[3];
            float uNorm, vNorm;
            if (faceIdx == 0 || faceIdx == 1) {
                uNorm = (px - x0) / spanX;
                vNorm = (pz - z0) / spanZ;
            } else if (faceIdx == 2 || faceIdx == 3) {
                uNorm = (px - x0) / spanX;
                vNorm = 1.0F - (py - y0) / spanY;
            } else {
                uNorm = (pz - z0) / spanZ;
                vNorm = 1.0F - (py - y0) / spanY;
            }

            TextureAtlasSprite sprite = faceSprites[faceIdx] != null ? faceSprites[faceIdx] : fallbackSprite;
            int tint = faceSprites[faceIdx] != null ? faceTints[faceIdx] : 0xFFFFFF;
            int argb = sampleSpritePixel(sprite, uNorm, vNorm, tint, mapFallbackRgb);
            float hNorm = Math.max(0.0F, Math.min(1.0F, (py - y0) / spanY));
            float seed = SkinVoxelSampler.hash01(px * 43.3F + py * 71.1F + pz * 29.7F);
            points.add(new VoxelPoint(px, py, pz, argb, 0.078F, hNorm, seed));
        }

        points.sort((a, b) -> Float.compare(a.y, b.y));
        return SkinVoxelSampler.normalizeCount(points, SkinVoxelSampler.TARGET_VOXEL_COUNT);
    }

    private static int resolveTint(Minecraft mc, BlockState state, ClientLevel level, BlockPos pos, int tintIndex) {
        try {
            BlockTintSource src = mc.getBlockColors().getTintSource(state, tintIndex);
            if (src != null) {
                int c = (level != null && pos != null)
                        ? src.colorInWorld(state, level, pos)
                        : src.color(state);
                return c & 0x00FFFFFF;
            }
        } catch (Throwable ignored) {
        }
        return 0xFFFFFF;
    }

    private static int sampleSpritePixel(TextureAtlasSprite sprite, float uNorm, float vNorm, int tintRgb, int fallbackArgb) {
        if (sprite != null && sprite.contents() != null) {
            try {
                NativeImage img = ((SpriteContentsAccessor) (Object) sprite.contents()).voxelshift$getOriginalImage();
                if (img != null) {
                    int w = Math.max(1, sprite.contents().width());
                    int h = Math.max(1, sprite.contents().height());
                    int px = Math.max(0, Math.min(w - 1, (int) (uNorm * w)));
                    int py = Math.max(0, Math.min(h - 1, (int) (vNorm * h)));
                    int argb = img.getPixel(px, py);
                    if (((argb >>> 24) & 0xFF) < 32) {

                        for (int dy = -2; dy <= 2; dy++) {
                            for (int dx = -2; dx <= 2; dx++) {
                                int tx = Math.floorMod(px + dx, w);
                                int ty = Math.floorMod(py + dy, h);
                                int cand = img.getPixel(tx, ty);
                                if (((cand >>> 24) & 0xFF) >= 96) {
                                    argb = cand;
                                    break;
                                }
                            }
                        }
                    }
                    if (((argb >>> 24) & 0xFF) >= 32) {
                        int r = (argb >>> 16) & 0xFF;
                        int g = (argb >>> 8) & 0xFF;
                        int b = argb & 0xFF;
                        if (tintRgb != 0xFFFFFF) {
                            r = (r * ((tintRgb >>> 16) & 0xFF)) / 255;
                            g = (g * ((tintRgb >>> 8) & 0xFF)) / 255;
                            b = (b * (tintRgb & 0xFF)) / 255;
                        }
                        return 0xFF000000 | (r << 16) | (g << 8) | b;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return fallbackArgb;
    }
}
