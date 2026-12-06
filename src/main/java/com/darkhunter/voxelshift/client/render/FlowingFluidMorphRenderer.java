package com.darkhunter.voxelshift.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class FlowingFluidMorphRenderer {
    public static final Identifier WATER_STILL_TEX = Identifier.withDefaultNamespace("textures/block/water_still.png");
    public static final Identifier WATER_FLOW_TEX = Identifier.withDefaultNamespace("textures/block/water_flow.png");
    public static final Identifier LAVA_STILL_TEX = Identifier.withDefaultNamespace("textures/block/lava_still.png");
    public static final Identifier LAVA_FLOW_TEX = Identifier.withDefaultNamespace("textures/block/lava_flow.png");

    private static final Direction[] HORIZ = {
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private static final class FluidCell {
        float targetHeight;
        float currentHeight;
        float flowX;
        float flowZ;
        int ringDist;
        boolean falling;
        boolean source;
    }

    private static final class PlayerFluidState {
        boolean isLava;
        long lastFrameMs;
        long lastSolveMs;
        BlockPos lastSourcePos;
        float submergeVisibility = 1.0F;
        final Map<BlockPos, FluidCell> cells = new HashMap<>();
    }

    private static final Map<UUID, PlayerFluidState> STATES = new ConcurrentHashMap<>();

    public static void clearCache() {
        STATES.clear();
    }

    public static void clearOwner(UUID ownerUuid) {
        if (ownerUuid != null) {
            STATES.remove(ownerUuid);
        }
    }

    public static void submitPreviewFluid(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            boolean isLava,
            int packedLight,
            float ageInTicks
    ) {
        int rgb = isLava ? 0xFFFFFF : 0x3F76E4;
        int r = (rgb >>> 16) & 0xFF;
        int g = (rgb >>> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = isLava ? 250 : 206;
        int light = isLava ? 0x00F000F0 : packedLight;

        Identifier stillTex = isLava ? LAVA_STILL_TEX : WATER_STILL_TEX;
        int frames = isLava ? 20 : 32;
        int frame = Math.floorMod((int) (ageInTicks * (isLava ? 0.5F : 0.65F)), frames);
        float v0 = frame / (float) frames;
        float v1 = (frame + 1) / (float) frames;

        collector.submitCustomGeometry(
                poseStack,
                isLava ? RenderTypes.entitySolid(stillTex) : RenderTypes.entityTranslucent(stillTex),
                (pose, vc) -> {
                    float hSrc = 0.88F;
                    float hMid = 0.56F;
                    float hTip = 0.20F;
                    emitSlopedCell(pose, vc, -0.5F, 0.002F, -0.5F,
                            hSrc, hSrc, hMid, hMid,
                            true, false, true, true, true, true,
                            0.0F, v0, 1.0F, v1, r, g, b, a, light, !isLava);
                    emitSlopedCell(pose, vc, -0.5F, 0.002F, 0.5F,
                            hMid, hMid, hTip, hTip,
                            false, true, true, true, true, true,
                            0.0F, v0, 1.0F, v1, r, g, b, a, light, !isLava);
                }
        );
    }

    public static void submitFlowingFluid(
            UUID ownerUuid,
            double entityX, double entityY, double entityZ,
            double velX, double velZ,
            float morphScale,
            boolean isLava,
            ClientLevel level,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float ageInTicks
    ) {
        submitFlowingFluid(
                ownerUuid, entityX, entityY, entityZ, velX, velZ,
                morphScale, 1.0F, isLava, level, poseStack, collector, packedLight, ageInTicks
        );
    }

    public static void submitFlowingFluid(
            UUID ownerUuid,
            double entityX, double entityY, double entityZ,
            double velX, double velZ,
            float morphScale,
            float appearBlend,
            boolean isLava,
            ClientLevel level,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            float ageInTicks
    ) {
        if (level == null || ownerUuid == null) {
            submitPreviewFluid(poseStack, collector, isLava, packedLight, ageInTicks);
            return;
        }

        float clampedAppear = Mth.clamp(appearBlend, 0.0F, 1.0F);
        if (clampedAppear <= 0.01F) {
            return;
        }

        long now = System.currentTimeMillis();
        PlayerFluidState st = STATES.computeIfAbsent(ownerUuid, k -> new PlayerFluidState());
        boolean resetFresh = st.isLava != isLava || (st.lastFrameMs > 0L && (now - st.lastFrameMs) > 450L);
        if (resetFresh) {
            st.isLava = isLava;
            st.cells.clear();
            st.lastSourcePos = null;
            st.submergeVisibility = 1.0F;
        }

        float dt = (st.lastFrameMs > 0L && now >= st.lastFrameMs)
                ? Mth.clamp((now - st.lastFrameMs) * 0.001F, 0.001F, 0.05F)
                : 0.016F;
        st.lastFrameMs = now;

        BlockPos rawSourcePos = BlockPos.containing(entityX, entityY + 0.14, entityZ);
        if (!isPassableForFluid(level, rawSourcePos) && isPassableForFluid(level, rawSourcePos.above())) {
            rawSourcePos = rawSourcePos.above();
        }

        BlockPos sourcePos = rawSourcePos;
        if (st.lastSourcePos != null && !st.lastSourcePos.equals(rawSourcePos)
                && st.lastSourcePos.getY() == rawSourcePos.getY()
                && isPassableForFluid(level, st.lastSourcePos)) {
            double dxPrev = Math.abs(entityX - (st.lastSourcePos.getX() + 0.5));
            double dzPrev = Math.abs(entityZ - (st.lastSourcePos.getZ() + 0.5));
            if (dxPrev < 0.64 && dzPrev < 0.64) {
                sourcePos = st.lastSourcePos;
            }
        }

        TagKey<Fluid> sameFluidTag = isLava ? FluidTags.LAVA : FluidTags.WATER;
        boolean submergedInSameFluid = isSameWorldFluid(level, sourcePos, sameFluidTag)
                || isSameWorldFluid(level, rawSourcePos, sameFluidTag);

        float targetVis = submergedInSameFluid ? 0.0F : 1.0F;
        float visRate = submergedInSameFluid ? 5.5F : 4.2F;
        st.submergeVisibility = Mth.clamp(
                st.submergeVisibility + (targetVis - st.submergeVisibility) * Math.min(1.0F, dt * visRate),
                0.0F, 1.0F
        );

        if (st.submergeVisibility <= 0.015F) {
            st.lastSourcePos = sourcePos;
            st.cells.clear();
            return;
        }

        if (st.lastSourcePos == null || !st.lastSourcePos.equals(sourcePos) || (now - st.lastSolveMs) >= 65L) {
            st.lastSourcePos = sourcePos;
            st.lastSolveMs = now;
            solveFluidSpread(st, level, sourcePos, entityX, entityZ, isLava, sameFluidTag);
        }

        float riseRate = isLava ? 1.85F : 3.45F;
        float drainRate = isLava ? 1.50F : 2.60F;
        Iterator<Map.Entry<BlockPos, FluidCell>> it = st.cells.entrySet().iterator();
        while (it.hasNext()) {
            FluidCell c = it.next().getValue();
            float ringGate = computeRingAppearGate(clampedAppear, c.ringDist, c.falling);
            float effectiveTarget = c.targetHeight * ringGate;
            if (c.currentHeight < effectiveTarget) {
                c.currentHeight = Math.min(effectiveTarget, c.currentHeight + riseRate * dt);
            } else if (c.currentHeight > effectiveTarget) {
                c.currentHeight = Math.max(effectiveTarget, c.currentHeight - drainRate * dt);
            }
            if (effectiveTarget <= 0.001F && c.currentHeight <= 0.015F) {
                it.remove();
            }
        }

        if (st.cells.isEmpty()) {
            return;
        }

        int rgb = 0xFFFFFF;
        if (!isLava) {
            rgb = 0x3F76E4;
            try {
                rgb = level.getBiome(sourcePos).value().getWaterColor();
                if (rgb == 0) rgb = 0x3F76E4;
            } catch (Throwable ignored) {
            }
        }
        final int r = (rgb >>> 16) & 0xFF;
        final int g = (rgb >>> 8) & 0xFF;
        final int b = rgb & 0xFF;
        float alphaMul = Mth.clamp(st.submergeVisibility * Mth.clamp(clampedAppear * 1.45F, 0.0F, 1.0F), 0.0F, 1.0F);
        final int a = Math.max(12, Math.round((isLava ? 250 : 204) * alphaMul));
        final int light = isLava ? 0x00F000F0 : packedLight;

        int stillFrames = isLava ? 20 : 32;
        int stillFrame = Math.floorMod((int) (ageInTicks * (isLava ? 0.50F : 0.65F)), stillFrames);
        final float sv0 = stillFrame / (float) stillFrames;
        final float sv1 = (stillFrame + 1) / (float) stillFrames;

        int flowFrames = isLava ? 16 : 32;
        int flowFrame = Math.floorMod((int) (ageInTicks * (isLava ? 0.55F : 1.05F)), flowFrames);
        final float fv0 = flowFrame / (float) flowFrames;
        final float fvHalf = (flowFrame + 0.5F) / (float) flowFrames;

        final Map<BlockPos, FluidCell> snap = new HashMap<>(st.cells.size());
        for (Map.Entry<BlockPos, FluidCell> e : st.cells.entrySet()) {
            if (isSameWorldFluid(level, e.getKey(), sameFluidTag)) {
                continue;
            }
            if (e.getValue().currentHeight > 0.015F) {
                FluidCell copy = new FluidCell();
                copy.currentHeight = e.getValue().currentHeight;
                copy.flowX = e.getValue().flowX;
                copy.flowZ = e.getValue().flowZ;
                copy.ringDist = e.getValue().ringDist;
                copy.falling = e.getValue().falling;
                copy.source = e.getValue().source;
                snap.put(e.getKey(), copy);
            }
        }
        if (snap.isEmpty()) return;

        final double baseX = entityX;
        final double baseY = entityY;
        final double baseZ = entityZ;
        final boolean translucent = !isLava || alphaMul < 0.96F;
        final float sc = Mth.clamp(morphScale, 0.1F, 16.0F);
        final float ox = sourcePos.getX() + 0.5F;
        final float oy = sourcePos.getY();
        final float oz = sourcePos.getZ() + 0.5F;

        Identifier stillTex = isLava ? LAVA_STILL_TEX : WATER_STILL_TEX;
        Identifier flowTex = isLava ? LAVA_FLOW_TEX : WATER_FLOW_TEX;

        collector.submitCustomGeometry(
                poseStack,
                translucent ? RenderTypes.entityTranslucent(stillTex) : RenderTypes.entitySolid(stillTex),
                (pose, vc) -> {
                    for (Map.Entry<BlockPos, FluidCell> e : snap.entrySet()) {
                        FluidCell c = e.getValue();
                        if (!c.source) continue;
                        emitWorldCell(pose, vc, e.getKey(), c, snap, level, sameFluidTag,
                                baseX, baseY, baseZ, ox, oy, oz, sc,
                                0.0F, sv0, 1.0F, sv1, false, r, g, b, a, light, translucent);
                    }
                }
        );

        collector.submitCustomGeometry(
                poseStack,
                translucent ? RenderTypes.entityTranslucent(flowTex) : RenderTypes.entitySolid(flowTex),
                (pose, vc) -> {
                    for (Map.Entry<BlockPos, FluidCell> e : snap.entrySet()) {
                        FluidCell c = e.getValue();
                        if (c.source) continue;
                        emitWorldCell(pose, vc, e.getKey(), c, snap, level, sameFluidTag,
                                baseX, baseY, baseZ, ox, oy, oz, sc,
                                0.0F, fv0, 0.5F, fvHalf, true, r, g, b, a, light, translucent);
                    }
                }
        );
    }

    private static float computeRingAppearGate(float appearBlend, int ringDist, boolean falling) {
        if (appearBlend >= 0.999F) return 1.0F;
        int effRing = falling ? Math.max(1, ringDist) : Math.max(0, ringDist);
        float delay = Math.min(0.55F, effRing * 0.16F);
        float span = Math.max(0.25F, 0.45F - effRing * 0.03F);
        float t = Mth.clamp((appearBlend - delay) / span, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static boolean isSameWorldFluid(ClientLevel level, BlockPos pos, TagKey<Fluid> sameTag) {
        FluidState fs = level.getFluidState(pos);
        return !fs.isEmpty() && fs.is(sameTag);
    }

    private static void solveFluidSpread(
            PlayerFluidState st,
            ClientLevel level,
            BlockPos sourcePos,
            double entityX,
            double entityZ,
            boolean isLava,
            TagKey<Fluid> sameTag
    ) {
        for (FluidCell c : st.cells.values()) {
            c.targetHeight = 0.0F;
            c.source = false;
            c.falling = false;
        }

        int maxSpread = isLava ? 2 : 3;
        int maxDrop = 5;

        Map<BlockPos, Integer> distMap = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        putTarget(st, sourcePos, 0.888F, 0.0F, 0.0F, 0, false, true);
        distMap.put(sourcePos, 0);
        queue.add(sourcePos);

        int[] dirDropDist = new int[4];
        int bestDropDist = 99;
        for (int i = 0; i < 4; i++) {
            dirDropDist[i] = findDropDistance(level, sourcePos.relative(HORIZ[i]), maxSpread + 1);
            if (dirDropDist[i] < bestDropDist) {
                bestDropDist = dirDropDist[i];
            }
        }

        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            int curDist = distMap.getOrDefault(cur, 0);
            FluidCell curCell = st.cells.get(cur);
            if (curCell == null) continue;

            BlockPos below = cur.below();
            if (isPassableForFluid(level, below) && !isSameWorldFluid(level, below, sameTag)) {
                int dropSteps = 0;
                BlockPos fallPos = below;
                while (dropSteps < maxDrop && isPassableForFluid(level, fallPos)
                        && !isSameWorldFluid(level, fallPos, sameTag)) {
                    putTarget(st, fallPos, 1.0F, curCell.flowX, curCell.flowZ, curDist + 1 + dropSteps, true, false);
                    dropSteps++;
                    BlockPos nextDown = fallPos.below();
                    if (!isPassableForFluid(level, nextDown) || isSameWorldFluid(level, nextDown, sameTag)) {
                        for (Direction d : HORIZ) {
                            BlockPos splash = fallPos.relative(d);
                            if (isPassableForFluid(level, splash) && !isSameWorldFluid(level, splash, sameTag)
                                    && !distMap.containsKey(splash)) {
                                putTarget(st, splash, isLava ? 0.42F : 0.48F,
                                        d.getStepX(), d.getStepZ(), curDist + 2, false, false);
                                distMap.put(splash, maxSpread);
                            }
                        }
                        break;
                    }
                    fallPos = nextDown;
                }
                if (curDist > 0) {
                    continue;
                }
            }

            for (int di = 0; di < 4; di++) {
                Direction d = HORIZ[di];
                int dirLimit = maxSpread;
                if (bestDropDist < 99 && dirDropDist[di] <= bestDropDist + 1) {
                    dirLimit = maxSpread + 1;
                }
                if (curDist >= dirLimit) continue;

                BlockPos nb = cur.relative(d);
                if (!isPassableForFluid(level, nb)) continue;
                if (isSameWorldFluid(level, nb, sameTag)) continue;

                int nextDist = curDist + 1;
                if (nextDist < distMap.getOrDefault(nb, 999)) {
                    float stepDrop = isLava ? 0.27F : 0.22F;
                    float h = Mth.clamp(0.888F - nextDist * stepDrop, 0.14F, 0.85F);
                    if (nextDist == 1) {
                        double cx = nb.getX() + 0.5;
                        double cz = nb.getZ() + 0.5;
                        double contDist = Math.hypot(cx - entityX, cz - entityZ);
                        float waveBias = Mth.clamp((float) ((1.0 - contDist) * 0.14), -0.06F, 0.10F);
                        h = Mth.clamp(h + waveBias, 0.20F, 0.86F);
                    }
                    distMap.put(nb, nextDist);
                    putTarget(st, nb, h, d.getStepX(), d.getStepZ(), nextDist, false, false);
                    queue.add(nb);
                }
            }
        }
    }

    private static int findDropDistance(ClientLevel level, BlockPos start, int maxDepth) {
        if (!isPassableForFluid(level, start)) return 99;
        if (isPassableForFluid(level, start.below())) return 0;
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        Map<BlockPos, Integer> seen = new HashMap<>();
        q.add(start);
        seen.put(start, 1);
        while (!q.isEmpty()) {
            BlockPos p = q.poll();
            int dist = seen.get(p);
            if (dist >= maxDepth) continue;
            for (Direction d : HORIZ) {
                BlockPos n = p.relative(d);
                if (seen.containsKey(n) || !isPassableForFluid(level, n)) continue;
                if (isPassableForFluid(level, n.below())) return dist;
                seen.put(n, dist + 1);
                q.add(n);
            }
        }
        return 99;
    }

    private static void putTarget(
            PlayerFluidState st, BlockPos pos,
            float targetH, float fx, float fz,
            int ringDist,
            boolean falling, boolean source
    ) {
        BlockPos imm = pos.immutable();
        FluidCell cell = st.cells.get(imm);
        if (cell == null) {
            cell = new FluidCell();
            cell.currentHeight = 0.02F;
            cell.ringDist = ringDist;
            st.cells.put(imm, cell);
        }
        if (targetH > cell.targetHeight) {
            cell.targetHeight = targetH;
            cell.flowX = fx;
            cell.flowZ = fz;
            cell.ringDist = ringDist;
            cell.falling = falling;
            cell.source = source;
        }
    }

    private static boolean isPassableForFluid(ClientLevel level, BlockPos pos) {
        BlockState bs = level.getBlockState(pos);
        if (bs.isAir()) return true;
        if (!bs.getFluidState().isEmpty()) return true;
        return bs.getCollisionShape(level, pos, CollisionContext.empty()).isEmpty();
    }

    private static float cornerHeight(
            int cornerX, int y, int cornerZ,
            Map<BlockPos, FluidCell> cells,
            ClientLevel level,
            TagKey<Fluid> sameTag
    ) {
        float sum = 0.0F;
        float weight = 0.0F;
        for (int dx = -1; dx <= 0; dx++) {
            for (int dz = -1; dz <= 0; dz++) {
                BlockPos bp = new BlockPos(cornerX + dx, y, cornerZ + dz);
                FluidCell above = cells.get(bp.above());
                if ((above != null && above.currentHeight > 0.05F) || isSameWorldFluid(level, bp.above(), sameTag)) {
                    return 1.0F;
                }
                FluidCell c = cells.get(bp);
                if (c != null) {
                    float h = c.falling ? Math.min(c.currentHeight, 0.888F) : c.currentHeight;
                    float w = c.source ? 8.0F : 1.0F;
                    sum += h * w;
                    weight += w;
                } else if (isSameWorldFluid(level, bp, sameTag)) {
                    FluidState fs = level.getFluidState(bp);
                    float wh = Mth.clamp(fs.getHeight(level, bp), 0.12F, 0.888F);
                    float w = fs.isSource() ? 8.0F : 1.0F;
                    sum += wh * w;
                    weight += w;
                } else if (isPassableForFluid(level, bp)) {
                    weight += 1.0F;
                }
            }
        }
        if (weight <= 0.001F) return 0.12F;
        return Mth.clamp(sum / weight, 0.04F, 1.0F);
    }

    private static void emitWorldCell(
            PoseStack.Pose pose,
            VertexConsumer vc,
            BlockPos pos,
            FluidCell cell,
            Map<BlockPos, FluidCell> cells,
            ClientLevel level,
            TagKey<Fluid> sameTag,
            double entityX, double entityY, double entityZ,
            float srcCenterX, float srcY, float srcCenterZ,
            float scale,
            float u0, float v0, float u1, float v1,
            boolean isFlowingTex,
            int r, int g, int b, int a,
            int light,
            boolean translucent
    ) {
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();

        FluidCell above = cells.get(pos.above());
        boolean fluidAbove = (above != null && above.currentHeight > 0.05F) || isSameWorldFluid(level, pos.above(), sameTag);
        FluidCell below = cells.get(pos.below());
        boolean fluidBelow = (below != null && below.currentHeight > 0.05F) || isSameWorldFluid(level, pos.below(), sameTag);

        float h00, h10, h11, h01;
        if (fluidAbove || cell.falling) {
            h00 = h10 = h11 = h01 = 1.0F;
        } else {
            h00 = cornerHeight(bx, by, bz, cells, level, sameTag);
            h10 = cornerHeight(bx + 1, by, bz, cells, level, sameTag);
            h11 = cornerHeight(bx + 1, by, bz + 1, cells, level, sameTag);
            h01 = cornerHeight(bx, by, bz + 1, cells, level, sameTag);
        }

        boolean showNorth = shouldShowSide(cells, level, sameTag, pos.north());
        boolean showSouth = shouldShowSide(cells, level, sameTag, pos.south());
        boolean showWest = shouldShowSide(cells, level, sameTag, pos.west());
        boolean showEast = shouldShowSide(cells, level, sameTag, pos.east());
        boolean showTop = !fluidAbove;
        boolean showBottom = !fluidBelow;

        float relX = (float) (bx - entityX);
        float relY = (float) (by - entityY) + 0.004F;
        float relZ = (float) (bz - entityZ);
        if (Math.abs(scale - 1.0F) > 0.01F) {
            float dx = (bx - (srcCenterX - 0.5F)) * scale;
            float dy = (by - srcY) * scale;
            float dz = (bz - (srcCenterZ - 0.5F)) * scale;
            relX = (float) (srcCenterX - 0.5F - entityX) + dx;
            relY = (float) (srcY - entityY) + dy + 0.004F;
            relZ = (float) (srcCenterZ - 0.5F - entityZ) + dz;
        }

        float cellSpan = Math.abs(scale - 1.0F) > 0.01F ? scale : 1.0F;
        float sh00 = h00 * cellSpan;
        float sh10 = h10 * cellSpan;
        float sh11 = h11 * cellSpan;
        float sh01 = h01 * cellSpan;

        float x0 = relX;
        float x1 = relX + cellSpan;
        float y0 = relY;
        float z0 = relZ;
        float z1 = relZ + cellSpan;

        if (showTop) {
            if (isFlowingTex && (Math.abs(cell.flowX) > 0.01F || Math.abs(cell.flowZ) > 0.01F)) {
                float ang = (float) Math.atan2(cell.flowZ, cell.flowX) - Mth.HALF_PI;
                float cu = (u0 + u1) * 0.5F;
                float cv = (v0 + v1) * 0.5F;
                float ru = (u1 - u0) * 0.48F;
                float rv = (v1 - v0) * 0.48F;
                float cs = Mth.cos(ang), sn = Mth.sin(ang);
                float[] du = {-1.0F, -1.0F, 1.0F, 1.0F};
                float[] dv = {-1.0F, 1.0F, 1.0F, -1.0F};
                float[] tu = new float[4];
                float[] tv = new float[4];
                for (int k = 0; k < 4; k++) {
                    tu[k] = cu + (du[k] * cs - dv[k] * sn) * ru;
                    tv[k] = cv + (du[k] * sn + dv[k] * cs) * rv;
                }
                emitQuadRawUv(pose, vc,
                        x0, y0 + sh00, z0, tu[0], tv[0],
                        x0, y0 + sh01, z1, tu[1], tv[1],
                        x1, y0 + sh11, z1, tu[2], tv[2],
                        x1, y0 + sh10, z0, tu[3], tv[3],
                        r, g, b, a, light, 0, 1, 0);
                if (translucent) {
                    float uy = y0 - 0.006F;
                    emitQuadRawUv(pose, vc,
                            x1, uy + sh10, z0, tu[3], tv[3],
                            x1, uy + sh11, z1, tu[2], tv[2],
                            x0, uy + sh01, z1, tu[1], tv[1],
                            x0, uy + sh00, z0, tu[0], tv[0],
                            (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F), (int) (a * 0.80F), light, 0, -1, 0);
                }
            } else {
                emitQuad(pose, vc,
                        x0, y0 + sh00, z0,
                        x0, y0 + sh01, z1,
                        x1, y0 + sh11, z1,
                        x1, y0 + sh10, z0,
                        u0, v0, u1, v1, r, g, b, a, light, 0, 1, 0);
                if (translucent) {
                    float uy = y0 - 0.006F;
                    emitQuad(pose, vc,
                            x1, uy + sh10, z0,
                            x1, uy + sh11, z1,
                            x0, uy + sh01, z1,
                            x0, uy + sh00, z0,
                            u0, v0, u1, v1, (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F), (int) (a * 0.80F), light, 0, -1, 0);
                }
            }
        }

        if (showBottom) {
            float bm = translucent ? 0.72F : 0.90F;
            int br = (int) (r * bm), bg = (int) (g * bm), bb = (int) (b * bm);
            emitQuad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, br, bg, bb, a, light, 0, -1, 0);
        }

        float sm = translucent ? 0.88F : 0.96F;
        float wm = translucent ? 0.80F : 0.92F;
        int sr = (int) (r * sm), sg = (int) (g * sm), sb = (int) (b * sm);
        int wr = (int) (r * wm), wg = (int) (g * wm), wb = (int) (b * wm);

        if (showNorth && (sh00 > 0.01F || sh10 > 0.01F)) {
            emitQuad(pose, vc, x1, y0 + sh10, z0, x1, y0, z0, x0, y0, z0, x0, y0 + sh00, z0, u0, v0, u1, v1, sr, sg, sb, a, light, 0, 0, -1);
        }
        if (showSouth && (sh01 > 0.01F || sh11 > 0.01F)) {
            emitQuad(pose, vc, x0, y0 + sh01, z1, x0, y0, z1, x1, y0, z1, x1, y0 + sh11, z1, u0, v0, u1, v1, sr, sg, sb, a, light, 0, 0, 1);
        }
        if (showWest && (sh00 > 0.01F || sh01 > 0.01F)) {
            emitQuad(pose, vc, x0, y0 + sh00, z0, x0, y0, z0, x0, y0, z1, x0, y0 + sh01, z1, u0, v0, u1, v1, wr, wg, wb, a, light, -1, 0, 0);
        }
        if (showEast && (sh10 > 0.01F || sh11 > 0.01F)) {
            emitQuad(pose, vc, x1, y0 + sh11, z1, x1, y0, z1, x1, y0, z0, x1, y0 + sh10, z0, u0, v0, u1, v1, wr, wg, wb, a, light, 1, 0, 0);
        }
    }

    private static boolean shouldShowSide(Map<BlockPos, FluidCell> cells, ClientLevel level, TagKey<Fluid> sameTag, BlockPos neighborPos) {
        if (isSameWorldFluid(level, neighborPos, sameTag)) return false;
        FluidCell nb = cells.get(neighborPos);
        if (nb == null) return true;
        return nb.currentHeight <= 0.015F;
    }

    private static void emitSlopedCell(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float h00, float h10, float h11, float h01,
            boolean showNorth, boolean showSouth, boolean showWest, boolean showEast,
            boolean showTop, boolean showBottom,
            float u0, float v0, float u1, float v1,
            int r, int g, int b, int a,
            int light, boolean translucent
    ) {
        float x1 = x0 + 1.0F;
        float z1 = z0 + 1.0F;
        if (showTop) {
            emitQuad(pose, vc, x0, y0 + h00, z0, x0, y0 + h01, z1, x1, y0 + h11, z1, x1, y0 + h10, z0, u0, v0, u1, v1, r, g, b, a, light, 0, 1, 0);
            if (translucent) {
                float uy = y0 - 0.006F;
                emitQuad(pose, vc, x1, uy + h10, z0, x1, uy + h11, z1, x0, uy + h01, z1, x0, uy + h00, z0, u0, v0, u1, v1, (int) (r * 0.85F), (int) (g * 0.85F), (int) (b * 0.85F), (int) (a * 0.80F), light, 0, -1, 0);
            }
        }
        if (showBottom) {
            emitQuad(pose, vc, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, u0, v0, u1, v1, (int) (r * 0.72F), (int) (g * 0.72F), (int) (b * 0.72F), a, light, 0, -1, 0);
        }
        int sr = (int) (r * 0.88F), sg = (int) (g * 0.88F), sb = (int) (b * 0.88F);
        int wr = (int) (r * 0.80F), wg = (int) (g * 0.80F), wb = (int) (b * 0.80F);
        if (showNorth) emitQuad(pose, vc, x1, y0 + h10, z0, x1, y0, z0, x0, y0, z0, x0, y0 + h00, z0, u0, v0, u1, v1, sr, sg, sb, a, light, 0, 0, -1);
        if (showSouth) emitQuad(pose, vc, x0, y0 + h01, z1, x0, y0, z1, x1, y0, z1, x1, y0 + h11, z1, u0, v0, u1, v1, sr, sg, sb, a, light, 0, 0, 1);
        if (showWest) emitQuad(pose, vc, x0, y0 + h00, z0, x0, y0, z0, x0, y0, z1, x0, y0 + h01, z1, u0, v0, u1, v1, wr, wg, wb, a, light, -1, 0, 0);
        if (showEast) emitQuad(pose, vc, x1, y0 + h11, z1, x1, y0, z1, x1, y0, z0, x1, y0 + h10, z0, u0, v0, u1, v1, wr, wg, wb, a, light, 1, 0, 0);
    }

    private static void emitQuad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            int r, int g, int b, int a,
            int light, float nx, float ny, float nz
    ) {
        emitQuadRawUv(pose, vc,
                x0, y0, z0, u0, v0,
                x1, y1, z1, u0, v1,
                x2, y2, z2, u1, v1,
                x3, y3, z3, u1, v0,
                r, g, b, a, light, nx, ny, nz);
    }

    private static void emitQuadRawUv(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int r, int g, int b, int a,
            int light, float nx, float ny, float nz
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
