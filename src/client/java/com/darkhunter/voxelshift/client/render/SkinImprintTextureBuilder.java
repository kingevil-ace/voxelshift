package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class SkinImprintTextureBuilder {
    private static final Map<String, Identifier> WRAPPED_CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, DynamicTexture> REGISTERED_TEXTURES = new ConcurrentHashMap<>();
    private static final AtomicInteger TEX_SEQ = new AtomicInteger(1);

    private SkinImprintTextureBuilder() {}

    public static void clearCache() {
        var toRelease = new java.util.ArrayList<>(REGISTERED_TEXTURES.keySet());
        REGISTERED_TEXTURES.clear();
        WRAPPED_CACHE.clear();
        if (toRelease.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            Runnable releaseTask = () -> {
                for (Identifier id : toRelease) {
                    try {
                        mc.getTextureManager().release(id);
                    } catch (Throwable ignored) {
                    }
                }
            };
            if (mc.isSameThread()) {
                releaseTask.run();
            } else {
                mc.execute(releaseTask);
            }
        }
    }

    public static Identifier getOrBuildWrappedTexture(
            Identifier playerSkinTex,
            Identifier mobBaseTex,
            EntityType<?> mobType
    ) {
        if (playerSkinTex == null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getTextureManager() == null) return playerSkinTex;

        String mobKey = mobBaseTex != null
                ? mobBaseTex.toString()
                : (mobType != null ? BuiltInRegistries.ENTITY_TYPE.getKey(mobType).toString() : "generic");
        String cacheKey = playerSkinTex + "|" + mobKey;
        Identifier cached = WRAPPED_CACHE.get(cacheKey);
        if (cached != null) return cached;

        SkinVoxelSampler.LoadedImage skinLoaded = SkinVoxelSampler.loadSkinImage(playerSkinTex);
        if (skinLoaded.image() == null) {

            return playerSkinTex;
        }

        NativeImage mobImg = null;
        try {
            if (mobBaseTex != null) {
                mobImg = loadResourceImage(mc, mobBaseTex);
            }
            NativeImage wrapped = buildWrappedImage(skinLoaded.image(), mobImg, mobType);
            Identifier dynId = VoxelShiftMod.id("skin_imprint/" + TEX_SEQ.getAndIncrement());
            DynamicTexture dynTex = new DynamicTexture(() -> "voxelshift_skin_imprint_" + dynId.getPath(), wrapped);
            mc.getTextureManager().register(dynId, dynTex);

            if (WRAPPED_CACHE.size() > 96) {
                clearCache();
            }
            REGISTERED_TEXTURES.put(dynId, dynTex);
            WRAPPED_CACHE.put(cacheKey, dynId);
            return dynId;
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.warn("VoxelShift SkinImprintTextureBuilder fallback for {}: {}", mobKey, t.toString());
            return playerSkinTex;
        } finally {
            if (skinLoaded.owns() && skinLoaded.image() != null) {
                skinLoaded.image().close();
            }
            if (mobImg != null) {
                mobImg.close();
            }
        }
    }

    public static int[] inspectWrappedCoverage(Identifier playerSkinTex, Identifier mobBaseTex, EntityType<?> mobType) {
        Identifier id = getOrBuildWrappedTexture(playerSkinTex, mobBaseTex, mobType);
        DynamicTexture dyn = id != null ? REGISTERED_TEXTURES.get(id) : null;
        if (dyn == null || dyn.getPixels() == null) {
            return new int[]{0, 0, 0, 0, -1};
        }
        NativeImage img = dyn.getPixels();
        int w = img.getWidth();
        int h = img.getHeight();
        int total = w * h;
        int opaque = 0;
        int emptyGaps = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = img.getPixel(x, y);
                int a = (p >>> 24) & 0xFF;
                if (a >= 240) {
                    opaque++;
                } else if (!usesAlphaCutout(mobType)) {
                    emptyGaps++;
                }
            }
        }
        return new int[]{w, h, total, opaque, emptyGaps};
    }

    private static NativeImage buildWrappedImage(NativeImage skinImg, NativeImage mobImg, EntityType<?> mobType) {
        int outW = mobImg != null ? Mth.clamp(mobImg.getWidth(), 16, 512) : 64;
        int outH = mobImg != null ? Mth.clamp(mobImg.getHeight(), 16, 512) : 64;

        int fallbackRgb = findDominantOpaqueRgb(skinImg);
        int[][] face  = extractSwatch(skinImg, 8, 8, 40, 8, 8, 8, fallbackRgb);
        int[][] hair  = extractSwatch(skinImg, 8, 0, 40, 0, 8, 8, fallbackRgb);
        int[][] chest = extractSwatch(skinImg, 20, 20, 20, 36, 8, 12, fallbackRgb);
        int[][] back  = extractSwatch(skinImg, 32, 20, 32, 36, 8, 12, fallbackRgb);
        int[][] arm   = extractSwatch(skinImg, 44, 20, 44, 36, 4, 12, fallbackRgb);
        int[][] leg   = extractSwatch(skinImg, 4, 20, 4, 36, 4, 12, fallbackRgb);

        if (isMostlyUniformFallback(hair, fallbackRgb)) {
            hair = extractSwatch(skinImg, 24, 8, 56, 8, 8, 8, fallbackRgb);
        }

        NativeImage out = new NativeImage(outW, outH, false);

        if (isPlayerUvHumanoid(mobType) && outW == 64 && outH == 64) {
            int sw = skinImg.getWidth();
            int sh = skinImg.getHeight();
            int sx = Math.max(1, sw / 64);
            int sy = Math.max(1, sh >= 64 ? (sh / 64) : (sh / 32));
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int base = sampleCompositeHumanoidPixel(skinImg, x, y, sx, sy);
                    int a = (base >>> 24) & 0xFF;
                    int finalArgb;
                    if (a >= 160) {
                        finalArgb = 0xFF000000 | (base & 0x00FFFFFF);
                    } else {
                        int fill = (y < 16)
                                ? sampleMirrored(hair, x, y)
                                : (y < 48 ? sampleMirrored(chest, x, y) : sampleMirrored(leg, x, y));
                        finalArgb = 0xFF000000 | (fill & 0x00FFFFFF);
                    }
                    out.setPixel(x, y, finalArgb);
                }
            }
            return out;
        }

        float avgMobLum = computeAverageMobLuminance(mobImg);
        boolean allowCutout = mobImg != null && usesAlphaCutout(mobType);

        int tileStep = Math.max(1, Math.min(outW, outH) / 64);

        for (int y = 0; y < outH; y++) {
            float v = (y + 0.5F) / outH;
            int ty = y / tileStep;
            for (int x = 0; x < outW; x++) {
                float u = (x + 0.5F) / outW;
                int tx = x / tileStep;

                int skinRgb;
                if (v < 0.34F && u < 0.54F) {

                    if (u >= 0.08F && u < 0.34F && v >= 0.10F && v < 0.30F) {
                        skinRgb = sampleMirrored(face, tx, ty);
                    } else {
                        skinRgb = sampleMirrored(hair, tx, ty);
                    }
                } else if (u >= 0.68F || v >= 0.78F) {

                    skinRgb = (v < 0.54F) ? sampleMirrored(arm, tx, ty) : sampleMirrored(leg, tx, ty);
                } else {

                    skinRgb = (u < 0.50F) ? sampleMirrored(chest, tx, ty) : sampleMirrored(back, tx, ty);
                }

                int outAlpha = 0xFF;
                if (mobImg != null) {
                    int mp = mobImg.getPixel(x, y);
                    int ma = (mp >>> 24) & 0xFF;
                    if (ma < 16) {
                        if (allowCutout) {
                            outAlpha = 0x00;
                        }

                    } else {

                        int mr = (mp >>> 16) & 0xFF;
                        int mg = (mp >>> 8) & 0xFF;
                        int mb = mp & 0xFF;
                        float mobLum = 0.299F * mr + 0.587F * mg + 0.114F * mb;
                        float rel = Mth.clamp(mobLum / Math.max(24.0F, avgMobLum), 0.70F, 1.30F);
                        float shade = Mth.lerp(0.34F, 1.0F, rel);
                        skinRgb = scaleRgb(skinRgb, shade);
                    }
                }

                out.setPixel(x, y, (outAlpha << 24) | (skinRgb & 0x00FFFFFF));
            }
        }
        return out;
    }

    private static int sampleCompositeHumanoidPixel(NativeImage skinImg, int u, int v, int sx, int sy) {
        int w = skinImg.getWidth();
        int h = skinImg.getHeight();
        int px = Math.floorMod(u * sx + sx / 2, Math.max(1, w));
        int py = Math.floorMod(v * sy + sy / 2, Math.max(1, h));
        int base = skinImg.getPixel(px, py);

        int ou = -1, ov = -1;
        if (u < 32 && v < 16) { ou = u + 32; ov = v; }
        else if (u >= 16 && u < 40 && v >= 16 && v < 32) { ou = u; ov = v + 16; }
        else if (u >= 40 && u < 56 && v >= 16 && v < 32) { ou = u; ov = v + 16; }
        else if (u < 16 && v >= 16 && v < 32) { ou = u; ov = v + 16; }
        else if (u >= 32 && u < 48 && v >= 48 && v < 64) { ou = u + 16; ov = v; }
        else if (u >= 16 && u < 32 && v >= 48 && v < 64) { ou = u - 16; ov = v; }

        if (h >= 64 && ou >= 0 && ov >= 0) {
            int opx = Math.floorMod(ou * sx + sx / 2, Math.max(1, w));
            int opy = Math.floorMod(ov * sy + sy / 2, Math.max(1, h));
            int over = skinImg.getPixel(opx, opy);
            int oa = (over >>> 24) & 0xFF;
            if (oa > 210) return 0xFF000000 | (over & 0x00FFFFFF);
            if (oa > 24 && ((base >>> 24) & 0xFF) > 24) {
                return VoxelPoint.lerpArgb(0xFF000000 | (base & 0x00FFFFFF), 0xFF000000 | (over & 0x00FFFFFF), oa / 255.0F);
            }
        }
        return base;
    }

    private static int[][] extractSwatch(
            NativeImage img, int u0, int v0, int ou0, int ov0, int sw, int sh, int fallbackRgb
    ) {
        int[][] grid = new int[sh][sw];
        int iw = img.getWidth();
        int ih = img.getHeight();
        int sx = Math.max(1, iw / 64);
        int sy = Math.max(1, ih >= 64 ? (ih / 64) : (ih / 32));
        for (int y = 0; y < sh; y++) {
            for (int x = 0; x < sw; x++) {
                int bu = Math.floorMod((u0 + x) * sx + sx / 2, Math.max(1, iw));
                int bv = Math.floorMod((v0 + y) * sy + sy / 2, Math.max(1, ih));
                int base = img.getPixel(bu, bv);
                int rgb = (((base >>> 24) & 0xFF) > 32) ? (base & 0x00FFFFFF) : fallbackRgb;

                if (ih >= 64 && ou0 >= 0 && ov0 >= 0) {
                    int ou = (ou0 + x) * sx + sx / 2;
                    int ov = (ov0 + y) * sy + sy / 2;
                    if (ou >= 0 && ou < iw && ov >= 0 && ov < ih) {
                        int over = img.getPixel(ou, ov);
                        int oa = (over >>> 24) & 0xFF;
                        if (oa > 200) {
                            rgb = over & 0x00FFFFFF;
                        } else if (oa > 24) {
                            rgb = VoxelPoint.lerpArgb(0xFF000000 | rgb, 0xFF000000 | (over & 0x00FFFFFF), oa / 255.0F) & 0x00FFFFFF;
                        }
                    }
                }
                grid[y][x] = rgb;
            }
        }
        return grid;
    }

    private static int sampleMirrored(int[][] tile, int x, int y) {
        int h = tile.length;
        int w = tile[0].length;
        int mx = mirrorIndex(x, w);
        int my = mirrorIndex(y, h);
        return tile[my][mx];
    }

    private static int mirrorIndex(int coord, int size) {
        if (size <= 1) return 0;
        int period = size * 2;
        int m = Math.floorMod(coord, period);
        return m < size ? m : (period - 1 - m);
    }

    private static int findDominantOpaqueRgb(NativeImage img) {
        long rSum = 0, gSum = 0, bSum = 0, count = 0;
        int w = img.getWidth();
        int h = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = img.getPixel(x, y);
                if (((p >>> 24) & 0xFF) > 200) {
                    rSum += (p >>> 16) & 0xFF;
                    gSum += (p >>> 8) & 0xFF;
                    bSum += p & 0xFF;
                    count++;
                }
            }
        }
        if (count == 0) return 0x3A86C8;
        int r = (int) (rSum / count);
        int g = (int) (gSum / count);
        int b = (int) (bSum / count);
        return (r << 16) | (g << 8) | b;
    }

    private static boolean isMostlyUniformFallback(int[][] grid, int fallbackRgb) {
        int same = 0, total = 0;
        for (int[] row : grid) {
            for (int c : row) {
                total++;
                if (c == fallbackRgb) same++;
            }
        }
        return total > 0 && same > (total * 3) / 4;
    }

    private static float computeAverageMobLuminance(NativeImage mobImg) {
        if (mobImg == null) return 128.0F;
        double sum = 0.0;
        long count = 0;
        int w = mobImg.getWidth();
        int h = mobImg.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = mobImg.getPixel(x, y);
                if (((p >>> 24) & 0xFF) >= 32) {
                    int r = (p >>> 16) & 0xFF;
                    int g = (p >>> 8) & 0xFF;
                    int b = p & 0xFF;
                    sum += 0.299 * r + 0.587 * g + 0.114 * b;
                    count++;
                }
            }
        }
        return count > 0 ? (float) (sum / count) : 128.0F;
    }

    private static int scaleRgb(int rgb, float factor) {
        int r = Mth.clamp(Math.round(((rgb >>> 16) & 0xFF) * factor), 0, 255);
        int g = Mth.clamp(Math.round(((rgb >>> 8) & 0xFF) * factor), 0, 255);
        int b = Mth.clamp(Math.round((rgb & 0xFF) * factor), 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    private static boolean isPlayerUvHumanoid(EntityType<?> type) {
        return type == EntityTypes.PLAYER
                || type == EntityTypes.ZOMBIE
                || type == EntityTypes.HUSK
                || type == EntityTypes.DROWNED
                || type == EntityTypes.GIANT
                || type == EntityTypes.PIGLIN
                || type == EntityTypes.PIGLIN_BRUTE
                || type == EntityTypes.ZOMBIFIED_PIGLIN
                || type == EntityTypes.ARMOR_STAND;
    }

    private static boolean usesAlphaCutout(EntityType<?> type) {
        return type == EntityTypes.ENDER_DRAGON
                || type == EntityTypes.BEE
                || type == EntityTypes.PHANTOM
                || type == EntityTypes.ALLAY
                || type == EntityTypes.VEX
                || type == EntityTypes.BAT
                || type == EntityTypes.PARROT
                || type == EntityTypes.AXOLOTL
                || type == EntityTypes.BLAZE
                || type == EntityTypes.BREEZE
                || type == EntityTypes.COD
                || type == EntityTypes.SALMON
                || type == EntityTypes.TROPICAL_FISH
                || type == EntityTypes.PUFFERFISH
                || type == EntityTypes.TADPOLE;
    }

    private static NativeImage loadResourceImage(Minecraft mc, Identifier texId) {
        if (mc == null || texId == null) return null;
        try {
            Optional<Resource> res = mc.getResourceManager().getResource(texId);
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    return NativeImage.read(in);
                }
            }
            String path = texId.getPath();
            if (!path.startsWith("textures/") || !path.endsWith(".png")) {
                String norm = path.startsWith("textures/") ? path : ("textures/" + path);
                if (!norm.endsWith(".png")) norm = norm + ".png";
                Identifier normId = Identifier.fromNamespaceAndPath(texId.getNamespace(), norm);
                Optional<Resource> res2 = mc.getResourceManager().getResource(normId);
                if (res2.isPresent()) {
                    try (InputStream in = res2.get().open()) {
                        return NativeImage.read(in);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
