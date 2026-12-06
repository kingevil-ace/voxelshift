package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.client.mixin.EnderDragonRendererAccessor;
import com.darkhunter.voxelshift.client.mixin.ModelPartAccessor;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class ChimeraPartRenderer {
    private static final ResourceLocation DRAGON_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/enderdragon/dragon.png");
    private static final ResourceLocation WARDEN_BIOLUM_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/warden/warden_bioluminescent_layer.png");
    private static final ResourceLocation SPIDER_EYES_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/spider/spider_eyes.png");
    private static final ResourceLocation ENDERMAN_EYES_TEXTURE =
            new ResourceLocation("minecraft", "textures/entity/enderman/enderman_eyes.png");
    public static final int FULL_BRIGHT_LIGHT = 0x00F000F0;

    public static volatile ChimeraSpec labPreviewOverride = null;
    public static volatile float labPreviewScale = 1.0F;
    public static volatile ResourceLocation activeSkinImprintTexture = null;

    private static final Map<Class<?>, List<Field>> MODEL_PART_FIELDS_CACHE = new ConcurrentHashMap<>();

    public record ResolvedModel(Object model, ModelPart root, ResourceLocation texture, Entity dummy) {}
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
                || k.equals("left_hand") || k.equals("right_hand")
                || k.equals("leftarm") || k.equals("rightarm");
    }

    public static boolean isLegPartName(String k) {
        return k.contains("leg") || k.contains("foot") || k.equals("feet")
                || k.equals("left_pants") || k.equals("right_pants");
    }

    public static boolean isWingPartName(String k) {
        return k.contains("wing") || k.startsWith("part") || k.contains("rod") || k.contains("wind");
    }

    public static boolean isFullBrightCreature(EntityType<?> type) {
        return type == EntityType.BLAZE || type == EntityType.ALLAY || type == EntityType.VEX
                || type == EntityType.MAGMA_CUBE || type == EntityType.GLOW_SQUID;
    }

    public static ResourceLocation resolveGlowOverlayTexture(EntityType<?> type) {
        if (type == EntityType.WARDEN) return WARDEN_BIOLUM_TEXTURE;
        if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) return SPIDER_EYES_TEXTURE;
        if (type == EntityType.ENDERMAN) return ENDERMAN_EYES_TEXTURE;
        return null;
    }

    public static void collectAllParts(ModelPart part, Map<String, ModelPart> out) {
        if (part == null) return;
        Map<String, ModelPart> children = ((ModelPartAccessor) (Object) part).voxelshift$getChildren();
        if (children == null) return;
        for (var e : children.entrySet()) {
            String key = e.getKey().toLowerCase(Locale.ROOT);
            out.putIfAbsent(key, e.getValue());
            collectAllParts(e.getValue(), out);
        }
    }

    public static Map<String, ModelPart> extractModelParts(Object model) {
        Map<String, ModelPart> out = new LinkedHashMap<>();
        if (model == null) return out;
        if (model instanceof HierarchicalModel<?> hm) {
            ModelPart root = hm.root();
            if (root != null) {
                collectAllParts(root, out);
                if (!out.isEmpty()) return out;
            }
        }
        List<Field> fields = MODEL_PART_FIELDS_CACHE.computeIfAbsent(model.getClass(), cls -> {
            List<Field> found = new ArrayList<>();
            Class<?> c = cls;
            while (c != null && c != Object.class) {
                for (Field f : c.getDeclaredFields()) {
                    if (ModelPart.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        found.add(f);
                    }
                }
                c = c.getSuperclass();
            }
            return found;
        });
        for (Field f : fields) {
            try {
                ModelPart mp = (ModelPart) f.get(model);
                if (mp != null) {
                    String name = normalizeFieldName(f.getName());
                    out.putIfAbsent(name, mp);
                    collectAllParts(mp, out);
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static String normalizeFieldName(String raw) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isUpperCase(c) && i > 0) sb.append('_');
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    public static PartBounds computeCubeBounds(ModelPart part) {
        float[] mm = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        accumulateBounds(part, 0, 0, 0, mm);
        return new PartBounds(mm[0], mm[1], mm[2], mm[3], mm[4], mm[5]);
    }

    private static void accumulateBounds(ModelPart part, float ox, float oy, float oz, float[] mm) {
        if (part == null) return;
        float px = ox + part.x;
        float py = oy + part.y;
        float pz = oz + part.z;
        List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).voxelshift$getCubes();
        if (cubes != null) {
            for (ModelPart.Cube cube : cubes) {
                mm[0] = Math.min(mm[0], px + cube.minX);
                mm[1] = Math.min(mm[1], py + cube.minY);
                mm[2] = Math.min(mm[2], pz + cube.minZ);
                mm[3] = Math.max(mm[3], px + cube.maxX);
                mm[4] = Math.max(mm[4], py + cube.maxY);
                mm[5] = Math.max(mm[5], pz + cube.maxZ);
            }
        }
        Map<String, ModelPart> children = ((ModelPartAccessor) (Object) part).voxelshift$getChildren();
        if (children != null) {
            for (ModelPart child : children.values()) {
                accumulateBounds(child, px, py, pz, mm);
            }
        }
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
                EnderDragonRenderer.DragonModel dm = ((EnderDragonRendererAccessor) edr).voxelshift$getDragonModel();
                if (dm == null) return null;
                Map<String, ModelPart> parts = extractModelParts(dm);
                ModelPart syntheticRoot = new ModelPart(List.of(), parts);
                ResourceLocation tex = activeSkinImprintTexture != null
                        ? SkinImprintTextureBuilder.getOrBuildWrappedTexture(activeSkinImprintTexture, DRAGON_TEXTURE, type)
                        : DRAGON_TEXTURE;
                return new ResolvedModel(dm, syntheticRoot, tex != null ? tex : DRAGON_TEXTURE, dummy);
            }
            if (renderer instanceof LivingEntityRenderer ler && dummy instanceof LivingEntity lv) {
                EntityModel model = ler.getModel();
                if (model == null) return null;
                ResourceLocation tex = ler.getTextureLocation(lv);
                if (tex == null) return null;
                if (activeSkinImprintTexture != null) {
                    ResourceLocation wrapped = SkinImprintTextureBuilder.getOrBuildWrappedTexture(activeSkinImprintTexture, tex, type, model);
                    if (wrapped != null) tex = wrapped;
                }
                ModelPart root = (model instanceof HierarchicalModel<?> hm)
                        ? hm.root()
                        : new ModelPart(List.of(), extractModelParts(model));
                return new ResolvedModel(model, root, tex, dummy);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean submitAssembledChimera(
            ChimeraSpec spec,
            UUID ownerUuid,
            ClientLevel level,
            float bodyYaw,
            float headRelYaw,
            float headPitch,
            float walkPos,
            float walkSpeed,
            float ageInTicks,
            float scale,
            boolean hurtFlash,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        if (spec == null || level == null || buffer == null) return false;
        EntityType<?> bodyType = spec.resolveBody();
        if (bodyType == null) return false;

        ResolvedModel bodyRm = resolveModelAndTexture(bodyType, level, ownerUuid);
        if (bodyRm == null) return false;

        EntityType<?> headType = spec.resolveHead();
        EntityType<?> armsType = spec.resolveArms();
        EntityType<?> legsType = spec.resolveLegs();
        EntityType<?> wingsType = spec.resolveWings();

        boolean swapHead = headType != null && headType != bodyType;
        boolean swapArms = armsType != null && armsType != bodyType;
        boolean swapLegs = legsType != null && legsType != bodyType;
        boolean hasWings = wingsType != null;

        int overlay = OverlayTexture.pack(0.0F, hurtFlash);
        int bodyLight = isFullBrightCreature(bodyType) ? FULL_BRIGHT_LIGHT : packedLight;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        poseStack.scale(-scale, -scale, scale);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        Map<String, ModelPart> bodyParts = extractModelParts(bodyRm.model());
        if (bodyRm.model() instanceof EntityModel em && bodyRm.dummy() instanceof LivingEntity lv) {
            try {
                em.setupAnim(lv, walkPos, walkSpeed, ageInTicks, headRelYaw, headPitch);
            } catch (Throwable ignored) {
            }
        }

        List<ModelPart> hiddenParts = new ArrayList<>();
        try {
            for (var e : bodyParts.entrySet()) {
                String k = e.getKey();
                boolean hide = (swapHead && isHeadPartName(k))
                        || (swapArms && isArmPartName(k))
                        || (swapLegs && isLegPartName(k));
                if (hide && e.getValue().visible) {
                    e.getValue().visible = false;
                    hiddenParts.add(e.getValue());
                }
            }
            VertexConsumer bodyVc = buffer.getBuffer(RenderType.entityCutoutNoCull(bodyRm.texture()));
            if (bodyRm.model() instanceof EntityModel em) {
                em.renderToBuffer(poseStack, bodyVc, bodyLight, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            } else if (bodyRm.root() != null) {
                bodyRm.root().render(poseStack, bodyVc, bodyLight, overlay);
            }
            ResourceLocation bodyGlow = resolveGlowOverlayTexture(bodyType);
            if (bodyGlow != null && bodyRm.model() instanceof EntityModel em) {
                em.renderToBuffer(poseStack, buffer.getBuffer(RenderType.eyes(bodyGlow)), FULL_BRIGHT_LIGHT, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        } finally {
            for (ModelPart p : hiddenParts) p.visible = true;
        }

        if (swapHead) {
            renderDonorSubset(headType, ownerUuid, level, ChimeraPartRenderer::isHeadPartName,
                    walkPos, walkSpeed, ageInTicks, headRelYaw, headPitch, poseStack, buffer, packedLight, overlay);
        }
        if (swapArms) {
            renderDonorSubset(armsType, ownerUuid, level, ChimeraPartRenderer::isArmPartName,
                    walkPos, walkSpeed, ageInTicks, headRelYaw, headPitch, poseStack, buffer, packedLight, overlay);
        }
        if (swapLegs) {
            renderDonorSubset(legsType, ownerUuid, level, ChimeraPartRenderer::isLegPartName,
                    walkPos, walkSpeed, ageInTicks, headRelYaw, headPitch, poseStack, buffer, packedLight, overlay);
        }
        if (hasWings) {
            renderWings(wingsType, ownerUuid, level, ageInTicks, poseStack, buffer, packedLight, overlay);
        }

        poseStack.popPose();
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void renderDonorSubset(
            EntityType<?> donorType,
            UUID ownerUuid,
            ClientLevel level,
            Predicate<String> partFilter,
            float walkPos, float walkSpeed, float ageInTicks, float headYaw, float headPitch,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int overlay
    ) {
        ResolvedModel rm = resolveModelAndTexture(donorType, level, ownerUuid);
        if (rm == null) return;
        Map<String, ModelPart> parts = extractModelParts(rm.model());
        if (parts.isEmpty()) return;
        if (rm.model() instanceof EntityModel em && rm.dummy() instanceof LivingEntity lv) {
            try {
                em.setupAnim(lv, walkPos, walkSpeed, ageInTicks, headYaw, headPitch);
            } catch (Throwable ignored) {
            }
        }
        int light = isFullBrightCreature(donorType) ? FULL_BRIGHT_LIGHT : packedLight;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(rm.texture()));
        ResourceLocation glow = resolveGlowOverlayTexture(donorType);
        for (var e : parts.entrySet()) {
            if (partFilter.test(e.getKey())) {
                ModelPart part = e.getValue();
                part.render(poseStack, vc, light, overlay);
                if (glow != null) {
                    part.render(poseStack, buffer.getBuffer(RenderType.eyes(glow)), FULL_BRIGHT_LIGHT, overlay);
                }
            }
        }
    }

    private static void renderWings(
            EntityType<?> wingType,
            UUID ownerUuid,
            ClientLevel level,
            float ageInTicks,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int overlay
    ) {
        ResolvedModel rm = resolveModelAndTexture(wingType, level, ownerUuid);
        if (rm == null) return;
        Map<String, ModelPart> parts = extractModelParts(rm.model());
        List<ModelPart> wingParts = new ArrayList<>();
        for (var e : parts.entrySet()) {
            if (isWingPartName(e.getKey())) wingParts.add(e.getValue());
        }
        if (wingParts.isEmpty()) return;

        int light = isFullBrightCreature(wingType) ? FULL_BRIGHT_LIGHT : packedLight;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(rm.texture()));
        float flap = Mth.sin(ageInTicks * 0.35F) * 0.45F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.05F, 0.14F);
        int idx = 0;
        for (ModelPart wp : wingParts) {
            PartPose saved = wp.storePose();
            try {
                float side = (idx % 2 == 0) ? 1.0F : -1.0F;
                wp.yRot += side * flap;
                wp.render(poseStack, vc, light, overlay);
            } finally {
                wp.loadPose(saved);
            }
            idx++;
        }
        poseStack.popPose();
    }
}
