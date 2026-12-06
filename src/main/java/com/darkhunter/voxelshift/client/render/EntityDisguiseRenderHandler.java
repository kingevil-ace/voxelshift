package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.mixin.EntityRenderDispatcherMixin;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AllayRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.AxolotlRenderState;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.client.renderer.entity.state.BeeRenderState;
import net.minecraft.client.renderer.entity.state.BreezeRenderState;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.CreakingRenderState;
import net.minecraft.client.renderer.entity.state.DolphinRenderState;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.entity.state.FrogRenderState;
import net.minecraft.client.renderer.entity.state.GhastRenderState;
import net.minecraft.client.renderer.entity.state.GuardianRenderState;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PhantomRenderState;
import net.minecraft.client.renderer.entity.state.RabbitRenderState;
import net.minecraft.client.renderer.entity.state.ShulkerRenderState;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.entity.state.SquidRenderState;
import net.minecraft.client.renderer.entity.state.TurtleRenderState;
import net.minecraft.client.renderer.entity.state.VexRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EntityDisguiseRenderHandler {
    private static final BlockDisplayContext DISPLAY_CONTEXT = BlockDisplayContext.create();
    private static boolean guardReentrant = false;
    private static boolean submittingDisguisedHurt = false;
    private static PlayerModel cachedWidePlayerModel;
    private static PlayerModel cachedSlimPlayerModel;
    private static final Map<UUID, Integer> LAST_DRAGON_HIST_TICK = new ConcurrentHashMap<>();

    public static boolean isSubmittingDisguisedHurt() {
        return submittingDisguisedHurt;
    }

    public static void clearCache() {
        cachedWidePlayerModel = null;
        cachedSlimPlayerModel = null;
        LAST_DRAGON_HIST_TICK.clear();
    }

    public static void extractForMob(LivingEntity entity, LivingEntityRenderState state, float partialTick) {
        if (guardReentrant || entity == null || state == null) return;
        EntityDisguiseStateAccess acc = (EntityDisguiseStateAccess) state;
        acc.voxelshift$setEntityUuid(entity.getUUID());
        acc.voxelshift$setEntityBlockPos(entity.blockPosition());

        float attackAnim = entity.getAttackAnim(partialTick);
        boolean aggressive = (entity instanceof Mob m && m.isAggressive()) || entity.swinging;
        boolean airborne = !entity.onGround() && !entity.isInWater();
        boolean baby = entity.isBaby();
        acc.voxelshift$setMobAnimFlags(attackAnim, aggressive, airborne, baby);
        acc.voxelshift$setLiveYaw(state.bodyRot);

        state.hasRedOverlay = state.hasRedOverlay || entity.hurtTime > 0 || entity.deathTime > 0;

        EntityDisguiseData disguise = EntityDisguiseManager.getClient(entity.getUUID());
        acc.voxelshift$setEntityDisguise(disguise);
        if (disguise != null && disguise.altersHitbox()) {
            var expected = disguise.computeDimensions(entity.getPose());
            if (expected != null) {
                if (Math.abs(entity.getBbWidth() - expected.width()) > 0.03F
                        || Math.abs(entity.getBbHeight() - expected.height()) > 0.03F) {
                    entity.refreshDimensions();
                }
                state.shadowRadius = Mth.clamp(expected.width() * 0.5F, 0.15F, 6.0F);
            }
        }
        if (disguise != null && disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            PlayerSkin sk = PlayerDisguiseSkinCache.resolveSkin(disguise.playerName());
            acc.voxelshift$setSkinImprintTexture(sk != null ? sk.body().texturePath() : null);
            if (state instanceof HorseRenderState hrs) {
                hrs.markings = Markings.NONE;
            }
        } else {
            acc.voxelshift$setSkinImprintTexture(null);
        }
    }

    public static void extractForEnderDragon(EnderDragon entity, EnderDragonRenderState state, float partialTick) {
        if (guardReentrant || entity == null || state == null) return;
        EntityDisguiseStateAccess acc = (EntityDisguiseStateAccess) state;
        acc.voxelshift$setEntityUuid(entity.getUUID());
        acc.voxelshift$setEntityBlockPos(entity.blockPosition());
        acc.voxelshift$setMobAnimFlags(entity.getAttackAnim(partialTick), true, !entity.onGround(), false);

        acc.voxelshift$setLiveYaw(Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()) + 180.0F);

        state.hasRedOverlay = state.hasRedOverlay || entity.hurtTime > 0 || entity.deathTime > 0;

        EntityDisguiseData disguise = EntityDisguiseManager.getClient(entity.getUUID());
        acc.voxelshift$setEntityDisguise(disguise);
        if (disguise != null && disguise.altersHitbox()) {
            var expected = disguise.computeDimensions(entity.getPose());
            if (expected != null) {
                if (Math.abs(entity.getBbWidth() - expected.width()) > 0.03F
                        || Math.abs(entity.getBbHeight() - expected.height()) > 0.03F) {
                    entity.refreshDimensions();
                }
                state.shadowRadius = Mth.clamp(expected.width() * 0.5F, 0.15F, 6.0F);
            }
        }
        if (disguise != null && disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            PlayerSkin sk = PlayerDisguiseSkinCache.resolveSkin(disguise.playerName());
            acc.voxelshift$setSkinImprintTexture(sk != null ? sk.body().texturePath() : null);
        } else {
            acc.voxelshift$setSkinImprintTexture(null);
        }
    }

    public static boolean handleEnderDragonSubmit(
            EnderDragonRenderState dragonState,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (guardReentrant || dragonState == null) return false;
        EntityDisguiseStateAccess src = (EntityDisguiseStateAccess) dragonState;
        EntityDisguiseData disguise = src.voxelshift$getEntityDisguise();
        if (disguise == null || !disguise.isActive() || disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            return false;
        }
        LivingEntityRenderState synthetic = new LivingEntityRenderState();
        synthetic.entityType = EntityTypes.ENDER_DRAGON;
        synthetic.ageInTicks = dragonState.ageInTicks;
        synthetic.lightCoords = dragonState.lightCoords;
        synthetic.outlineColor = dragonState.outlineColor;
        synthetic.displayFireAnimation = dragonState.displayFireAnimation;
        synthetic.x = dragonState.x;
        synthetic.y = dragonState.y;
        synthetic.z = dragonState.z;
        synthetic.hasRedOverlay = dragonState.hasRedOverlay;
        synthetic.deathTime = dragonState.deathTime;
        synthetic.bodyRot = src.voxelshift$getLiveYaw();
        synthetic.yRot = 0.0F;
        synthetic.xRot = 0.0F;
        synthetic.walkAnimationPos = dragonState.ageInTicks * 0.35F;
        synthetic.walkAnimationSpeed = 0.55F;
        synthetic.pose = Pose.STANDING;
        synthetic.scale = 1.0F;
        EntityDisguiseStateAccess dst = (EntityDisguiseStateAccess) synthetic;
        dst.voxelshift$setEntityUuid(src.voxelshift$getEntityUuid());
        dst.voxelshift$setEntityBlockPos(src.voxelshift$getEntityBlockPos());
        dst.voxelshift$setEntityDisguise(disguise);
        dst.voxelshift$setMobAnimFlags(src.voxelshift$getMobAttackAnim(), true, true, false);
        return handleLivingSubmit(synthetic, poseStack, collector, cameraState);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean handleLivingSubmit(
            LivingEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (guardReentrant || state == null) return false;
        EntityDisguiseStateAccess acc = (EntityDisguiseStateAccess) state;
        EntityDisguiseData disguise = acc.voxelshift$getEntityDisguise();
        if (disguise == null || !disguise.isActive() || disguise.kind() == EntityDisguiseData.Kind.SKIN_IMPRINT) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) return false;

        guardReentrant = true;
        try {
            float sc = disguise.scale();
            return switch (disguise.kind()) {
                case PLAYER -> submitAsPlayerModel(state, acc, disguise.playerName(), sc, poseStack, collector);
                case BLOCK -> submitAsBlock(state, acc.voxelshift$getEntityBlockPos(), disguise.blockState(), sc, mc.level, poseStack, collector);
                case MOB -> submitAsMob(state, acc, disguise.resolveEntityType(), sc, mc.level, poseStack, collector, cameraState);
                case CHIMERA -> submitAsChimera(state, acc, disguise.resolveChimera(), sc, mc.level, poseStack, collector);
                default -> false;
            };
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.warn("VoxelShift EntityDisguise render fallback: {}", t.toString());
            return false;
        } finally {
            guardReentrant = false;
        }
    }

    private static float deathToppleDegrees(LivingEntityRenderState state) {
        if (state.deathTime <= 0.0F) return 0.0F;
        float f = (state.deathTime - 1.0F) / 20.0F * 1.6F;
        f = Mth.sqrt(Math.max(0.0F, f));
        return Math.min(1.0F, f) * 90.0F;
    }

    private static boolean submitAsPlayerModel(
            LivingEntityRenderState state,
            EntityDisguiseStateAccess acc,
            String playerName,
            float disguiseScale,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        Minecraft mc = Minecraft.getInstance();
        PlayerSkin skin = PlayerDisguiseSkinCache.resolveSkin(playerName);
        if (skin == null) return false;
        boolean slim = skin.model() == PlayerModelType.SLIM;
        Identifier tex = skin.body().texturePath();

        PlayerModel model = slim ? cachedSlimPlayerModel : cachedWidePlayerModel;
        if (model == null) {
            model = new PlayerModel(mc.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
            if (slim) cachedSlimPlayerModel = model;
            else cachedWidePlayerModel = model;
        }

        AvatarRenderState ps = new AvatarRenderState();
        ps.ageInTicks = state.ageInTicks;
        ps.walkAnimationPos = state.walkAnimationPos;
        ps.walkAnimationSpeed = state.walkAnimationSpeed;
        ps.yRot = state.yRot;
        ps.xRot = state.xRot;
        ps.bodyRot = state.bodyRot;
        ps.isCrouching = state.pose == Pose.CROUCHING;
        ps.attackTime = acc.voxelshift$getMobAttackAnim();
        ps.scale = 1.0F;
        model.setupAnim(ps);

        boolean red = state.hasRedOverlay || state.deathTime > 0.0F;
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(red));
        float totalScale = 0.9375F * disguiseScale * (acc.voxelshift$isMobBaby() ? 0.55F : 1.0F);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.bodyRot));
        if (state.deathTime > 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(deathToppleDegrees(state)));
        }
        poseStack.scale(-totalScale, -totalScale, totalScale);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        collector.submitModelPart(model.root(), poseStack, RenderTypes.entityTranslucent(tex),
                state.lightCoords, overlay, null, red ? 0xFFFF6666 : -1, null);
        poseStack.popPose();
        return true;
    }

    private static boolean submitAsBlock(
            LivingEntityRenderState state,
            BlockPos pos,
            BlockState blockState,
            float disguiseScale,
            ClientLevel level,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        if (blockState == null || blockState.isAir()) return false;
        BlockPos safePos = pos != null ? pos : BlockPos.ZERO;
        boolean red = state.hasRedOverlay || state.deathTime > 0.0F;

        if (!blockState.getFluidState().isEmpty()
                && (blockState.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)
                || blockState.getFluidState().is(net.minecraft.tags.FluidTags.WATER))) {
            boolean isLava = blockState.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
            poseStack.pushPose();
            if (state.hasRedOverlay) {
                float shake = Mth.sin(state.ageInTicks * 2.8F) * 0.04F;
                poseStack.translate(shake, 0.02F, -shake);
            }
            UUID entUuid = ((EntityDisguiseStateAccess) state).voxelshift$getEntityUuid();
            FlowingFluidMorphRenderer.submitFlowingFluid(
                    entUuid,
                    state.x, state.y, state.z,
                    0.0, 0.0,
                    disguiseScale,
                    isLava,
                    level,
                    poseStack,
                    collector,
                    state.lightCoords,
                    state.ageInTicks
            );
            poseStack.popPose();
            return true;
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
        if (state.deathTime > 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(deathToppleDegrees(state)));
        } else if (state.hasRedOverlay) {
            float shake = Mth.sin(state.ageInTicks * 2.8F) * 0.04F;
            poseStack.translate(shake, 0.02F, -shake);
        }
        if (Math.abs(disguiseScale - 1.0F) > 0.01F) {
            poseStack.scale(disguiseScale, disguiseScale, disguiseScale);
        }
        if (!blockState.getFluidState().isEmpty()) {
            VoxelCubeBatchRenderer.submitFluidCube(poseStack, collector,
                    blockState.getFluidState().is(net.minecraft.tags.FluidTags.LAVA), state.lightCoords, state.ageInTicks);
        } else if (blockState.getRenderShape() == RenderShape.MODEL) {
            MovingBlockRenderState mb = new MovingBlockRenderState();
            mb.randomSeedPos = safePos;
            mb.blockPos = safePos;
            mb.blockState = blockState;
            mb.biome = level.getBiome(safePos);
            mb.cardinalLighting = level.cardinalLighting();
            mb.lightEngine = level.getLightEngine();
            poseStack.pushPose();
            poseStack.translate(-0.5, 0.0, -0.5);
            collector.submitMovingBlock(poseStack, mb, state.outlineColor);
            poseStack.popPose();
        } else {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            BlockModelResolver resolver = ((EntityRenderDispatcherMixin) (Object) dispatcher).voxelshift$getBlockModelResolver();
            BlockModelRenderState bmr = new BlockModelRenderState();
            resolver.update(bmr, blockState, DISPLAY_CONTEXT);
            if (!bmr.isEmpty()) {
                int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(red));
                poseStack.pushPose();
                poseStack.translate(-0.5, 0.0, -0.5);
                bmr.submit(poseStack, collector, state.lightCoords, overlay, state.outlineColor);
                poseStack.popPose();
            }
        }
        if (red) {
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, MorphEntityRenderHandler.HURT_FLASH_BOX, state.lightCoords);
        }
        poseStack.popPose();
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean submitAsMob(
            LivingEntityRenderState sourceState,
            EntityDisguiseStateAccess acc,
            EntityType<?> targetType,
            float disguiseScale,
            ClientLevel level,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        if (targetType == null || targetType == EntityTypes.PLAYER) return false;
        UUID uuid = acc.voxelshift$getEntityUuid() != null ? acc.voxelshift$getEntityUuid() : UUID.randomUUID();
        Entity dummy = MorphEntityRenderHandler.getOrCreateDummy(uuid, targetType, level);
        if (dummy == null) return false;

        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderer renderer = dispatcher.getRenderer(dummy);
        if (renderer == null) return false;

        EntityRenderState targetState = extractTargetMobState(sourceState, acc, targetType, uuid, dummy, renderer);
        if (targetState == null) return false;

        Vec3 off = renderer.getRenderOffset(targetState);
        poseStack.pushPose();
        if (Math.abs(disguiseScale - 1.0F) > 0.01F) {
            poseStack.scale(disguiseScale, disguiseScale, disguiseScale);
        }
        if (off != null && off != Vec3.ZERO) poseStack.translate(off.x, off.y, off.z);
        boolean prevHurt = submittingDisguisedHurt;
        submittingDisguisedHurt = sourceState.hasRedOverlay || sourceState.deathTime > 0.0F;
        try {
            renderer.submit(targetState, poseStack, collector, cameraState);
        } finally {
            submittingDisguisedHurt = prevHurt;
        }
        poseStack.popPose();
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static EntityRenderState extractTargetMobState(
            LivingEntityRenderState sourceState,
            EntityDisguiseStateAccess acc,
            EntityType<?> targetType,
            UUID uuid,
            Entity dummy,
            EntityRenderer renderer
    ) {
        float yawOff = (targetType == EntityTypes.ENDER_DRAGON) ? 180.0F : 0.0F;
        float bodyYaw = sourceState.bodyRot + yawOff;
        float headYaw = sourceState.bodyRot + sourceState.yRot + yawOff;
        int curTick = (int) sourceState.ageInTicks;

        dummy.setPosRaw(sourceState.x, sourceState.y, sourceState.z);
        dummy.setYRot(headYaw);
        dummy.yRotO = headYaw;
        dummy.setXRot(sourceState.xRot);
        dummy.xRotO = sourceState.xRot;
        dummy.tickCount = curTick;
        dummy.setOnGround(!acc.voxelshift$isMobAirborne());

        if (dummy instanceof LivingEntity dl) {
            float atk = acc.voxelshift$getMobAttackAnim();
            dl.yBodyRot = bodyYaw;
            dl.yBodyRotO = bodyYaw;
            dl.yHeadRot = headYaw;
            dl.yHeadRotO = headYaw;
            dl.attackAnim = atk;
            dl.oAttackAnim = atk;
            dl.swinging = atk > 0.05F;
            dl.hurtTime = (sourceState.hasRedOverlay || sourceState.deathTime > 0.0F) ? 10 : 0;
            dl.deathTime = (int) sourceState.deathTime;
        }
        if (dummy instanceof net.minecraft.world.entity.npc.villager.VillagerDataHolder vdh) {
            vdh.setVillagerData(net.minecraft.world.entity.npc.villager.Villager.createDefaultVillagerData());
        }

        if (dummy instanceof EnderDragon dummyDragon) {
            Integer prevTick = LAST_DRAGON_HIST_TICK.get(uuid);
            if (prevTick == null || Math.abs(curTick - prevTick) > 6) {

                for (int i = 0; i < 12; i++) {
                    dummyDragon.flightHistory.record(sourceState.y, bodyYaw);
                }
                LAST_DRAGON_HIST_TICK.put(uuid, curTick);
            } else if (curTick != prevTick) {
                dummyDragon.flightHistory.record(sourceState.y, bodyYaw);
                LAST_DRAGON_HIST_TICK.put(uuid, curTick);
            }
        }

        EntityRenderState targetState = renderer.createRenderState();
        renderer.extractRenderState(dummy, targetState, 1.0F);
        targetState.entityType = targetType;
        targetState.lightCoords = sourceState.lightCoords;
        targetState.ageInTicks = sourceState.ageInTicks;
        targetState.outlineColor = sourceState.outlineColor;
        targetState.displayFireAnimation = sourceState.displayFireAnimation;

        if (targetState instanceof EnderDragonRenderState drs) {
            drs.flapTime = (sourceState.ageInTicks * 0.055F) % 1.0F;
            drs.hasRedOverlay = sourceState.hasRedOverlay || sourceState.deathTime > 0.0F;
            drs.deathTime = sourceState.deathTime;
            drs.isLandingOrTakingOff = acc.voxelshift$isMobAirborne();
            drs.isSitting = !acc.voxelshift$isMobAirborne() && sourceState.walkAnimationSpeed < 0.04F;
        } else if (targetState instanceof LivingEntityRenderState lrs) {
            lrs.bodyRot = bodyYaw;
            lrs.yRot = sourceState.yRot;
            lrs.xRot = sourceState.xRot;
            lrs.walkAnimationPos = sourceState.walkAnimationPos;
            lrs.walkAnimationSpeed = sourceState.walkAnimationSpeed;
            lrs.hasRedOverlay = sourceState.hasRedOverlay || sourceState.deathTime > 0.0F;
            lrs.deathTime = sourceState.deathTime;
            lrs.isInWater = sourceState.isInWater;
            lrs.isBaby = acc.voxelshift$isMobBaby();
            lrs.pose = sourceState.pose;
            if (lrs.scale <= 0.01F) lrs.scale = 1.0F;

            if (lrs instanceof ShulkerRenderState sh) {
                sh.yBodyRot = sourceState.bodyRot;
                sh.yHeadRot = sourceState.bodyRot + sourceState.yRot;
                sh.peekAmount = sourceState.walkAnimationSpeed > 0.04F ? 0.35F : 0.15F;
            } else if (lrs instanceof WitherRenderState wth) {
                wth.yHeadRots[0] = sourceState.bodyRot + sourceState.yRot;
                wth.yHeadRots[1] = sourceState.bodyRot + sourceState.yRot;
                wth.xHeadRots[0] = sourceState.xRot;
                wth.xHeadRots[1] = sourceState.xRot;
            } else if (lrs instanceof SquidRenderState sq) {
                sq.tentacleAngle = 0.25F + 0.75F * Mth.abs(Mth.sin(sourceState.ageInTicks * 0.28F));
                sq.xBodyRot = sourceState.isInWater ? Mth.clamp(sourceState.xRot + 90.0F, 10.0F, 170.0F) : 0.0F;
            } else if (lrs instanceof PhantomRenderState ph) {
                ph.flapTime = sourceState.ageInTicks * 0.5F;
            } else if (lrs instanceof ChickenRenderState chk) {
                chk.flap = acc.voxelshift$isMobAirborne() ? (sourceState.ageInTicks * 0.95F) : 0.0F;
                chk.flapSpeed = acc.voxelshift$isMobAirborne() ? 1.0F : 0.0F;
            } else if (lrs instanceof BatRenderState bat) {
                bat.isResting = false;
            } else if (lrs instanceof BeeRenderState bee) {
                bee.isOnGround = !acc.voxelshift$isMobAirborne();
                bee.isAngry = acc.voxelshift$isMobAggressive();
            } else if (lrs instanceof DolphinRenderState dol) {
                dol.isMoving = sourceState.walkAnimationSpeed > 0.04F || sourceState.isInWater;
            } else if (lrs instanceof GuardianRenderState grd) {
                grd.tailAnimation = sourceState.ageInTicks * 0.65F;
            } else if (lrs instanceof GhastRenderState gh) {
                gh.isCharging = acc.voxelshift$getMobAttackAnim() > 0.05F;
            } else if (lrs instanceof AllayRenderState al) {
                al.isDancing = sourceState.walkAnimationSpeed > 0.04F;
            } else if (lrs instanceof VexRenderState vx) {
                vx.isCharging = acc.voxelshift$isMobAggressive();
            } else if (lrs instanceof WolfRenderState wf) {
                wf.isAngry = acc.voxelshift$isMobAggressive();
            } else if (lrs instanceof EquineRenderState eq) {
                eq.animateTail = sourceState.walkAnimationSpeed > 0.04F;
            } else if (lrs instanceof ZombieRenderState zrs) {
                zrs.isAggressive = acc.voxelshift$isMobAggressive();
            } else if (lrs instanceof IronGolemRenderState ig) {
                ig.attackTicksRemaining = acc.voxelshift$getMobAttackAnim() > 0.05F ? 7 : 0;
            } else if (lrs instanceof SlimeRenderState slm) {
                slm.size = 2;
                slm.squish = acc.voxelshift$isMobAirborne() ? 0.35F : 0.0F;
            } else if (lrs instanceof AxolotlRenderState ars) {
                ars.inWaterFactor = sourceState.isInWater ? 1.0F : 0.0F;
                ars.onGroundFactor = 1.0F - ars.inWaterFactor;
                ars.movingFactor = sourceState.walkAnimationSpeed > 0.03F ? 1.0F : 0.0F;
            } else if (lrs instanceof TurtleRenderState trs) {
                trs.isOnLand = !sourceState.isInWater;
            } else if (lrs instanceof CreakingRenderState crk) {
                crk.eyesGlowing = true;
                crk.canMove = true;
            } else if (lrs instanceof RabbitRenderState rrs) {
                rrs.jumpCompletion = acc.voxelshift$isMobAirborne() ? 0.5F : 0.0F;
            } else if (lrs instanceof FrogRenderState frg) {
                frg.isSwimming = sourceState.isInWater;
            } else if (lrs instanceof BreezeRenderState brs) {
                brs.idle.startIfStopped((int) sourceState.ageInTicks);
            } else if (lrs instanceof WardenRenderState wrs) {
                wrs.tendrilAnimation = sourceState.walkAnimationSpeed > 0.05F ? Mth.abs(Mth.sin(sourceState.ageInTicks * 0.32F)) : 0.12F;
                wrs.heartAnimation = 0.5F + 0.5F * Mth.sin(sourceState.ageInTicks * 0.22F);
            }
        }
        return targetState;
    }

    private static boolean submitAsChimera(
            LivingEntityRenderState sourceState,
            EntityDisguiseStateAccess acc,
            ChimeraSpec spec,
            float disguiseScale,
            ClientLevel level,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        if (spec == null || spec.resolveBody() == null) return false;
        UUID uuid = acc.voxelshift$getEntityUuid() != null ? acc.voxelshift$getEntityUuid() : UUID.randomUUID();
        boolean red = sourceState.hasRedOverlay || sourceState.deathTime > 0.0F;
        boolean attacking = acc.voxelshift$getMobAttackAnim() > 0.05F || acc.voxelshift$isMobAggressive();

        poseStack.pushPose();
        if (Math.abs(disguiseScale - 1.0F) > 0.01F) {
            poseStack.scale(disguiseScale, disguiseScale, disguiseScale);
        }
        if (sourceState.deathTime > 0.0F) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - sourceState.bodyRot));
            poseStack.mulPose(Axis.ZP.rotationDegrees(deathToppleDegrees(sourceState)));
            poseStack.mulPose(Axis.YP.rotationDegrees(-(180.0F - sourceState.bodyRot)));
        }
        boolean ok = ChimeraPartRenderer.submitAssembledChimera(
                spec, sourceState, uuid,
                sourceState.bodyRot, sourceState.yRot, sourceState.xRot,
                sourceState.walkAnimationPos, sourceState.walkAnimationSpeed, sourceState.ageInTicks,
                sourceState.isInWater, acc.voxelshift$isMobAirborne(), attacking, false, red,
                sourceState.lightCoords, poseStack, collector
        );
        poseStack.popPose();
        return ok;
    }
}
