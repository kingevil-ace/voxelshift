package com.darkhunter.voxelshift.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.LivingEntity;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SkinVoxelSampler {

    public static final int TARGET_VOXEL_COUNT = 1280;
    public static final int[] NO_ARMOR = new int[]{0, 0, 0, 0};

    private static final Map<String, List<VoxelPoint>> SKIN_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<VoxelPoint>> SKIN_CUBE_CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        SKIN_CACHE.clear();
        SKIN_CUBE_CACHE.clear();
    }

    public static int[] extractArmorPalette(LivingEntity entity) {
        return NO_ARMOR;
    }

    public static List<VoxelPoint> getPlayerVoxels(ResourceLocation skinTexture, boolean slim) {
        return getPlayerVoxels(skinTexture, slim, NO_ARMOR);
    }

    public static List<VoxelPoint> getPlayerVoxels(ResourceLocation skinTexture, boolean slim, int[] ignoredArmor) {
        String key = (skinTexture == null ? "default" : skinTexture.toString()) + (slim ? "_slim" : "_wide");
        List<VoxelPoint> cached = SKIN_CACHE.get(key);
        if (cached != null) return cached;

        LoadedImage loaded = loadSkinImage(skinTexture);
        List<VoxelPoint> pts = buildHumanoidVoxels(loaded.image, slim);
        boolean hasRealSkin = loaded.image != null;
        if (loaded.owns && loaded.image != null) {
            loaded.image.close();
        }

        if (hasRealSkin) {
            if (SKIN_CACHE.size() > 64) SKIN_CACHE.clear();
            SKIN_CACHE.put(key, pts);
        }
        return pts;
    }

    public static List<VoxelPoint> getSkinCubeVoxels(ResourceLocation skinTexture, boolean slim) {
        return getSkinCubeVoxels(skinTexture, slim, NO_ARMOR);
    }

    public static List<VoxelPoint> getSkinCubeVoxels(ResourceLocation skinTexture, boolean slim, int[] ignoredArmor) {
        String key = (skinTexture == null ? "default" : skinTexture.toString()) + (slim ? "_slim" : "_wide");
        List<VoxelPoint> cached = SKIN_CUBE_CACHE.get(key);
        if (cached != null) return cached;

        List<VoxelPoint> skinVoxels = getPlayerVoxels(skinTexture, slim);
        List<VoxelPoint> cube = buildSkinCubeFromHumanoid(skinVoxels);
        if (SKIN_CACHE.containsKey(key)) {
            if (SKIN_CUBE_CACHE.size() > 64) SKIN_CUBE_CACHE.clear();
            SKIN_CUBE_CACHE.put(key, cube);
        }
        return cube;
    }

    public static boolean canReadRealSkinPixels(ResourceLocation skinTexture) {
        LoadedImage loaded = loadSkinImage(skinTexture);
        boolean ok = loaded.image != null;
        if (loaded.owns && loaded.image != null) {
            loaded.image.close();
        }
        return ok;
    }

    public record LoadedImage(NativeImage image, boolean owns) {}

    public static LoadedImage loadSkinImage(ResourceLocation skinTexture) {
        if (skinTexture == null) return new LoadedImage(null, false);
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) return new LoadedImage(null, false);

            try {
                AbstractTexture tex = mc.getTextureManager().getTexture(skinTexture);
                if (tex instanceof DynamicTexture dyn && dyn.getPixels() != null) {
                    return new LoadedImage(dyn.getPixels(), false);
                }

                if (tex != null) {
                    NativeImage reflected = tryExtractNativeImageField(tex);
                    if (reflected != null) {
                        return new LoadedImage(reflected, false);
                    }
                }
            } catch (Throwable ignored) {
            }

            LoadedImage fromRes = readFromResources(mc, skinTexture);
            if (fromRes != null) return fromRes;

            String path = skinTexture.getPath();
            if (!path.startsWith("textures/") || !path.endsWith(".png")) {
                String norm = (path.startsWith("textures/") ? path : ("textures/" + path));
                if (!norm.endsWith(".png")) norm = norm + ".png";
                ResourceLocation normId = ResourceLocation.fromNamespaceAndPath(skinTexture.getNamespace(), norm);
                LoadedImage fromNorm = readFromResources(mc, normId);
                if (fromNorm != null) return fromNorm;
            }

            if (path.startsWith("skins/")) {
                String hash = path.substring("skins/".length());
                if (hash.endsWith(".png")) hash = hash.substring(0, hash.length() - 4);
                if (hash.length() >= 3) {
                    String prefix = hash.substring(0, 2);
                    Path gameDir = mc.gameDirectory.toPath();
                    Path[] candidates = new Path[]{
                            gameDir.resolve("assets").resolve("skins").resolve(prefix).resolve(hash),
                            gameDir.getParent() != null
                                    ? gameDir.getParent().resolve("assets").resolve("skins").resolve(prefix).resolve(hash)
                                    : null
                    };
                    for (Path cand : candidates) {
                        if (cand != null && Files.isRegularFile(cand)) {
                            try (InputStream in = Files.newInputStream(cand)) {
                                return new LoadedImage(NativeImage.read(in), true);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return new LoadedImage(null, false);
    }

    private static LoadedImage readFromResources(Minecraft mc, ResourceLocation id) {
        try {
            Optional<Resource> res = mc.getResourceManager().getResource(id);
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    return new LoadedImage(NativeImage.read(in), true);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static NativeImage tryExtractNativeImageField(Object obj) {
        Class<?> cls = obj.getClass();
        while (cls != null && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                if (NativeImage.class.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        Object val = f.get(obj);
                        if (val instanceof NativeImage ni) return ni;
                    } catch (Throwable ignored) {
                    }
                }
            }
            cls = cls.getSuperclass();
        }
        return null;
    }

    private static List<VoxelPoint> buildHumanoidVoxels(NativeImage img, boolean slim) {
        List<VoxelPoint> pts = new ArrayList<>(TARGET_VOXEL_COUNT + 160);
        float armW = slim ? 0.1875F : 0.25F;
        int armUvW = slim ? 3 : 4;

        sampleMcSkinBox(pts, img, VoxelPoint.PART_HEAD,
                -0.25F, 1.38F, -0.25F, 0.25F, 1.88F, 0.25F,
                8, 8, 8, 8, 8, 8, 6,
                0, 0, 8, 8, 8, 32, 0, 0.0625F);

        sampleMcSkinBox(pts, img, VoxelPoint.PART_TORSO,
                -0.25F, 0.72F, -0.125F, 0.25F, 1.38F, 0.125F,
                8, 12, 8, 12, 4, 12, 6,
                16, 16, 8, 12, 4, 16, 32, 0.060F);

        sampleMcSkinBox(pts, img, VoxelPoint.PART_RIGHT_ARM,
                -0.25F - armW, 0.72F, -0.125F, -0.25F, 1.38F, 0.125F,
                armUvW, 10, armUvW, 10, 4, 10, 3,
                40, 16, armUvW, 12, 4, 40, 32, 0.058F);

        sampleMcSkinBox(pts, img, VoxelPoint.PART_LEFT_ARM,
                0.25F, 0.72F, -0.125F, 0.25F + armW, 1.38F, 0.125F,
                armUvW, 10, armUvW, 10, 4, 10, 3,
                32, 48, armUvW, 12, 4, 48, 48, 0.058F);

        sampleMcSkinBox(pts, img, VoxelPoint.PART_RIGHT_LEG,
                -0.25F, 0.00F, -0.125F, 0.00F, 0.72F, 0.125F,
                4, 10, 4, 10, 4, 10, 3,
                0, 16, 4, 12, 4, 0, 32, 0.060F);

        sampleMcSkinBox(pts, img, VoxelPoint.PART_LEFT_LEG,
                0.00F, 0.00F, -0.125F, 0.25F, 0.72F, 0.125F,
                4, 10, 4, 10, 4, 10, 3,
                16, 48, 4, 12, 4, 0, 48, 0.060F);

        pts = normalizeCount(pts, TARGET_VOXEL_COUNT);

        pts.sort((a, b) -> Float.compare(a.y, b.y));
        return pts;
    }

    private static void sampleMcSkinBox(
            List<VoxelPoint> out, NativeImage img, int partId,
            float x0, float y0, float z0, float x1, float y1, float z1,
            int frontNx, int frontNy,
            int backNx, int backNy,
            int sideNz, int sideNy,
            int capNx,
            int u0, int v0, int w, int h, int d,
            int ovU0, int ovV0,
            float voxelSize
    ) {

        for (int ix = 0; ix < frontNx; ix++) {
            float fx = (ix + 0.5F) / frontNx;
            float px = x0 + (x1 - x0) * fx;
            int uOff = d + clampIdx(fx, w);
            for (int iy = 0; iy < frontNy; iy++) {
                float fy = (iy + 0.5F) / frontNy;
                float py = y0 + (y1 - y0) * fy;
                int vOff = d + clampIdx(1.0F - fy, h);
                int col = sampleSkinPixel(img, u0 + uOff, v0 + vOff, ovU0 + uOff, ovV0 + vOff, py);
                out.add(makePoint(px, py, z1, col, voxelSize, partId));
            }
        }

        for (int ix = 0; ix < backNx; ix++) {
            float fx = (ix + 0.5F) / backNx;
            float px = x0 + (x1 - x0) * fx;
            int uOff = 2 * d + w + clampIdx(1.0F - fx, w);
            for (int iy = 0; iy < backNy; iy++) {
                float fy = (iy + 0.5F) / backNy;
                float py = y0 + (y1 - y0) * fy;
                int vOff = d + clampIdx(1.0F - fy, h);
                int col = sampleSkinPixel(img, u0 + uOff, v0 + vOff, ovU0 + uOff, ovV0 + vOff, py);
                out.add(makePoint(px, py, z0, col, voxelSize, partId));
            }
        }

        for (int iz = 0; iz < sideNz; iz++) {
            float fz = (iz + 0.5F) / sideNz;
            float pz = z0 + (z1 - z0) * fz;
            int uRight = clampIdx(fz, d);
            int uLeft = d + w + clampIdx(1.0F - fz, d);
            for (int iy = 0; iy < sideNy; iy++) {
                float fy = (iy + 0.5F) / sideNy;
                float py = y0 + (y1 - y0) * fy;
                int vOff = d + clampIdx(1.0F - fy, h);
                int cRight = sampleSkinPixel(img, u0 + uRight, v0 + vOff, ovU0 + uRight, ovV0 + vOff, py);
                int cLeft = sampleSkinPixel(img, u0 + uLeft, v0 + vOff, ovU0 + uLeft, ovV0 + vOff, py);
                out.add(makePoint(x0, py, pz, cRight, voxelSize, partId));
                out.add(makePoint(x1, py, pz, cLeft, voxelSize, partId));
            }
        }

        int topNz = (partId == VoxelPoint.PART_HEAD) ? 8 : 3;
        int topNx = (partId == VoxelPoint.PART_HEAD) ? 8 : capNx;
        for (int ix = 0; ix < topNx; ix++) {
            float fx = (ix + 0.5F) / topNx;
            float px = x0 + (x1 - x0) * fx;
            int uOff = d + clampIdx(fx, w);
            for (int iz = 0; iz < topNz; iz++) {
                float fz = (iz + 0.5F) / topNz;
                float pz = z0 + (z1 - z0) * fz;
                int vOff = clampIdx(fz, d);
                int col = sampleSkinPixel(img, u0 + uOff, v0 + vOff, ovU0 + uOff, ovV0 + vOff, y1);
                out.add(makePoint(px, y1, pz, col, voxelSize, partId));
            }
        }

        int botNz = (partId == VoxelPoint.PART_HEAD) ? 4 : 2;
        for (int ix = 0; ix < capNx; ix++) {
            float fx = (ix + 0.5F) / capNx;
            float px = x0 + (x1 - x0) * fx;
            int uOff = d + w + clampIdx(fx, w);
            for (int iz = 0; iz < botNz; iz++) {
                float fz = (iz + 0.5F) / botNz;
                float pz = z0 + (z1 - z0) * fz;
                int vOff = clampIdx(1.0F - fz, d);
                int col = sampleSkinPixel(img, u0 + uOff, v0 + vOff, ovU0 + uOff, ovV0 + vOff, y0);
                out.add(makePoint(px, y0, pz, col, voxelSize, partId));
            }
        }
    }

    private static int clampIdx(float f, int len) {
        int idx = (int) (f * len);
        return Math.max(0, Math.min(len - 1, idx));
    }

    private static int sampleSkinPixel(NativeImage img, int u, int v, int ou, int ov, float yHeight) {
        if (img != null) {
            int w = img.getWidth();
            int h = img.getHeight();

            int scaleX = Math.max(1, w / 64);
            int scaleY = Math.max(1, h >= 64 ? (h / 64) : (h / 32));
            int su = Math.floorMod(u * scaleX + scaleX / 2, Math.max(1, w));
            int sv = Math.floorMod(v * scaleY + scaleY / 2, Math.max(1, h));
            int sou = ou * scaleX + scaleX / 2;
            int sov = ov * scaleY + scaleY / 2;

            if (h >= 64 && sou >= 0 && sou < w && sov >= 0 && sov < h) {
                int over = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(sou, sov));
                int oa = (over >>> 24) & 0xFF;
                if (oa > 200) {
                    return 0xFF000000 | (over & 0x00FFFFFF);
                } else if (oa > 24) {
                    int base = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(su, sv));
                    int baseOp = 0xFF000000 | (base & 0x00FFFFFF);
                    int overOp = 0xFF000000 | (over & 0x00FFFFFF);
                    return VoxelPoint.lerpArgb(baseOp, overOp, oa / 255.0F);
                }
            }
            int base = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(su, sv));
            if (((base >>> 24) & 0xFF) > 32) {
                return 0xFF000000 | (base & 0x00FFFFFF);
            }
        }

        if (yHeight > 1.62F) return 0xFF3E291A;
        if (yHeight > 1.38F) return 0xFFD9A682;
        if (yHeight > 0.72F) return 0xFF1CB4B8;
        return 0xFF3B438A;
    }

    private static VoxelPoint makePoint(float x, float y, float z, int argb, float size, int partId) {
        float hNorm = Math.max(0.0F, Math.min(1.0F, y / 1.88F));
        float seed = hash01(x * 37.1F + y * 91.7F + z * 53.3F + partId * 7.3F);
        return new VoxelPoint(x, y, z, argb, size, hNorm, seed, partId);
    }

    private static List<VoxelPoint> buildSkinCubeFromHumanoid(List<VoxelPoint> skinVoxels) {
        List<float[]> cubeCoords = generateCubeShellCoords(TARGET_VOXEL_COUNT, -0.46F, 0.04F, -0.46F, 0.46F, 0.96F, 0.46F);
        cubeCoords.sort((a, b) -> Float.compare(a[1], b[1]));

        List<VoxelPoint> out = new ArrayList<>(TARGET_VOXEL_COUNT);
        int n = Math.min(skinVoxels.size(), cubeCoords.size());
        for (int i = 0; i < n; i++) {
            float[] c = cubeCoords.get(i);
            VoxelPoint src = skinVoxels.get(i);
            out.add(new VoxelPoint(c[0], c[1], c[2], src.argb, 0.062F, c[1], src.seed, src.partId));
        }
        return normalizeCount(out, TARGET_VOXEL_COUNT);
    }

    public static List<float[]> generateCubeShellCoords(int targetCount, float x0, float y0, float z0, float x1, float y1, float z1) {
        int grid = Math.max(9, (int) Math.ceil(Math.sqrt(targetCount / 6.0)));
        List<float[]> raw = new ArrayList<>(grid * grid * 6);
        for (int a = 0; a < grid; a++) {
            float fa = (a + 0.5F) / grid;
            for (int b = 0; b < grid; b++) {
                float fb = (b + 0.5F) / grid;
                float px = x0 + (x1 - x0) * fa;
                float py = y0 + (y1 - y0) * fb;
                float pz = z0 + (z1 - z0) * fa;
                float pyZ = z0 + (z1 - z0) * fb;
                raw.add(new float[]{px, py, z0, 2});
                raw.add(new float[]{px, py, z1, 3});
                raw.add(new float[]{x0, py, pz, 4});
                raw.add(new float[]{x1, py, pz, 5});
                raw.add(new float[]{px, y1, pyZ, 1});
                raw.add(new float[]{px, y0, pyZ, 0});
            }
        }
        if (raw.size() == targetCount) return raw;
        List<float[]> res = new ArrayList<>(targetCount);
        for (int i = 0; i < targetCount; i++) {
            int idx = (int) ((long) i * raw.size() / targetCount);
            res.add(raw.get(Math.min(idx, raw.size() - 1)));
        }
        return res;
    }

    public static List<VoxelPoint> normalizeCount(List<VoxelPoint> input, int target) {
        if (input.isEmpty()) {
            List<VoxelPoint> fallback = new ArrayList<>(target);
            for (int i = 0; i < target; i++) {
                fallback.add(new VoxelPoint(0, 0.5F, 0, 0xFFCC8844, 0.078F, 0.5F, (i % 97) / 97.0F));
            }
            return fallback;
        }
        if (input.size() == target) return input;
        List<VoxelPoint> res = new ArrayList<>(target);
        for (int i = 0; i < target; i++) {
            int idx = (int) ((long) i * input.size() / target);
            res.add(input.get(Math.min(idx, input.size() - 1)));
        }
        return res;
    }

    public static float hash01(float v) {
        double s = Math.sin(v * 12.9898) * 43758.5453;
        return (float) (s - Math.floor(s));
    }
}
