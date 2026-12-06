package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.network.MorphActionIds;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.util.Direction;
import net.minecraft.util.registry.Registry;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntitySize;
import net.minecraft.entity.EntityType;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attribute;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.AbstractArrowEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.DragonFireballEntity;
import net.minecraft.entity.projectile.EvokerFangsEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.entity.projectile.SnowballEntity;
import net.minecraft.entity.projectile.PotionEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.PotionUtils;
import net.minecraft.potion.Potions;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.world.Explosion;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;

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

    public static MorphData get(PlayerEntity player) {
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

    public static void handleAction(ServerPlayerEntity player, int actionId, String strParam, float floatParam, boolean boolParam) {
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

    public static void applyMorph(ServerPlayerEntity player, MorphData next, boolean announce) {
        if (player == null) return;
        MorphData clean = next == null ? MorphData.HUMAN : next;
        if (clean.isDefaultHuman()) SERVER_STATES.remove(player.getUUID());
        else SERVER_STATES.put(player.getUUID(), clean);

        applyAttributesAndFlight(player, clean);
        player.refreshDimensions();
        VoxelShiftPlatform.broadcastSync(player, clean);

        if (announce && player.level instanceof ServerWorld) {
            ServerWorld sl = (ServerWorld) player.level;
            sl.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 0.9, player.getZ(), 18, 0.4, 0.5, 0.4, 0.2);
            sl.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.6F, 1.35F);
            if (clean.isHuman()) {
            } else {
                EntityType<?> t = clean.resolveEntityType();
                String nm = t != null ? t.getDescription().getString() : clean.entityId();
            }
        }
    }

    public static void applyAttributesAndFlight(ServerPlayerEntity player, MorphData data) {
        float oldMax = Math.max(1.0F, player.getMaxHealth());
        float ratio = MathHelper.clamp(player.getHealth() / oldMax, 0.05F, 1.0F);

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
        player.setHealth(MathHelper.clamp(newMax * ratio, 1.0F, newMax));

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

    private static void clearModifiers(PlayerEntity player) {
        player.maxUpStep = 0.6F;
        removeMod(player, Attributes.MAX_HEALTH, MOD_HEALTH);
        removeMod(player, Attributes.MOVEMENT_SPEED, MOD_SPEED);
        removeMod(player, Attributes.ATTACK_DAMAGE, MOD_DAMAGE);
        removeMod(player, Attributes.ARMOR, MOD_ARMOR);
        removeMod(player, Attributes.MAX_HEALTH, MOD_SCALE_HP);
    }

    private static void putMod(PlayerEntity p, Attribute attr, UUID id, double val, AttributeModifier.Operation op) {
        ModifiableAttributeInstance inst = p.getAttribute(attr);
        if (inst != null) {
            inst.removeModifier(id);
            inst.addTransientModifier(new AttributeModifier(id, "voxelshift_lite", val, op));
        }
    }

    private static void removeMod(PlayerEntity p, Attribute attr, UUID id) {
        ModifiableAttributeInstance inst = p.getAttribute(attr);
        if (inst != null) inst.removeModifier(id);
    }

    public static EntitySize computeDimensions(PlayerEntity player, MorphData data) {
        if (data == null || data.isDefaultHuman()) return null;
        float sc = data.scale();
        if (data.isHuman()) {
            return EntitySize.scalable(MathHelper.clamp(0.6F * sc, 0.08F, 12.0F), MathHelper.clamp(1.8F * sc, 0.12F, 24.0F));
        }
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return null;
        EntitySize base = type.getDimensions();
        float babyMult = data.baby() ? 0.55F : 1.0F;
        float w = MathHelper.clamp(base.width * babyMult * sc, 0.12F, 16.0F);
        float h = MathHelper.clamp(base.height * babyMult * sc, 0.15F, 24.0F);
        return EntitySize.scalable(w, h);
    }

    public static float computeEyeHeight(MorphData data, EntitySize dims) {
        if (data == null || data.isDefaultHuman() || dims == null) return -1.0F;
        return MathHelper.clamp(dims.height * 0.85F, 0.08F, Math.max(0.08F, dims.height - 0.06F));
    }

    public static void tickServerPlayer(ServerPlayerEntity player) {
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
                player.addEffect(new EffectInstance(Effects.DOLPHINS_GRACE, 45, 0, true, false, false));
                player.addEffect(new EffectInstance(Effects.NIGHT_VISION, 260, 0, true, false, false));
            }
        }
        if (prof.canFly && player.abilities.flying) {
            player.fallDistance = 0.0F;
        }
        if (prof.bouncyHop && player.isOnGround() && !player.isInWater()) {
            Vector3d v = player.getDeltaMovement();
            if (v.x * v.x + v.z * v.z > 0.002) {
                player.setDeltaMovement(v.x * 1.15, 0.44, v.z * 1.15);
                player.hurtMarked = true;
            }
        }
        if (prof.sunlightBurn && !player.isCreative() && player.tickCount % 20 == 0
                && player.level.isDay() && !player.level.isRaining()
                && !player.isInWater() && player.level.canSeeSky(player.blockPosition())) {
            ItemStack helm = player.getItemBySlot(EquipmentSlotType.HEAD);
            if (helm.isEmpty()) {
                player.setSecondsOnFire(4);
            }
        }
    }

    public static void executePrimarySkill(ServerPlayerEntity player, MorphData cur) {
        if (cur == null || cur.isHuman() || !(player.level instanceof ServerWorld)) return;
        if (cur.cooldownTicks() > 0) {
            return;
        }
        EntityType<?> type = cur.resolveEntityType();
        if (type == null) return;
        MorphTraits.Profile prof = MorphTraits.of(type);
        ServerWorld level = (ServerWorld) player.level;
        Vector3d eye = player.getEyePosition(1.0F);
        Vector3d look = player.getLookAngle().normalize();
        float sc = Math.max(0.5F, cur.scale());

        if (type == EntityType.ENDERMAN) {
            Vector3d end = eye.add(look.scale(24.0));
            BlockRayTraceResult hit = level.clip(new RayTraceContext(eye, end, RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
            Vector3d dst = hit.getType() == RayTraceResult.Type.BLOCK
                    ? Vector3d.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()))
                    : end;
            player.teleportTo(dst.x, dst.y, dst.z);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.PORTAL, dst.x, dst.y + 0.8, dst.z, 24, 0.4, 0.6, 0.4, 0.2);
        } else if (type == EntityType.CREEPER) {
            player.addEffect(new EffectInstance(Effects.DAMAGE_RESISTANCE, 15, 4, true, false, false));
            level.explode(player, player.getX(), player.getY() + 0.5, player.getZ(), MathHelper.clamp(3.2F * sc, 2.0F, 8.0F), Explosion.Mode.BREAK);
        } else if (type == EntityType.BLAZE) {
            for (int i = -1; i <= 1; i++) {
                Vector3d side = look.cross(new Vector3d(0, 1, 0)).normalize().scale(i * 0.14);
                Vector3d dir = look.add(side).normalize();
                SmallFireballEntity fb = new SmallFireballEntity(level, player, dir.x, dir.y, dir.z);
                fb.setPos(eye.x + dir.x, eye.y + dir.y, eye.z + dir.z);
                level.addFreshEntity(fb);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundCategory.PLAYERS, 0.9F, 1.0F);
        } else if (type == EntityType.GHAST) {
            FireballEntity lf = new FireballEntity(level, player, look.x, look.y, look.z);
            lf.explosionPower = MathHelper.clamp(Math.round(2.0F * sc), 1, 6);
            lf.setPos(eye.x + look.x * 1.6, eye.y + look.y * 1.6, eye.z + look.z * 1.6);
            level.addFreshEntity(lf);
            level.playSound(null, player.blockPosition(), SoundEvents.GHAST_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.WITHER) {
            WitherSkullEntity sk = new WitherSkullEntity(level, player, look.x, look.y, look.z);
            sk.setPos(eye.x + look.x * 1.2, eye.y + look.y * 1.2, eye.z + look.z * 1.2);
            level.addFreshEntity(sk);
            level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.ENDER_DRAGON) {
            DragonFireballEntity df = new DragonFireballEntity(level, player, look.x, look.y, look.z);
            df.setPos(eye.x + look.x * 1.6, eye.y + look.y * 1.6, eye.z + look.z * 1.6);
            level.addFreshEntity(df);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.PILLAGER || type == EntityType.ILLUSIONER) {
            ArrowEntity arr = new ArrowEntity(level, player);
            arr.setPos(eye.x + look.x * 0.6, eye.y + look.y * 0.6, eye.z + look.z * 0.6);
            arr.shoot(look.x, look.y, look.z, 2.7F, 0.4F);
            arr.pickup = AbstractArrowEntity.PickupStatus.CREATIVE_ONLY;
            level.addFreshEntity(arr);
            level.playSound(null, player.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.WITCH) {
            PotionEntity pot = new PotionEntity(level, player);
            pot.setItem(PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), Potions.HARMING));
            pot.setPos(eye.x + look.x * 0.6, eye.y + look.y * 0.6, eye.z + look.z * 0.6);
            pot.shoot(look.x, look.y + 0.1, look.z, 0.95F, 0.4F);
            level.addFreshEntity(pot);
            level.playSound(null, player.blockPosition(), SoundEvents.WITCH_THROW, SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.SNOW_GOLEM) {
            SnowballEntity sb = new SnowballEntity(level, player);
            sb.setPos(eye.x + look.x * 0.6, eye.y + look.y * 0.6, eye.z + look.z * 0.6);
            sb.shoot(look.x, look.y, look.z, 1.8F, 0.5F);
            level.addFreshEntity(sb);
            level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundCategory.PLAYERS, 0.8F, 1.1F);
        } else if (type == EntityType.SHULKER) {
            LivingEntity tgt = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(20.0),
                    e -> e != player && e.isAlive()).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(player))).orElse(null);
            if (tgt != null) {
                ShulkerBulletEntity b = new ShulkerBulletEntity(level, player, tgt, Direction.Axis.Y);
                b.setPos(eye.x + look.x * 0.8, eye.y + look.y * 0.8, eye.z + look.z * 0.8);
                level.addFreshEntity(b);
                level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.0F);
            }
        } else if (type == EntityType.EVOKER) {
            for (int i = 1; i <= 7; i++) {
                double fx = player.getX() + look.x * (i * 1.4);
                double fz = player.getZ() + look.z * (i * 1.4);
                EvokerFangsEntity f = new EvokerFangsEntity(level, fx, player.getY(), fz, (float) Math.atan2(look.z, look.x), i * 2, player);
                level.addFreshEntity(f);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundCategory.PLAYERS, 1.0F, 1.0F);
        } else if (type == EntityType.IRON_GOLEM || type == EntityType.RAVAGER) {
            AxisAlignedBB box = player.getBoundingBox().inflate(5.5 * Math.min(2.5, sc));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                e.hurt(net.minecraft.util.DamageSource.playerAttack(player), 10.0F * Math.min(3.0F, sc));
                e.setDeltaMovement(e.getDeltaMovement().add(0, 0.75, 0));
                e.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 0.4, player.getZ(), 10, 1.5, 0.3, 1.5, 0.05);
            level.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_ATTACK, SoundCategory.PLAYERS, 1.2F, 0.8F);
        } else {
            player.setDeltaMovement(look.scale(1.15).add(0, 0.45, 0));
            player.hurtMarked = true;
            level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundCategory.PLAYERS, 0.7F, 1.25F);
        }

        MorphData cooled = cur.withCooldown(prof.skillCooldown);
        SERVER_STATES.put(player.getUUID(), cooled);
        VoxelShiftPlatform.sendSync(player, player.getUUID(), cooled);
    }

    private static void tryRideLookTarget(ServerPlayerEntity player) {
        if (player.isPassenger()) {
            player.stopRiding();
            return;
        }
        Vector3d eye = player.getEyePosition(1.0F);
        Vector3d look = player.getLookAngle();
        AxisAlignedBB box = player.getBoundingBox().expandTowards(look.scale(8.0)).inflate(1.5);
        LivingEntity best = null;
        double bestDist = 64.0;
        for (LivingEntity e : player.level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
            double d = e.distanceToSqr(player);
            Vector3d to = e.getEyePosition(1.0F).subtract(eye).normalize();
            if (to.dot(look) > 0.82 && d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        if (best != null) {
            player.startRiding(best, true);
        }
    }

    public static void syncAllToJoining(ServerPlayerEntity joining) {
        MinecraftServer srv = joining.getServer();
        if (srv == null) return;
        for (ServerPlayerEntity other : srv.getPlayerList().getPlayers()) {
            MorphData d = getServer(other.getUUID());
            if (!d.isDefaultHuman()) {
                VoxelShiftPlatform.sendSync(joining, other.getUUID(), d);
            }
        }
        VoxelShiftPlatform.sendSync(joining, joining.getUUID(), getServer(joining.getUUID()));
    }
}
