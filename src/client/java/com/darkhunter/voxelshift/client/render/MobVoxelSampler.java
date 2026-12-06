package com.darkhunter.voxelshift.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class MobVoxelSampler {
    private static final Map<Identifier, List<VoxelPoint>> CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        CACHE.clear();
    }

    public static List<VoxelPoint> getMobVoxels(EntityType<?> type, Entity dummyEntity, EntityRenderState extractedState) {
        if (type == null) {
            return SkinVoxelSampler.normalizeCount(List.of(), SkinVoxelSampler.TARGET_VOXEL_COUNT);
        }
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return CACHE.computeIfAbsent(id, k -> sampleMob(type, dummyEntity, extractedState, id));
    }

    private static List<VoxelPoint> sampleMob(EntityType<?> type, Entity dummyEntity, EntityRenderState extractedState, Identifier id) {
        int[] palette = sampleEntityPalette(dummyEntity, extractedState, id);

        EntityDimensions dims = type.getDimensions();
        float halfW = Mth.clamp(dims.width() * 0.48F, 0.22F, 2.2F);
        float height = Mth.clamp(dims.height(), 0.35F, 4.2F);
        float halfD = halfW;
        float voxelSize = Mth.clamp(Math.min(halfW * 0.32F, height * 0.10F), 0.068F, 0.16F);

        List<float[]> coords = SkinVoxelSampler.generateCubeShellCoords(
                SkinVoxelSampler.TARGET_VOXEL_COUNT,
                -halfW, 0.04F, -halfD,
                halfW, height - 0.02F, halfD
        );
        coords.sort((a, b) -> Float.compare(a[1], b[1]));

        List<VoxelPoint> out = new ArrayList<>(coords.size());
        for (int i = 0; i < coords.size(); i++) {
            float[] c = coords.get(i);
            float hNorm = Mth.clamp(c[1] / Math.max(0.1F, height), 0.0F, 1.0F);
            float pinch = 1.0F - 0.16F * Math.abs(hNorm - 0.45F);
            int color = palette[(int) ((long) i * palette.length / Math.max(1, coords.size()))];
            float seed = SkinVoxelSampler.hash01(c[0] * 31.7F + c[1] * 83.3F + c[2] * 47.9F);
            out.add(new VoxelPoint(c[0] * pinch, c[1], c[2] * pinch, color, voxelSize, hNorm, seed));
        }
        return SkinVoxelSampler.normalizeCount(out, SkinVoxelSampler.TARGET_VOXEL_COUNT);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int[] sampleEntityPalette(Entity dummyEntity, EntityRenderState extractedState, Identifier id) {
        List<Integer> colors = new ArrayList<>();
        try {
            Minecraft mc = Minecraft.getInstance();
            Identifier texId = null;
            if (dummyEntity != null) {
                EntityRenderer renderer = mc.getEntityRenderDispatcher().getRenderer(dummyEntity);
                if (renderer instanceof LivingEntityRenderer livingRenderer) {
                    LivingEntityRenderState lrs = (extractedState instanceof LivingEntityRenderState existing)
                            ? existing
                            : (LivingEntityRenderState) livingRenderer.createRenderState();
                    if (lrs != null) {
                        texId = livingRenderer.getTextureLocation(lrs);
                    }
                }
            }
            if (texId != null) {
                Optional<Resource> res = mc.getResourceManager().getResource(texId);
                if (res.isPresent()) {
                    try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
                        int w = img.getWidth();
                        int h = img.getHeight();
                        int step = Math.max(1, Math.min(w, h) / 20);
                        for (int y = 0; y < h; y += step) {
                            for (int x = 0; x < w; x += step) {
                                int argb = img.getPixel(x, y);
                                if (((argb >>> 24) & 0xFF) > 160) {
                                    colors.add(0xFF000000 | (argb & 0x00FFFFFF));
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        if (colors.isEmpty()) {
            int h = id.toString().hashCode();
            int c1 = 0xFF000000 | ((h & 0x7F7F7F) | 0x353535);
            int c2 = 0xFF000000 | (((h >>> 8) & 0x7F7F7F) | 0x454545);
            return new int[]{c1, c2};
        }
        int[] arr = new int[colors.size()];
        for (int i = 0; i < colors.size(); i++) arr[i] = colors.get(i);
        return arr;
    }
}
