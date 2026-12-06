package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.client.mixin.EnderDragonRendererAccessor;
import com.darkhunter.voxelshift.client.mixin.ModelPartAccessor;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

public final class ChimeraPartRenderer {
    private static final Identifier DRAGON_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/enderdragon/dragon.png");
    private static final Identifier WARDEN_BIOLUM_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/warden/warden_bioluminescent_layer.png");
    private static final Identifier SPIDER_EYES_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/spider/spider_eyes.png");
    private static final Identifier ENDERMAN_EYES_TEXTURE =
            Identifier.withDefaultNamespace("textures/entity/enderman/enderman_eyes.png");
    public static final int FULL_BRIGHT_LIGHT = 0x00F000F0;

    public static volatile ChimeraSpec labPreviewOverride = null;
    public static volatile float labPreviewScale = 1.0F;

    public static volatile Identifier activeSkinImprintTexture = null;

    public record ResolvedModel(EntityModel<?> model, Identifier texture, EntityRenderState state) {}
    public record NamedPart(String name, ModelPart part) {}
    public record PartBounds(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        public float centerX() { return (minX + maxX) * 0.5F; }
        public float centerY() { return (minY + maxY) * 0.5F; }
        public float centerZ() { return (minZ + maxZ) * 0.5F; }
        public float sizeX() { return Math.max(0.01F, maxX - minX); }
        public float sizeY() { return Math.max(0.01F, maxY - minY); }
        public float sizeZ() { return Math.max(0.01F, maxZ - minZ); }
        public float maxSpan() { return Math.max(sizeX(), Math.max(sizeY(), sizeZ())); }
        public boolean valid() { return Float.isFinite(minX) && (maxX > minX || maxY > minY || maxZ > minZ); }
    }

    private static final class WorldNode {
        final String name;
        final ModelPart part;
        final Vector3f pivotPx;
        final Matrix4f worldMatrix;

        WorldNode(String name, ModelPart part, Vector3f pivotPx, Matrix4f worldMatrix) {
            this.name = name;
            this.part = part;
            this.pivotPx = pivotPx;
            this.worldMatrix = worldMatrix;
        }
    }

    private static final class RigMetrics {
        boolean hasSeparateBody = false;
        PartBounds torsoBounds = new PartBounds(-4, 6, -4, 4, 18, 4);
        PartBounds upperTorsoBounds = new PartBounds(-4, 6, -4, 4, 12, 4);
        PartBounds fullBounds = new PartBounds(-4, 0, -4, 4, 24, 4);
        Vector3f headPivot = new Vector3f(0, 6, 0);
        boolean hasHeadSocket = false;
        Vector3f leftArmPivot = null;
        Vector3f rightArmPivot = null;
        float hipY = 18.0F;
        boolean hasLegs = false;
        float legSpanX = 8.0F;
    }

    public static boolean isHeadPartName(String k) {
        return k.equals("head") || k.equals("real_head") || k.equals("hat") || k.equals("hat_rim")
                || k.equals("center_head") || k.equals("left_head") || k.equals("right_head")
                || k.equals("jaw") || k.equals("nose") || k.equals("snout") || k.equals("beak")
                || k.equals("mouth") || k.equals("upper_mouth") || k.equals("lower_mouth") || k.equals("inner_mouth")
                || k.equals("neck") || k.startsWith("neck") || k.equals("head_parts")
                || k.contains("tendril") || k.contains("horn") || k.equals("left_ear") || k.equals("right_ear")
                || k.equals("top_gills") || k.equals("left_gills") || k.equals("right_gills")
                || k.equals("eyes") || k.equals("left_eye") || k.equals("right_eye");
    }

    public static boolean isArmPartName(String k) {
        return k.equals("left_arm") || k.equals("right_arm") || k.equals("arms")
                || k.equals("left_sleeve") || k.equals("right_sleeve")
                || k.equals("left_hand") || k.equals("right_hand");
    }

    public static boolean isLegPartName(String k) {
        return k.contains("leg") || k.contains("foot") || k.equals("feet")
                || k.equals("left_pants") || k.equals("right_pants");
    }

