package com.darkhunter.voxelshift.morph;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

public final class EntityTargetHelper {
    public static final double DEFAULT_TOOL_RANGE = 40.0;

    private EntityTargetHelper() {}

    public static LivingEntity unwrapLiving(Entity entity) {
        if (entity == null) return null;
        if (entity instanceof LivingEntity lv) return lv;
        if (entity instanceof EnderDragonPart part) return part.parentMob;

        Class<?> cls = entity.getClass();
        while (cls != null && cls != Entity.class && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                if (LivingEntity.class.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        Object val = f.get(entity);
                        if (val instanceof LivingEntity parent && parent != entity) {
                            return parent;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
            cls = cls.getSuperclass();
        }
        return null;
    }

    public static LivingEntity findLookTarget(Player viewer, double range, boolean allowPlayers) {
        if (viewer == null || viewer.level() == null) return null;
        Level level = viewer.level();
        Vec3 eye = viewer.getEyePosition(1.0F);
        Vec3 look = viewer.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range));
        AABB searchBox = viewer.getBoundingBox().expandTowards(look.scale(range)).inflate(2.5);

        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                viewer, eye, end, searchBox,
                e -> {
                    if (e == null || e == viewer || e.isSpectator()) return false;
                    LivingEntity owner = unwrapLiving(e);
                    if (owner == null || owner == viewer || !owner.isAlive() || owner.isSpectator()) return false;
                    if (!allowPlayers && owner instanceof Player) return false;
                    return true;
                },
                range * range
        );
        if (hit != null && hit.getEntity() != null) {
            LivingEntity resolved = unwrapLiving(hit.getEntity());
            if (resolved != null && resolved != viewer && resolved.isAlive()) {
                return resolved;
            }
        }

        LivingEntity bestBoss = null;
        double bestDistSq = range * range;
        List<EnderDragon> dragons = level.getEntitiesOfClass(EnderDragon.class, searchBox.inflate(8.0),
                d -> d != null && d.isAlive());
        for (EnderDragon dragon : dragons) {
            EnderDragonPart[] parts = dragon.getSubEntities();
            if (parts != null) {
                for (EnderDragonPart part : parts) {
                    if (part == null) continue;
                    Optional<Vec3> clip = part.getBoundingBox().inflate(0.75).clip(eye, end);
                    if (clip.isPresent()) {
                        double dSq = eye.distanceToSqr(clip.get());
                        if (dSq < bestDistSq) {
                            bestDistSq = dSq;
                            bestBoss = dragon;
                        }
                    }
                }
            }
            Optional<Vec3> mainClip = dragon.getBoundingBox().inflate(1.2).clip(eye, end);
            if (mainClip.isPresent()) {
                double dSq = eye.distanceToSqr(mainClip.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestBoss = dragon;
                }
            }
        }
        return bestBoss;
    }
}
