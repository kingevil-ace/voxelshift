package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.mixin.EntityBoundsInvoker;
import net.legacyfabric.fabric.api.networking.v1.PacketByteBufs;
import net.legacyfabric.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.AttributeModifier;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.DragonFireballEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.entity.thrown.SnowballEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.client.sound.SoundCategory;
import net.minecraft.sound.Sound;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Identifier;
import net.minecraft.util.PacketByteBuf;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphManager {
    public static final int ACTION_UNMORPH = 0;
    public static final int ACTION_MORPH = 1;
    public static final int ACTION_SCALE = 2;
    public static final int ACTION_BABY = 3;
    public static final int ACTION_SKILL = 4;
    public static final int ACTION_RIDE = 5;
    public static final int ACTION_RANDOM = 6;

    private static final Map<UUID, MorphData> SERVER_STATES = new ConcurrentHashMap<UUID, MorphData>();
    private static final Map<UUID, MorphData> CLIENT_STATES = new ConcurrentHashMap<UUID, MorphData>();

    private static final UUID MOD_HEALTH = UUID.nameUUIDFromBytes("voxelshift:lite_hp".getBytes());
    private static final UUID MOD_SPEED = UUID.nameUUIDFromBytes("voxelshift:lite_speed".getBytes());
    private static final UUID MOD_DAMAGE = UUID.nameUUIDFromBytes("voxelshift:lite_dmg".getBytes());
    private static final UUID MOD_ARMOR = UUID.nameUUIDFromBytes("voxelshift:lite_armor".getBytes());
    private static final UUID MOD_SCALE_HP = UUID.nameUUIDFromBytes("voxelshift:lite_scale_hp".getBytes());

    public static MorphData get(PlayerEntity player) {
        if (player == null) return MorphData.HUMAN;
        return (player.world != null && player.world.isClient)
                ? getClient(player.getUuid())
                : getServer(player.getUuid());
    }

    public static MorphData getServer(UUID uuid) {
        return uuid == null ? MorphData.HUMAN : SERVER_STATES.getOrDefault(uuid, MorphData.HUMAN);
    }

    public static MorphData getClient(UUID uuid) {
        return uuid == null ? MorphData.HUMAN : CLIENT_STATES.getOrDefault(uuid, MorphData.HUMAN);
    }

    public static void setClientState(UUID uuid, MorphData data) {
        if (uuid == null) return;
        if (data == null || data.isDefaultHuman()) CLIENT_STATES.remove(uuid);
        else CLIENT_STATES.put(uuid, data);
    }

    public static void clearClientStates() { CLIENT_STATES.clear(); }
    public static void clearServerPlayer(UUID uuid) { if (uuid != null) SERVER_STATES.remove(uuid); }

    public static void applyDimensions(PlayerEntity player, MorphData data) {
        if (player == null || data == null) return;
        float w = 0.6F;
        float h = 1.8F;
        if (!data.isHuman()) {
            MorphTraits.Profile prof = MorphTraits.of(data.entityKey(), player.world);
            float bm = data.baby() ? 0.55F : 1.0F;
            w = prof.width * bm;
            h = prof.height * bm;
        }
        float sc = data.scale();
        float fw = MathHelper.clamp(w * sc, 0.12F, 12.0F);
        float fh = MathHelper.clamp(h * sc, 0.15F, 24.0F);
        if (Math.abs(player.width - fw) > 0.02F || Math.abs(player.height - fh) > 0.02F) {
            ((EntityBoundsInvoker) player).voxelshift$setBounds(fw, fh);
            double hw = fw * 0.5;
            player.setBoundingBox(new Box(player.x - hw, player.y, player.z - hw, player.x + hw, player.y + fh, player.z + hw));
        }
    }

    public static void sendSync(ServerPlayerEntity target, UUID morphedUuid, MorphData data) {
        if (target == null || morphedUuid == null || data == null) return;
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeUuid(morphedUuid);
        data.write(buf);
        ServerPlayNetworking.send(target, VoxelShiftMod.CH_SYNC, buf);
    }

    public static void broadcastSync(ServerPlayerEntity subject, MorphData data) {
        if (subject == null || subject.server == null) return;
        for (ServerPlayerEntity sp : subject.server.getPlayerManager().getPlayers()) {
            sendSync(sp, subject.getUuid(), data);
        }
    }

    public static void handleAction(ServerPlayerEntity player, int actionId, String str, float fl, boolean bl) {
        if (player == null || !player.isAlive()) return;
        MorphData cur = getServer(player.getUuid());
        if (actionId == ACTION_UNMORPH) {
            applyMorph(player, MorphData.HUMAN, true);
        } else if (actionId == ACTION_MORPH) {
            Identifier id = new Identifier(str);
            if (EntityType.isValid(id)) {
                float sc = fl > 0.0F ? fl : cur.scale();
                applyMorph(player, new MorphData(id.toString(), sc, bl, 0), true);
            }
        } else if (actionId == ACTION_SCALE) {
            applyMorph(player, cur.withScale(fl), false);
        } else if (actionId == ACTION_BABY) {
            if (!cur.isHuman()) {
                MorphData next = cur.withBaby(!cur.baby());
                applyMorph(player, next, false);
            }
        } else if (actionId == ACTION_SKILL) {
            executeSkill(player, cur);
        } else if (actionId == ACTION_RIDE) {
            tryRideLookTarget(player);
        } else if (actionId == ACTION_RANDOM) {
            List<Identifier> all = MorphTraits.getAllLivingEntities();
            if (!all.isEmpty()) {
                Identifier pick = all.get(player.getRandom().nextInt(all.size()));
                applyMorph(player, new MorphData(pick.toString(), cur.scale(), false, 0), true);
            }
        }
    }

    public static void applyMorph(ServerPlayerEntity player, MorphData next, boolean announce) {
        if (player == null) return;
        MorphData clean = next == null ? MorphData.HUMAN : next;
        if (clean.isDefaultHuman()) SERVER_STATES.remove(player.getUuid());
        else SERVER_STATES.put(player.getUuid(), clean);

        applyAttributesAndFlight(player, clean);
        applyDimensions(player, clean);
        broadcastSync(player, clean);

        if (announce && player.world instanceof ServerWorld) {
            playSoundById(player.world, player.x, player.y, player.z, "entity.endermen.teleport", 0.6F, 1.35F);
            if (clean.isHuman()) {
            } else {
                player.sendMessage(new LiteralText("§bMorphed: §f" + MorphTraits.prettyName(clean.entityKey())
                        + " §7[" + Math.round(player.getMaxHealth()) + " HP]"), true);
            }
        }
    }

    public static void applyAttributesAndFlight(ServerPlayerEntity player, MorphData data) {
        float oldMax = Math.max(1.0F, player.getMaxHealth());
        float ratio = MathHelper.clamp(player.getHealth() / oldMax, 0.05F, 1.0F);
        clearMods(player);

        boolean shouldFly = false;
        float step = 0.6F;

        if (!data.isHuman()) {
            MorphTraits.Profile prof = MorphTraits.of(data.entityKey(), player.world);
            double hpDelta = prof.maxHealth - 20.0;
            if (Math.abs(hpDelta) > 0.01) putMod(player, EntityAttributes.GENERIC_MAX_HEALTH, MOD_HEALTH, hpDelta, 0);
            if (Math.abs(prof.speedMult - 1.0) > 0.01) putMod(player, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED, prof.speedMult - 1.0, 2);
            if (prof.attackBonus > 0.01) putMod(player, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_DAMAGE, prof.attackBonus, 0);
            if (prof.armorBonus > 0.01) putMod(player, EntityAttributes.GENERIC_ARMOR, MOD_ARMOR, prof.armorBonus, 0);
            step = Math.max(step, prof.stepHeight);
            shouldFly = prof.canFly;
        }
        if (data.hasCustomScale()) {
            float sc = data.scale();
            if (sc > 1.0F) {
                putMod(player, EntityAttributes.GENERIC_MAX_HEALTH, MOD_SCALE_HP, Math.min(8.0, Math.pow(sc, 0.55) - 1.0), 2);
                step = Math.max(step, Math.min(4.0F, 0.6F + (sc - 1.0F) * 0.7F));
            } else {
                putMod(player, EntityAttributes.GENERIC_MAX_HEALTH, MOD_SCALE_HP, Math.max(-0.75, Math.pow(sc, 0.35) - 1.0), 2);
            }
        }
        player.stepHeight = step;

        float newMax = Math.max(2.0F, player.getMaxHealth());
        player.setHealth(MathHelper.clamp(newMax * ratio, 1.0F, newMax));

        if (!player.abilities.creativeMode && !player.isSpectator()) {
            if (shouldFly && !player.abilities.allowFlying) {
                player.abilities.allowFlying = true;
                player.sendAbilitiesUpdate();
            } else if (!shouldFly && player.abilities.allowFlying) {
                player.abilities.allowFlying = false;
                player.abilities.flying = false;
                player.sendAbilitiesUpdate();
            }
        }
    }

    private static void clearMods(PlayerEntity p) {
        p.stepHeight = 0.6F;
        removeMod(p, EntityAttributes.GENERIC_MAX_HEALTH, MOD_HEALTH);
        removeMod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, MOD_SPEED);
        removeMod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, MOD_DAMAGE);
        removeMod(p, EntityAttributes.GENERIC_ARMOR, MOD_ARMOR);
        removeMod(p, EntityAttributes.GENERIC_MAX_HEALTH, MOD_SCALE_HP);
    }

    private static void putMod(PlayerEntity p, EntityAttribute attr, UUID id, double val, int op) {
        EntityAttributeInstance inst = p.initializeAttribute(attr);
        if (inst != null) {
            inst.method_13093(id);
            inst.addModifier(new AttributeModifier(id, "voxelshift_lite", val, op));
        }
    }

    private static void removeMod(PlayerEntity p, EntityAttribute attr, UUID id) {
        EntityAttributeInstance inst = p.initializeAttribute(attr);
        if (inst != null) inst.method_13093(id);
    }

    public static void tickServerPlayer(ServerPlayerEntity player) {
        if (player == null || !player.isAlive()) return;
        MorphData cur = getServer(player.getUuid());
        if (!cur.isDefaultHuman()) {
            applyDimensions(player, cur);
        }
        if (cur.cooldownTicks() > 0) {
            MorphData next = cur.withCooldown(cur.cooldownTicks() - 1);
            SERVER_STATES.put(player.getUuid(), next);
            if (next.cooldownTicks() == 0 || player.ticksAlive % 5 == 0) {
                sendSync(player, player.getUuid(), next);
            }
            cur = next;
        }
        if (cur.isHuman()) return;
        MorphTraits.Profile prof = MorphTraits.of(cur.entityKey(), player.world);

        if (prof.fireImmune && player.isOnFire()) player.extinguish();
        if (prof.waterBreathing && player.isTouchingWater()) {
            player.setAir(300);
            if (player.ticksAlive % 20 == 0) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 260, 0, true, false));
            }
        }
        if (prof.wallClimb && player.horizontalCollision && !player.isSneaking()) {
            player.velocityY = 0.22;
            player.fallDistance = 0.0F;
            player.velocityModified = true;
        }
        if (prof.canFly && player.abilities.flying) {
            player.fallDistance = 0.0F;
        }
        if (prof.bouncyHop && player.onGround && !player.isTouchingWater()) {
            if (player.velocityX * player.velocityX + player.velocityZ * player.velocityZ > 0.002) {
                player.velocityY = 0.44;
                player.velocityModified = true;
            }
        }
        if (prof.sunlightBurn && !player.abilities.creativeMode && player.ticksAlive % 20 == 0
                && player.world.isDay() && !player.world.isRaining()
                && !player.isTouchingWater() && player.world.getLightLevel(new BlockPos(player.x, player.y + 1, player.z)) >= 14) {
            if (player.getStack(EquipmentSlot.HEAD).isEmpty()) {
                player.setOnFireFor(4);
            }
        }
    }

    public static void executeSkill(ServerPlayerEntity player, MorphData cur) {
        if (cur == null || cur.isHuman() || !(player.world instanceof ServerWorld)) return;
        if (cur.cooldownTicks() > 0) {
            return;
        }
        Identifier key = cur.entityKey();
        if (key == null) return;
        String p = key.getPath();
        MorphTraits.Profile prof = MorphTraits.of(key, player.world);
        ServerWorld ws = (ServerWorld) player.world;
        Vec3d eye = player.getCameraPosVec(1.0F);
        Vec3d look = player.getRotationVector(1.0F).normalize();
        float sc = Math.max(0.5F, cur.scale());
        BlockPos pos = new BlockPos(player.x, player.y, player.z);

        if ("enderman".equals(p)) {
            Vec3d end = eye.add(look.multiply(24.0));
            BlockHitResult hit = ws.rayTrace(eye, end, false, true, false);
            Vec3d dst = hit != null && hit.pos != null ? hit.pos : end;
            player.refreshPositionAfterTeleport(dst.x, dst.y + 0.2, dst.z);
            playSoundById(ws, player.x, player.y, player.z, "entity.endermen.teleport", 1.0F, 1.0F);
        } else if ("creeper".equals(p)) {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 15, 4, true, false));
            ws.createExplosion(player, player.x, player.y + 0.5, player.z, MathHelper.clamp(3.2F * sc, 2.0F, 8.0F), true);
        } else if ("blaze".equals(p)) {
            SmallFireballEntity fb = new SmallFireballEntity(ws, player, look.x, look.y, look.z);
            fb.updatePosition(eye.x + look.x, eye.y + look.y, eye.z + look.z);
            ws.spawnEntity(fb);
            playSoundById(ws, player.x, player.y, player.z, "entity.blaze.shoot", 0.9F, 1.0F);
        } else if ("ghast".equals(p)) {
            FireballEntity lf = new FireballEntity(ws, player, look.x, look.y, look.z);
            lf.explosionPower = MathHelper.clamp(Math.round(2.0F * sc), 1, 6);
            lf.updatePosition(eye.x + look.x * 1.6, eye.y + look.y * 1.6, eye.z + look.z * 1.6);
            ws.spawnEntity(lf);
            playSoundById(ws, player.x, player.y, player.z, "entity.ghast.shoot", 1.0F, 1.0F);
        } else if ("wither".equals(p)) {
            WitherSkullEntity sk = new WitherSkullEntity(ws, player, look.x, look.y, look.z);
            sk.updatePosition(eye.x + look.x * 1.2, eye.y + look.y * 1.2, eye.z + look.z * 1.2);
            ws.spawnEntity(sk);
            playSoundById(ws, player.x, player.y, player.z, "entity.wither.shoot", 1.0F, 1.0F);
        } else if ("ender_dragon".equals(p)) {
            DragonFireballEntity df = new DragonFireballEntity(ws, player, look.x, look.y, look.z);
            df.updatePosition(eye.x + look.x * 1.6, eye.y + look.y * 1.6, eye.z + look.z * 1.6);
            ws.spawnEntity(df);
            playSoundById(ws, player.x, player.y, player.z, "entity.enderdragon.shoot", 1.0F, 1.0F);
        } else if ("skeleton".equals(p) || "stray".equals(p)) {
            ArrowEntity arr = new ArrowEntity(ws, player);
            arr.setVelocity(look.x, look.y, look.z, 2.7F, 0.4F);
            ws.spawnEntity(arr);
            playSoundById(ws, player.x, player.y, player.z, "entity.skeleton.shoot", 1.0F, 1.0F);
        } else if ("snowman".equals(p)) {
            SnowballEntity sb = new SnowballEntity(ws, player);
            sb.setProperties(player, player.pitch, player.yaw, 0.0F, 1.8F, 0.5F);
            ws.spawnEntity(sb);
            playSoundById(ws, player.x, player.y, player.z, "entity.snowball.throw", 0.8F, 1.1F);
        } else if ("villager_golem".equals(p)) {
            Box box = player.getBoundingBox().expand(5.5 * Math.min(2.5, sc));
            for (LivingEntity e : ws.getEntitiesInBox(LivingEntity.class, box)) {
                if (e == player || !e.isAlive()) continue;
                e.damage(DamageSource.player(player), 10.0F * Math.min(3.0F, sc));
                e.velocityY += 0.75;
                e.velocityModified = true;
            }
            playSoundById(ws, player.x, player.y, player.z, "entity.irongolem.attack", 1.2F, 0.8F);
        } else {
            player.velocityX += look.x * 1.15;
            player.velocityY += Math.max(0.45, look.y * 0.8 + 0.4);
            player.velocityZ += look.z * 1.15;
            player.velocityModified = true;
            playSoundById(ws, player.x, player.y, player.z, "entity.enderdragon.flap", 0.7F, 1.25F);
        }

        MorphData cooled = cur.withCooldown(prof.skillCooldown);
        SERVER_STATES.put(player.getUuid(), cooled);
        sendSync(player, player.getUuid(), cooled);
    }

    private static void tryRideLookTarget(ServerPlayerEntity player) {
        if (player.getVehicle() != null) {
            player.stopRiding();
            return;
        }
        Vec3d eye = player.getCameraPosVec(1.0F);
        Vec3d look = player.getRotationVector(1.0F).normalize();
        Box box = player.getBoundingBox().expand(8.0);
        LivingEntity best = null;
        double bestDist = 64.0;
        for (LivingEntity e : player.world.getEntitiesInBox(LivingEntity.class, box)) {
            if (e == player || !e.isAlive()) continue;
            Vec3d to = e.getCameraPosVec(1.0F).subtract(eye).normalize();
            double d = e.squaredDistanceTo(player);
            if (to.dotProduct(look) > 0.82 && d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        if (best != null) {
            player.startRiding(best, true);
        }
    }

    private static void playSoundById(net.minecraft.world.World w, double x, double y, double z, String id, float vol, float pitch) {
        try {
            Sound snd = Sound.REGISTRY.get(new Identifier("minecraft", id));
            if (snd != null) w.playSound(null, x, y, z, snd, SoundCategory.PLAYERS, vol, pitch);
        } catch (Throwable ignored) {
        }
    }

    public static void syncAllToJoining(ServerPlayerEntity joining) {
        MinecraftServer srv = joining.server;
        if (srv == null) return;
        for (ServerPlayerEntity other : srv.getPlayerManager().getPlayers()) {
            MorphData d = getServer(other.getUuid());
            if (!d.isDefaultHuman()) {
                sendSync(joining, other.getUuid(), d);
            }
        }
        sendSync(joining, joining.getUuid(), getServer(joining.getUuid()));
    }
}