    public static boolean isWingPartName(String k) {
        return k.contains("wing") || k.startsWith("part") || k.contains("rod") || k.contains("wind");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static ResolvedModel resolveModelAndTexture(EntityType<?> type, ClientLevel level, UUID ownerUuid) {
        if (type == null || level == null) return null;
        try {
            Entity dummy = MorphEntityRenderHandler.getOrCreateDummy(ownerUuid, type, level);
            if (dummy == null) return null;
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderer renderer = dispatcher.getRenderer(dummy);
            if (renderer == null) return null;

            if (renderer instanceof EnderDragonRenderer edr) {
                EntityModel<?> model = ((EnderDragonRendererAccessor) edr).voxelshift$getDragonModel();
                if (model == null) return null;
                Identifier tex = activeSkinImprintTexture != null
                        ? SkinImprintTextureBuilder.getOrBuildWrappedTexture(activeSkinImprintTexture, DRAGON_TEXTURE, type)
                        : DRAGON_TEXTURE;
                return new ResolvedModel(model, tex != null ? tex : DRAGON_TEXTURE, null);
            }
            if (renderer instanceof LivingEntityRenderer ler) {
                EntityModel model = ler.getModel();
                if (model == null) return null;
                EntityRenderState st = renderer.createRenderState();
                renderer.extractRenderState(dummy, st, 0.0F);
                if (!(st instanceof LivingEntityRenderState lrs)) return null;
                Identifier tex = ler.getTextureLocation(lrs);
                if (tex == null) return null;
                if (activeSkinImprintTexture != null) {
                    Identifier wrapped = SkinImprintTextureBuilder.getOrBuildWrappedTexture(activeSkinImprintTexture, tex, type);
                    if (wrapped != null) tex = wrapped;
                }
                return new ResolvedModel(model, tex, lrs);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void driveDonorAnimation(
            ResolvedModel rm,
            EntityType<?> donorType,
            float ageInTicks,
            float walkPos,
            float walkSpeed,
            float relHeadYaw,
            float headPitch,
            boolean isInWater,
            boolean attacking,
            boolean carrying
    ) {
        if (rm == null || rm.model() == null) return;
        try {
            if (rm.state() instanceof LivingEntityRenderState lrs) {
                lrs.ageInTicks = ageInTicks;
                lrs.walkAnimationPos = walkPos;
                lrs.walkAnimationSpeed = walkSpeed;
                lrs.yRot = Mth.clamp(relHeadYaw, -75.0F, 75.0F);
                lrs.xRot = Mth.clamp(headPitch, -55.0F, 55.0F);
                lrs.isInWater = isInWater;
                if (lrs instanceof IronGolemRenderState ig) {
                    ig.attackTicksRemaining = carrying ? 5 : (attacking ? 7 : 0);
                } else if (lrs instanceof WardenRenderState wrs) {
                    wrs.tendrilAnimation = walkSpeed > 0.05F ? Mth.abs(Mth.sin(ageInTicks * 0.32F)) : 0.12F;
                    wrs.heartAnimation = 0.5F + 0.5F * Mth.sin(ageInTicks * 0.22F);
                }
                ((EntityModel) rm.model()).setupAnim(lrs);
            }
        } catch (Throwable ignored) {
        }
    }

    private static ModelPart snapshotPart(
            ModelPart src,
            Predicate<String> excludeChildName,
            boolean zeroRootPos,
            boolean zeroRootRot
    ) {
        List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) src).voxelshift$getCubes();
        Map<String, ModelPart> origChildren = ((ModelPartAccessor) (Object) src).voxelshift$getChildren();
        Map<String, ModelPart> newChildren = new LinkedHashMap<>();
        if (origChildren != null) {
            for (Map.Entry<String, ModelPart> e : origChildren.entrySet()) {
                String key = e.getKey();
                if (excludeChildName != null && excludeChildName.test(key.toLowerCase(Locale.ROOT))) {
                    continue;
                }
                newChildren.put(key, snapshotPart(e.getValue(), excludeChildName, false, false));
            }
        }
        ModelPart copy = new ModelPart(cubes != null ? cubes : List.of(), newChildren);
        copy.x = zeroRootPos ? 0.0F : src.x;
        copy.y = zeroRootPos ? 0.0F : src.y;
        copy.z = zeroRootPos ? 0.0F : src.z;
        copy.xRot = zeroRootRot ? 0.0F : src.xRot;
        copy.yRot = zeroRootRot ? 0.0F : src.yRot;
        copy.zRot = zeroRootRot ? 0.0F : src.zRot;
        copy.xScale = src.xScale;
        copy.yScale = src.yScale;
        copy.zScale = src.zScale;
        copy.visible = src.visible;
        copy.skipDraw = src.skipDraw;
        return copy;
    }

    public static void collectAllParts(ModelPart root, Map<String, ModelPart> out) {
        if (root == null) return;
        Map<String, ModelPart> children = ((ModelPartAccessor) (Object) root).voxelshift$getChildren();
        if (children == null || children.isEmpty()) return;
        for (Map.Entry<String, ModelPart> e : children.entrySet()) {
            out.putIfAbsent(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
            collectAllParts(e.getValue(), out);
        }
    }

    public static PartBounds computeCubeBounds(ModelPart part) {
        float[] b = emptyBounds();
        accumulateCubesMatrix(part, new Matrix4f(), b, 0, true);
        if (!Float.isFinite(b[0])) return new PartBounds(0, 0, 0, 0, 0, 0);
        return new PartBounds(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    private static float[] emptyBounds() {
        return new float[] {
                Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
        };
    }

    private static void accumulateCubesMatrix(ModelPart part, Matrix4f mat, float[] b, int depth, boolean ignoreRootTransform) {
        if (part == null || !part.visible || depth > 6) return;
        Matrix4f cur = new Matrix4f(mat);
        if (!ignoreRootTransform) {
            applyPartTransformPx(part, cur);
        }
        List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).voxelshift$getCubes();
        if (cubes != null && !part.skipDraw) {
            Vector3f tmp = new Vector3f();
            for (ModelPart.Cube c : cubes) {
                float[] xs = { c.minX, c.maxX };
                float[] ys = { c.minY, c.maxY };
                float[] zs = { c.minZ, c.maxZ };
                for (float cx : xs) {
                    for (float cy : ys) {
                        for (float cz : zs) {
                            tmp.set(cx, cy, cz).mulPosition(cur);
                            if (tmp.x < b[0]) b[0] = tmp.x;
                            if (tmp.y < b[1]) b[1] = tmp.y;
                            if (tmp.z < b[2]) b[2] = tmp.z;
                            if (tmp.x > b[3]) b[3] = tmp.x;
                            if (tmp.y > b[4]) b[4] = tmp.y;
                            if (tmp.z > b[5]) b[5] = tmp.z;
                        }
                    }
                }
            }
        }
        Map<String, ModelPart> children = ((ModelPartAccessor) (Object) part).voxelshift$getChildren();
        if (children != null) {
            for (ModelPart ch : children.values()) {
                accumulateCubesMatrix(ch, cur, b, depth + 1, false);
            }
        }
    }

    private static void applyPartTransformPx(ModelPart p, Matrix4f m) {
        m.translate(p.x, p.y, p.z);
        if (p.zRot != 0.0F) m.rotateZ(p.zRot);
        if (p.yRot != 0.0F) m.rotateY(p.yRot);
        if (p.xRot != 0.0F) m.rotateX(p.xRot);
        if (p.xScale != 1.0F || p.yScale != 1.0F || p.zScale != 1.0F) {
            m.scale(p.xScale, p.yScale, p.zScale);
        }
    }

    private static void collectWorldNodes(ModelPart node, Matrix4f parentMat, List<WorldNode> out, int depth) {
        if (node == null || depth > 7) return;
        Map<String, ModelPart> children = ((ModelPartAccessor) (Object) node).voxelshift$getChildren();
        if (children == null) return;
        for (Map.Entry<String, ModelPart> e : children.entrySet()) {
            String k = e.getKey().toLowerCase(Locale.ROOT);
            ModelPart ch = e.getValue();
            Vector3f pivot = new Vector3f(ch.x, ch.y, ch.z).mulPosition(parentMat);
            Matrix4f childMat = new Matrix4f(parentMat);
            applyPartTransformPx(ch, childMat);
            out.add(new WorldNode(k, ch, pivot, childMat));
            collectWorldNodes(ch, childMat, out, depth + 1);
        }
    }

    private static RigMetrics analyzeRig(ModelPart root) {
        RigMetrics m = new RigMetrics();
        List<WorldNode> nodes = new ArrayList<>();
        collectWorldNodes(root, new Matrix4f(), nodes, 0);

        float[] torsoB = emptyBounds();
        float legYSum = 0.0F;
        int legCount = 0;
        float legMinX = Float.POSITIVE_INFINITY;
        float legMaxX = Float.NEGATIVE_INFINITY;

        for (WorldNode wn : nodes) {
            String k = wn.name;
            if (k.equals("body") || k.equals("body0") || k.equals("body1") || k.equals("bone")
                    || k.equals("upper_body") || k.equals("inner_body") || k.equals("torso")
                    || k.equals("ribcage") || k.equals("shoulders") || k.equals("chest")) {
                m.hasSeparateBody = true;
            }
            if ((k.equals("head") || k.equals("real_head") || k.equals("center_head")) && !m.hasHeadSocket) {
                m.headPivot.set(wn.pivotPx);
                m.hasHeadSocket = true;
            }
            if (k.equals("left_arm") && m.leftArmPivot == null) {
                m.leftArmPivot = new Vector3f(wn.pivotPx);
            }
            if (k.equals("right_arm") && m.rightArmPivot == null) {
                m.rightArmPivot = new Vector3f(wn.pivotPx);
            }
            if (isLegPartName(k) && !k.contains("tip") && !k.contains("foot") && !k.contains("pants")) {
                legYSum += wn.pivotPx.y;
                legCount++;
                if (wn.pivotPx.x < legMinX) legMinX = wn.pivotPx.x;
                if (wn.pivotPx.x > legMaxX) legMaxX = wn.pivotPx.x;
            }

            boolean isCoreTorso = !isHeadPartName(k) && !isArmPartName(k) && !isLegPartName(k) && !isWingPartName(k)
                    && !k.contains("jacket") && !k.contains("cloak") && !k.contains("cape") && !k.contains("saddle")
                    && !k.contains("tail");
            if (isCoreTorso) {
                List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) wn.part).voxelshift$getCubes();
                if (cubes != null && !cubes.isEmpty() && wn.part.visible && !wn.part.skipDraw) {
                    Vector3f tmp = new Vector3f();
                    for (ModelPart.Cube c : cubes) {
                        float[] xs = { c.minX, c.maxX };
                        float[] ys = { c.minY, c.maxY };
                        float[] zs = { c.minZ, c.maxZ };
                        for (float cx : xs) {
                            for (float cy : ys) {
                                for (float cz : zs) {
                                    tmp.set(cx, cy, cz).mulPosition(wn.worldMatrix);
                                    if (tmp.x < torsoB[0]) torsoB[0] = tmp.x;
                                    if (tmp.y < torsoB[1]) torsoB[1] = tmp.y;
                                    if (tmp.z < torsoB[2]) torsoB[2] = tmp.z;
                                    if (tmp.x > torsoB[3]) torsoB[3] = tmp.x;
                                    if (tmp.y > torsoB[4]) torsoB[4] = tmp.y;
                                    if (tmp.z > torsoB[5]) torsoB[5] = tmp.z;
                                }
                            }
                        }
                    }
                }
            }
        }

        PartBounds fullB = computeCubeBounds(root);
        if (fullB.valid()) m.fullBounds = fullB;

        if (Float.isFinite(torsoB[0])) {
            m.torsoBounds = new PartBounds(torsoB[0], torsoB[1], torsoB[2], torsoB[3], torsoB[4], torsoB[5]);
        } else if (fullB.valid()) {
            m.torsoBounds = fullB;
        }

        float upperCutoffY = m.torsoBounds.minY() + m.torsoBounds.sizeY() * 0.48F;
        float[] upperB = emptyBounds();
        for (WorldNode wn : nodes) {
            String k = wn.name;
            if (isHeadPartName(k) || isArmPartName(k) || isLegPartName(k) || isWingPartName(k)
                    || k.contains("jacket") || k.contains("cloak") || k.contains("tail")) continue;
            List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) wn.part).voxelshift$getCubes();
            if (cubes == null || cubes.isEmpty() || !wn.part.visible || wn.part.skipDraw) continue;
            Vector3f tmp = new Vector3f();
            for (ModelPart.Cube c : cubes) {
                float[] xs = { c.minX, c.maxX };
                float[] ys = { c.minY, c.maxY };
                float[] zs = { c.minZ, c.maxZ };
                for (float cx : xs) {
                    for (float cy : ys) {
                        for (float cz : zs) {
                            tmp.set(cx, cy, cz).mulPosition(wn.worldMatrix);
                            if (tmp.y <= upperCutoffY + 1.5F) {
                                if (tmp.x < upperB[0]) upperB[0] = tmp.x;
                                if (tmp.y < upperB[1]) upperB[1] = tmp.y;
                                if (tmp.z < upperB[2]) upperB[2] = tmp.z;
                                if (tmp.x > upperB[3]) upperB[3] = tmp.x;
                                if (tmp.y > upperB[4]) upperB[4] = tmp.y;
                                if (tmp.z > upperB[5]) upperB[5] = tmp.z;
                            }
                        }
                    }
                }
            }
        }
        m.upperTorsoBounds = Float.isFinite(upperB[0])
                ? new PartBounds(upperB[0], upperB[1], upperB[2], upperB[3], upperB[4], upperB[5])
                : m.torsoBounds;

        if (legCount > 0) {
            m.hasLegs = true;
            m.hipY = legYSum / legCount;
            if (Float.isFinite(legMinX) && Float.isFinite(legMaxX) && legMaxX > legMinX) {
                m.legSpanX = legMaxX - legMinX;
            }
        } else {
            m.hipY = m.torsoBounds.maxY();
        }

        boolean horizTorso = m.torsoBounds.sizeZ() > m.torsoBounds.sizeY() * 1.15F;
        float shY = m.upperTorsoBounds.minY() + m.upperTorsoBounds.sizeY() * (horizTorso ? 0.34F : 0.28F);
        float shZ = horizTorso
                ? (m.torsoBounds.minZ() + m.torsoBounds.sizeZ() * 0.36F)
                : m.upperTorsoBounds.centerZ();
        float flushLeftX = m.upperTorsoBounds.maxX() - 0.55F;
        float flushRightX = m.upperTorsoBounds.minX() + 0.55F;

        if (m.leftArmPivot == null) {
            m.leftArmPivot = new Vector3f(flushLeftX, shY, shZ);
        } else {

            m.leftArmPivot.x = Mth.clamp(m.leftArmPivot.x, flushLeftX - 0.5F, flushLeftX + 0.35F);
            m.leftArmPivot.y = Mth.clamp(m.leftArmPivot.y, m.upperTorsoBounds.minY(), m.upperTorsoBounds.maxY());
        }
        if (m.rightArmPivot == null) {
            m.rightArmPivot = new Vector3f(flushRightX, shY, shZ);
        } else {
            m.rightArmPivot.x = Mth.clamp(m.rightArmPivot.x, flushRightX - 0.35F, flushRightX + 0.5F);
            m.rightArmPivot.y = Mth.clamp(m.rightArmPivot.y, m.upperTorsoBounds.minY(), m.upperTorsoBounds.maxY());
        }

        if (!m.hasHeadSocket) {
            m.headPivot.set(m.upperTorsoBounds.centerX(), m.upperTorsoBounds.minY(),
                    horizTorso ? (m.torsoBounds.minZ() + m.torsoBounds.sizeZ() * 0.20F) : m.upperTorsoBounds.centerZ());
        }
        return m;
    }

