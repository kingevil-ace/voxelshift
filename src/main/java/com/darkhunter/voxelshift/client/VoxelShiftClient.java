package com.darkhunter.voxelshift.client;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import com.mojang.blaze3d.platform.GlStateManager;
import net.fabricmc.api.ClientModInitializer;
import net.legacyfabric.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.legacyfabric.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.legacyfabric.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.legacyfabric.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.PacketByteBuf;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.input.Keyboard;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class VoxelShiftClient implements ClientModInitializer {
    private static final String CAT = "key.categories.voxelshift";
    private static final Map<UUID, LivingEntity> DUMMY_CACHE = new ConcurrentHashMap<UUID, LivingEntity>();
    private static final Map<UUID, String> DUMMY_ID = new ConcurrentHashMap<UUID, String>();
    private static boolean rendering = false;
    private static boolean showHud = true;
    private static final Map<UUID, Boolean> ELYTRA_WORN = new ConcurrentHashMap<UUID, Boolean>();
    private static final Map<UUID, Long> ELYTRA_LAST_WORN_MS = new ConcurrentHashMap<UUID, Long>();
    private static final class ElytraLiteState {
        long lastFrameMs;
        long lastFlyMs;
        float blend;
        float stardustAge;
        float smoothSpd = 0.65F;
    }
    private static final Map<UUID, ElytraLiteState> ELYTRA_STATES = new ConcurrentHashMap<UUID, ElytraLiteState>();

    private static KeyBinding keyOpenMenu;
    private static KeyBinding keySkill;
    private static KeyBinding keyQuickMorph;
    private static KeyBinding keyScaleDown;
    private static KeyBinding keyScaleUp;
    private static KeyBinding keyToggleBaby;
    private static KeyBinding keyRide;
    private static KeyBinding keyToggleHud;

    @Override
    public void onInitializeClient() {
        keyOpenMenu = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.open_menu", Keyboard.KEY_M, CAT));
        keySkill = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.primary_skill", Keyboard.KEY_Z, CAT));
        keyQuickMorph = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.quick_morph", Keyboard.KEY_B, CAT));
        keyScaleDown = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.scale_down", Keyboard.KEY_LBRACKET, CAT));
        keyScaleUp = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.scale_up", Keyboard.KEY_RBRACKET, CAT));
        keyToggleBaby = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.toggle_baby", Keyboard.KEY_V, CAT));
        keyRide = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.ride_target", Keyboard.KEY_K, CAT));
        keyToggleHud = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.voxelshift.toggle_hud", Keyboard.KEY_RMENU, CAT));

        ClientPlayNetworking.registerGlobalReceiver(VoxelShiftMod.CH_SYNC, (client, handler, buf, responseSender) -> {
            final UUID uuid = buf.readUuid();
            final MorphData data = MorphData.read(buf);
            client.submit(() -> onSync(uuid, data));
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            MorphManager.clearClientStates();
            DUMMY_CACHE.clear();
            DUMMY_ID.clear();
            ELYTRA_WORN.clear();
            ELYTRA_LAST_WORN_MS.clear();
            ELYTRA_STATES.clear();
        });
    }

    public static void sendAction(int actionId, String str, float fl, boolean bl) {
        if (ClientPlayNetworking.canSend(VoxelShiftMod.CH_ACTION)) {
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeVarInt(actionId);
            buf.writeString(str == null ? "" : str);
            buf.writeFloat(fl);
            buf.writeBoolean(bl);
            ClientPlayNetworking.send(VoxelShiftMod.CH_ACTION, buf);
        }
    }

    private static void onSync(UUID uuid, MorphData data) {
        MinecraftClient mc = MinecraftClient.getInstance();
        MorphManager.setClientState(uuid, data);
        if (mc.world != null) {
            PlayerEntity p = mc.world.getPlayerByUuid(uuid);
            if (p != null) {
                MorphManager.applyDimensions(p, data);
                if (mc.player != null && uuid.equals(mc.player.getUuid()) && !p.abilities.creativeMode && !p.isSpectator()) {
                    boolean fly = !data.isHuman() && MorphTraits.of(data.entityKey(), mc.world).canFly;
                    p.abilities.allowFlying = fly;
                    if (!fly) p.abilities.flying = false;
                }
            }
        }
    }

    public static LivingEntity getOrCreateDummy(UUID key, Identifier id, World world) {
        if (key == null || id == null || world == null) return null;
        String want = id.toString();
        LivingEntity cur = DUMMY_CACHE.get(key);
        if (cur != null && cur.world == world && want.equals(DUMMY_ID.get(key))) return cur;
        try {
            Entity created = EntityType.createInstanceFromId(id, world);
            if (created instanceof LivingEntity) {
                LivingEntity lv = (LivingEntity) created;
                DUMMY_CACHE.put(key, lv);
                DUMMY_ID.put(key, want);
                return lv;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void onClientTick(MinecraftClient mc) {
        if (mc == null || mc.player == null || mc.world == null) return;
        tickElytraParticles(mc);
        MorphData cur = MorphManager.getClient(mc.player.getUuid());
        if (!cur.isDefaultHuman()) {
            MorphManager.applyDimensions(mc.player, cur);
        }
        if (keyOpenMenu != null && keyOpenMenu.wasPressed()) mc.setScreen(new MorphCatalogScreen());
        if (keySkill != null && keySkill.wasPressed()) sendAction(MorphManager.ACTION_SKILL, "", 0.0F, false);
        if (keyQuickMorph != null && keyQuickMorph.wasPressed()) {
            LivingEntity target = findLookTarget(mc.player);
            if (target != null) {
                Identifier id = EntityType.getId(target);
                if (id != null) {
                    sendAction(MorphManager.ACTION_MORPH, id.toString(), cur.scale(), target.isBaby());
                }
            } else {
                sendAction(MorphManager.ACTION_UNMORPH, "", 1.0F, false);
            }
        }
        if (keyScaleDown != null && keyScaleDown.wasPressed()) {
            sendAction(MorphManager.ACTION_SCALE, "", Math.max(MorphData.MIN_SCALE, cur.scale() * 0.75F), false);
        }
        if (keyScaleUp != null && keyScaleUp.wasPressed()) {
            sendAction(MorphManager.ACTION_SCALE, "", Math.min(MorphData.MAX_SCALE, cur.scale() * 1.333F), false);
        }
        if (keyToggleBaby != null && keyToggleBaby.wasPressed()) sendAction(MorphManager.ACTION_BABY, "", 0.0F, false);
        if (keyRide != null && keyRide.wasPressed()) sendAction(MorphManager.ACTION_RIDE, "", 0.0F, false);
        if (keyToggleHud != null && keyToggleHud.wasPressed()) showHud = !showHud;
    }

    public static boolean renderMorphedPlayer(
            AbstractClientPlayerEntity player, double x, double y, double z, float yaw, float tickDelta
    ) {
        if (rendering || player == null) return false;
        net.minecraft.item.ItemStack chest = player.getStack(net.minecraft.entity.EquipmentSlot.CHEST);
        boolean wearingElytra = !chest.isEmpty() && chest.getItem() == net.minecraft.item.Items.ELYTRA;
        long nowE = System.currentTimeMillis();
        ElytraLiteState est = ELYTRA_STATES.get(player.getUuid());
        boolean flyingNow = wearingElytra && player.method_13055();
        if (flyingNow || est != null) {
            if (est == null) {
                est = new ElytraLiteState();
                est.lastFrameMs = nowE;
                ELYTRA_STATES.put(player.getUuid(), est);
            }
            float dtE = est.lastFrameMs > 0L ? Math.min(0.05F, Math.max(0.0F, (nowE - est.lastFrameMs) * 0.001F)) : 0.016F;
            est.lastFrameMs = nowE;
            if (flyingNow) est.lastFlyMs = nowE;
            boolean effFly = flyingNow || (!player.onGround && est.lastFlyMs > 0L && (nowE - est.lastFlyMs) < 400L);
            if (effFly) {
                est.blend = Math.min(1.0F, est.blend + dtE / 0.38F);
                est.stardustAge += dtE * (0.46F + 0.34F * est.smoothSpd);
            } else {
                est.blend = Math.max(0.0F, est.blend - dtE / 0.58F);
                est.stardustAge += dtE * 0.25F;
            }
            if (est.blend > 0.01F) {
                renderElytraParticleCloud(player, x, y, z, est);
                if (est.blend >= 0.22F) return true;
            } else if (!effFly) {
                ELYTRA_STATES.remove(player.getUuid());
            }
        }
        MorphData data = MorphManager.getClient(player.getUuid());
        if (data.isHuman()) return false;
        LivingEntity dummy = getOrCreateDummy(player.getUuid(), data.entityKey(), player.world);
        if (dummy == null) return false;

        syncDummy(dummy, player, data);
        rendering = true;
        try {
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            float sc = data.scale();
            if (Math.abs(sc - 1.0F) > 0.002F) GlStateManager.scale(sc, sc, sc);
            MinecraftClient.getInstance().getEntityRenderManager().method_12446(dummy, 0.0, 0.0, 0.0, yaw, tickDelta, false);
            GlStateManager.popMatrix();
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            rendering = false;
        }
    }

    public static void renderHud() {
        if (!showHud) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        MorphData data = MorphManager.getClient(mc.player.getUuid());
        if (data.isDefaultHuman()) return;

        String name = data.isHuman() ? "Human" : MorphTraits.prettyName(data.entityKey());
        if (data.baby() && !data.isHuman()) name = "Baby " + name;
        String scaleTxt = data.hasCustomScale() ? (" " + MorphData.formatScale(data.scale()) + "x") : "";
        String line1 = "VoxelShift Lite: " + name + scaleTxt;
        String line2;
        if (!data.isHuman()) {
            MorphTraits.Profile p = MorphTraits.of(data.entityKey(), mc.world);
            line2 = data.cooldownTicks() > 0
                    ? ("[Z] " + p.skillName + " (" + ((data.cooldownTicks() + 19) / 20) + "s)")
                    : ("[Z] " + p.skillName + " READY");
        } else {
            line2 = "";
        }
        int w = Math.max(mc.textRenderer.getStringWidth(line1), mc.textRenderer.getStringWidth(line2)) + 14;
        DrawableHelper.fill(6, 6, 6 + w, 32, 0xB8111827);
        DrawableHelper.fill(6, 6, 8, 32, 0xFF38BDF8);
        mc.textRenderer.drawWithShadow(line1, 12, 10, 0xFFF8FAFC);
        mc.textRenderer.drawWithShadow(line2, 12, 20, data.cooldownTicks() > 0 ? 0xFFFBBF24 : 0xFF38BDF8);
    }

    private static void syncDummy(LivingEntity d, PlayerEntity p, MorphData data) {
        d.x = p.x; d.y = p.y; d.z = p.z;
        d.prevX = p.prevX; d.prevY = p.prevY; d.prevZ = p.prevZ;
        d.prevTickX = p.prevTickX; d.prevTickY = p.prevTickY; d.prevTickZ = p.prevTickZ;
        d.yaw = p.yaw; d.prevYaw = p.prevYaw;
        d.pitch = p.pitch; d.prevPitch = p.prevPitch;
        d.bodyYaw = p.bodyYaw; d.prevBodyYaw = p.prevBodyYaw;
        d.headYaw = p.headYaw; d.prevHeadYaw = p.prevHeadYaw;
        d.handSwingProgress = p.handSwingProgress; d.lastHandSwingProgress = p.lastHandSwingProgress;
        d.hurtTime = p.hurtTime; d.maxHurtTime = p.maxHurtTime;
        d.deathTime = p.deathTime; d.ticksAlive = p.ticksAlive;
        d.onGround = p.onGround; d.setSneaking(p.isSneaking());
        d.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, p.getStack(net.minecraft.entity.EquipmentSlot.CHEST).copy());
        if (d instanceof PassiveEntity) ((PassiveEntity) d).setAge(data.baby() ? -24000 : 0);
        else if (d instanceof ZombieEntity) ((ZombieEntity) d).setBaby(data.baby());
    }

    private static LivingEntity findLookTarget(PlayerEntity player) {
        Vec3d eye = player.getCameraPosVec(1.0F);
        Vec3d look = player.getRotationVector(1.0F).normalize();
        Box box = player.getBoundingBox().expand(16.0);
        LivingEntity best = null;
        double bestDist = 256.0;
        for (LivingEntity e : player.world.getEntitiesInBox(LivingEntity.class, box)) {
            if (e == player || !e.isAlive()) continue;
            Vec3d to = e.getCameraPosVec(1.0F).subtract(eye).normalize();
            double d = e.squaredDistanceTo(player);
            if (to.dotProduct(look) > 0.90 && d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    private static void tickElytraParticles(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        for (PlayerEntity p : mc.world.playerEntities) {
            net.minecraft.item.ItemStack chest = p.getStack(net.minecraft.entity.EquipmentSlot.CHEST);
            boolean wearing = !chest.isEmpty() && chest.getItem() == net.minecraft.item.Items.ELYTRA;
            Boolean prev = ELYTRA_WORN.get(p.getUuid());
            Long lastWorn = ELYTRA_LAST_WORN_MS.get(p.getUuid());
            if (wearing) {
                boolean freshEquip = (prev != null && !prev) && (lastWorn == null || (now - lastWorn) > 500L) && !p.method_13055();
                ELYTRA_WORN.put(p.getUuid(), true);
                ELYTRA_LAST_WORN_MS.put(p.getUuid(), now);
                if (freshEquip) {
                    for (int i = 0; i < 16; i++) {
                        double ox = (p.getRandom().nextDouble() - 0.5) * 0.95;
                        double oy = 0.55 + p.getRandom().nextDouble() * 0.95;
                        double oz = (p.getRandom().nextDouble() - 0.5) * 0.95;
                        mc.world.addParticle(net.minecraft.client.particle.ParticleType.END_ROD, p.x + ox, p.y + oy, p.z + oz, ox * 0.08, 0.03, oz * 0.08);
                    }
                }
            } else if (lastWorn == null || (now - lastWorn) > 500L) {
                ELYTRA_WORN.put(p.getUuid(), false);
            }
            if (wearing && p.method_13055()) {
                for (int i = 0; i < 6; i++) {
                    double ox = (p.getRandom().nextDouble() - 0.5) * 4.4;
                    double oy = (p.getRandom().nextDouble() - 0.5) * 3.0 + 0.6;
                    double oz = (p.getRandom().nextDouble() - 0.5) * 4.4;
                    double trail = 0.6 + p.getRandom().nextDouble() * 2.4;
                    mc.world.addParticle(
                            net.minecraft.client.particle.ParticleType.END_ROD,
                            p.x + ox - p.velocityX * trail, p.y + oy - p.velocityY * trail, p.z + oz - p.velocityZ * trail,
                            (p.getRandom().nextDouble() - 0.5) * 0.06, (p.getRandom().nextDouble() - 0.5) * 0.05, (p.getRandom().nextDouble() - 0.5) * 0.06
                    );
                }
            }
        }
    }

    private static void renderElytraParticleCloud(AbstractClientPlayerEntity player, double x, double y, double z, ElytraLiteState est) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (player == mc.player && mc.options.perspective == 0 && mc.currentScreen == null) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.disableTexture();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(770, 771, 1, 0);
        net.minecraft.client.render.Tessellator tess = net.minecraft.client.render.Tessellator.getInstance();
        net.minecraft.client.render.BufferBuilder bb = tess.getBuffer();
        bb.begin(org.lwjgl.opengl.GL11.GL_QUADS, net.minecraft.client.render.VertexFormats.POSITION_COLOR);
        float timeSec = (System.currentTimeMillis() % 1000000L) * 0.001F;
        float vx = (float) player.velocityX, vy = (float) player.velocityY, vz = (float) player.velocityZ;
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
        for (int i = 0; i < 320; i++) {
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
            float wLat = (float) Math.sin(timeSec * (1.0F + h1 * 2.1F) + h2 * 41.0F) * 0.36F;
            float wVert = (float) Math.cos(timeSec * (1.2F + h4 * 1.9F) + h6 * 37.0F) * 0.32F;
            float lat = ((h2 - 0.5F) * 0.8F + driftLat * life + wLat * (0.2F + life * 0.85F)) * scatter;
            float vert = ((h3 - 0.5F) * 0.7F + driftVert * life + wVert * (0.2F + life * 0.85F)) * scatter;
            float back = (driftBack * life) * scatter;
            float cx = -fx * back + rx * lat + ux * vert;
            float cy = 0.75F - fy * back + uy * vert;
            float cz = -fz * back + rz * lat + uz * vert;
            float twinkle = 0.58F + 0.42F * (float) Math.sin(timeSec * (3.5F + h5 * 6.0F) + h6 * 47.0F);
            float env = Math.min(1.0F, life / 0.12F) * Math.min(1.0F, Math.max(0.0F, (1.0F - life) / 0.25F));
            float h = (0.016F + 0.020F * h6) * (0.76F + 0.32F * twinkle);
            boolean star = h5 > 0.58F;
            int rCol = star ? 255 : (int) (110 + h1 * 125);
            int gCol = star ? (h6 > 0.5F ? 250 : 240) : (int) (130 + h2 * 105);
            int bCol = star ? (h6 > 0.5F ? 255 : 205) : (int) (155 + h3 * 90);
            int aCol = (int) (240.0F * Math.min(1.0F, Math.max(0.0F, env * scatter * (0.70F + 0.30F * twinkle))));
            if (aCol <= 8) continue;
            float x0 = cx - h, x1 = cx + h, y0 = cy - h, y1 = cy + h, z0 = cz - h, z1 = cz + h;
            bb.vertex(x0, y1, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y1, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y1, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y1, z0).color(rCol, gCol, bCol, aCol).next();
            bb.vertex(x0, y0, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y0, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y0, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y0, z1).color(rCol, gCol, bCol, aCol).next();
            bb.vertex(x1, y1, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y0, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y0, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y1, z0).color(rCol, gCol, bCol, aCol).next();
            bb.vertex(x0, y1, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y0, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y0, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y1, z1).color(rCol, gCol, bCol, aCol).next();
            bb.vertex(x0, y1, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y0, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y0, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x0, y1, z1).color(rCol, gCol, bCol, aCol).next();
            bb.vertex(x1, y1, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y0, z1).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y0, z0).color(rCol, gCol, bCol, aCol).next(); bb.vertex(x1, y1, z0).color(rCol, gCol, bCol, aCol).next();
        }
        tess.draw();
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture();
        GlStateManager.popMatrix();
    }
}
