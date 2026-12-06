package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class DisguiseCrosshairHelper {
    public record LookedAtDisguise(Player player, MorphData data, BlockPos displayPos, double distSq) {}

    public static LookedAtDisguise findLookedAtDisguisedPlayer(Entity camera, double reach) {
        if (!VoxelShiftConfig.get().spoofF3DebugScreen) return null;
        if (camera == null || camera.level() == null) return null;

        Vec3 eye = camera.getEyePosition(1.0F);
        Vec3 look = camera.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(reach));

        double maxDistSq = reach * reach;
        HitResult blockHit = camera.pick(reach, 0.0F, false);
        if (blockHit != null && blockHit.getType() != HitResult.Type.MISS) {
            maxDistSq = eye.distanceToSqr(blockHit.getLocation()) + 0.05;
        }

        AABB search = camera.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0);
        EntityHitResult entHit = ProjectileUtil.getEntityHitResult(
                camera, eye, end, search,
                e -> e instanceof Player p && p != camera && !p.isSpectator() && MorphManager.getClient(p.getUUID()).isDisguised(),
                maxDistSq
        );

        if (entHit == null || !(entHit.getEntity() instanceof Player target)) {
            return null;
        }

        MorphData data = MorphManager.getClient(target.getUUID());
        if (!data.isDisguised()) return null;

        BlockPos pos = data.gridSnapped()
                ? BlockPos.containing(data.snapX(), data.snapY() + 0.1, data.snapZ())
                : target.blockPosition();
        double distSq = eye.distanceToSqr(entHit.getLocation());
        return new LookedAtDisguise(target, data, pos, distSq);
    }

    public static LookedAtDisguise findCrosshairDisguisedPlayer() {
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (cam == null) return null;
        return findLookedAtDisguisedPlayer(cam, 20.0);
    }
}
