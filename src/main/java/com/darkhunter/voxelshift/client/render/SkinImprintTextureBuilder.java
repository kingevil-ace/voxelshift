package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.mixin.ModelPartAccessor;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import org.joml.Vector3fc;

import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class SkinImprintTextureBuilder {
    private static final Map<String, ResourceLocation> WRAPPED_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, DynamicTexture> REGISTERED_TEXTURES = new ConcurrentHashMap<>();
    private static final AtomicInteger TEX_SEQ = new AtomicInteger(1);

    private enum RegionKind {
        SKIP, HEAD, HAIR, TORSO, ARM, LEG
    }

    private static java.lang.reflect.Field CUBE_POLYS_FIELD;
    private static java.lang.reflect.Field POLY_VERTS_FIELD;
    private static java.lang.reflect.Field POLY_NORM_FIELD;
    private static java.lang.reflect.Field VERT_U_FIELD;
    private static java.lang.reflect.Field VERT_V_FIELD;
    private static boolean POLY_REFLECT_INIT = false;

    private static void initPolyReflect() {
        if (POLY_REFLECT_INIT) return;
        POLY_REFLECT_INIT = true;
        try {
            for (var f : ModelPart.Cube.class.getDeclaredFields()) {
                if (f.getType().isArray()) {
                    f.setAccessible(true);
                    CUBE_POLYS_FIELD = f;
                    Class<?> polyCls = f.getType().getComponentType();
                    for (var pf : polyCls.getDeclaredFields()) {
                        pf.setAccessible(true);
                        if (pf.getType().isArray()) {
                            POLY_VERTS_FIELD = pf;
                            Class<?> vCls = pf.getType().getComponentType();
                            int floatIdx = 0;
                            for (var vf : vCls.getDeclaredFields()) {
                                if (vf.getType() == float.class) {
                                    vf.setAccessible(true);
                                    if (floatIdx == 0) VERT_U_FIELD = vf;
                                    else if (floatIdx == 1) VERT_V_FIELD = vf;
                                    floatIdx++;
                                }
                            }
                        } else if (org.joml.Vector3fc.class.isAssignableFrom(pf.getType()) || org.joml.Vector3f.class.isAssignableFrom(pf.getType())) {
                            POLY_NORM_FIELD = pf;
                        }
                    }
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private SkinImprintTextureBuilder() {}

    public static void clearCache() {
        var toRelease = new java.util.ArrayList<>(REGISTERED_TEXTURES.keySet());
        REGISTERED_TEXTURES.clear();
        WRAPPED_CACHE.clear();
        if (toRelease.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            Runnable releaseTask = () -> {
                for (ResourceLocation id : toRelease) {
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

    public static ResourceLocation getOrBuildWrappedTexture(
            ResourceLocation playerSkinTex,
            ResourceLocation mobBaseTex,
            EntityType<?> mobType
    ) {
        return getOrBuildWrappedTexture(playerSkinTex, mobBaseTex, mobType, null);
    }

    public static ResourceLocation getOrBuildWrappedTexture(
            ResourceLocation playerSkinTex,
            ResourceLocation mobBaseTex,
            EntityType<?> mobType,
            EntityModel<?> model
    ) {
        if (playerSkinTex == null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getTextureManager() == null) return playerSkinTex;

        String mobKey = mobBaseTex != null
                ? mobBaseTex.toString()
                : (mobType != null ? BuiltInRegistries.ENTITY_TYPE.getKey(mobType).toString() : "generic");
        String modelTag = model != null ? model.getClass().getSimpleName() : "nomodel";
        String cacheKey = playerSkinTex + "|" + mobKey + "|" + modelTag;
        ResourceLocation cached = WRAPPED_CACHE.get(cacheKey);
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
            NativeImage wrapped = buildWrappedImage(skinLoaded.image(), mobImg, mobType, model);
            ResourceLocation dynId = VoxelShiftMod.id("skin_imprint/" + TEX_SEQ.getAndIncrement());
            DynamicTexture dynTex = new DynamicTexture(wrapped);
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

    public static int[] inspectWrappedCoverage(ResourceLocation playerSkinTex, ResourceLocation mobBaseTex, EntityType<?> mobType) {
        ResourceLocation id = getOrBuildWrappedTexture(playerSkinTex, mobBaseTex, mobType, null);
        DynamicTexture dyn = id != null ? REGISTERED_TEXTURES.get(id) : null;
        if (dyn == null || dyn.getPixels() == null) {
            return new int[]{0, 0, 0, 0, -1};
        }
        NativeImage img = dyn.getPixels();
        int w = img.getWidth();
        int h = img.getHeight();
        Minecraft mc = Minecraft.getInstance();
        NativeImage mobImg = (mc != null && mobBaseTex != null) ? loadResourceImage(mc, mobBaseTex) : null;
        int expectedOpaque = 0;
        int coveredOpaque = 0;
        int emptyGaps = 0;
        try {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int p = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(x, y));
                    int a = (p >>> 24) & 0xFF;
                    if (mobImg != null && x < mobImg.getWidth() && y < mobImg.getHeight()) {
                        int ma = (VoxelCubeBatchRenderer.abgrToArgb(mobImg.getPixelRGBA(x, y)) >>> 24) & 0xFF;
                        if (ma >= 240) {
                            expectedOpaque++;
                            if (a >= 240) coveredOpaque++;
                            else emptyGaps++;
                        } else if (ma < 16 && a >= 16) {
                            emptyGaps++;
                        }
                    } else {
                        expectedOpaque++;
                        if (a >= 240) coveredOpaque++;
                        else if (!usesAlphaCutout(mobType)) emptyGaps++;
                    }
                }
            }
        } finally {
            if (mobImg != null) mobImg.close();
        }
        return new int[]{w, h, expectedOpaque, coveredOpaque, emptyGaps};
    }

    private static NativeImage buildWrappedImage(
            NativeImage skinImg,
            NativeImage mobImg,
            EntityType<?> mobType,
            EntityModel<?> model
    ) {
        int outW = mobImg != null ? Mth.clamp(mobImg.getWidth(), 16, 512) : 64;
        int outH = mobImg != null ? Mth.clamp(mobImg.getHeight(), 16, 512) : 64;

        int fallbackRgb = findDominantOpaqueRgb(skinImg);
        int[][] faceFront  = extractSwatch(skinImg, 8, 8, 40, 8, 8, 8, fallbackRgb);
        int[][] headTop    = extractSwatch(skinImg, 8, 0, 40, 0, 8, 8, fallbackRgb);
        int[][] headBottom = extractSwatch(skinImg, 16, 0, 48, 0, 8, 8, fallbackRgb);
        int[][] headBack   = extractSwatch(skinImg, 24, 8, 56, 8, 8, 8, fallbackRgb);
        int[][] headRight  = extractSwatch(skinImg, 0, 8, 32, 8, 8, 8, fallbackRgb);
        int[][] headLeft   = extractSwatch(skinImg, 16, 8, 48, 8, 8, 8, fallbackRgb);
        int[][] torsoFront = extractSwatch(skinImg, 20, 20, 20, 36, 8, 12, fallbackRgb);
        int[][] torsoBack  = extractSwatch(skinImg, 32, 20, 32, 36, 8, 12, fallbackRgb);
        int[][] armSwatch  = extractSwatch(skinImg, 44, 20, 44, 36, 4, 12, fallbackRgb);
        int[][] legSwatch  = extractSwatch(skinImg, 4, 20, 4, 36, 4, 12, fallbackRgb);

        if (isMostlyUniformFallback(headTop, fallbackRgb)) {
            headTop = headBack;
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
                                ? sampleScaled(headTop, x, y, 64, 16)
                                : (y < 48 ? sampleScaled(torsoFront, x, y - 16, 64, 32) : sampleScaled(legSwatch, x, y - 48, 64, 16));
                        finalArgb = 0xFF000000 | (fill & 0x00FFFFFF);
                    }
                    out.setPixelRGBA(x, y, VoxelCubeBatchRenderer.argbToAbgr(finalArgb));
                }
            }
            return out;
        }

        int[][] rgbCanvas = new int[outH][outW];
        boolean[][] isFaceMask = new boolean[outH][outW];

        int bodyTone = averageSwatchRgb(torsoFront, fallbackRgb);
        int hairTone = averageSwatchRgb(headTop, fallbackRgb);
        for (int y = 0; y < outH; y++) {
            float v = (y + 0.5F) / outH;
            for (int x = 0; x < outW; x++) {
                rgbCanvas[y][x] = (v < 0.28F) ? hairTone : bodyTone;
            }
        }

        boolean paintedFromModel = false;
        if (model != null) {
            try {
                ModelPart root = new ModelPart(List.of(), ChimeraPartRenderer.extractModelParts(model));
                if (root != null) {
                    paintedFromModel = paintModelPartRecursive(
                            "root", root, RegionKind.TORSO, mobType,
                            outW, outH, rgbCanvas, isFaceMask,
                            faceFront, headTop, headBottom, headBack, headRight, headLeft,
                            torsoFront, torsoBack, armSwatch, legSwatch
                    );
                }
            } catch (Throwable ignored) {
            }
        }

        if (!paintedFromModel) {
            int fx0 = Math.round(outW * 0.125F);
            int fy0 = Math.round(outH * 0.125F);
            int fx1 = Math.max(fx0 + 4, Math.round(outW * 0.25F));
            int fy1 = Math.max(fy0 + 4, Math.round(outH * 0.25F));
            blitScaledSwatch(rgbCanvas, isFaceMask, outW, outH, fx0, fy0, fx1, fy1, faceFront, true);
            blitScaledSwatch(rgbCanvas, null, outW, outH, 0, Math.round(outH * 0.30F), outW, Math.round(outH * 0.72F), torsoFront, false);
            blitScaledSwatch(rgbCanvas, null, outW, outH, 0, Math.round(outH * 0.72F), outW, outH, legSwatch, false);
        }

        float avgMobLum = computeAverageMobLuminance(mobImg);
        boolean skeletal = isSkeletalMob(mobType);

        for (int y = 0; y < outH; y++) {
            for (int x = 0; x < outW; x++) {
                int skinRgb = rgbCanvas[y][x];
                int outAlpha = 0xFF;
                if (mobImg != null) {
                    int mp = VoxelCubeBatchRenderer.abgrToArgb(mobImg.getPixelRGBA(x, y));
                    int ma = (mp >>> 24) & 0xFF;
                    if (ma < 16) {
                        outAlpha = 0x00;
                    } else {
                        outAlpha = ma;
                        int mr = (mp >>> 16) & 0xFF;
                        int mg = (mp >>> 8) & 0xFF;
                        int mb = mp & 0xFF;
                        float mobLum = 0.299F * mr + 0.587F * mg + 0.114F * mb;
                        float rel = Mth.clamp(mobLum / Math.max(24.0F, avgMobLum), 0.75F, 1.25F);
                        float blend = isFaceMask[y][x] ? 0.12F : 0.26F;
                        float shade = Mth.lerp(blend, 1.0F, rel);
                        skinRgb = scaleRgb(skinRgb, shade);
                        if (skeletal && !isFaceMask[y][x]) {
                            int mobRgb = (mr << 16) | (mg << 8) | mb;
                            skinRgb = VoxelPoint.lerpArgb(0xFF000000 | mobRgb, 0xFF000000 | skinRgb, 0.28F) & 0x00FFFFFF;
                        }
                    }
                }
                out.setPixelRGBA(x, y, VoxelCubeBatchRenderer.argbToAbgr((outAlpha << 24)) | (skinRgb & 0x00FFFFFF));
            }
        }
        return out;
    }

    private static boolean isSkeletalMob(EntityType<?> type) {
        return type == EntityType.SKELETON_HORSE
                || type == EntityType.SKELETON
                || type == EntityType.WITHER_SKELETON
                || type == EntityType.STRAY
                || type == EntityType.BOGGED
               ;
    }

    private static boolean paintModelPartRecursive(
            String partName,
            ModelPart part,
            RegionKind inherited,
            EntityType<?> mobType,
            int outW,
            int outH,
            int[][] rgbCanvas,
            boolean[][] isFaceMask,
            int[][] faceFront,
            int[][] headTop,
            int[][] headBottom,
            int[][] headBack,
            int[][] headRight,
            int[][] headLeft,
            int[][] torsoFront,
            int[][] torsoBack,
            int[][] armSwatch,
            int[][] legSwatch
    ) {
        if (part == null) return false;
        RegionKind kind = classifyPart(partName, inherited, mobType);
        boolean paintedAny = false;

        ModelPartAccessor acc = (ModelPartAccessor) (Object) part;
        if (kind != RegionKind.SKIP) {
            List<ModelPart.Cube> cubes = acc.voxelshift$getCubes();
            if (cubes != null) {
                for (ModelPart.Cube cube : cubes) {
                    initPolyReflect();
                    Object[] polys = null;
                    try {
                        if (cube != null && CUBE_POLYS_FIELD != null) {
                            polys = (Object[]) CUBE_POLYS_FIELD.get(cube);
                        }
                    } catch (Throwable ignored) {
                    }
                    if (polys == null || POLY_VERTS_FIELD == null || VERT_U_FIELD == null || VERT_V_FIELD == null) continue;
                    for (Object poly : polys) {
                        Object[] verts = null;
                        Vector3fc n = null;
                        try {
                            if (poly != null) {
                                verts = (Object[]) POLY_VERTS_FIELD.get(poly);
                                if (POLY_NORM_FIELD != null) n = (Vector3fc) POLY_NORM_FIELD.get(poly);
                            }
                        } catch (Throwable ignored) {
                        }
                        if (verts == null || verts.length < 3) continue;
                        float minU = Float.MAX_VALUE, maxU = -Float.MAX_VALUE;
                        float minV = Float.MAX_VALUE, maxV = -Float.MAX_VALUE;
                        for (Object v : verts) {
                            try {
                                float vu = VERT_U_FIELD.getFloat(v);
                                float vv = VERT_V_FIELD.getFloat(v);
                                if (vu < minU) minU = vu;
                                if (vu > maxU) maxU = vu;
                                if (vv < minV) minV = vv;
                                if (vv > maxV) maxV = vv;
                            } catch (Throwable ignored) {
                            }
                        }
                        int px0 = Mth.clamp((int) Math.floor(minU * outW), 0, outW);
                        int px1 = Mth.clamp((int) Math.ceil(maxU * outW), 0, outW);
                        int py0 = Mth.clamp((int) Math.floor(minV * outH), 0, outH);
                        int py1 = Mth.clamp((int) Math.ceil(maxV * outH), 0, outH);
                        if (px1 <= px0 || py1 <= py0) continue;
                        float nx = n != null ? n.x() : 0.0F;
                        float ny = n != null ? n.y() : 0.0F;
                        float nz = n != null ? n.z() : -1.0F;

                        int[][] swatch;
                        boolean markFace = false;
                        if (kind == RegionKind.HEAD) {
                            if (nz < -0.5F) {
                                swatch = faceFront;
                                markFace = true;
                            } else if (nz > 0.5F) {
                                swatch = headBack;
                            } else if (ny < -0.5F) {
                                swatch = headTop;
                            } else if (ny > 0.5F) {
                                swatch = headBottom;
                            } else if (nx < -0.5F) {
                                swatch = headRight;
                            } else {
                                swatch = headLeft;
                            }
                        } else if (kind == RegionKind.HAIR) {
                            swatch = (nz > 0.5F) ? headBack : headTop;
                        } else if (kind == RegionKind.ARM) {
                            swatch = armSwatch;
                        } else if (kind == RegionKind.LEG) {
                            swatch = legSwatch;
                        } else {
                            swatch = (nz > 0.5F) ? torsoBack : torsoFront;
                        }

                        blitScaledSwatch(rgbCanvas, isFaceMask, outW, outH, px0, py0, px1, py1, swatch, markFace);
                        paintedAny = true;
                    }
                }
            }
        }

        Map<String, ModelPart> children = acc.voxelshift$getChildren();
        if (children != null) {
            for (Map.Entry<String, ModelPart> entry : children.entrySet()) {
                if (paintModelPartRecursive(
                        entry.getKey(), entry.getValue(),
                        kind == RegionKind.SKIP ? RegionKind.SKIP : kind, mobType,
                        outW, outH, rgbCanvas, isFaceMask,
                        faceFront, headTop, headBottom, headBack, headRight, headLeft,
                        torsoFront, torsoBack, armSwatch, legSwatch)) {
                    paintedAny = true;
                }
            }
        }
        return paintedAny;
    }

    private static RegionKind classifyPart(String rawName, RegionKind inherited, EntityType<?> mobType) {
        if (rawName == null || rawName.isEmpty() || "root".equals(rawName)) return inherited;
        String k = rawName.toLowerCase(Locale.ROOT);
        if (k.contains("hat_rim") || k.contains("brim")) {
            return RegionKind.SKIP;
        }
        if ((mobType == EntityType.VILLAGER || mobType == EntityType.ZOMBIE_VILLAGER
                || mobType == EntityType.WANDERING_TRADER || mobType == EntityType.WITCH)
                && (k.equals("hat") || k.equals("headwear"))) {
            return RegionKind.SKIP;
        }
        if (k.contains("saddle") || k.contains("bridle") || k.contains("rein") || k.contains("harness")) {
            return RegionKind.SKIP;
        }
        if (k.contains("mane") || k.contains("ear") || k.contains("horn") || k.contains("crest")
                || k.contains("hair") || k.contains("comb") || k.contains("antler") || k.contains("tendril")) {
            return RegionKind.HAIR;
        }
        if (k.equals("head") || k.contains("head") || k.contains("skull") || k.contains("face")
                || k.contains("snout") || k.contains("muzzle") || k.contains("nose") || k.contains("jaw")
                || k.contains("beak") || k.contains("mouth") || k.contains("bill")) {
            return RegionKind.HEAD;
        }
        if (k.contains("arm") || k.contains("wing") || k.contains("fin") || k.contains("flipper")
                || k.contains("hand") || k.contains("sleeve")) {
            return RegionKind.ARM;
        }
        if (k.contains("leg") || k.contains("foot") || k.contains("hoof") || k.contains("thigh")
                || k.contains("calf") || k.contains("paw") || k.contains("tail") || k.contains("tentacle")) {
            return RegionKind.LEG;
        }
        if (k.contains("body") || k.contains("torso") || k.contains("chest") || k.contains("neck")
                || k.contains("abdomen") || k.contains("shell") || k.contains("ribcage") || k.contains("jacket")) {
            return RegionKind.TORSO;
        }
        return inherited;
    }

    private static void blitScaledSwatch(
            int[][] rgbCanvas,
            boolean[][] isFaceMask,
            int outW,
            int outH,
            int x0,
            int y0,
            int x1,
            int y1,
            int[][] swatch,
            boolean markFace
    ) {
        int dw = x1 - x0;
        int dh = y1 - y0;
        if (dw <= 0 || dh <= 0) return;
        int sh = swatch.length;
        int sw = swatch[0].length;
        for (int y = y0; y < y1; y++) {
            if (y < 0 || y >= outH) continue;
            int sy = Mth.clamp(((y - y0) * sh) / dh, 0, sh - 1);
            for (int x = x0; x < x1; x++) {
                if (x < 0 || x >= outW) continue;
                int sx = Mth.clamp(((x - x0) * sw) / dw, 0, sw - 1);
                if (!markFace && isFaceMask != null && isFaceMask[y][x]) continue;
                rgbCanvas[y][x] = swatch[sy][sx];
                if (markFace && isFaceMask != null) {
                    isFaceMask[y][x] = true;
                }
            }
        }
    }

    private static int sampleScaled(int[][] tile, int x, int y, int dstW, int dstH) {
        int sh = tile.length;
        int sw = tile[0].length;
        int sx = Mth.clamp((x * sw) / Math.max(1, dstW), 0, sw - 1);
        int sy = Mth.clamp((y * sh) / Math.max(1, dstH), 0, sh - 1);
        return tile[sy][sx];
    }

    private static int averageSwatchRgb(int[][] tile, int fallback) {
        long r = 0, g = 0, b = 0, c = 0;
        for (int[] row : tile) {
            for (int p : row) {
                r += (p >>> 16) & 0xFF;
                g += (p >>> 8) & 0xFF;
                b += p & 0xFF;
                c++;
            }
        }
        if (c == 0) return fallback;
        return ((int) (r / c) << 16) | ((int) (g / c) << 8) | (int) (b / c);
    }

    private static int sampleCompositeHumanoidPixel(NativeImage skinImg, int u, int v, int sx, int sy) {
        int w = skinImg.getWidth();
        int h = skinImg.getHeight();
        int px = Math.floorMod(u * sx + sx / 2, Math.max(1, w));
        int py = Math.floorMod(v * sy + sy / 2, Math.max(1, h));
        int base = VoxelCubeBatchRenderer.abgrToArgb(skinImg.getPixelRGBA(px, py));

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
            int over = VoxelCubeBatchRenderer.abgrToArgb(skinImg.getPixelRGBA(opx, opy));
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
                int base = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(bu, bv));
                int rgb = (((base >>> 24) & 0xFF) > 32) ? (base & 0x00FFFFFF) : fallbackRgb;

                if (ih >= 64 && ou0 >= 0 && ov0 >= 0) {
                    int ou = (ou0 + x) * sx + sx / 2;
                    int ov = (ov0 + y) * sy + sy / 2;
                    if (ou >= 0 && ou < iw && ov >= 0 && ov < ih) {
                        int over = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(ou, ov));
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

    private static int findDominantOpaqueRgb(NativeImage img) {
        long rSum = 0, gSum = 0, bSum = 0, count = 0;
        int w = img.getWidth();
        int h = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int p = VoxelCubeBatchRenderer.abgrToArgb(img.getPixelRGBA(x, y));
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
                int p = VoxelCubeBatchRenderer.abgrToArgb(mobImg.getPixelRGBA(x, y));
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
        return type == EntityType.PLAYER
                || type == EntityType.ZOMBIE
                || type == EntityType.HUSK
                || type == EntityType.DROWNED
                || type == EntityType.GIANT
                || type == EntityType.PIGLIN
                || type == EntityType.PIGLIN_BRUTE
                || type == EntityType.ZOMBIFIED_PIGLIN
                || type == EntityType.ARMOR_STAND;
    }

    private static boolean usesAlphaCutout(EntityType<?> type) {
        return type == EntityType.ENDER_DRAGON
                || type == EntityType.VILLAGER
                || type == EntityType.ZOMBIE_VILLAGER
                || type == EntityType.WANDERING_TRADER
                || type == EntityType.WITCH
                || type == EntityType.EVOKER
                || type == EntityType.VINDICATOR
                || type == EntityType.PILLAGER
                || type == EntityType.ILLUSIONER
                || type == EntityType.BEE
                || type == EntityType.PHANTOM
                || type == EntityType.ALLAY
                || type == EntityType.VEX
                || type == EntityType.BAT
                || type == EntityType.PARROT
                || type == EntityType.AXOLOTL
                || type == EntityType.BLAZE
                || type == EntityType.BREEZE
                || type == EntityType.COD
                || type == EntityType.SALMON
                || type == EntityType.TROPICAL_FISH
                || type == EntityType.PUFFERFISH
                || type == EntityType.TADPOLE;
    }

    private static NativeImage loadResourceImage(Minecraft mc, ResourceLocation texId) {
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
                ResourceLocation normId = ResourceLocation.fromNamespaceAndPath(texId.getNamespace(), norm);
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
