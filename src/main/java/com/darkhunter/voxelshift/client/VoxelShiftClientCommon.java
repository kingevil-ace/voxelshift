package com.darkhunter.voxelshift.client;

import com.darkhunter.voxelshift.client.gui.MorphCatalogScreen;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderer;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import com.darkhunter.voxelshift.network.MorphActionIds;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

public final class VoxelShiftClientCommon {
    public static final String CAT = "key.categories.voxelshift";
    public static KeyBinding keyOpenMenu;
    public static KeyBinding keyPrimarySkill;
    public static KeyBinding keyQuickMorph;
    public static KeyBinding keyScaleDown;
    public static KeyBinding keyScaleUp;
    public static KeyBinding keyToggleBaby;
    public static KeyBinding keyRideTarget;
    public static KeyBinding keyToggleHud;
    private static final java.util.Map<UUID, Boolean> ELYTRA_WORN = new java.util.HashMap<UUID, Boolean>();
    private static final java.util.Map<UUID, Long> ELYTRA_LAST_WORN_MS = new java.util.HashMap<UUID, Long>();

    public static KeyBinding[] createKeys() {
        keyOpenMenu = new KeyBinding("key.voxelshift.open_menu", GLFW.GLFW_KEY_M, CAT);
        keyPrimarySkill = new KeyBinding("key.voxelshift.primary_skill", GLFW.GLFW_KEY_Z, CAT);
        keyQuickMorph = new KeyBinding("key.voxelshift.quick_morph", GLFW.GLFW_KEY_B, CAT);
        keyScaleDown = new KeyBinding("key.voxelshift.scale_down", GLFW.GLFW_KEY_LEFT_BRACKET, CAT);
        keyScaleUp = new KeyBinding("key.voxelshift.scale_up", GLFW.GLFW_KEY_RIGHT_BRACKET, CAT);
        keyToggleBaby = new KeyBinding("key.voxelshift.toggle_baby", GLFW.GLFW_KEY_V, CAT);
        keyRideTarget = new KeyBinding("key.voxelshift.ride_target", GLFW.GLFW_KEY_K, CAT);
        keyToggleHud = new KeyBinding("key.voxelshift.toggle_hud", GLFW.GLFW_KEY_RIGHT_ALT, CAT);
        return new KeyBinding[]{
                keyOpenMenu, keyPrimarySkill, keyQuickMorph, keyScaleDown,
                keyScaleUp, keyToggleBaby, keyRideTarget, keyToggleHud
        };
    }

    public static void onSyncReceived(UUID playerUuid, MorphData data) {
        Minecraft mc = Minecraft.getInstance();
        MorphManager.setClientState(playerUuid, data);
        if (mc.level != null) {
            PlayerEntity p = mc.level.getPlayerByUUID(playerUuid);
            if (p != null) {
                p.refreshDimensions();
                if (mc.player != null && playerUuid.equals(mc.player.getUUID()) && !p.isCreative() && !p.isSpectator()) {
                    EntityType<?> t = data.resolveEntityType();
                    boolean fly = t != null && MorphTraits.of(t).canFly;
                    p.abilities.mayfly = fly;
                    if (!fly) p.abilities.flying = false;
                }
            }
        }
    }

    public static void onDisconnect() {
        MorphManager.clearClientStates();
        MorphEntityRenderer.clearCache();
        ELYTRA_WORN.clear();
        ELYTRA_LAST_WORN_MS.clear();
    }

