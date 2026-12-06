package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.network.MorphActionIds;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.DragonFireball;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphManager {
    private static final Map<UUID, MorphData> SERVER_STATES = new ConcurrentHashMap<UUID, MorphData>();
    private static final Map<UUID, MorphData> CLIENT_STATES = new ConcurrentHashMap<UUID, MorphData>();

    private static final UUID MOD_HEALTH = UUID.nameUUIDFromBytes("voxelshift:lite_hp".getBytes());
    private static final UUID MOD_SPEED = UUID.nameUUIDFromBytes("voxelshift:lite_speed".getBytes());
    private static final UUID MOD_DAMAGE = UUID.nameUUIDFromBytes("voxelshift:lite_dmg".getBytes());
    private static final UUID MOD_ARMOR = UUID.nameUUIDFromBytes("voxelshift:lite_armor".getBytes());
    private static final UUID MOD_SCALE_HP = UUID.nameUUIDFromBytes("voxelshift:lite_scale_hp".getBytes());

    public static MorphData get(Player player) {
        if (player == null) return MorphData.HUMAN;
        return (player.level != null && player.level.isClientSide)
                ? getClient(player.getUUID())
                : getServer(player.getUUID());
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

    public static void clearClientStates() {
        CLIENT_STATES.clear();
    }

    public static void clearServerPlayer(UUID uuid) {
        if (uuid != null) SERVER_STATES.remove(uuid);
    }

    public static void handleAction(ServerPlayer player, int actionId, String strParam, float floatParam, boolean boolParam) {
        if (player == null || !player.isAlive()) return;
        MorphData cur = getServer(player.getUUID());
        if (actionId == MorphActionIds.UNMORPH) {
            applyMorph(player, MorphData.HUMAN, true);
        } else if (actionId == MorphActionIds.MORPH_MOB) {
            ResourceLocation id = ResourceLocation.tryParse(strParam);
            if (id != null && Registry.ENTITY_TYPE.containsKey(id)) {
                float sc = floatParam > 0.0F ? floatParam : cur.scale();
                applyMorph(player, new MorphData(id.toString(), sc, boolParam, 0), true);
            }
        } else if (actionId == MorphActionIds.SET_SCALE) {
            applyMorph(player, cur.withScale(floatParam), false);
        } else if (actionId == MorphActionIds.TOGGLE_BABY) {
            if (!cur.isHuman()) {
                MorphData next = cur.withBaby(!cur.baby());
                applyMorph(player, next, false);
            }
        } else if (actionId == MorphActionIds.PRIMARY_SKILL) {
            executePrimarySkill(player, cur);
        } else if (actionId == MorphActionIds.RIDE_TARGET) {
            tryRideLookTarget(player);
        } else if (actionId == MorphActionIds.RANDOM_MORPH) {
            List<EntityType<?>> all = MorphTraits.getAllMorphableCreatures();
            if (!all.isEmpty()) {
                EntityType<?> pick = all.get(player.getRandom().nextInt(all.size()));
                ResourceLocation key = Registry.ENTITY_TYPE.getKey(pick);
                if (key != null) {
                    applyMorph(player, new MorphData(key.toString(), cur.scale(), false, 0), true);
                }
            }
        }
    }

    public static void applyMorph(ServerPlayer player, MorphData next, boolean announce) {
        if (player == null) return;
        MorphData clean = next == null ? MorphData.HUMAN : next;
        if (clean.isDefaultHuman()) SERVER_STATES.remove(player.getUUID());
        else SERVER_STATES.put(player.getUUID(), clean);

        applyAttributesAndFlight(player, clean);
        player.refreshDimensions();
        VoxelShiftPlatform.broadcastSync(player, clean);

        if (announce && player.level instanceof ServerLevel) {
            ServerLevel sl = (ServerLevel) player.level;
            sl.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 0.9, player.getZ(), 18, 0.4, 0.5, 0.4, 0.2);
            sl.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.35F);
            if (clean.isHuman()) {
            } else {
                EntityType<?> t = clean.resolveEntityType();
                String nm = t != null ? t.getDescription().getString() : clean.entityId();
            }
        }
    }

    public static void applyAttributesAndFlight(ServerPlayer player, MorphData data) {
        float oldMax = Math.max(1.0F, player.getMaxHealth());
        float ratio = Mth.clamp(player.getHealth() / oldMax, 0.05F, 1.0F);

        clearModifiers(player);
        boolean shouldFly = false;
        float step = 0.6F;

        EntityType<?> type = data.resolveEntityType();
        if (type != null) {
            MorphTraits.Profile prof = MorphTraits.of(type);
            double hpDelta = prof.maxHealth - 20.0;
            if (Math.abs(hpDelta) > 0.01) putMod(player, Attributes.MAX_HEALTH, MOD_HEALTH, hpDelta, AttributeModifier.Operation.ADDITION);
            if (Math.abs(prof.speedMult - 1.0) > 0.01) putMod(player, Attributes.MOVEMENT_SPEED, MOD_SPEED, prof.speedMult - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL);
            if (prof.attackBonus > 0.01) putMod(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE, prof.attackBonus, AttributeModifier.Operation.ADDITION);
            if (prof.armorBonus > 0.01) putMod(player, Attributes.ARMOR, MOD_ARMOR, prof.armorBonus, AttributeModifier.Operation.ADDITION);
            step = Math.max(step, prof.stepHeight);
            shouldFly = prof.canFly;
        }

        if (data.hasCustomScale()) {
            float sc = data.scale();
            if (sc > 1.0F) {
                double hpMult = Math.min(8.0, Math.pow(sc, 0.55) - 1.0);
                putMod(player, Attributes.MAX_HEALTH, MOD_SCALE_HP, hpMult, AttributeModifier.Operation.MULTIPLY_TOTAL);
                step = Math.max(step, Math.min(4.0F, 0.6F + (sc - 1.0F) * 0.7F));
            } else {
                double hpMult = Math.max(-0.75, Math.pow(sc, 0.35) - 1.0);
                putMod(player, Attributes.MAX_HEALTH, MOD_SCALE_HP, hpMult, AttributeModifier.Operation.MULTIPLY_TOTAL);
            }
        }
        player.maxUpStep = step;

        float newMax = Math.max(2.0F, player.getMaxHealth());
        player.setHealth(Mth.clamp(newMax * ratio, 1.0F, newMax));

        if (!player.isCreative() && !player.isSpectator()) {
            if (shouldFly && !player.abilities.mayfly) {
                player.abilities.mayfly = true;
                player.abilities.setFlyingSpeed(0.065F);
                player.onUpdateAbilities();
            } else if (!shouldFly && player.abilities.mayfly) {
                player.abilities.mayfly = false;
                player.abilities.flying = false;
                player.abilities.setFlyingSpeed(0.05F);
                player.onUpdateAbilities();
            }
        }
    }

    private static void clearModifiers(Player player) {
        player.maxUpStep = 0.6F;
        removeMod(player, Attributes.MAX_HEALTH, MOD_HEALTH);
        removeMod(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);
        removeMod(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE);
        removeMod(player, Attributes.ARMOR, MOD_ARMOR);
        removeMod(player, Attributes.MAX_HEALTH, MOD_SCALE_HP);
    }

    private static void putMod(Player p, Attribute attr, UUID id, double val, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst != null) {
            inst.removeModifier(id);
            inst.addTransientModifier(new AttributeModifier(id, "voxelshift_lite", val, op));
        }
    }

    private static void removeMod(Player p, Attribute attr, UUID id) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst != null) inst.removeModifier(id);
    }

    public static EntityDimensions computeDimensions(Player player, MorphData data) {
        if (data == null || data.isDefaultHuman()) return null;
        float sc = data.scale();
        if (data.isHuman()) {
            return EntityDimensions.scalable(Mth.clamp(0.6F * sc, 0.08F, 12.0F), Mth.clamp(1.8F * sc, 0.12F, 24.0F));
        }
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return null;
        EntityDimensions base = type.getDimensions();
        float babyMult = data.baby() ? 0.55F : 1.0F;
        float w = Mth.clamp(base.width * babyMult * sc, 0.12F, 16.0F);
        float h = Mth.clamp(base.height * babyMult * sc, 0.15F, 24.0F);
        return EntityDimensions.scalable(w, h);
    }

    public static float computeEyeHeight(MorphData data, EntityDimensions dims) {
        if (data == null || data.isDefaultHuman() || dims == null) return -1.0F;
        return Mth.clamp(dims.height * 0.85F, 0.08F, Math.max(0.08F, dims.height - 0.06F));
    }

    public static void tickServerPlayer(ServerPlayer player) {
        if (player == null || !player.isAlive()) return;
        MorphData cur = getServer(player.getUUID());
        if (cur.cooldownTicks() > 0) {
            MorphData next = cur.withCooldown(cur.cooldownTicks() - 1);
            SERVER_STATES.put(player.getUUID(), next);
            if (next.cooldownTicks() == 0 || player.tickCount % 5 == 0) {
                VoxelShiftPlatform.sendSync(player, player.getUUID(), next);
            }
            cur = next;
        }
        EntityType<?> type = cur.resolveEntityType();
        if (type == null) return;
        MorphTraits.Profile prof = MorphTraits.of(type);

        if (prof.fireImmune && player.isOnFire()) {
            player.clearFire();
        }
        if (prof.waterBreathing && player.isInWater()) {
            player.setAirSupply(player.getMaxAirSupply());
            if (player.tickCount % 20 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 45, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            }
        }
        if (prof.canFly && player.abilities.flying) {
            player.fallDistance = 0.0F;
        }
        if (prof.bouncyHop && player.isOnGround() && !player.isInWater()) {
            Vec3 v = player.getDeltaMovement();
            if (v.x * v.x + v.z * v.z > 0.002) {
                player.setDeltaMovement(v.x * 1.15, 0.44, v.z * 1.15);
                player.hurtMarked = true;
            }
        }
        if (prof.sunlightBurn && !player.isCreative() && player.tickCount % 20 == 0
                && player.level.isDay() && !player.level.isRaining()
                && !player.isInWater() && player.level.canSeeSky(player.blockPosition())) {
            ItemStack helm = player.getItemBySlot(EquipmentSlot.HEAD);
            if (helm.isEmpty()) {
                player.setSecondsOnFire(4);
            }
        }
    }

    public static void executePrimarySkill(ServerPlayer player, MorphData cur) {
        if (cur == null || cur.isHuman() || !(player.level instanceof ServerLevel)) return;
        if (cur.cooldownTicks() > 0) {
            return;
        }
        EntityType<?> type = cur.resolveEntityType();
        if (type == null) return;
        MorphTraits.Profile prof = MorphTraits.of(type);
        ServerLevel level = (ServerLevel) player.level;
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle().normalize();
        float sc = Math.max(0.5F, cur.scale());

        if (type == EntityType.ENDERMAN) {
            Vec3 end = eye.add(look.scale(24.0));
            BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 dst = hit.getType() == HitResult.Type.BLOCK
                    ? Vec3.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()))
                    : end;
            player.teleportTo(dst.x, dst.y, dst.z);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.PORTAL, dst.x, dst.y + 0.8, dst.z, 24, 0.4, 0.6, 0.4, 0.2);
        } else if (type == EntityType.CREEPER) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 15, 4, true, false, false));
            level.explode(player, player.getX(), player.getY() + 0.5, player.getZ(), Mth.clamp(3.2F * sc, 2.0F, 8.0F), Explosion.BlockInteraction.BREAK);
        } else if (type == EntityType.BLAZE) {
            for (int i = -1; i <= 1; i++) {
                Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(i * 0.14);
                Vec3 dir = look.add(side).normalize();
                SmallFireball fb = new SmallFireball(level, player, dir.x, dir.y, dir.z);
                fb.setPos(eye.x + dir.x, eye.y + dir.y, eye.z + dir.z);
                level.addFreshEntity(fb);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityType.GHAST) {
            LargeFireball lf = new LargeFireball(level, player, look.x, look.y, look.z);
            lf.explosionPower = Mth.clamp(Math.round(2.0F * sc), 1, 6);
            lf.setPos(eye.x + look.x * 1.6, eye.y + look.y * 1.6, eye.z + look.z * 1.6);
            level.addFreshEntity(lf);
            level.playSound(null, player.blockPosition(), SoundEvents.GHAST_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.WITHER) {
            WitherSkull sk = new WitherSkull(level, player, look.x, look.y, look.z);
            sk.setPos(eye.x + look.x * 1.2, eye.y + look.y * 1.2, eye.z + look.z * 1.2);
            level.addFreshEntity(sk);
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.ENDER_DRAGON) {
            DragonFireball df = new DragonFireball(level, player, look.x, look.y, look.z);
            df.setPos(eye.x + look.x * 1.6, eye.y + look.y * 1.6, eye.z + look.z * 1.6);
            level.addFreshEntity(df);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.PILLAGER || type == EntityType.ILLUSIONER) {
            Arrow arr = new Arrow(level, player);
            arr.setPos(eye.x + look.x * 0.6, eye.y + look.y * 0.6, eye.z + look.z * 0.6);
            arr.shoot(look.x, look.y, look.z, 2.7F, 0.4F);
            arr.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            level.addFreshEntity(arr);
            level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.WITCH) {
            ThrownPotion pot = new ThrownPotion(level, player);
            pot.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.HARMING));
            pot.setPos(eye.x + look.x * 0.6, eye.y + look.y * 0.6, eye.z + look.z * 0.6);
            pot.shoot(look.x, look.y + 0.1, look.z, 0.95F, 0.4F);
            level.addFreshEntity(pot);
            level.playSound(null, player.blockPosition(), SoundEvents.WITCH_THROW, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.SNOW_GOLEM) {
            Snowball sb = new Snowball(level, player);
            sb.setPos(eye.x + look.x * 0.6, eye.y + look.y * 0.6, eye.z + look.z * 0.6);
            sb.shoot(look.x, look.y, look.z, 1.8F, 0.5F);
            level.addFreshEntity(sb);
            level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 1.1F);
        } else if (type == EntityType.SHULKER) {
            LivingEntity tgt = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(20.0),
                    e -> e != player && e.isAlive()).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
            if (tgt != null) {
                ShulkerBullet b = new ShulkerBullet(level, player, tgt, Direction.Axis.Y);
                b.setPos(eye.x + look.x * 0.8, eye.y + look.y * 0.8, eye.z + look.z * 0.8);
                level.addFreshEntity(b);
                level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        } else if (type == EntityType.EVOKER) {
            for (int i = 1; i <= 7; i++) {
                double fx = player.getX() + look.x * (i * 1.4);
                double fz = player.getZ() + look.z * (i * 1.4);
                EvokerFangs f = new EvokerFangs(level, fx, player.getY(), fz, (float) Math.atan2(look.z, look.x), i * 2, player);
                level.addFreshEntity(f);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.IRON_GOLEM || type == EntityType.RAVAGER) {
            AABB box = player.getBoundingBox().inflate(5.5 * Math.min(2.5, sc));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.hurt(net.minecraft.world.damagesource.DamageSource.playerAttack(player), 10.0F * Math.min(3.0F, sc));
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.75, 0));
                e.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.4, player.getZ(), 10, 1.5, 0.3, 1.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.2F, 0.8F);
        } else {
            player.setDeltaMovement(look.scale(1.15).add(0, 0.45, 0));
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.7F, 1.25F);
        }

        MorphData cooled = cur.withCooldown(prof.skillCooldown);
        SERVER_STATES.put(player.getUUID(), cooled);
        VoxelShiftPlatform.sendSync(player, player.getUUID(), cooled);
    }

    private static void tryRideLookTarget(ServerPlayer player) {
        if (player.isPassenger()) {
            player.stopRiding();
            return;
        }
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle();
        AABB box = player.getBoundingBox().expandTowards(look.scale(8.0)).inflate(1.5);
        LivingEntity best = null;
        double bestDist = 64.0;
        for (LivingEntity e : player.level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
            double d = e.distanceToSqr(player);
            Vec3 to = e.getEyePosition(1.0F).subtract(eye).normalize();
            if (to.dot(look) > 0.82 && d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        if (best != null) {
            player.startRiding(best, true);
        }
    }

    public static void syncAllToJoining(ServerPlayer joining) {
        MinecraftServer srv = joining.getServer();
        if (srv == null) return;
        for (ServerPlayer other : srv.getPlayerList().getPlayers()) {
            MorphData d = getServer(other.getUUID());
            if (!d.isDefaultHuman()) {
                VoxelShiftPlatform.sendSync(joining, other.getUUID(), d);
            }
        }
        VoxelShiftPlatform.sendSync(joining, joining.getUUID(), getServer(joining.getUUID()));
    }
}