    public static float resolveNativeBodyScale(EntityType<?> bodyType, RigMetrics bodyRig) {
        if (bodyType == null) return 1.0F;
        if (bodyType == EntityTypes.WITHER) return 2.0F;
        if (bodyType == EntityTypes.ELDER_GUARDIAN) return 2.35F;
        if (bodyType == EntityTypes.GHAST) return 2.6F;
        if (bodyType == EntityTypes.GIANT) return 2.6F;
        if (bodyType == EntityTypes.SLIME || bodyType == EntityTypes.MAGMA_CUBE) return 1.85F;
        if (bodyType == EntityTypes.CAVE_SPIDER) return 0.72F;
        if (bodyRig != null && bodyRig.fullBounds.valid()) {
            float modelH = Math.max(8.0F, bodyRig.fullBounds.sizeY());
            float expectedPx = bodyType.getDimensions().height() * 16.0F;
            float ratio = expectedPx / modelH;
            if (ratio >= 1.48F) {
                return Mth.clamp(ratio, 1.0F, 2.5F);
            }
        }
        return 1.0F;
    }

    public static List<NamedPart> findWingOrBackParts(EntityModel<?> model) {
        Map<String, ModelPart> all = new LinkedHashMap<>();
        collectAllParts(model.root(), all);

        List<NamedPart> found = new ArrayList<>();
        for (var e : all.entrySet()) {
            String k = e.getKey();
            if ((k.contains("wing") && !k.contains("tip")) || k.equals("left_wing_base") || k.equals("right_wing_base")) {
                if (computeCubeBounds(e.getValue()).valid()) {
                    found.add(new NamedPart(k, e.getValue()));
                }
            }
        }
        if (!found.isEmpty()) return found;

        for (var e : all.entrySet()) {
            String k = e.getKey();
            if (k.contains("rod") || k.startsWith("part") || k.contains("upperbodyparts") || k.contains("wind")
                    || k.contains("fin") || k.contains("tail") || k.contains("shell")
                    || k.contains("tentacle") || k.contains("gill") || k.contains("spike")) {
                if (computeCubeBounds(e.getValue()).valid()) {
                    found.add(new NamedPart(k, e.getValue()));
                    if (found.size() >= 8) break;
                }
            }
        }
        if (!found.isEmpty()) return found;

        for (var e : all.entrySet()) {
            String k = e.getKey();
            if (k.equals("left_arm") || k.equals("right_arm") || k.equals("left_front_leg") || k.equals("right_front_leg")) {
                if (computeCubeBounds(e.getValue()).valid()) {
                    found.add(new NamedPart(k, e.getValue()));
                }
            }
        }
        if (!found.isEmpty()) return found;

        for (var e : all.entrySet()) {
            if (!e.getKey().equals("head") && computeCubeBounds(e.getValue()).valid()) {
                found.add(new NamedPart(e.getKey(), e.getValue()));
                if (found.size() >= 2) break;
            }
        }
        return found;
    }

