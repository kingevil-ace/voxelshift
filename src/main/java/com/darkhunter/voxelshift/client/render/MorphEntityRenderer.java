package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.player.AbstractClientPlayerEntity;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.entity.AgeableEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.monster.ZombieEntity;
import net.minecraft.world.World;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphEntityRenderer {
    private static final Map<UUID, LivingEntity> DUMMY_CACHE = new ConcurrentHashMap<UUID, LivingEntity>();
    private static final Map<UUID, String> DUMMY_ID_CACHE = new ConcurrentHashMap<UUID, String>();
    private static boolean rendering = false;
    private static final class ElytraLiteState {
        long lastFrameMs;
        long lastFlyMs;
        float blend;
        float stardustAge;
        float smoothSpd = 0.65F;
    }
    private static final Map<UUID, ElytraLiteState> ELYTRA_STATES = new ConcurrentHashMap<UUID, ElytraLiteState>();
    private static final net.minecraft.util.ResourceLocation WHITE_TEX = new net.minecraft.util.ResourceLocation("voxelshift", "textures/misc/white.png");
    public static boolean showHud = true;

    public static void clearCache() {
        DUMMY_CACHE.clear();
        DUMMY_ID_CACHE.clear();
        ELYTRA_STATES.clear();
    }

    public static LivingEntity getOrCreateDummy(UUID key, EntityType<?> type, World level) {
        if (key == null || type == null || level == null) return null;
        String want = String.valueOf(net.minecraft.util.registry.Registry.ENTITY_TYPE.getKey(type));
        LivingEntity cur = DUMMY_CACHE.get(key);
        if (cur != null && cur.level == level && want.equals(DUMMY_ID_CACHE.get(key))) {
            return cur;
        }
        try {
            Entity created = type.create(level);
            if (created instanceof LivingEntity) {
                LivingEntity lv = (LivingEntity) created;
                DUMMY_CACHE.put(key, lv);
                DUMMY_ID_CACHE.put(key, want);
                return lv;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static boolean renderMorphedPlayer(
            AbstractClientPlayerEntity player, float entityYaw, float partialTick,
            MatrixStack poseStack, IRenderTypeBuffer buffer, int packedLight
    ) {
        if (rendering || player == null) return false;
        net.minecraft.item.ItemStack chest = player.getItemBySlot(net.minecraft.inventory.EquipmentSlotType.CHEST);
        boolean wearingElytra = !chest.isEmpty() && chest.getItem() == net.minecraft.item.Items.ELYTRA;
        long nowE = System.currentTimeMillis();
        ElytraLiteState est = ELYTRA_STATES.get(player.getUUID());
        boolean flyingNow = wearingElytra && player.isFallFlying();
        if (flyingNow || est != null) {
            if (est == null) {
                est = new ElytraLiteState();
                est.lastFrameMs = nowE;
                ELYTRA_STATES.put(player.getUUID(), est);
            }
            float dtE = est.lastFrameMs > 0L ? Math.min(0.05F, Math.max(0.0F, (nowE - est.lastFrameMs) * 0.001F)) : 0.016F;
            est.lastFrameMs = nowE;
            if (flyingNow) est.lastFlyMs = nowE;
            boolean effFly = flyingNow || (!player.isOnGround() && est.lastFlyMs > 0L && (nowE - est.lastFlyMs) < 400L);
            if (effFly) {
                est.blend = Math.min(1.0F, est.blend + dtE / 0.38F);
                est.stardustAge += dtE * (0.46F + 0.34F * est.smoothSpd);
            } else {
                est.blend = Math.max(0.0F, est.blend - dtE / 0.58F);
                est.stardustAge += dtE * 0.25F;
            }
            if (est.blend > 0.01F) {
                renderElytraParticleFlight(player, est, poseStack, buffer, packedLight);
                if (est.blend >= 0.22F) return true;
            } else if (!effFly) {
                ELYTRA_STATES.remove(player.getUUID());
            }
        }
        MorphData data = MorphManager.getClient(player.getUUID());
        if (data == null || data.isHuman()) return false;
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return false;

        LivingEntity dummy = getOrCreateDummy(player.getUUID(), type, player.level);
        if (dummy == null) return false;

        syncDummy(dummy, player, data);
        rendering = true;
        try {
            poseStack.pushPose();
            float sc = data.scale();
            if (Math.abs(sc - 1.0F) > 0.002F) {
                poseStack.scale(sc, sc, sc);
            }
            EntityRendererManager disp = Minecraft.getInstance().getEntityRenderDispatcher();
            disp.render(dummy, 0.0, 0.0, 0.0, entityYaw, partialTick, poseStack, buffer, packedLight);
            poseStack.popPose();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            rendering = false;
        }
    }

    private static void syncDummy(LivingEntity dummy, AbstractClientPlayerEntity player, MorphData data) {
        dummy.setPosRaw(player.getX(), player.getY(), player.getZ());
        dummy.xo = player.xo;
        dummy.yo = player.yo;
        dummy.zo = player.zo;
        dummy.yRot = player.yRot;
        dummy.yRotO = player.yRotO;
        dummy.xRot = player.xRot;
        dummy.xRotO = player.xRotO;
        dummy.yBodyRot = player.yBodyRot;
        dummy.yBodyRotO = player.yBodyRotO;
        dummy.yHeadRot = player.yHeadRot;
        dummy.yHeadRotO = player.yHeadRotO;
        dummy.animationSpeed = player.animationSpeed;
        dummy.animationSpeedOld = player.animationSpeedOld;
        dummy.animationPosition = player.animationPosition;
        dummy.attackAnim = player.attackAnim;
        dummy.oAttackAnim = player.oAttackAnim;
        dummy.hurtTime = player.hurtTime;
        dummy.hurtDuration = player.hurtDuration;
        dummy.deathTime = player.deathTime;
        dummy.tickCount = player.tickCount;
        dummy.setOnGround(player.isOnGround());
        dummy.setShiftKeyDown(player.isShiftKeyDown());
        dummy.setSwimming(player.isSwimming());
        dummy.setItemSlot(net.minecraft.inventory.EquipmentSlotType.CHEST, player.getItemBySlot(net.minecraft.inventory.EquipmentSlotType.CHEST).copy());
        if (dummy instanceof AgeableEntity) {
            ((AgeableEntity) dummy).setAge(data.baby() ? -24000 : 0);
        } else if (dummy instanceof ZombieEntity) {
            ((ZombieEntity) dummy).setBaby(data.baby());
        }
    }

    private static void renderElytraParticleFlight(
            AbstractClientPlayerEntity player, ElytraLiteState est,
            MatrixStack poseStack, IRenderTypeBuffer buffer, int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (player == mc.player && mc.options.getCameraType().isFirstPerson() && mc.screen == null) return;
        com.mojang.blaze3d.vertex.IVertexBuilder vc = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(WHITE_TEX));
        MatrixStack.Entry entry = poseStack.last();
        net.minecraft.util.math.vector.Vector3d vel = player.getDeltaMovement();
        float timeSec = (System.currentTimeMillis() % 1000000L) * 0.001F;
        float vx = (float) vel.x, vy = (float) vel.y, vz = (float) vel.z;
        float spd = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        est.smoothSpd = est.smoothSpd * 0.95F + Math.min(2.0F, Math.max(0.30F, spd)) * 0.05F;
        float fx = spd > 0.05F ? vx / spd : 0.0F;
        float fy = spd > 0.05F ? vy / spd : -0.15F;
        float fz = spd > 0.05F ? vz / spd : 1.0F;
        float rx = -fz, rz = fx;
        float rLen = (float) Math.sqrt(rx * rx + rz * rz);
        if (rLen < 0.001F) { rx = 1.0F; rz = 0.0F; } else { rx /= rLen; rz /= rLen; }
        float ux = -rz * fy;
        float uy = rz * fx - rx * fz;
        float uz = rx * fy;
        float scatter = est.blend;
        float age = est.stardustAge;
        float trailScale = 0.85F + 0.22F * est.smoothSpd;

        for (int i = 0; i < 360; i++) {
            float h1 = ((i * 73 + 11) % 101) / 101.0F;
            float h2 = ((i * 37 + 19) % 97) / 97.0F;
            float h3 = ((i * 53 + 7) % 89) / 89.0F;
            float h4 = ((i * 83 + 29) % 83) / 83.0F;
            float h5 = ((i * 41 + 3) % 79) / 79.0F;
            float h6 = ((i * 67 + 17) % 73) / 73.0F;

            float life = (age * (0.38F + h5 * 0.65F) + h1 * 17.3F) % 1.0F;
            if (life < 0.0F) life += 1.0F;
            float driftLat = ((h1 + h6) - 1.0F) * (1.8F + h2 * 2.4F);
            float driftVert = ((h3 + h5) - 1.0F) * (1.4F + h4 * 1.9F);
            float driftBack = (0.35F + (h2 * 0.55F + h6 * 0.45F) * 5.2F) * trailScale;
            float wLat = net.minecraft.util.math.MathHelper.sin(timeSec * (1.0F + h1 * 2.1F) + h2 * 41.0F) * 0.36F;
            float wVert = net.minecraft.util.math.MathHelper.cos(timeSec * (1.2F + h4 * 1.9F) + h6 * 37.0F) * 0.32F;

            float lat = ((h2 - 0.5F) * 0.8F + driftLat * life + wLat * (0.2F + life * 0.85F)) * scatter;
            float vert = ((h3 - 0.5F) * 0.7F + driftVert * life + wVert * (0.2F + life * 0.85F)) * scatter;
            float back = (driftBack * life) * scatter;

            float cx = -fx * back + rx * lat + ux * vert;
            float cy = 0.75F - fy * back + uy * vert;
            float cz = -fz * back + rz * lat + uz * vert;

            float twinkle = 0.58F + 0.42F * net.minecraft.util.math.MathHelper.sin(timeSec * (3.5F + h5 * 6.0F) + h6 * 47.0F);
            float env = Math.min(1.0F, life / 0.12F) * Math.min(1.0F, Math.max(0.0F, (1.0F - life) / 0.25F));
            float h = (0.016F + 0.020F * h6) * (0.76F + 0.32F * twinkle);
            boolean star = h5 > 0.58F;
            int rCol = star ? 255 : (int) (110 + h1 * 125);
            int gCol = star ? (h6 > 0.5F ? 250 : 240) : (int) (130 + h2 * 105);
            int bCol = star ? (h6 > 0.5F ? 255 : 205) : (int) (155 + h3 * 90);
            int aCol = (int) (240.0F * Math.min(1.0F, Math.max(0.0F, env * scatter * (0.70F + 0.30F * twinkle))));
            if (aCol > 8) {
                emitMiniCube(entry, vc, cx, cy, cz, h, rCol, gCol, bCol, aCol, (star && twinkle > 0.70F) ? 0x00F000F0 : packedLight);
            }
        }
    }

    private static void emitMiniCube(
            MatrixStack.Entry entry, com.mojang.blaze3d.vertex.IVertexBuilder vc,
            float cx, float cy, float cz, float h,
            int r, int g, int b, int a, int light
    ) {
        float x0 = cx - h, x1 = cx + h, y0 = cy - h, y1 = cy + h, z0 = cz - h, z1 = cz + h;
        quad(entry, vc, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a, light, 0, 1, 0);
        quad(entry, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, r, g, b, a, light, 0, -1, 0);
        quad(entry, vc, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, r, g, b, a, light, 0, 0, -1);
        quad(entry, vc, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, r, g, b, a, light, 0, 0, 1);
        quad(entry, vc, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, r, g, b, a, light, -1, 0, 0);
        quad(entry, vc, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, r, g, b, a, light, 1, 0, 0);
    }

    private static void quad(
            MatrixStack.Entry entry, com.mojang.blaze3d.vertex.IVertexBuilder vc,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            int r, int g, int b, int a, int light, float nx, float ny, float nz
    ) {
        vc.vertex(entry.pose(), x0, y0, z0).color(r, g, b, a).uv(0, 0).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(entry.normal(), nx, ny, nz).endVertex();
        vc.vertex(entry.pose(), x1, y1, z1).color(r, g, b, a).uv(0, 1).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(entry.normal(), nx, ny, nz).endVertex();
        vc.vertex(entry.pose(), x2, y2, z2).color(r, g, b, a).uv(1, 1).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(entry.normal(), nx, ny, nz).endVertex();
        vc.vertex(entry.pose(), x3, y3, z3).color(r, g, b, a).uv(1, 0).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(entry.normal(), nx, ny, nz).endVertex();
    }
}