    public static void onClientTick(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null) return;
        tickElytraParticles(mc);
        if (keyOpenMenu != null && keyOpenMenu.consumeClick()) {
            mc.setScreen(new MorphCatalogScreen());
        }
        if (keyPrimarySkill != null && keyPrimarySkill.consumeClick()) {
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.PRIMARY_SKILL, "", 0.0F, false);
        }
        if (keyQuickMorph != null && keyQuickMorph.consumeClick()) {
            LivingEntity target = findLookedLiving(mc.player);
            if (target != null) {
                ResourceLocation id = Registry.ENTITY_TYPE.getKey(target.getType());
                if (id != null) {
                    VoxelShiftPlatform.sendActionToServer(MorphActionIds.MORPH_MOB, id.toString(),
                            MorphManager.getClient(mc.player.getUUID()).scale(), target.isBaby());
                }
            } else {
                VoxelShiftPlatform.sendActionToServer(MorphActionIds.UNMORPH, "", 1.0F, false);
            }
        }
        if (keyScaleDown != null && keyScaleDown.consumeClick()) {
            float cur = MorphManager.getClient(mc.player.getUUID()).scale();
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.SET_SCALE, "", Math.max(MorphData.MIN_SCALE, cur * 0.75F), false);
        }
        if (keyScaleUp != null && keyScaleUp.consumeClick()) {
            float cur = MorphManager.getClient(mc.player.getUUID()).scale();
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.SET_SCALE, "", Math.min(MorphData.MAX_SCALE, cur * 1.333F), false);
        }
        if (keyToggleBaby != null && keyToggleBaby.consumeClick()) {
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.TOGGLE_BABY, "", 0.0F, false);
        }
        if (keyRideTarget != null && keyRideTarget.consumeClick()) {
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.RIDE_TARGET, "", 0.0F, false);
        }
        if (keyToggleHud != null && keyToggleHud.consumeClick()) {
            MorphEntityRenderer.showHud = !MorphEntityRenderer.showHud;
        }
    }

    private static LivingEntity findLookedLiving(PlayerEntity player) {
        Vector3d eye = player.getEyePosition(1.0F);
        Vector3d look = player.getLookAngle();
        AxisAlignedBB box = player.getBoundingBox().expandTowards(look.scale(16.0)).inflate(1.5);
        LivingEntity best = null;
        double bestDist = 256.0;
        for (Entity e : player.level.getEntities(player, box)) {
            if (e instanceof LivingEntity && e.isAlive()) {
                Vector3d to = e.getEyePosition(1.0F).subtract(eye).normalize();
                double d = e.distanceToSqr(player);
                if (to.dot(look) > 0.90 && d < bestDist) {
                    bestDist = d;
                    best = (LivingEntity) e;
                }
            }
        }
        return best;
    }

    private static void tickElytraParticles(Minecraft mc) {
        long now = System.currentTimeMillis();
        for (PlayerEntity p : mc.level.players()) {
            net.minecraft.item.ItemStack chest = p.getItemBySlot(net.minecraft.inventory.EquipmentSlotType.CHEST);
            boolean wearing = !chest.isEmpty() && chest.getItem() == net.minecraft.item.Items.ELYTRA;
            Boolean prev = ELYTRA_WORN.get(p.getUUID());
            Long lastWorn = ELYTRA_LAST_WORN_MS.get(p.getUUID());
            if (wearing) {
                boolean freshEquip = (prev != null && !prev) && (lastWorn == null || (now - lastWorn) > 500L) && !p.isFallFlying();
                ELYTRA_WORN.put(p.getUUID(), true);
                ELYTRA_LAST_WORN_MS.put(p.getUUID(), now);
                if (freshEquip) {
                    for (int i = 0; i < 16; i++) {
                        double ox = (p.getRandom().nextDouble() - 0.5) * 0.95;
                        double oy = 0.55 + p.getRandom().nextDouble() * 0.95;
                        double oz = (p.getRandom().nextDouble() - 0.5) * 0.95;
                        mc.level.addParticle(net.minecraft.particles.ParticleTypes.END_ROD, p.getX() + ox, p.getY() + oy, p.getZ() + oz, ox * 0.08, 0.03, oz * 0.08);
                    }
                }
            } else if (lastWorn == null || (now - lastWorn) > 500L) {
                ELYTRA_WORN.put(p.getUUID(), false);
            }
            if (wearing && p.isFallFlying()) {
                net.minecraft.util.math.vector.Vector3d v = p.getDeltaMovement();
                for (int i = 0; i < 6; i++) {
                    double ox = (p.getRandom().nextDouble() - 0.5) * 4.4;
                    double oy = (p.getRandom().nextDouble() - 0.5) * 3.0 + 0.6;
                    double oz = (p.getRandom().nextDouble() - 0.5) * 4.4;
                    double trail = 0.6 + p.getRandom().nextDouble() * 2.4;
                    mc.level.addParticle(
                            net.minecraft.particles.ParticleTypes.END_ROD,
                            p.getX() + ox - v.x * trail, p.getY() + oy - v.y * trail, p.getZ() + oz - v.z * trail,
                            (p.getRandom().nextDouble() - 0.5) * 0.06, (p.getRandom().nextDouble() - 0.5) * 0.05, (p.getRandom().nextDouble() - 0.5) * 0.06
                    );
                }
            }
        }
    }
}