    public static ModelPart findHeadPart(EntityModel<?> model) {
        Map<String, ModelPart> all = new LinkedHashMap<>();
        collectAllParts(model.root(), all);
        String[] keys = { "head", "real_head", "upper_body", "cube", "body" };
        for (String k : keys) {
            ModelPart p = all.get(k);
            if (p != null && computeCubeBounds(p).valid()) return p;
        }
        for (var e : all.entrySet()) {
            if (e.getKey().contains("head") && computeCubeBounds(e.getValue()).valid()) {
                return e.getValue();
            }
        }
        return null;
    }

    public static List<NamedPart> findArmParts(EntityModel<?> model) {
        Map<String, ModelPart> all = new LinkedHashMap<>();
        collectAllParts(model.root(), all);
        List<NamedPart> out = new ArrayList<>();
        ModelPart la = all.get("left_arm");
        ModelPart ra = all.get("right_arm");
        if (la != null && computeCubeBounds(la).valid()) out.add(new NamedPart("left_arm", la));
        if (ra != null && computeCubeBounds(ra).valid()) out.add(new NamedPart("right_arm", ra));
        if (!out.isEmpty()) return out;

        ModelPart lfl = all.get("left_front_leg");
        ModelPart rfl = all.get("right_front_leg");
        if (lfl != null && computeCubeBounds(lfl).valid()) out.add(new NamedPart("left_arm", lfl));
        if (rfl != null && computeCubeBounds(rfl).valid()) out.add(new NamedPart("right_arm", rfl));
        if (!out.isEmpty()) return out;

        ModelPart arms = all.get("arms");
        if (arms != null && computeCubeBounds(arms).valid()) out.add(new NamedPart("arms", arms));
        return out;
    }

    public static List<NamedPart> findLegParts(EntityModel<?> model) {
        Map<String, ModelPart> all = new LinkedHashMap<>();
        collectAllParts(model.root(), all);
        List<NamedPart> out = new ArrayList<>();
        for (var e : all.entrySet()) {
            String k = e.getKey();
            if (isLegPartName(k) && !k.contains("tip") && !k.contains("foot") && !k.contains("pants")) {
                if (computeCubeBounds(e.getValue()).valid()) {
                    out.add(new NamedPart(k, e.getValue()));
                }
            }
        }
        return out;
    }

    public static Identifier resolveGlowOverlayTexture(EntityType<?> type) {
        if (type == EntityTypes.WARDEN) return WARDEN_BIOLUM_TEXTURE;
        if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) return SPIDER_EYES_TEXTURE;
        if (type == EntityTypes.ENDERMAN) return ENDERMAN_EYES_TEXTURE;
        return null;
    }

    public static Identifier resolveBodyGlowTexture(EntityType<?> type, boolean headHidden) {
        if (type == EntityTypes.WARDEN) return WARDEN_BIOLUM_TEXTURE;
        if (headHidden) return null;
        if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) return SPIDER_EYES_TEXTURE;
        if (type == EntityTypes.ENDERMAN) return ENDERMAN_EYES_TEXTURE;
        return null;
    }

    public static Identifier resolveLimbGlowTexture(EntityType<?> type) {
        return type == EntityTypes.WARDEN ? WARDEN_BIOLUM_TEXTURE : null;
    }

    public static boolean isFullBrightCreature(EntityType<?> type) {
        return type == EntityTypes.BLAZE || type == EntityTypes.GLOW_SQUID
                || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.ALLAY || type == EntityTypes.VEX;
    }

    public static boolean submitAssembledChimera(
            ChimeraSpec spec,
            EntityRenderState baseMobState,
            UUID ownerUuid,
            float bodyYaw,
            float relHeadYaw,
            float headPitch,
            float walkPos,
            float walkSpeed,
            float ageInTicks,
            boolean isInWater,
            boolean airborne,
            boolean attacking,
            boolean carrying,
            boolean hasRedOverlay,
            int packedLight,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc != null ? mc.level : null;
        if (spec == null || level == null) return false;

        EntityType<?> bodyType = spec.resolveBody();
        if (bodyType == null) return false;

        if (bodyType == EntityTypes.ENDER_DRAGON) return false;

        ResolvedModel bodyRm = resolveModelAndTexture(bodyType, level, ownerUuid);
        if (bodyRm == null) return false;

        try {
            int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(hasRedOverlay));

            driveDonorAnimation(bodyRm, bodyType, ageInTicks, walkPos, walkSpeed,
                    relHeadYaw, headPitch, isInWater, attacking, carrying);
            RigMetrics bodyRig = analyzeRig(bodyRm.model().root());

            EntityType<?> legsType = spec.resolveLegs();
            ResolvedModel legsRm = (legsType != null) ? resolveModelAndTexture(legsType, level, ownerUuid) : null;
            RigMetrics legsRig = null;
            float torsoLiftPx = 0.0F;
            if (legsRm != null) {
                driveDonorAnimation(legsRm, legsType, ageInTicks, walkPos, walkSpeed,
                        0.0F, 0.0F, isInWater, attacking, carrying);
                legsRig = analyzeRig(legsRm.model().root());
                if (legsRig.hasLegs) {

                    torsoLiftPx = Mth.clamp(legsRig.hipY - bodyRig.hipY, -34.0F, 16.0F);
                }
            }

            EntityType<?> headType = spec.resolveHead();
            EntityType<?> armsType = spec.resolveArms();
            EntityType<?> wingsType = spec.resolveWings();

            boolean hideBodyHead = (headType != null) && bodyRig.hasSeparateBody;
            boolean hideBodyArms = (armsType != null);
            boolean hideBodyLegs = (legsRm != null);
            boolean hideBodyWings = (wingsType != null && wingsType != bodyType);

            float nativeBodyScale = resolveNativeBodyScale(bodyType, bodyRig);
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
            poseStack.scale(-nativeBodyScale, -nativeBodyScale, nativeBodyScale);
            poseStack.translate(0.0F, -1.501F, 0.0F);

            if (legsRm != null) {
                submitGraftedLegs(legsRm, legsType, legsRig, bodyRig, packedLight, overlay, poseStack, collector);
            }

            poseStack.pushPose();
            if (Math.abs(torsoLiftPx) > 0.05F) {
                poseStack.translate(0.0F, torsoLiftPx / 16.0F, 0.0F);
            }

            Predicate<String> bodyExcluder = k ->
                    (hideBodyHead && isHeadPartName(k))
                            || (hideBodyArms && isArmPartName(k))
                            || (hideBodyLegs && isLegPartName(k))
                            || (hideBodyWings && isWingPartName(k));
            ModelPart bodySnapshot = snapshotPart(bodyRm.model().root(), bodyExcluder, false, false);
            int bodyLight = isFullBrightCreature(bodyType) ? FULL_BRIGHT_LIGHT : packedLight;
            RenderType bodyRt = RenderTypes.entityCutout(bodyRm.texture());
            collector.submitModelPart(bodySnapshot, poseStack, bodyRt, bodyLight, overlay, null);
            Identifier bodyGlow = resolveBodyGlowTexture(bodyType, hideBodyHead);
            if (bodyGlow != null) {
                collector.submitModelPart(bodySnapshot, poseStack, RenderTypes.eyes(bodyGlow), FULL_BRIGHT_LIGHT, overlay, null);
            }

            if (headType != null) {
                ResolvedModel headRm = resolveModelAndTexture(headType, level, ownerUuid);
                if (headRm != null) {
                    driveDonorAnimation(headRm, headType, ageInTicks, 0.0F, 0.0F,
                            relHeadYaw, headPitch, isInWater, attacking, carrying);
                    submitGraftedHead(headRm, headType, bodyRig, relHeadYaw, headPitch, packedLight, overlay, poseStack, collector);
                }
            }

            if (armsType != null) {
                ResolvedModel armsRm = resolveModelAndTexture(armsType, level, ownerUuid);
                if (armsRm != null) {
                    driveDonorAnimation(armsRm, armsType, ageInTicks, walkPos, walkSpeed,
                            0.0F, 0.0F, isInWater, attacking, carrying);
                    submitGraftedArms(armsRm, armsType, bodyRig, torsoLiftPx, packedLight, overlay, poseStack, collector);
                }
            }

            if (wingsType != null) {
                ResolvedModel wingsRm = resolveModelAndTexture(wingsType, level, ownerUuid);
                if (wingsRm != null) {
                    submitGraftedWings(wingsRm, wingsType, bodyRig, ageInTicks, airborne, packedLight, overlay, poseStack, collector);
                }
            }

            poseStack.popPose();
            poseStack.popPose();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void submitGraftedHead(
            ResolvedModel headRm,
            EntityType<?> headType,
            RigMetrics bodyRig,
            float relHeadYaw,
            float headPitch,
            int packedLight,
            int overlay,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        ModelPart donorHead = findHeadPart(headRm.model());
        if (donorHead == null) return;

        ModelPart headSnap = snapshotPart(donorHead, null, true, true);
        PartBounds hb = computeCubeBounds(headSnap);
        if (!hb.valid()) return;

        float torsoW = Mth.clamp(bodyRig.torsoBounds.sizeX(), 6.0F, 22.0F);
        float headW = Math.max(4.0F, hb.sizeX());
        float headScale = Mth.clamp((torsoW * 0.92F) / headW, 0.62F, 1.45F);

        if (Math.abs(headScale - 1.0F) < 0.22F) headScale = 1.0F;

        boolean horizontalNeck = bodyRig.headPivot.z < bodyRig.torsoBounds.centerZ() - 1.5F;
        int light = isFullBrightCreature(headType) ? FULL_BRIGHT_LIGHT : packedLight;

        poseStack.pushPose();
        poseStack.translate(bodyRig.headPivot.x / 16.0F, bodyRig.headPivot.y / 16.0F, bodyRig.headPivot.z / 16.0F);

        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.clamp(relHeadYaw, -75.0F, 75.0F)));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(headPitch, -55.0F, 55.0F)));
        poseStack.scale(headScale, headScale, headScale);

        if (horizontalNeck) {

            poseStack.translate(-hb.centerX() / 16.0F, -hb.centerY() / 16.0F, -hb.maxZ() / 16.0F);
        } else {

            poseStack.translate(-hb.centerX() / 16.0F, -hb.maxY() / 16.0F, -hb.centerZ() / 16.0F);
        }

        RenderType rt = RenderTypes.entityCutout(headRm.texture());
        collector.submitModelPart(headSnap, poseStack, rt, light, overlay, null);
        Identifier glow = resolveGlowOverlayTexture(headType);
        if (glow != null) {
            collector.submitModelPart(headSnap, poseStack, RenderTypes.eyes(glow), FULL_BRIGHT_LIGHT, overlay, null);
        }
        poseStack.popPose();
    }

    private static void submitGraftedArms(
            ResolvedModel armsRm,
            EntityType<?> armsType,
            RigMetrics bodyRig,
            float torsoLiftPx,
            int packedLight,
            int overlay,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        List<NamedPart> arms = findArmParts(armsRm.model());
        if (arms.isEmpty()) return;

        int light = isFullBrightCreature(armsType) ? FULL_BRIGHT_LIGHT : packedLight;
        RenderType rt = RenderTypes.entityCutout(armsRm.texture());
        Identifier glow = resolveLimbGlowTexture(armsType);
        float torsoH = Mth.clamp(bodyRig.torsoBounds.sizeY(), 8.0F, 24.0F);

        for (NamedPart np : arms) {
            ModelPart orig = np.part();
            float animXRot = orig.xRot;
            float animYRot = orig.yRot;
            float animZRot = orig.zRot;

            ModelPart armSnap = snapshotPart(orig, null, true, true);
            PartBounds ab = computeCubeBounds(armSnap);
            if (!ab.valid()) continue;

            boolean isMergedFoldedArms = np.name().equals("arms")
                    || (!np.name().contains("left") && !np.name().contains("right"));
            if (isMergedFoldedArms) {
                PartBounds ub = bodyRig.upperTorsoBounds;
                float fitW = Mth.clamp((ub.sizeX() * 0.88F) / Math.max(8.0F, ab.sizeX()), 0.55F, 1.05F);
                float mountY = ub.minY() + ub.sizeY() * 0.50F;
                float mountZ = ub.minZ() + 0.8F;
                poseStack.pushPose();
                poseStack.translate(ub.centerX() / 16.0F, mountY / 16.0F, mountZ / 16.0F);
                if (animXRot != 0.0F) poseStack.mulPose(Axis.XP.rotation(animXRot));
                poseStack.scale(fitW, fitW, fitW);
                poseStack.translate(-ab.centerX() / 16.0F, -ab.minY() / 16.0F, -ab.maxZ() / 16.0F);
                collector.submitModelPart(armSnap, poseStack, rt, light, overlay, null);
                if (glow != null) {
                    collector.submitModelPart(armSnap, poseStack, RenderTypes.eyes(glow), FULL_BRIGHT_LIGHT, overlay, null);
                }
                poseStack.popPose();
                continue;
            }

            boolean isLeft = np.name().contains("left");
            Vector3f socket = isLeft ? bodyRig.leftArmPivot : bodyRig.rightArmPivot;
            if (socket == null) continue;

            float armLen = Math.max(8.0F, ab.sizeY());

            float groundClearancePx = Math.max(7.5F, (24.0F - (socket.y + torsoLiftPx)) * 0.88F);
            float armScale = Mth.clamp(Math.min((torsoH * 1.12F) / armLen, groundClearancePx / armLen), 0.42F, 1.35F);

            poseStack.pushPose();
            poseStack.translate(socket.x / 16.0F, socket.y / 16.0F, socket.z / 16.0F);
            if (animZRot != 0.0F) poseStack.mulPose(Axis.ZP.rotation(animZRot));
            if (animYRot != 0.0F) poseStack.mulPose(Axis.YP.rotation(animYRot));
            if (animXRot != 0.0F) poseStack.mulPose(Axis.XP.rotation(animXRot));
            poseStack.scale(armScale, armScale, armScale);

            float alignX = isLeft ? (-ab.minX() / 16.0F) : (-ab.maxX() / 16.0F);
            float alignY = -(ab.minY() + Math.min(2.5F, ab.sizeY() * 0.14F)) / 16.0F;
            poseStack.translate(alignX, alignY, -ab.centerZ() / 16.0F);

            collector.submitModelPart(armSnap, poseStack, rt, light, overlay, null);
            if (glow != null) {
                collector.submitModelPart(armSnap, poseStack, RenderTypes.eyes(glow), FULL_BRIGHT_LIGHT, overlay, null);
            }
            poseStack.popPose();
        }
    }

    private static void submitGraftedLegs(
            ResolvedModel legsRm,
            EntityType<?> legsType,
            RigMetrics legsRig,
            RigMetrics bodyRig,
            int packedLight,
            int overlay,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        List<WorldNode> nodes = new ArrayList<>();
        collectWorldNodes(legsRm.model().root(), new Matrix4f(), nodes, 0);

        List<WorldNode> legNodes = new ArrayList<>();
        for (WorldNode wn : nodes) {
            String k = wn.name;
            if (isLegPartName(k) && !k.contains("tip") && !k.contains("foot") && !k.contains("pants")) {
                if (computeCubeBounds(wn.part).valid()) {
                    legNodes.add(wn);
                }
            }
        }
        if (legNodes.isEmpty()) return;

        int light = isFullBrightCreature(legsType) ? FULL_BRIGHT_LIGHT : packedLight;
        RenderType rt = RenderTypes.entityCutout(legsRm.texture());
        Identifier glow = resolveLimbGlowTexture(legsType);

        float extraHalfW = 0.0F;
        if (legsRig != null) {
            float bodyW = bodyRig.torsoBounds.sizeX();
            float donorW = Math.max(4.0F, legsRig.legSpanX);
            if (bodyW > donorW + 1.5F) {
                extraHalfW = Mth.clamp((bodyW - donorW) * 0.42F, 0.0F, 4.0F);
            }
        }

        for (WorldNode wn : legNodes) {
            ModelPart legSnap = snapshotPart(wn.part, null, false, false);
            float nudgeX = 0.0F;
            if (extraHalfW > 0.1F) {
                if (wn.name.contains("left") || wn.pivotPx.x > 0.5F) nudgeX = extraHalfW;
                else if (wn.name.contains("right") || wn.pivotPx.x < -0.5F) nudgeX = -extraHalfW;
            }
            legSnap.x = wn.pivotPx.x + nudgeX;
            legSnap.y = wn.pivotPx.y;
            legSnap.z = wn.pivotPx.z;

            collector.submitModelPart(legSnap, poseStack, rt, light, overlay, null);
            if (glow != null) {
                collector.submitModelPart(legSnap, poseStack, RenderTypes.eyes(glow), FULL_BRIGHT_LIGHT, overlay, null);
            }
        }
    }

    private static void submitGraftedWings(
            ResolvedModel wingsRm,
            EntityType<?> wingsType,
            RigMetrics bodyRig,
            float ageInTicks,
            boolean airborne,
            int packedLight,
            int overlay,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        List<NamedPart> wingParts = findWingOrBackParts(wingsRm.model());
        if (wingParts.isEmpty()) return;

        int light = isFullBrightCreature(wingsType) ? FULL_BRIGHT_LIGHT : packedLight;
        RenderType rt = RenderTypes.entityCutout(wingsRm.texture());

        PartBounds tb = bodyRig.torsoBounds;
        boolean horizontalTorso = tb.sizeZ() > tb.sizeY() * 1.15F;
        float mountY = horizontalTorso ? tb.minY() : (tb.minY() + tb.sizeY() * 0.28F);
        float mountZ = horizontalTorso ? tb.centerZ() : tb.maxZ();
        float torsoSpan = Math.max(8.0F, Math.max(tb.sizeX(), tb.sizeY()));

        if (wingsType == EntityTypes.BLAZE) {
            int count = Math.min(8, wingParts.size());
            float orbitR = Math.max(9.0F, tb.sizeX() * 0.85F + 4.0F);
            for (int i = 0; i < count; i++) {
                ModelPart rodSnap = snapshotPart(wingParts.get(i).part(), null, true, true);
                double ang = (ageInTicks * 0.12) + (i * (Math.PI * 2.0 / count));
                float rx = (float) Math.cos(ang) * orbitR;
                float rz = (float) Math.sin(ang) * orbitR;
                float ry = tb.centerY() + Mth.sin(ageInTicks * 0.18F + i) * 2.0F;
                poseStack.pushPose();
                poseStack.translate(rx / 16.0F, ry / 16.0F, rz / 16.0F);
                collector.submitModelPart(rodSnap, poseStack, rt, FULL_BRIGHT_LIGHT, overlay, null);
                poseStack.popPose();
            }
            return;
        }

        float flapSpeed = airborne ? 0.42F : 0.12F;
        float flapAmp = airborne ? 0.52F : 0.14F;
        float flap = Mth.sin(ageInTicks * flapSpeed) * flapAmp;
        float flapLag = Mth.sin(ageInTicks * flapSpeed - 0.85F) * flapAmp;

        if (wingsType == EntityTypes.ENDER_DRAGON) {
            float wingScale = Mth.clamp(torsoSpan / 46.0F, 0.24F, 0.48F);
            for (NamedPart np : wingParts) {
                boolean isLeft = np.name().contains("left");
                float side = isLeft ? 1.0F : -1.0F;
                ModelPart wingSnap = snapshotPart(np.part(), null, true, true);

                Map<String, ModelPart> ch = ((ModelPartAccessor) (Object) wingSnap).voxelshift$getChildren();
                if (ch != null) {
                    for (ModelPart tip : ch.values()) {
                        tip.zRot = side * (0.58F - flapLag * 0.80F);
                        tip.yRot = -side * 0.30F;
                    }
                }

                poseStack.pushPose();
                poseStack.translate((side * (tb.sizeX() * 0.24F)) / 16.0F, mountY / 16.0F, (mountZ + 0.8F) / 16.0F);

                poseStack.mulPose(Axis.YP.rotation(-side * (0.48F + Mth.sin(ageInTicks * flapSpeed) * (airborne ? 0.26F : 0.08F))));
                poseStack.mulPose(Axis.XP.rotation(0.16F));
                poseStack.mulPose(Axis.ZP.rotation(side * (-0.22F + flap)));
                poseStack.scale(wingScale, wingScale, wingScale);
                collector.submitModelPart(wingSnap, poseStack, rt, light, overlay, null);
                poseStack.popPose();
            }
            return;
        }

        int maxParts = Math.min(4, wingParts.size());
        float targetWingPx = Mth.clamp(torsoSpan * 1.15F, 10.0F, 34.0F);
        for (int i = 0; i < maxParts; i++) {
            NamedPart np = wingParts.get(i);
            ModelPart partSnap = snapshotPart(np.part(), null, true, true);
            PartBounds wb = computeCubeBounds(partSnap);
            if (!wb.valid()) continue;

            float fitScale = Mth.clamp(targetWingPx / Math.max(5.0F, wb.maxSpan()), 0.35F, 1.45F);
            boolean isLeft = np.name().contains("left");
            boolean isRight = np.name().contains("right");
            float side = isLeft ? 1.0F : (isRight ? -1.0F : (i % 2 == 0 ? 1.0F : -1.0F));

            poseStack.pushPose();
            poseStack.translate((side * (tb.sizeX() * 0.38F)) / 16.0F, mountY / 16.0F, (mountZ + 0.8F) / 16.0F);
            poseStack.mulPose(Axis.YP.rotation(-side * (0.48F + Mth.sin(ageInTicks * flapSpeed) * (airborne ? 0.35F : 0.10F))));
            poseStack.mulPose(Axis.ZP.rotation(side * (-0.18F + flap)));
            poseStack.scale(fitScale, fitScale, fitScale);
            float anchorX = isLeft ? (-wb.minX() / 16.0F) : (isRight ? (-wb.maxX() / 16.0F) : (-wb.centerX() / 16.0F));
            poseStack.translate(anchorX, -wb.centerY() / 16.0F, -wb.minZ() / 16.0F);
            collector.submitModelPart(partSnap, poseStack, rt, light, overlay, null);
            poseStack.popPose();
        }
    }

    public static void submitDragonOverlayAttachments(
            ChimeraSpec spec,
            UUID ownerUuid,
            float bodyYaw,
            float headYaw,
            float headPitch,
            float ageInTicks,
            boolean airborne,
            int packedLight,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null || spec == null || !spec.hasHead()) return;
        ResolvedModel headRm = resolveModelAndTexture(spec.resolveHead(), mc.level, ownerUuid);
        if (headRm == null) return;
        RigMetrics dragonHeadRig = new RigMetrics();
        dragonHeadRig.headPivot.set(0.0F, -6.0F, -24.0F);
        dragonHeadRig.torsoBounds = new PartBounds(-12, -12, -16, 12, 12, 16);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        submitGraftedHead(headRm, spec.resolveHead(), dragonHeadRig, headYaw - bodyYaw, headPitch, packedLight, OverlayTexture.NO_OVERLAY, poseStack, collector);
        poseStack.popPose();
    }
}
