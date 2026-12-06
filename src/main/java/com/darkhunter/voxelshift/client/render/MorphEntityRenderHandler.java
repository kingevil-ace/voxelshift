package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.mixin.EntityRenderDispatcherMixin;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.MobVariantRegistry;
import com.darkhunter.voxelshift.morph.ModCompatEngine;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.animal.parrot.ParrotModel;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.CatRenderState;
import net.minecraft.client.renderer.entity.state.CowRenderState;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.entity.state.PigRenderState;
import net.minecraft.client.renderer.entity.state.SalmonRenderState;
import net.minecraft.client.renderer.entity.state.TropicalFishRenderState;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.client.renderer.entity.state.ZombieVillagerRenderState;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.animal.chicken.ChickenVariant;
import net.minecraft.world.entity.animal.cow.CowVariant;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.feline.CatVariant;
import net.minecraft.world.entity.animal.fish.Salmon;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.frog.FrogVariant;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.pig.PigVariant;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AllayRenderState;
import net.minecraft.client.renderer.entity.state.ArmadilloRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.AxolotlRenderState;
import net.minecraft.client.renderer.entity.state.BatRenderState;
import net.minecraft.client.renderer.entity.state.BeeRenderState;
import net.minecraft.client.renderer.entity.state.BreezeRenderState;
import net.minecraft.client.renderer.entity.state.CamelRenderState;
import net.minecraft.client.renderer.entity.state.ChickenRenderState;
import net.minecraft.client.renderer.entity.state.CopperGolemRenderState;
import net.minecraft.client.renderer.entity.state.CreakingRenderState;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.client.renderer.entity.state.DolphinRenderState;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.entity.state.FelineRenderState;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.client.renderer.entity.state.FrogRenderState;
import net.minecraft.client.renderer.entity.state.GhastRenderState;
import net.minecraft.client.renderer.entity.state.GuardianRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.MushroomCowRenderState;
import net.minecraft.client.renderer.entity.state.PandaRenderState;
import net.minecraft.client.renderer.entity.state.ParrotRenderState;
import net.minecraft.client.renderer.entity.state.PhantomRenderState;
import net.minecraft.client.renderer.entity.state.PiglinRenderState;
import net.minecraft.client.renderer.entity.state.PolarBearRenderState;
import net.minecraft.client.renderer.entity.state.PufferfishRenderState;
import net.minecraft.client.renderer.entity.state.RabbitRenderState;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
import net.minecraft.client.renderer.entity.state.ShulkerRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.entity.state.SnifferRenderState;
import net.minecraft.client.renderer.entity.state.SquidRenderState;
import net.minecraft.client.renderer.entity.state.StriderRenderState;
import net.minecraft.client.renderer.entity.state.TurtleRenderState;
import net.minecraft.client.renderer.entity.state.VexRenderState;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.PiglinArmPose;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class MorphEntityRenderHandler {
    private static final BlockDisplayContext DISPLAY_CONTEXT = BlockDisplayContext.create();
    private static final EntitySpawnRequest FORCE_SPAWN = new EntitySpawnRequest(EntitySpawnReason.COMMAND, true);

    private static final AtomicInteger DUMMY_ID_COUNTER = new AtomicInteger(1_900_000_000);

    private static final Map<String, Entity> DUMMY_MOB_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, EntityRenderState> DUMMY_STATE_CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, MobAnimTracker> ANIM_TRACKERS = new ConcurrentHashMap<>();
    private static final Set<Identifier> FAILED_ENTITY_TYPES = ConcurrentHashMap.newKeySet();

    private static final class MobAnimTracker {
        int lastTick = -1;
        int lastDragonHistTick = -1;
        float prevWalkPos = 0.0F;
        float walkPos = 0.0F;
        float prevWalkSpeed = 0.0F;
        float walkSpeed = 0.0F;
        float flapAngle = 0.0F;
        float squish = 0.0F;
        boolean wasOnGround = true;
        int attackTicks = 0;
        int lastPrimaryCd = 0;
        int lastSecondaryCd = 0;
        int skillAnimTicks = 0;

        float prevAxInWater = 0.0F, axInWater = 0.0F;
        float prevAxMoving = 0.0F, axMoving = 0.0F;
        float prevAxPlayDead = 0.0F, axPlayDead = 0.0F;
        float prevSitBlend = 0.0F, sitBlend = 0.0F;
        float prevCrouchBlend = 0.0F, crouchBlend = 0.0F;
        float prevBearStand = 0.0F, bearStand = 0.0F;
        float prevHopPhase = 0.0F, hopPhase = 0.0F;

        final AnimationState idleAnim = new AnimationState();
        final AnimationState moveAnim = new AnimationState();
        final AnimationState jumpAnim = new AnimationState();
        final AnimationState attackAnim = new AnimationState();
        final AnimationState specialAnim = new AnimationState();
        final AnimationState crouchAnim = new AnimationState();
        final AnimationState swimAnim = new AnimationState();

        float walkPos(float pt) { return Mth.lerp(pt, prevWalkPos, walkPos); }
        float walkSpeed(float pt) { return Mth.lerp(pt, prevWalkSpeed, walkSpeed); }
        float axInWater(float pt) { return Mth.lerp(pt, prevAxInWater, axInWater); }
        float axMoving(float pt) { return Mth.lerp(pt, prevAxMoving, axMoving); }
        float axPlayDead(float pt) { return Mth.lerp(pt, prevAxPlayDead, axPlayDead); }
        float sitBlend(float pt) { return Mth.lerp(pt, prevSitBlend, sitBlend); }
        float crouchBlend(float pt) { return Mth.lerp(pt, prevCrouchBlend, crouchBlend); }
        float bearStand(float pt) { return Mth.lerp(pt, prevBearStand, bearStand); }
        float hopPhase(float pt) { return Mth.lerp(pt, prevHopPhase, hopPhase); }

        void stepIfNewTick(Avatar avatar, MorphData data) {
            int tick = avatar.tickCount;
            if (tick == lastTick) return;
            lastTick = tick;

            prevWalkPos = walkPos;
            prevWalkSpeed = walkSpeed;
            prevAxInWater = axInWater;
            prevAxMoving = axMoving;
            prevAxPlayDead = axPlayDead;
            prevSitBlend = sitBlend;
            prevCrouchBlend = crouchBlend;
            prevBearStand = bearStand;
            prevHopPhase = hopPhase;

            if (!Float.isFinite(walkPos) || !Float.isFinite(walkSpeed)) {
                walkPos = 0.0F;
                prevWalkPos = 0.0F;
                walkSpeed = 0.0F;
                prevWalkSpeed = 0.0F;
            }
            if (walkPos > 10000.0F) {
                float wrapped = walkPos % 1000.0F;
                prevWalkPos = wrapped - (walkPos - prevWalkPos);
                walkPos = wrapped;
            }

            double dx = avatar.getX() - avatar.xOld;
            double dy = avatar.getY() - avatar.yOld;
            double dz = avatar.getZ() - avatar.zOld;
            float horiz = (float) Math.hypot(dx, dz);
            if (horiz > 4.0F) {
                horiz = 0.0F;
            }
            Vec3 vel = avatar.getDeltaMovement();
            float velHoriz = (float) Math.hypot(vel.x, vel.z);
            float effHoriz = Math.max(horiz, velHoriz * 0.85F);
            float total = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

            boolean inWater = avatar.isInWater();
            boolean onGround = avatar.onGround();
            boolean crouching = avatar.isShiftKeyDown();

            float scaleNorm = Mth.clamp((float) Math.pow(Math.max(0.01F, data.morphScale()), 0.14), 0.72F, 1.32F);
            float rawSpeed = Mth.clamp((inWater ? Math.max(effHoriz, 0.06F) : effHoriz) * 4.0F / scaleNorm, 0.0F, 1.0F);
            walkSpeed = Mth.lerp(0.40F, walkSpeed, rawSpeed);
            if (walkSpeed > 0.004F) {
                walkPos += walkSpeed;
            }

            if (!onGround) {
                flapAngle += 0.65F;
            } else if (horiz > 0.02F) {
                flapAngle += 0.25F;
            } else {
                flapAngle *= 0.82F;
            }

            if (wasOnGround && !onGround && dy > 0.05) {
                squish = 0.65F;
            } else if (!wasOnGround && onGround) {
                squish = -0.65F;
            } else {
                squish *= 0.72F;
            }
            wasOnGround = onGround;

            if (avatar.swinging || avatar.attackAnim > 0.05F) {
                attackTicks = 10;
            } else if (attackTicks > 0) {
                attackTicks--;
            }

            int pCd = data.primaryCooldownTicks();
            int sCd = data.secondaryCooldownTicks();
            if (pCd > lastPrimaryCd || sCd > lastSecondaryCd) {
                skillAnimTicks = 20;
            } else if (skillAnimTicks > 0) {
                skillAnimTicks--;
            }
            lastPrimaryCd = pCd;
            lastSecondaryCd = sCd;

            boolean moving = horiz > 0.014F || total > 0.026F;

            axInWater = Mth.lerp(0.24F, axInWater, inWater ? 1.0F : 0.0F);
            axMoving = Mth.lerp(0.26F, axMoving, moving ? 1.0F : 0.0F);
            axPlayDead = Mth.lerp(0.22F, axPlayDead, data.specialToggle() ? 1.0F : 0.0F);
            sitBlend = Mth.lerp(0.25F, sitBlend, (crouching && !moving) ? 1.0F : 0.0F);
            crouchBlend = Mth.lerp(0.25F, crouchBlend, (crouching && moving) ? 1.0F : 0.0F);
            bearStand = Mth.lerp(0.28F, bearStand, (attackTicks > 0 || skillAnimTicks > 0) ? 1.0F : 0.0F);
            hopPhase = moving || !onGround ? ((hopPhase + 0.22F) % 1.0F) : Mth.lerp(0.35F, hopPhase, 0.0F);

            idleAnim.startIfStopped(tick);
            moveAnim.animateWhen(moving, tick);
            jumpAnim.animateWhen(!onGround && !inWater, tick);
            attackAnim.animateWhen(attackTicks > 0, tick);
            specialAnim.animateWhen(skillAnimTicks > 0, tick);
            crouchAnim.animateWhen(crouching && !moving, tick);
            swimAnim.animateWhen(inWater, tick);
        }
    }

    static final List<VoxelCubeBatchRenderer.RenderVoxel> HURT_FLASH_BOX;
    static {
        VoxelCubeBatchRenderer.RenderVoxel rv = new VoxelCubeBatchRenderer.RenderVoxel();
        rv.x = 0.0F;
        rv.y = 0.50F;
        rv.z = 0.0F;
        rv.halfSize = 0.515F;
        rv.r = 255;
        rv.g = 40;
        rv.b = 40;
        rv.a = 115;
        HURT_FLASH_BOX = Collections.singletonList(rv);
    }

    public static float[] computeSmoothAvatarWalk(Avatar avatar, MorphData data, float partialTick) {
        if (avatar == null || data == null) return new float[]{0.0F, 0.0F};
        MobAnimTracker tr = ANIM_TRACKERS.computeIfAbsent(avatar.getUUID(), k -> new MobAnimTracker());
        tr.stepIfNewTick(avatar, data);
        return new float[]{tr.walkPos(partialTick), tr.walkSpeed(partialTick)};
    }

    public static void clearCache() {
        DUMMY_MOB_CACHE.clear();
        DUMMY_STATE_CACHE.clear();
        ANIM_TRACKERS.clear();
        FAILED_ENTITY_TYPES.clear();
    }

    public static Set<Identifier> getFailedEntityTypes() {
        return Collections.unmodifiableSet(FAILED_ENTITY_TYPES);
    }

    private static final UUID LAB_PREVIEW_UUID = UUID.fromString("00000000-0000-4000-8000-c41a3a000001");
    private static final UUID STUDIO_PREVIEW_UUID = UUID.fromString("00000000-0000-4000-8000-c41a3a000002");

    public static volatile MorphData studioPreviewOverride = null;

    public static float[] computePreviewBoxDims(MorphData data) {
        if (data == null || data.isHuman() || data.isPlayerDisguise() || data.mode() == MorphMode.SWARM) {
            return new float[]{0.75F, 1.85F};
        }
        if (data.isBlock() || data.mode() == MorphMode.CUBE) {
            return new float[]{1.05F, 1.05F};
        }
        EntityType<?> type = data.resolveEntityType();
        if (type == null) {
            return new float[]{0.85F, 1.8F};
        }
        if (type == EntityTypes.ENDER_DRAGON) return new float[]{6.4F, 3.8F};
        if (type == EntityTypes.WITHER) return new float[]{2.0F, 3.6F};
        if (type == EntityTypes.GHAST || type == EntityTypes.HAPPY_GHAST) return new float[]{4.2F, 4.8F};
        if (type == EntityTypes.ELDER_GUARDIAN) return new float[]{2.5F, 2.5F};
        if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) {
            int sz = data.variantIndex() == 0 ? 2 : data.variantIndex();
            float d = Math.max(0.55F, sz * 0.52F);
            return new float[]{d, d};
        }
        var dims = type.getDimensions();
        float w = Math.max(0.45F, dims.width());
        float h = Math.max(0.45F, dims.height());
        if (data.isChimera() && data.resolveChimera() != null) {
            EntityType<?> legs = data.resolveChimera().resolveLegs();
            if (legs != null) {
                w = Math.max(w, legs.getDimensions().width() * 0.9F);
                h = Math.max(h, legs.getDimensions().height());
            }
        }
        MorphPackRegistry.MorphPack pack = data.resolvePack();
        if (pack != null && pack.isMountedDuo()) {
            h += 0.75F;
        }
        return new float[]{w, h};
    }

    public static void extractMorphState(Avatar avatar, AvatarRenderState state, float partialTick) {
        MorphRenderStateAccess acc = (MorphRenderStateAccess) state;
        Minecraft mc = Minecraft.getInstance();

        MorphData studioPreview = studioPreviewOverride;
        if (studioPreview != null && avatar == mc.player) {
            float[] pDims = computePreviewBoxDims(studioPreview);
            state.boundingBoxWidth = pDims[0];
            state.boundingBoxHeight = pDims[1];
            state.scale = 1.0F;
            state.nameTag = null;
            state.shadowRadius = 0.0F;
            state.shadowPieces.clear();

            acc.voxelshift$setPlayerUuid(STUDIO_PREVIEW_UUID);
            acc.voxelshift$setPartialTick(partialTick);
            acc.voxelshift$setMorphData(studioPreview);
            acc.voxelshift$setLocalFirstPerson(false);
            acc.voxelshift$setBlockPos(avatar.blockPosition());
            acc.voxelshift$setPlayerBodyYaw(state.bodyRot);
            acc.voxelshift$setVelocity(0, 0, 0);
            acc.voxelshift$setSnapOffset(0, 0, 0);
            acc.voxelshift$setMovingBlockState(null);
            acc.voxelshift$setSpecialBlockState(null);
            acc.voxelshift$setMobRenderState(null);
            acc.voxelshift$setRiderRenderState(null);
            acc.voxelshift$setRiderOffsetY(0.0);
            if (studioPreview.isPlayerDisguise() && !studioPreview.playerName().isEmpty()) {
                var skin = PlayerDisguiseSkinCache.resolveSkin(studioPreview.playerName());
                if (skin != null) {
                    state.skin = skin;
                }
            } else if (mc.level != null) {
                if (studioPreview.isBlock()) {
                    extractBlockRenderData(acc, studioPreview.blockState(), mc.level, avatar.blockPosition());
                } else if (studioPreview.isMob()) {
                    extractMobRenderData(acc, avatar, state, studioPreview, mc.level, partialTick);
                }
            }
            return;
        }

        ChimeraSpec previewSpec = ChimeraPartRenderer.labPreviewOverride;
        if (previewSpec != null && avatar == mc.player) {
            MorphData previewData = new MorphData(
                    MorphMode.MOB, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    previewSpec.bodyId(), false, 0, false, 0, 0, 0, 0, false, 0, 0, 1,
                    "", "", 1.0F, previewSpec.encode(), 0, 0, 0
            );
            float[] pDims = computePreviewBoxDims(previewData);
            state.boundingBoxWidth = pDims[0];
            state.boundingBoxHeight = pDims[1];
            state.scale = 1.0F;
            state.nameTag = null;
            state.shadowRadius = 0.0F;
            state.shadowPieces.clear();

            acc.voxelshift$setPlayerUuid(LAB_PREVIEW_UUID);
            acc.voxelshift$setPartialTick(partialTick);
            acc.voxelshift$setMorphData(previewData);
            acc.voxelshift$setLocalFirstPerson(false);
            acc.voxelshift$setBlockPos(avatar.blockPosition());
            acc.voxelshift$setPlayerBodyYaw(state.bodyRot);
            acc.voxelshift$setVelocity(0, 0, 0);
            acc.voxelshift$setSnapOffset(0, 0, 0);
            acc.voxelshift$setMovingBlockState(null);
            acc.voxelshift$setSpecialBlockState(null);
            acc.voxelshift$setMobRenderState(null);
            acc.voxelshift$setRiderRenderState(null);
            acc.voxelshift$setRiderOffsetY(0.0);
            if (mc.level != null) {
                extractMobRenderData(acc, avatar, state, previewData, mc.level, partialTick);
            }
            return;
        }

        UUID uuid = avatar.getUUID();
        acc.voxelshift$setPlayerUuid(uuid);
        acc.voxelshift$setPartialTick(partialTick);

        MorphData data = MorphManager.getClient(uuid);

        if (avatar == mc.player && data.mode() == MorphMode.SWARM && !data.specialToggle()) {
            var effective = com.darkhunter.voxelshift.morph.SwarmAdaptationEngine.resolveEffectiveForm(mc.player, data);
            if (effective.id != data.variantIndex()) {
                data = data.withVariant(effective.id);
            }
        }
        acc.voxelshift$setMorphData(data);

        VoxelSwarmAnimator.AnimState anim = VoxelSwarmAnimator.getOrUpdate(uuid, data);
        long now = System.currentTimeMillis();

        boolean hasScreen = mc.gui != null && mc.gui.screen() != null;
        boolean isLocalFirstPerson = (avatar == mc.player) && mc.options.getCameraType().isFirstPerson() && !hasScreen;
        acc.voxelshift$setLocalFirstPerson(isLocalFirstPerson);

        if (avatar instanceof AbstractClientPlayer acp && acp.getSkin() != null) {
            acc.voxelshift$setSkinTexture(acp.getSkin().body().texturePath());
            acc.voxelshift$setSlimSkin(acp.getSkin().model() == PlayerModelType.SLIM);
        } else if (state.skin != null) {
            acc.voxelshift$setSkinTexture(state.skin.body().texturePath());
            acc.voxelshift$setSlimSkin(state.skin.model() == PlayerModelType.SLIM);
        }

        BlockPos pos = data.gridSnapped()
                ? BlockPos.containing(data.snapX(), data.snapY() + 0.1, data.snapZ())
                : avatar.blockPosition();
        acc.voxelshift$setBlockPos(pos);
        acc.voxelshift$setPlayerBodyYaw(Mth.rotLerp(partialTick, avatar.yBodyRotO, avatar.yBodyRot));

        Vec3 vel = avatar.getDeltaMovement();

        double moveDx = avatar.getX() - avatar.xOld;
        double moveDy = avatar.getY() - avatar.yOld;
        double moveDz = avatar.getZ() - avatar.zOld;
        double effVx = Math.abs(moveDx) > Math.abs(vel.x) ? moveDx : vel.x;
        double effVy = Math.abs(moveDy) > Math.abs(vel.y) ? moveDy : vel.y;
        double effVz = Math.abs(moveDz) > Math.abs(vel.z) ? moveDz : vel.z;
        acc.voxelshift$setVelocity(effVx, effVy, effVz);
        acc.voxelshift$setArmorPalette(SkinVoxelSampler.extractArmorPalette(avatar));
        acc.voxelshift$setOnGround(avatar.onGround());
        acc.voxelshift$setWalkAnim(state.walkAnimationPos, state.walkAnimationSpeed);
        float yawRate = Mth.wrapDegrees(avatar.yBodyRot - avatar.yBodyRotO);
        acc.voxelshift$setExtraSwarmMotion(yawRate, state.yRot, state.xRot, avatar.getAttackAnim(partialTick));

        ItemStack chest = avatar.getItemBySlot(EquipmentSlot.CHEST);
        boolean wearingElytra = !chest.isEmpty() && (chest.is(Items.ELYTRA)
                || chest.has(net.minecraft.core.component.DataComponents.GLIDER));
        boolean elytraFlying = wearingElytra && (avatar.isFallFlying() || state.isFallFlying);
        acc.voxelshift$setWearingElytra(wearingElytra);
        acc.voxelshift$setElytraFlying(elytraFlying);

        if (data.gridSnapped() && (data.isBlock() || data.mode() == MorphMode.CUBE)) {
            double lerpedX = Mth.lerp(partialTick, avatar.xOld, avatar.getX());
            double lerpedY = Mth.lerp(partialTick, avatar.yOld, avatar.getY());
            double lerpedZ = Mth.lerp(partialTick, avatar.zOld, avatar.getZ());
            acc.voxelshift$setSnapOffset(data.snapX() - lerpedX, data.snapY() - lerpedY, data.snapZ() - lerpedZ);
        } else {
            acc.voxelshift$setSnapOffset(0.0, 0.0, 0.0);
        }

        acc.voxelshift$setMovingBlockState(null);
        acc.voxelshift$setSpecialBlockState(null);
        acc.voxelshift$setMobRenderState(null);
        acc.voxelshift$setRiderRenderState(null);
        acc.voxelshift$setRiderOffsetY(0.0);

        MorphData targetToExtract = null;
        if (data.isDisguised()) {
            targetToExtract = data;
        } else if (anim.previousData.isDisguised() && anim.isTransitioning(now)) {
            targetToExtract = anim.previousData;
        }

        if (targetToExtract != null && mc.level != null) {
            if (targetToExtract.isBlock()) {
                extractBlockRenderData(acc, targetToExtract.blockState(), mc.level, pos);
            } else if (targetToExtract.isMob()) {
                extractMobRenderData(acc, avatar, state, targetToExtract, mc.level, partialTick);
            }
        }

        if (!data.isHuman() || anim.isTransitioning(now)) {
            boolean isFluidMorph = (data.isBlock() && !data.blockState().getFluidState().isEmpty())
                    || (anim.isTransitioning(now) && anim.previousData.isBlock()
                    && !anim.previousData.blockState().getFluidState().isEmpty());
            if (isFluidMorph || (data.isBlock() && (data.gridSnapped() || data.rotationLocked()))) {
                state.shadowRadius = 0.0F;
                state.shadowPieces.clear();
            }
        }
    }

    private static void extractBlockRenderData(MorphRenderStateAccess acc, BlockState blockState, ClientLevel level, BlockPos pos) {
        if (!blockState.getFluidState().isEmpty()) {
            return;
        }
        if (blockState.getRenderShape() == RenderShape.MODEL) {
            MovingBlockRenderState mb = new MovingBlockRenderState();
            mb.randomSeedPos = pos;
            mb.blockPos = pos;
            mb.blockState = blockState;
            mb.biome = level.getBiome(pos);
            mb.cardinalLighting = level.cardinalLighting();
            mb.lightEngine = level.getLightEngine();
            acc.voxelshift$setMovingBlockState(mb);
        } else {
            try {
                EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
                BlockModelResolver resolver = ((EntityRenderDispatcherMixin) (Object) dispatcher).voxelshift$getBlockModelResolver();
                BlockModelRenderState bmr = new BlockModelRenderState();
                resolver.update(bmr, blockState, DISPLAY_CONTEXT);
                if (!bmr.isEmpty()) {
                    acc.voxelshift$setSpecialBlockState(bmr);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void extractMobRenderData(
            MorphRenderStateAccess acc,
            Avatar avatar,
            AvatarRenderState avatarState,
            MorphData data,
            ClientLevel level,
            float partialTick
    ) {
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (FAILED_ENTITY_TYPES.contains(id)) return;

        Entity dummy = getOrCreateDummy(avatar.getUUID(), type, level);
        if (dummy == null) return;

        UUID trackerKey = (studioPreviewOverride != null || ChimeraPartRenderer.labPreviewOverride != null)
                ? STUDIO_PREVIEW_UUID
                : avatar.getUUID();
        MobAnimTracker tracker = ANIM_TRACKERS.computeIfAbsent(trackerKey, k -> new MobAnimTracker());
        tracker.stepIfNewTick(avatar, data);

        MorphPackRegistry.MorphPack pack = data.resolvePack();
        boolean isMountedPack = pack != null && pack.isMountedDuo();

        syncDummyWithPlayer(dummy, avatar, data, tracker, !isMountedPack);
        try {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderer renderer = dispatcher.getRenderer(dummy);
            if (renderer == null) return;

            String stateKey = avatar.getUUID() + "|" + id;
            EntityRenderState mobState = DUMMY_STATE_CACHE.computeIfAbsent(stateKey, k -> renderer.createRenderState());
            if (mobState == null) return;

            renderer.extractRenderState(dummy, mobState, partialTick);

            float yawOffset = (type == EntityTypes.ENDER_DRAGON) ? 180.0F : 0.0F;
            mobState.entityType = type;
            mobState.x = avatarState.x;
            mobState.y = avatarState.y;
            mobState.z = avatarState.z;
            mobState.ageInTicks = avatarState.ageInTicks;
            mobState.isInvisible = false;
            mobState.nameTag = null;
            mobState.scoreText = null;
            mobState.lightCoords = avatarState.lightCoords;
            mobState.outlineColor = avatarState.outlineColor;
            mobState.displayFireAnimation = avatarState.displayFireAnimation;
            mobState.distanceToCameraSq = avatarState.distanceToCameraSq;
            mobState.shadowPieces.clear();

            if (mobState instanceof LivingEntityRenderState lrs) {
                lrs.isInvisibleToPlayer = false;
                lrs.bodyRot = avatarState.bodyRot + yawOffset;
                lrs.yRot = avatarState.yRot;
                lrs.xRot = avatarState.xRot;

                float smoothSpeed = tracker.walkSpeed(partialTick);
                float smoothPos = tracker.walkPos(partialTick);
                if (mobState instanceof HumanoidRenderState && !data.hasCustomScale()) {
                    smoothSpeed = Math.max(avatarState.walkAnimationSpeed, smoothSpeed);
                    smoothPos = avatarState.walkAnimationPos;
                } else if (avatar.isInWater() && smoothSpeed < 0.35F) {
                    smoothSpeed = 0.42F;
                    smoothPos = avatarState.ageInTicks * 0.25F;
                }
                lrs.walkAnimationPos = smoothPos;
                lrs.walkAnimationSpeed = smoothSpeed;
                lrs.hasRedOverlay = avatarState.hasRedOverlay;
                lrs.deathTime = avatarState.deathTime;
                lrs.isInWater = avatar.isInWater();
                lrs.isBaby = MobVariantRegistry.isBabyVariant(data.variantIndex()) && MobVariantRegistry.canBeBaby(type);

                lrs.pose = (mobState instanceof HumanoidRenderState) ? avatar.getPose() : net.minecraft.world.entity.Pose.STANDING;
                if (lrs.scale <= 0.01F) lrs.scale = 1.0F;
            }

            applyMobAnimationsAndVariants(mobState, type, avatar, data, avatarState, tracker, level, partialTick);

            acc.voxelshift$setMobRenderState(mobState);

            if (isMountedPack) {
                extractRiderRenderData(acc, dummy, pack, avatar, avatarState, data, tracker, level, partialTick);
            }
        } catch (Throwable t) {
            FAILED_ENTITY_TYPES.add(id);
            VoxelShiftMod.LOGGER.warn("VoxelShift could not extract mob renderer for {}: {}", id, t.toString());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void extractRiderRenderData(
            MorphRenderStateAccess acc,
            Entity mountDummy,
            MorphPackRegistry.MorphPack pack,
            Avatar avatar,
            AvatarRenderState avatarState,
            MorphData data,
            MobAnimTracker tracker,
            ClientLevel level,
            float partialTick
    ) {
        EntityType<?> riderType = pack.riderEntity();
        if (riderType == null) return;
        Identifier riderId = BuiltInRegistries.ENTITY_TYPE.getKey(riderType);
        if (FAILED_ENTITY_TYPES.contains(riderId)) return;

        Entity riderDummy = getOrCreateDummy(avatar.getUUID(), riderType, level);
        if (riderDummy == null) return;

        syncDummyWithPlayer(riderDummy, avatar, data, tracker, true);
        if (riderDummy instanceof LivingEntity livingRider && pack.riderWeapon() != Items.AIR) {
            ItemStack playerMain = avatar.getMainHandItem();
            ItemStack desired = !playerMain.isEmpty() ? playerMain : new ItemStack(pack.riderWeapon());
            if (!ItemStack.matches(livingRider.getItemBySlot(EquipmentSlot.MAINHAND), desired)) {
                livingRider.setItemSlot(EquipmentSlot.MAINHAND, desired.copy());
            }
        }

        try {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderer riderRenderer = dispatcher.getRenderer(riderDummy);
            if (riderRenderer == null) return;

            String riderStateKey = avatar.getUUID() + "|rider|" + riderId;
            EntityRenderState riderState = DUMMY_STATE_CACHE.computeIfAbsent(riderStateKey, k -> riderRenderer.createRenderState());
            if (riderState == null) return;

            riderRenderer.extractRenderState(riderDummy, riderState, partialTick);

            double seatOffsetY = mountDummy.getPassengerRidingPosition(riderDummy).y - mountDummy.getY() + pack.riderSeatOffsetY();
            if (!Double.isFinite(seatOffsetY) || seatOffsetY < 0.1 || seatOffsetY > 4.0) {
                seatOffsetY = Math.max(0.45, mountDummy.getBbHeight() * 0.72);
            }

            riderState.entityType = riderType;
            riderState.x = avatarState.x;
            riderState.y = avatarState.y + seatOffsetY;
            riderState.z = avatarState.z;
            riderState.ageInTicks = avatarState.ageInTicks;
            riderState.isInvisible = false;
            riderState.nameTag = null;
            riderState.scoreText = null;
            riderState.lightCoords = avatarState.lightCoords;
            riderState.outlineColor = avatarState.outlineColor;
            riderState.displayFireAnimation = avatarState.displayFireAnimation;
            riderState.distanceToCameraSq = avatarState.distanceToCameraSq;
            riderState.shadowPieces.clear();

            if (riderState instanceof LivingEntityRenderState lrs) {
                lrs.isInvisibleToPlayer = false;
                lrs.bodyRot = avatarState.bodyRot;
                lrs.yRot = avatarState.yRot;
                lrs.xRot = avatarState.xRot;
                lrs.walkAnimationPos = 0.0F;
                lrs.walkAnimationSpeed = 0.0F;
                lrs.hasRedOverlay = avatarState.hasRedOverlay;
                lrs.deathTime = avatarState.deathTime;
                lrs.isInWater = avatar.isInWater();
                if (lrs.scale <= 0.01F) lrs.scale = 1.0F;
            }
            if (riderState instanceof HumanoidRenderState hrs) {
                hrs.isPassenger = true;
            }

            applyMobAnimationsAndVariants(riderState, riderType, avatar, data, avatarState, tracker, level, partialTick);

            boolean isLocalCharging = (avatar == Minecraft.getInstance().player) && VoxelShiftClient.isChargingSkill();
            if (riderState instanceof ArmedEntityRenderState ars && pack.riderWeapon() != Items.AIR) {
                if (pack.riderWeapon() == Items.IRON_SPEAR) {
                    ars.rightArmPose = HumanoidModel.ArmPose.SPEAR;
                } else if (pack.riderWeapon() == Items.TRIDENT) {
                    ars.rightArmPose = isLocalCharging ? HumanoidModel.ArmPose.THROW_TRIDENT : HumanoidModel.ArmPose.ITEM;
                }
            }
            if (riderState instanceof HumanoidRenderState hrs && isLocalCharging) {
                hrs.isUsingItem = true;
                hrs.ticksUsingItem = VoxelShiftClient.getChargeTicks();
            }

            acc.voxelshift$setRiderRenderState(riderState);
            acc.voxelshift$setRiderOffsetY(seatOffsetY);
        } catch (Throwable t) {
            FAILED_ENTITY_TYPES.add(riderId);
            VoxelShiftMod.LOGGER.warn("VoxelShift failed extracting rider renderer for {}: {}", riderId, t.toString());
        }
    }

    private static void applyMobAnimationsAndVariants(
            EntityRenderState mobState,
            EntityType<?> type,
            Avatar avatar,
            MorphData data,
            AvatarRenderState avatarState,
            MobAnimTracker tr,
            ClientLevel level,
            float partialTick
    ) {
        float age = avatarState.ageInTicks;
        boolean moving = tr.walkSpeed(partialTick) > 0.04F || avatarState.walkAnimationSpeed > 0.04F;
        boolean inWater = avatar.isInWater();
        boolean onGround = avatar.onGround();
        boolean crouching = avatar.isShiftKeyDown();

        MorphEmote emote = data.activeEmote();
        boolean emSit = emote == MorphEmote.SIT;
        boolean emSleep = emote == MorphEmote.SLEEP;
        boolean emDead = emote == MorphEmote.PLAY_DEAD;
        boolean emRoar = emote == MorphEmote.ROAR;
        boolean emWag = emote == MorphEmote.WAG_HAPPY;
        boolean emDance = emote == MorphEmote.DANCE;
        boolean emSpin = emote == MorphEmote.SPIN_TAUNT;

        if (mobState instanceof CreeperRenderState crs) {
            crs.isPowered = data.specialToggle();
            crs.swelling = emRoar ? 0.55F : (data.primaryCooldownTicks() > 75 ? (data.primaryCooldownTicks() - 75) / 15.0F : 0.0F);
        } else if (mobState instanceof FoxRenderState frs) {
            Fox.Variant[] vals = Fox.Variant.values();
            frs.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];
            frs.isSitting = emSit || (crouching && !moving);
            frs.isSleeping = emSleep;
            frs.isCrouching = !emSit && !emSleep && crouching && moving;
            frs.crouchAmount = tr.crouchBlend(partialTick);
            frs.isPouncing = !onGround && avatar.getDeltaMovement().y > 0.08;
        } else if (mobState instanceof FelineRenderState fls) {
            fls.isSitting = emSit || (crouching && !moving);
            fls.isCrouching = !emSit && !emSleep && crouching && moving;
            fls.isSprinting = avatar.isSprinting();
            fls.lieDownAmount = emSleep ? 1.0F : 0.0F;
            if (fls instanceof CatRenderState catState) {
                CatVariant cv = MobVariantRegistry.resolveRegistryVariant(level, Registries.CAT_VARIANT, data.variantIndex());
                if (cv != null) {
                    catState.texture = fls.isBaby ? cv.babyAssetInfo().texturePath() : cv.adultAssetInfo().texturePath();
                }
            }
        } else if (mobState instanceof VillagerRenderState vrs) {
            vrs.villagerData = MobVariantRegistry.resolveVillagerData(data.variantIndex(), level);
        } else if (mobState instanceof ZombieVillagerRenderState zvrs) {
            zvrs.villagerData = MobVariantRegistry.resolveVillagerData(data.variantIndex(), level);
        } else if (mobState instanceof TropicalFishRenderState tfrs) {
            TropicalFish.Variant tv = MobVariantRegistry.resolveTropicalFishVariant(data.variantIndex());
            tfrs.pattern = tv.pattern();
            tfrs.baseColor = tv.baseColor().getTextureDiffuseColor();
            tfrs.patternColor = tv.patternColor().getTextureDiffuseColor();
        } else if (mobState instanceof SalmonRenderState salRs) {
            Salmon.Variant[] vals = Salmon.Variant.values();
            salRs.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];
        } else if (mobState instanceof PigRenderState pigRs) {
            PigVariant pv = MobVariantRegistry.resolveRegistryVariant(level, Registries.PIG_VARIANT, data.variantIndex());
            if (pv != null) pigRs.variant = pv;
            pigRs.saddle = data.specialToggle() ? new ItemStack(Items.SADDLE) : ItemStack.EMPTY;
        } else if (mobState instanceof CowRenderState cowRs) {
            CowVariant cw = MobVariantRegistry.resolveRegistryVariant(level, Registries.COW_VARIANT, data.variantIndex());
            if (cw != null) cowRs.variant = cw;
        } else if (mobState instanceof LlamaRenderState llRs) {
            Llama.Variant[] vals = Llama.Variant.values();
            llRs.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];
        } else if (mobState instanceof AxolotlRenderState ars) {
            Axolotl.Variant[] vals = Axolotl.Variant.values();
            ars.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];

            float waterF = tr.axInWater(partialTick);
            ars.inWaterFactor = waterF;
            ars.onGroundFactor = 1.0F - waterF;
            ars.movingFactor = tr.axMoving(partialTick);
            ars.playingDeadFactor = emDead ? 1.0F : tr.axPlayDead(partialTick);

            ars.playDeadAnimationState.stop();
            ars.swimAnimation.stop();
            ars.walkAnimationState.stop();
            ars.walkUnderWaterAnimationState.stop();
            ars.idleUnderWaterAnimationState.stop();
            ars.idleUnderWaterOnGroundAnimationState.stop();
            ars.idleOnGroundAnimationState.stop();
            if (data.specialToggle() || emDead) {
                ars.playDeadAnimationState.copyFrom(tr.idleAnim);
            } else if (inWater && moving) {
                ars.swimAnimation.copyFrom(tr.moveAnim);
            } else if (inWater) {
                ars.idleUnderWaterAnimationState.copyFrom(tr.idleAnim);
            } else if (moving) {
                ars.walkAnimationState.copyFrom(tr.moveAnim);
            } else {
                ars.idleOnGroundAnimationState.copyFrom(tr.idleAnim);
            }
        } else if (mobState instanceof ParrotRenderState prs) {
            Parrot.Variant[] vals = Parrot.Variant.values();
            prs.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];
            prs.pose = emDance
                    ? ParrotModel.Pose.PARTY
                    : ((!onGround || avatar.getDeltaMovement().y > 0.05)
                    ? ParrotModel.Pose.FLYING
                    : ((emSit || (crouching && !moving)) ? ParrotModel.Pose.SITTING : ParrotModel.Pose.STANDING));
            prs.flapAngle = !onGround ? (0.5F + 0.5F * Mth.sin(age * 0.9F)) : (emDance ? 0.45F * Mth.abs(Mth.sin(age * 0.8F)) : 0.0F);
        } else if (mobState instanceof RabbitRenderState rrs) {
            Rabbit.Variant[] vals = Rabbit.Variant.values();
            rrs.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];
            rrs.jumpCompletion = tr.hopPhase(partialTick);
            rrs.hopAnimationState.stop();
            if (moving || !onGround || emWag || emDance) {
                rrs.hopAnimationState.copyFrom(tr.moveAnim.isStarted() ? tr.moveAnim : tr.idleAnim);
            }
        } else if (mobState instanceof TurtleRenderState trs) {
            trs.isOnLand = !inWater;
        } else if (mobState instanceof PandaRenderState pnd) {
            Panda.Gene[] genes = Panda.Gene.values();
            pnd.variant = genes[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), genes.length)];
            pnd.isSitting = emSit || (crouching && !moving);
            pnd.sitAmount = emSit ? 1.0F : tr.sitBlend(partialTick);
            pnd.rollAmount = (emSpin || tr.skillAnimTicks > 0) ? 1.0F : 0.0F;
            pnd.rollTime = emSpin ? (age % 32.0F) : (tr.skillAnimTicks > 0 ? (20 - tr.skillAnimTicks) : 0.0F);
        } else if (mobState instanceof PolarBearRenderState pbr) {
            pbr.standScale = (emRoar || data.isCarryingEntity()) ? 1.0F : tr.bearStand(partialTick);
        } else if (mobState instanceof MushroomCowRenderState mrs) {
            MushroomCow.Variant[] vals = MushroomCow.Variant.values();
            mrs.variant = vals[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), vals.length)];
        } else if (mobState instanceof EnderDragonRenderState drs) {
            drs.flapTime = (age * 0.055F) % 1.0F;
            drs.hasRedOverlay = avatarState.hasRedOverlay;
            drs.isLandingOrTakingOff = !onGround;
            drs.isSitting = emSit || (onGround && !moving);
        }

        else if (mobState instanceof WardenRenderState wrs) {
            wrs.tendrilAnimation = (moving || emRoar || tr.skillAnimTicks > 0) ? Mth.abs(Mth.sin(age * 0.35F)) : 0.15F * Mth.abs(Mth.sin(age * 0.12F));
            wrs.heartAnimation = 0.5F + 0.5F * Mth.sin(age * 0.22F);
            if (tr.attackTicks > 0) wrs.attackAnimationState.copyFrom(tr.attackAnim);
            if (data.primaryCooldownTicks() > 50) wrs.sonicBoomAnimationState.copyFrom(tr.specialAnim);
            else if (emRoar || data.secondaryCooldownTicks() > 85) wrs.roarAnimationState.copyFrom(emRoar ? tr.idleAnim : tr.specialAnim);
        } else if (mobState instanceof BreezeRenderState brs) {
            brs.idle.copyFrom(tr.idleAnim);
            if (moving && onGround) brs.slide.copyFrom(tr.moveAnim);
            if (!onGround) brs.longJump.copyFrom(tr.jumpAnim);
            if (tr.skillAnimTicks > 0 || tr.attackTicks > 0) brs.shoot.copyFrom(tr.specialAnim.isStarted() ? tr.specialAnim : tr.attackAnim);
        } else if (mobState instanceof BatRenderState bat) {
            bat.isResting = false;
            bat.flyAnimationState.copyFrom(tr.idleAnim);
        } else if (mobState instanceof ChickenRenderState chk) {
            ChickenVariant chv = MobVariantRegistry.resolveRegistryVariant(level, Registries.CHICKEN_VARIANT, data.variantIndex());
            if (chv != null) chk.variant = chv;
            chk.flap = !onGround ? (age * 0.95F) : (moving ? age * 0.35F : 0.0F);
            chk.flapSpeed = !onGround ? 1.0F : (moving ? 0.35F : 0.0F);
        } else if (mobState instanceof BeeRenderState bee) {
            bee.isOnGround = onGround && !moving;
            bee.hasStinger = true;
            bee.isAngry = tr.attackTicks > 0 || tr.skillAnimTicks > 0;
            bee.rollAmount = !onGround ? Mth.sin(age * 0.25F) * 0.18F : 0.0F;
        } else if (mobState instanceof PhantomRenderState ph) {
            ph.flapTime = age * 0.5F;
        } else if (mobState instanceof SquidRenderState sq) {
            float speedFactor = moving ? 0.42F : 0.16F;
            sq.tentacleAngle = 0.25F + 0.75F * Mth.abs(Mth.sin(age * speedFactor));
            sq.xBodyRot = inWater ? Mth.clamp(avatarState.xRot + 90.0F, 10.0F, 170.0F) : (moving ? 45.0F : 0.0F);
        } else if (mobState instanceof DolphinRenderState dol) {
            dol.isMoving = moving || inWater;
        } else if (mobState instanceof GuardianRenderState grd) {
            grd.tailAnimation = age * (moving ? 0.85F : 0.45F);
            grd.spikesAnimation = (tr.attackTicks > 0 || tr.skillAnimTicks > 0) ? 1.0F : (0.35F + 0.25F * Mth.sin(age * 0.15F));
        } else if (mobState instanceof FrogRenderState frg) {
            FrogVariant fv = MobVariantRegistry.resolveRegistryVariant(level, Registries.FROG_VARIANT, data.variantIndex());
            if (fv != null) frg.texture = fv.assetInfo().texturePath();
            frg.isSwimming = inWater;
            if (!onGround && !inWater) frg.jumpAnimationState.copyFrom(tr.jumpAnim);
            else if (inWater && !moving) frg.swimIdleAnimationState.copyFrom(tr.idleAnim);
            if (tr.attackTicks > 0 || tr.skillAnimTicks > 0) frg.tongueAnimationState.copyFrom(tr.attackAnim.isStarted() ? tr.attackAnim : tr.specialAnim);
        } else if (mobState instanceof CamelRenderState cam) {
            cam.idleAnimationState.copyFrom(tr.idleAnim);
            if (emSit || emSleep || (crouching && !moving)) cam.sitPoseAnimationState.copyFrom(emSit || emSleep ? tr.idleAnim : tr.crouchAnim);
            if (avatar.isSprinting() || tr.skillAnimTicks > 0) cam.dashAnimationState.copyFrom(tr.specialAnim.isStarted() ? tr.specialAnim : tr.moveAnim);
        } else if (mobState instanceof SnifferRenderState snf) {
            snf.isSearching = tr.skillAnimTicks > 0 || (crouching && !moving);
            if (tr.skillAnimTicks > 0) snf.sniffingAnimationState.copyFrom(tr.specialAnim);
            if (crouching && !moving) snf.diggingAnimationState.copyFrom(tr.crouchAnim);
        } else if (mobState instanceof CopperGolemRenderState cgr) {
            cgr.idleAnimationState.copyFrom(tr.idleAnim);
            if (tr.attackTicks > 0 || tr.skillAnimTicks > 0) {
                cgr.interactionGetNoItem.copyFrom(tr.attackAnim.isStarted() ? tr.attackAnim : tr.specialAnim);
            }
        } else if (mobState instanceof CreakingRenderState crk) {
            crk.eyesGlowing = true;
            crk.canMove = moving || !data.specialToggle();
            if (tr.attackTicks > 0) crk.attackAnimationState.copyFrom(tr.attackAnim);
        } else if (mobState instanceof ArmadilloRenderState arm) {
            arm.isHidingInShell = data.specialToggle() || crouching || emSleep;
            if (arm.isHidingInShell) arm.rollUpAnimationState.copyFrom(tr.crouchAnim.isStarted() ? tr.crouchAnim : tr.idleAnim);
        } else if (mobState instanceof IronGolemRenderState ig) {
            ig.attackTicksRemaining = data.isCarryingEntity() ? 5 : (emRoar ? 7 : tr.attackTicks);
        } else if (mobState instanceof RavagerRenderState rav) {
            rav.attackTicksRemaining = tr.attackTicks;
            rav.roarAnimation = emRoar ? 0.9F : (tr.skillAnimTicks > 0 ? tr.skillAnimTicks / 20.0F : 0.0F);
        } else if (mobState instanceof SlimeRenderState slm) {
            slm.squish = tr.squish;
            int sz = MobVariantRegistry.baseVariantIndex(data.variantIndex());
            slm.size = sz == 0 ? 2 : sz;
        } else if (mobState instanceof StriderRenderState str) {
            BlockPos bp = avatar.blockPosition();
            boolean warmLava = avatar.isInLava()
                    || level.getFluidState(bp).is(FluidTags.LAVA)
                    || level.getFluidState(bp.below()).is(FluidTags.LAVA);
            str.isSuffocating = !warmLava;
            str.saddle = data.specialToggle() ? new ItemStack(Items.SADDLE) : ItemStack.EMPTY;
            str.isRidden = !avatar.getPassengers().isEmpty();
        } else if (mobState instanceof ShulkerRenderState sh) {
            sh.color = MobVariantRegistry.resolveShulkerColor(data.variantIndex());
            boolean closed = data.specialToggle() || crouching;
            sh.peekAmount = closed ? 0.0F : (tr.skillAnimTicks > 0 ? 0.75F : (moving ? 0.35F : 0.15F));
            sh.yHeadRot = avatarState.bodyRot + avatarState.yRot;
            sh.yBodyRot = avatarState.bodyRot;
        } else if (mobState instanceof GhastRenderState gh) {
            gh.isCharging = emRoar || tr.skillAnimTicks > 0 || tr.attackTicks > 0;
        } else if (mobState instanceof AllayRenderState al) {
            al.isDancing = emDance || moving || tr.skillAnimTicks > 0;
            al.holdingAnimationProgress = (!avatar.getMainHandItem().isEmpty() || data.isCarryingEntity()) ? 1.0F : 0.35F;
        } else if (mobState instanceof VexRenderState vx) {
            vx.isCharging = emRoar || tr.attackTicks > 0 || tr.skillAnimTicks > 0 || avatar.isSprinting();
        } else if (mobState instanceof WolfRenderState wf) {
            wf.isSitting = emSit || (crouching && !moving);
            wf.isAngry = emRoar || tr.attackTicks > 0 || tr.skillAnimTicks > 0;
            wf.tailAngle = emWag ? (0.85F + 0.65F * Mth.sin(age * 1.45F)) : (0.65F + 0.35F * Mth.sin(age * 0.25F));
            WolfVariant wv = MobVariantRegistry.resolveRegistryVariant(level, Registries.WOLF_VARIANT, data.variantIndex());
            if (wv != null) {
                var wInfo = wf.isBaby ? wv.babyInfo() : wv.adultInfo();
                wf.texture = wf.isAngry ? wInfo.angry().texturePath() : wInfo.wild().texturePath();
            }
        } else if (mobState instanceof EquineRenderState eq) {
            eq.animateTail = moving || emWag;
            eq.standAnimation = emRoar ? 0.9F : ((!onGround && avatar.getDeltaMovement().y > 0.12) ? 0.55F : 0.0F);
            if (eq instanceof HorseRenderState hrs) {
                hrs.variant = MobVariantRegistry.resolveHorseColor(data.variantIndex());
                hrs.markings = MobVariantRegistry.resolveHorseMarkings(data.variantIndex());
            }
        } else if (mobState instanceof WitherRenderState wth) {
            wth.isPowered = avatar.getHealth() <= avatar.getMaxHealth() * 0.5F;
            wth.yHeadRots[0] = avatarState.bodyRot + avatarState.yRot;
            wth.yHeadRots[1] = avatarState.bodyRot + avatarState.yRot;
            wth.xHeadRots[0] = avatarState.xRot;
            wth.xHeadRots[1] = avatarState.xRot;
        } else if (mobState instanceof EndermanRenderState ems) {
            ems.isCreepy = emRoar || tr.attackTicks > 0 || tr.skillAnimTicks > 0;
        } else if (mobState instanceof PufferfishRenderState prs) {
            prs.puffState = emRoar ? 2 : Math.floorMod(data.variantIndex(), 3);
        }

        boolean localCharging = (avatar == Minecraft.getInstance().player) && VoxelShiftClient.isChargingSkill();
        if (mobState instanceof SkeletonRenderState sk) {
            sk.isHoldingBow = true;
            sk.isAggressive = localCharging || tr.attackTicks > 0 || tr.skillAnimTicks > 0 || avatar.isSprinting();
            if (localCharging) {
                sk.rightArmPose = HumanoidModel.ArmPose.BOW_AND_ARROW;
                sk.isUsingItem = true;
                sk.ticksUsingItem = VoxelShiftClient.getChargeTicks();
            }
        } else if (mobState instanceof IllagerRenderState ill) {
            ill.isAggressive = true;
            ill.attackAnim = avatar.attackAnim;
            if (type == EntityTypes.PILLAGER) {
                ill.armPose = (localCharging || tr.skillAnimTicks > 10)
                        ? AbstractIllager.IllagerArmPose.CROSSBOW_CHARGE
                        : AbstractIllager.IllagerArmPose.CROSSBOW_HOLD;
            } else if (type == EntityTypes.ILLUSIONER) {
                boolean drawingBow = localCharging || (avatar.isUsingItem() && avatar.getMainHandItem().is(Items.BOW));
                ill.armPose = drawingBow
                        ? AbstractIllager.IllagerArmPose.BOW_AND_ARROW
                        : (tr.skillAnimTicks > 0 ? AbstractIllager.IllagerArmPose.SPELLCASTING : AbstractIllager.IllagerArmPose.CROSSED);
                if (!drawingBow) {
                    ill.rightHandItemState.clear();
                    ill.leftHandItemState.clear();
                }
            } else if (type == EntityTypes.VINDICATOR) {
                ill.armPose = (tr.attackTicks > 0 || tr.skillAnimTicks > 0 || avatar.isSprinting())
                        ? AbstractIllager.IllagerArmPose.ATTACKING
                        : AbstractIllager.IllagerArmPose.CROSSED;
            } else if (type == EntityTypes.EVOKER) {
                ill.armPose = tr.skillAnimTicks > 0
                        ? AbstractIllager.IllagerArmPose.SPELLCASTING
                        : AbstractIllager.IllagerArmPose.CROSSED;
            }
        } else if (mobState instanceof PiglinRenderState pig) {
            if (type == EntityTypes.PIGLIN) {
                pig.armPose = (localCharging || tr.skillAnimTicks > 10)
                        ? PiglinArmPose.CROSSBOW_CHARGE
                        : PiglinArmPose.CROSSBOW_HOLD;
            } else if (type == EntityTypes.PIGLIN_BRUTE) {
                pig.armPose = PiglinArmPose.ATTACKING_WITH_MELEE_WEAPON;
            }
        } else if (mobState instanceof ZombieRenderState zrs) {
            zrs.isAggressive = localCharging || tr.attackTicks > 0 || tr.skillAnimTicks > 0 || avatar.isSprinting();
            if (type == EntityTypes.DROWNED && localCharging) {
                zrs.rightArmPose = HumanoidModel.ArmPose.THROW_TRIDENT;
                zrs.isUsingItem = true;
                zrs.ticksUsingItem = VoxelShiftClient.getChargeTicks();
            }
        } else if (mobState instanceof ArmedEntityRenderState ars && ModCompatEngine.isFirearmModdedMob(type, level)) {

            ars.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        }
    }

    public static Entity getOrCreateDummy(UUID uuid, EntityType<?> type, ClientLevel level) {
        if (type == null || level == null) return null;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (FAILED_ENTITY_TYPES.contains(id)) return null;

        String key = uuid.toString() + "|" + id;
        Entity existing = DUMMY_MOB_CACHE.get(key);
        if (existing != null && existing.level() == level) {
            return existing;
        }
        try {
            Entity created = type.create(level, FORCE_SPAWN);
            if (created != null) {

                created.setId(DUMMY_ID_COUNTER.incrementAndGet());
                created.setUUID(UUID.randomUUID());
                if (DUMMY_MOB_CACHE.size() > 96) {
                    DUMMY_MOB_CACHE.clear();
                    DUMMY_STATE_CACHE.clear();
                }
                created.setInvisible(false);
                DUMMY_MOB_CACHE.put(key, created);
                return created;
            } else {
                FAILED_ENTITY_TYPES.add(id);
            }
        } catch (Throwable t) {
            FAILED_ENTITY_TYPES.add(id);
            VoxelShiftMod.LOGGER.warn("VoxelShift failed creating client dummy for {}: {}", id, t.toString());
        }
        return null;
    }

    private static ItemStack resolveDefaultSignatureWeapon(EntityType<?> type, net.minecraft.world.level.Level level) {
        if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.BOGGED
                || type == EntityTypes.PARCHED) {
            return new ItemStack(Items.BOW);
        }
        if (type == EntityTypes.PILLAGER || type == EntityTypes.PIGLIN) {
            return new ItemStack(Items.CROSSBOW);
        }
        if (type == EntityTypes.WITHER_SKELETON) return new ItemStack(Items.STONE_SWORD);
        if (type == EntityTypes.VINDICATOR) return new ItemStack(Items.IRON_AXE);
        if (type == EntityTypes.PIGLIN_BRUTE) return new ItemStack(Items.GOLDEN_AXE);
        if (type == EntityTypes.ZOMBIFIED_PIGLIN) return new ItemStack(Items.GOLDEN_SWORD);
        if (type == EntityTypes.DROWNED) return new ItemStack(Items.TRIDENT);
        if (type == EntityTypes.VEX) return new ItemStack(Items.IRON_SWORD);
        return ModCompatEngine.getDefaultWeaponFor(type, level);
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private static void syncDummyWithPlayer(Entity dummy, Avatar player, MorphData data, MobAnimTracker tr, boolean syncArmor) {
        dummy.setPosRaw(player.getX(), player.getY(), player.getZ());
        dummy.xo = player.xo;
        dummy.yo = player.yo;
        dummy.zo = player.zo;
        dummy.xOld = player.xOld;
        dummy.yOld = player.yOld;
        dummy.zOld = player.zOld;
        dummy.setDeltaMovement(player.getDeltaMovement());
        dummy.setOnGround(player.onGround());
        dummy.setInvisible(false);
        dummy.tickCount = player.tickCount;
        dummy.setShiftKeyDown(player.isShiftKeyDown());
        dummy.setSprinting(player.isSprinting());
        dummy.setSwimming(player.isSwimming());
        dummy.setPose(player.getPose());

        float yawOffset = (dummy.getType() == EntityTypes.ENDER_DRAGON) ? 180.0F : 0.0F;
        dummy.setYRot(player.getYRot() + yawOffset);
        dummy.yRotO = player.yRotO + yawOffset;
        dummy.setXRot(player.getXRot());
        dummy.xRotO = player.xRotO;

        if (dummy instanceof LivingEntity living) {
            living.yBodyRot = player.yBodyRot + yawOffset;
            living.yBodyRotO = player.yBodyRotO + yawOffset;
            living.yHeadRot = player.yHeadRot + yawOffset;
            living.yHeadRotO = player.yHeadRotO + yawOffset;
            living.hurtTime = player.hurtTime;
            living.hurtDuration = player.hurtDuration;
            living.deathTime = player.deathTime;
            living.attackAnim = player.attackAnim;
            living.oAttackAnim = player.oAttackAnim;
            living.swinging = player.swinging;
            living.swingTime = player.swingTime;
            living.walkAnimation.setSpeed(tr.walkSpeed);

            ItemStack playerMain = player.getMainHandItem();
            ItemStack mainToEquip = !playerMain.isEmpty() ? playerMain : resolveDefaultSignatureWeapon(dummy.getType(), dummy.level());
            if (!ItemStack.matches(living.getItemBySlot(EquipmentSlot.MAINHAND), mainToEquip)) {
                living.setItemSlot(EquipmentSlot.MAINHAND, mainToEquip.copy());
            }
            ItemStack playerOff = player.getOffhandItem();
            if (!ItemStack.matches(living.getItemBySlot(EquipmentSlot.OFFHAND), playerOff)) {
                living.setItemSlot(EquipmentSlot.OFFHAND, playerOff.copy());
            }

            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack desired = syncArmor ? player.getItemBySlot(slot) : ItemStack.EMPTY;
                if (!ItemStack.matches(living.getItemBySlot(slot), desired)) {
                    living.setItemSlot(slot, desired.isEmpty() ? ItemStack.EMPTY : desired.copy());
                }
            }
        }

        boolean isBabyFlag = MobVariantRegistry.isBabyVariant(data.variantIndex()) && MobVariantRegistry.canBeBaby(dummy.getType());
        if (dummy instanceof net.minecraft.world.entity.AgeableMob ageable) {
            ageable.setBaby(isBabyFlag);
        } else if (dummy instanceof net.minecraft.world.entity.Mob mobDummy) {
            mobDummy.setBaby(isBabyFlag);
        }

        if (dummy instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dummyDragon) {
            int curTick = player.tickCount;
            if (tr.lastDragonHistTick < 0 || Math.abs(curTick - tr.lastDragonHistTick) > 6) {
                for (int i = 0; i < 12; i++) {
                    dummyDragon.flightHistory.record(player.getY(), player.yBodyRot + 180.0F);
                }
                tr.lastDragonHistTick = curTick;
            } else if (tr.lastDragonHistTick != curTick) {
                dummyDragon.flightHistory.record(player.getY(), player.yBodyRot + 180.0F);
                tr.lastDragonHistTick = curTick;
            }
        } else if (dummy instanceof AbstractCubeMob cube) {
            int sz = MobVariantRegistry.baseVariantIndex(data.variantIndex());
            if (sz == 0) sz = 2;
            if (cube.getSize() != sz) cube.setSize(sz, false);
        } else if (dummy instanceof Sheep sheep) {
            DyeColor col = DyeColor.byId(Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), DyeColor.values().length));
            if (sheep.getColor() != col) sheep.setColor(col);
        } else if (dummy instanceof CopperGolem golem) {
            WeatheringCopper.WeatherState[] states = WeatheringCopper.WeatherState.values();
            WeatheringCopper.WeatherState target = states[Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), states.length)];
            if (golem.getWeatherState() != target) golem.setWeatherState(target);
        } else if (dummy instanceof Armadillo armadillo) {
            Armadillo.ArmadilloState want = (data.specialToggle() || player.isShiftKeyDown())
                    ? Armadillo.ArmadilloState.SCARED
                    : Armadillo.ArmadilloState.IDLE;
            if (armadillo.getState() != want) armadillo.switchToState(want);
        } else if (dummy instanceof Pufferfish puff) {
            int pState = Math.floorMod(MobVariantRegistry.baseVariantIndex(data.variantIndex()), 3);
            if (puff.getPuffState() != pState) puff.setPuffState(pState);
        } else if (dummy instanceof SnowGolem sg) {
            boolean wantPumpkin = !data.specialToggle();
            if (sg.hasPumpkin() != wantPumpkin) sg.setPumpkin(wantPumpkin);
        } else if (dummy instanceof EnderMan em) {
            BlockState carried = data.blockState().isAir() ? null : data.blockState();
            if (em.getCarriedBlock() != carried) em.setCarriedBlock(carried);
        } else if (dummy instanceof net.minecraft.world.entity.npc.villager.VillagerDataHolder vdh) {
            vdh.setVillagerData(MobVariantRegistry.resolveVillagerData(data.variantIndex(), dummy.level()));
        }
    }

    public static boolean handleAvatarSubmit(
            AvatarRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        MorphRenderStateAccess acc = (MorphRenderStateAccess) state;
        UUID uuid = acc.voxelshift$getPlayerUuid();
        if (uuid == null) return false;

        MorphData data = acc.voxelshift$getMorphData();

        if (STUDIO_PREVIEW_UUID.equals(uuid) && data != null) {
            if (data.isMob()) {
                submitDisguisedMob(state, acc, data, poseStack, collector, cameraState);
                return true;
            }
            if (data.isBlock()) {
                submitDisguisedBlock(state, acc, data, poseStack, collector);
                return true;
            }
            return false;
        }
        if (LAB_PREVIEW_UUID.equals(uuid) && data != null && data.isMob()) {
            submitDisguisedMob(state, acc, data, poseStack, collector, cameraState);
            return true;
        }

        VoxelSwarmAnimator.AnimState anim = VoxelSwarmAnimator.getOrUpdate(uuid, data);
        long now = System.currentTimeMillis();

        boolean wearingElytra = acc.voxelshift$isWearingElytra();
        boolean elytraFlying = acc.voxelshift$isElytraFlying();
        VoxelSwarmAnimator.updateElytraState(anim, wearingElytra, elytraFlying, acc.voxelshift$isOnGround(), now);

        if (VoxelSwarmAnimator.isElytraFlightActive(anim, elytraFlying, now)) {
            List<VoxelCubeBatchRenderer.RenderVoxel> flightVoxels = VoxelSwarmAnimator.computeElytraParticleFlightVoxels(
                    anim,
                    acc.voxelshift$getSkinTexture(),
                    acc.voxelshift$isSlimSkin(),
                    acc.voxelshift$getArmorPalette(),
                    acc.voxelshift$getVelX(), acc.voxelshift$getVelY(), acc.voxelshift$getVelZ(),
                    acc.voxelshift$getPlayerBodyYaw(),
                    acc.voxelshift$getYawRate(),
                    elytraFlying,
                    acc.voxelshift$isLocalFirstPerson(),
                    now
            );
            poseStack.pushPose();
            if (data.hasCustomScale()) {
                float sc = data.morphScale();
                poseStack.scale(sc, sc, sc);
            }
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, flightVoxels, state.lightCoords);
            poseStack.popPose();

            if (VoxelSwarmAnimator.shouldHideSolidForElytra(anim, elytraFlying, now)) {
                return true;
            }
        }

        boolean showElytraOverlay = wearingElytra && !acc.voxelshift$isLocalFirstPerson()
                && !VoxelSwarmAnimator.isElytraFlightActive(anim, elytraFlying, now);
        boolean keepVoxelWings = showElytraOverlay && (data.mode() == MorphMode.SWARM || data.mode() == MorphMode.CUBE
                || (data.isMob() && !(acc.voxelshift$getMobRenderState() instanceof HumanoidRenderState)));
        if (showElytraOverlay && (keepVoxelWings || VoxelSwarmAnimator.isElytraEquipDissolving(anim, now))) {
            List<VoxelCubeBatchRenderer.RenderVoxel> wingVoxels = VoxelSwarmAnimator.computeElytraWingOverlayVoxels(
                    anim,
                    acc.voxelshift$getPlayerBodyYaw(),
                    acc.voxelshift$isOnGround(),
                    acc.voxelshift$getWalkSpeed(),
                    (float) acc.voxelshift$getVelY(),
                    keepVoxelWings,
                    now
            );
            poseStack.pushPose();
            if (data.hasCustomScale()) {
                float sc = data.morphScale();
                poseStack.scale(sc, sc, sc);
            }
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, wingVoxels, state.lightCoords);
            poseStack.popPose();
        }

        if ((data.isHuman() || data.isPlayerDisguise()) && !anim.isTransitioning(now)) {
            return false;
        }

        if (data.isSilverfishBurrowed() && !anim.isTransitioning(now)) {
            return true;
        }

        boolean renderHuman = VoxelSwarmAnimator.shouldRenderSolidHuman(anim, now);
        boolean renderTarget = VoxelSwarmAnimator.shouldRenderSolidTarget(anim, now);
        boolean renderVoxels = VoxelSwarmAnimator.shouldRenderVoxels(anim, now);

        boolean suppressSelfBlock = acc.voxelshift$isLocalFirstPerson() && data.isBlock();

        if (renderTarget && !suppressSelfBlock) {
            MorphData activeTarget = (data.isBlock() || data.isMob()) ? data : anim.previousData;
            if (activeTarget.isBlock()) {
                float fluidAppear = VoxelSwarmAnimator.computeFluidAppearBlend(anim, activeTarget, now);
                submitDisguisedBlock(state, acc, activeTarget, fluidAppear, poseStack, collector);
            } else if (activeTarget.isMob() && !acc.voxelshift$isLocalFirstPerson() && !activeTarget.isSilverfishBurrowed()) {
                submitDisguisedMob(state, acc, activeTarget, poseStack, collector, cameraState);
            }
        }

        if (renderVoxels && !(acc.voxelshift$isLocalFirstPerson() && (data.isBlock() || data.isParticleOnly()))) {
            Minecraft mc = Minecraft.getInstance();
            Entity dummy = null;
            MorphData mobSource = data.isMob() ? data : (anim.previousData.isMob() ? anim.previousData : null);
            if (mobSource != null && mc.level != null) {
                dummy = getOrCreateDummy(uuid, mobSource.resolveEntityType(), mc.level);
            }

            List<VoxelCubeBatchRenderer.RenderVoxel> voxels = VoxelSwarmAnimator.computeFrameVoxels(
                    anim,
                    acc.voxelshift$getSkinTexture(),
                    acc.voxelshift$isSlimSkin(),
                    acc.voxelshift$getArmorPalette(),
                    mc.level,
                    acc.voxelshift$getBlockPos(),
                    state.x, state.y, state.z,
                    dummy,
                    acc.voxelshift$getMobRenderState(),
                    acc.voxelshift$getVelX(), acc.voxelshift$getVelY(), acc.voxelshift$getVelZ(),
                    acc.voxelshift$getPlayerBodyYaw(),
                    acc.voxelshift$isOnGround(),
                    acc.voxelshift$getWalkPos(),
                    acc.voxelshift$getWalkSpeed(),
                    acc.voxelshift$getYawRate(),
                    acc.voxelshift$getHeadYawRel(),
                    acc.voxelshift$getHeadPitch(),
                    acc.voxelshift$getAttackAnim(),
                    now
            );

            poseStack.pushPose();
            if (data.gridSnapped()) {
                poseStack.translate(acc.voxelshift$getSnapOffsetX(), acc.voxelshift$getSnapOffsetY(), acc.voxelshift$getSnapOffsetZ());
            }
            if (data.hasCustomScale()) {
                float sc = data.morphScale();
                poseStack.scale(sc, sc, sc);
            }
            if ((data.isBlock() || data.mode() == MorphMode.CUBE) && data.rotationLocked()) {
                poseStack.mulPose(Axis.YP.rotationDegrees(-data.lockedYaw()));
            }
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, voxels, state.lightCoords);
            poseStack.popPose();
        }

        if (VoxelTransferEffectRenderer.hasActiveTransfer(uuid)) {
            VoxelTransferEffectRenderer.submitIfActive(
                    uuid,
                    state.x, state.y, state.z,
                    acc.voxelshift$getSkinTexture(),
                    acc.voxelshift$isSlimSkin(),
                    acc.voxelshift$getArmorPalette(),
                    poseStack, collector, state.lightCoords
            );
        }

        return !renderHuman;
    }

    private static void submitDisguisedBlock(
            AvatarRenderState state,
            MorphRenderStateAccess acc,
            MorphData blockData,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        submitDisguisedBlock(state, acc, blockData, 1.0F, poseStack, collector);
    }

    private static void submitDisguisedBlock(
            AvatarRenderState state,
            MorphRenderStateAccess acc,
            MorphData blockData,
            float fluidAppearBlend,
            PoseStack poseStack,
            SubmitNodeCollector collector
    ) {
        BlockState rawBlockState = blockData.blockState();
        if (!rawBlockState.getFluidState().isEmpty()
                && (rawBlockState.getFluidState().is(FluidTags.LAVA) || rawBlockState.getFluidState().is(FluidTags.WATER))) {
            boolean isLava = rawBlockState.getFluidState().is(FluidTags.LAVA);
            UUID ownerUuid = acc.voxelshift$getPlayerUuid();
            boolean isPreview = STUDIO_PREVIEW_UUID.equals(ownerUuid) || LAB_PREVIEW_UUID.equals(ownerUuid);
            poseStack.pushPose();
            if (isPreview) {
                poseStack.scale(0.68F, 0.68F, 0.68F);
                poseStack.translate(0.0, 0.0, -0.35);
                FlowingFluidMorphRenderer.submitPreviewFluid(poseStack, collector, isLava, state.lightCoords, state.ageInTicks);
            } else {
                if (state.hasRedOverlay) {
                    float shake = Mth.sin(state.ageInTicks * 2.8F) * 0.035F;
                    poseStack.translate(shake, 0.02F, -shake);
                }
                Minecraft mc = Minecraft.getInstance();
                FlowingFluidMorphRenderer.submitFlowingFluid(
                        ownerUuid,
                        state.x, state.y, state.z,
                        acc.voxelshift$getVelX(), acc.voxelshift$getVelZ(),
                        blockData.hasCustomScale() ? blockData.morphScale() : 1.0F,
                        fluidAppearBlend,
                        isLava,
                        mc.level,
                        poseStack,
                        collector,
                        state.lightCoords,
                        state.ageInTicks
                );
            }
            if (state.hasRedOverlay) {
                VoxelCubeBatchRenderer.submitBatch(poseStack, collector, HURT_FLASH_BOX, state.lightCoords);
            }
            poseStack.popPose();
            return;
        }

        MovingBlockRenderState mb = acc.voxelshift$getMovingBlockState();
        BlockModelRenderState special = acc.voxelshift$getSpecialBlockState();

        poseStack.pushPose();
        if (blockData.gridSnapped()) {
            poseStack.translate(acc.voxelshift$getSnapOffsetX(), acc.voxelshift$getSnapOffsetY(), acc.voxelshift$getSnapOffsetZ());
        }
        if (blockData.hasCustomScale()) {
            float sc = blockData.morphScale();
            poseStack.scale(sc, sc, sc);
        }

        if (state.hasRedOverlay) {
            float shake = Mth.sin(state.ageInTicks * 2.8F) * 0.035F;
            poseStack.translate(shake, 0.02F, -shake);
        }

        float yaw = blockData.rotationLocked()
                ? blockData.lockedYaw()
                : acc.voxelshift$getPlayerBodyYaw();
        if (Math.abs(yaw) > 0.01F) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        }

        if (mb != null) {
            poseStack.translate(-0.5, 0.0, -0.5);
            collector.submitMovingBlock(poseStack, mb, state.outlineColor);
            poseStack.translate(0.5, 0.0, 0.5);
        } else if (special != null) {
            poseStack.translate(-0.5, 0.0, -0.5);
            special.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.translate(0.5, 0.0, 0.5);
        } else {
            BlockState bs = blockData.blockState();
            if (bs.getFluidState().is(FluidTags.LAVA)) {
                VoxelCubeBatchRenderer.submitFluidCube(poseStack, collector, true, state.lightCoords, state.ageInTicks);
            } else if (bs.getFluidState().is(FluidTags.WATER)) {
                VoxelCubeBatchRenderer.submitFluidCube(poseStack, collector, false, state.lightCoords, state.ageInTicks);
            } else {
                int rgb = 0x3F76E4;
                try {
                    Minecraft mc = Minecraft.getInstance();
                    int mapCol = bs.getMapColor(mc.level, acc.voxelshift$getBlockPos()).col;
                    if (mapCol != 0) rgb = mapCol;
                } catch (Throwable ignored) {}
                VoxelCubeBatchRenderer.RenderVoxel rv = new VoxelCubeBatchRenderer.RenderVoxel();
                rv.x = 0.0F;
                rv.y = 0.50F;
                rv.z = 0.0F;
                rv.halfSize = 0.498F;
                rv.r = (rgb >>> 16) & 0xFF;
                rv.g = (rgb >>> 8) & 0xFF;
                rv.b = rgb & 0xFF;
                rv.a = 220;
                VoxelCubeBatchRenderer.submitBatch(poseStack, collector, Collections.singletonList(rv), state.lightCoords);
            }
        }

        if (state.hasRedOverlay) {
            VoxelCubeBatchRenderer.submitBatch(poseStack, collector, HURT_FLASH_BOX, state.lightCoords);
        }
        poseStack.popPose();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void submitDisguisedMob(
            AvatarRenderState avatarState,
            MorphRenderStateAccess acc,
            MorphData data,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState cameraState
    ) {
        EntityRenderState mobState = acc.voxelshift$getMobRenderState();
        if (mobState == null || mobState.entityType == null) return;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(mobState.entityType);
        if (FAILED_ENTITY_TYPES.contains(id)) return;

        try {
            EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
            EntityRenderer renderer = dispatcher.getRenderer(mobState);
            if (renderer == null) return;

            boolean isLabPreview = LAB_PREVIEW_UUID.equals(acc.voxelshift$getPlayerUuid())
                    || STUDIO_PREVIEW_UUID.equals(acc.voxelshift$getPlayerUuid());
            float yawOffset = (mobState.entityType == EntityTypes.ENDER_DRAGON) ? 180.0F : 0.0F;
            Identifier possessorSkinTex = null;
            if (data != null && data.isMob() && !data.playerName().isEmpty()) {
                var sk = PlayerDisguiseSkinCache.resolveSkin(data.playerName());
                possessorSkinTex = sk != null ? sk.body().texturePath() : null;
            }
            if (mobState instanceof LivingEntityRenderState lrs) {
                float effectiveBodyRot = avatarState.bodyRot;
                if (isLabPreview) {

                    effectiveBodyRot += 32.0F + Mth.sin((System.currentTimeMillis() % 8000L) * 0.000785F) * 26.0F;
                }
                lrs.bodyRot = effectiveBodyRot + yawOffset;
                lrs.yRot = avatarState.yRot;
                lrs.xRot = avatarState.xRot;
                if (possessorSkinTex != null && lrs instanceof net.minecraft.client.renderer.entity.state.HorseRenderState hrs) {
                    hrs.markings = net.minecraft.world.entity.animal.equine.Markings.NONE;
                }
            }

            if (mobState instanceof EntityDisguiseStateAccess dsAcc) {
                dsAcc.voxelshift$setSkinImprintTexture(possessorSkinTex);
            }

            float sc = isLabPreview ? 1.0F : (data != null ? data.morphScale() : 1.0F);
            boolean scaled = Math.abs(sc - 1.0F) > 0.00005F;

            poseStack.pushPose();
            if (isLabPreview) {
                if (mobState.entityType == EntityTypes.ENDER_DRAGON) {
                    poseStack.translate(0.0, 1.75, 0.0);
                } else if (mobState.entityType == EntityTypes.GHAST || mobState.entityType == EntityTypes.HAPPY_GHAST) {
                    poseStack.translate(0.0, 0.45, 0.0);
                }
            }
            if (scaled) {
                poseStack.scale(sc, sc, sc);
            }
            if (data != null && data.hasActiveEmote()) {
                applyEmotePoseTransform(data.activeEmote(), mobState.ageInTicks, mobState.entityType, poseStack);
            }

            boolean renderedModularChimera = false;
            if (data != null && data.isChimera()) {
                ChimeraSpec spec = data.resolveChimera();
                if (spec != null && spec.hasAnyVisualModification()) {
                    float bodyYaw = (mobState instanceof LivingEntityRenderState lrs) ? lrs.bodyRot : acc.voxelshift$getPlayerBodyYaw();
                    float relHeadYaw = (mobState instanceof LivingEntityRenderState lrs) ? lrs.yRot : 0.0F;
                    float headPitch = (mobState instanceof LivingEntityRenderState lrs) ? lrs.xRot : 0.0F;
                    float walkPos = (mobState instanceof LivingEntityRenderState lrs) ? lrs.walkAnimationPos : 0.0F;
                    float walkSpeed = (mobState instanceof LivingEntityRenderState lrs) ? lrs.walkAnimationSpeed : 0.0F;
                    boolean inWater = (mobState instanceof LivingEntityRenderState lrs) && lrs.isInWater;
                    boolean redOverlay = (mobState instanceof LivingEntityRenderState lrs) && lrs.hasRedOverlay;
                    boolean airborne = Math.abs(acc.voxelshift$getVelY()) > 0.06;
                    MobAnimTracker tr = ANIM_TRACKERS.get(acc.voxelshift$getPlayerUuid());
                    boolean attacking = tr != null && (tr.attackTicks > 0 || tr.skillAnimTicks > 0);
                    ChimeraPartRenderer.activeSkinImprintTexture = possessorSkinTex;
                    try {
                        renderedModularChimera = ChimeraPartRenderer.submitAssembledChimera(
                                spec, mobState, acc.voxelshift$getPlayerUuid(),
                                bodyYaw, relHeadYaw, headPitch, walkPos, walkSpeed, mobState.ageInTicks,
                                inWater, airborne, attacking, data.isCarryingEntity(), redOverlay,
                                mobState.lightCoords, poseStack, collector
                        );
                    } finally {
                        ChimeraPartRenderer.activeSkinImprintTexture = null;
                    }
                }
            }

            if (!renderedModularChimera) {
                Vec3 offset = renderer.getRenderOffset(mobState);
                if (offset != null && offset != Vec3.ZERO) {
                    poseStack.translate(offset.x, offset.y, offset.z);
                }
                renderer.submit(mobState, poseStack, collector, cameraState);

                if (data != null && data.isChimera() && data.resolveChimera() != null) {
                    float bodyYaw = acc.voxelshift$getPlayerBodyYaw();
                    float headYaw = (mobState instanceof LivingEntityRenderState lrs) ? (lrs.bodyRot + lrs.yRot) : bodyYaw;
                    float headPitch = (mobState instanceof LivingEntityRenderState lrs) ? lrs.xRot : 0.0F;
                    ChimeraPartRenderer.submitDragonOverlayAttachments(
                            data.resolveChimera(), acc.voxelshift$getPlayerUuid(),
                            bodyYaw, headYaw, headPitch, mobState.ageInTicks,
                            Math.abs(acc.voxelshift$getVelY()) > 0.06, mobState.lightCoords, poseStack, collector
                    );
                }
            }
            poseStack.popPose();

            EntityRenderState riderState = acc.voxelshift$getRiderRenderState();
            if (riderState != null && riderState.entityType != null) {
                Identifier riderId = BuiltInRegistries.ENTITY_TYPE.getKey(riderState.entityType);
                if (!FAILED_ENTITY_TYPES.contains(riderId)) {
                    EntityRenderer riderRenderer = dispatcher.getRenderer(riderState);
                    if (riderRenderer != null) {
                        poseStack.pushPose();
                        if (scaled) {
                            poseStack.scale(sc, sc, sc);
                        }
                        poseStack.translate(0.0, acc.voxelshift$getRiderOffsetY(), 0.0);
                        Vec3 rOff = riderRenderer.getRenderOffset(riderState);
                        if (rOff != null && rOff != Vec3.ZERO) {
                            poseStack.translate(rOff.x, rOff.y, rOff.z);
                        }
                        riderRenderer.submit(riderState, poseStack, collector, cameraState);
                        poseStack.popPose();
                    }
                }
            }
        } catch (Throwable t) {
            FAILED_ENTITY_TYPES.add(id);
            VoxelShiftMod.LOGGER.warn("VoxelShift failed submitting mob renderer for {}: {}", id, t.toString());
        }
    }

    private static void applyEmotePoseTransform(MorphEmote emote, float age, EntityType<?> type, PoseStack poseStack) {
        if (emote == null || emote == MorphEmote.NONE) return;
        float h = type != null ? Mth.clamp(type.getDimensions().height(), 0.4F, 3.0F) : 1.5F;
        switch (emote) {
            case SIT -> {

                if (type != EntityTypes.WOLF && type != EntityTypes.CAT && type != EntityTypes.OCELOT
                        && type != EntityTypes.FOX && type != EntityTypes.PANDA && type != EntityTypes.CAMEL) {
                    poseStack.translate(0.0F, -h * 0.14F, 0.0F);
                    poseStack.scale(1.04F, 0.88F, 1.04F);
                }
            }
            case SLEEP -> {
                if (type != EntityTypes.FOX && type != EntityTypes.CAT && type != EntityTypes.OCELOT) {
                    poseStack.translate(0.0F, h * 0.18F, 0.0F);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
                    float breathe = 1.0F + 0.025F * Mth.sin(age * 0.14F);
                    poseStack.scale(breathe, 1.0F, breathe);
                }
            }
            case PLAY_DEAD -> {
                if (type != EntityTypes.AXOLOTL) {
                    poseStack.translate(0.0F, h * 0.35F, 0.0F);
                    poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
                }
            }
            case ROAR -> {
                float pulse = 1.0F + 0.09F * Mth.abs(Mth.sin(age * 0.55F));
                poseStack.scale(pulse, pulse, pulse);
                poseStack.mulPose(Axis.XP.rotationDegrees(-10.0F * Mth.abs(Mth.sin(age * 0.45F))));
            }
            case WAG_HAPPY -> {
                float hop = Mth.abs(Mth.sin(age * 0.65F)) * 0.14F;
                float sway = Mth.sin(age * 1.1F) * 7.5F;
                poseStack.translate(0.0F, hop, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(sway));
            }
            case DANCE -> {
                float bounce = Mth.abs(Mth.sin(age * 0.55F)) * 0.16F;
                float groove = Mth.sin(age * 0.55F) * 14.0F;
                float squash = 1.0F + 0.07F * Mth.sin(age * 1.1F);
                poseStack.translate(0.0F, bounce, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(groove));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.55F) * 8.0F));
                poseStack.scale(1.0F / squash, squash, 1.0F / squash);
            }
            case WAVE -> {
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.85F) * 11.0F));
                poseStack.translate(0.0F, Mth.abs(Mth.sin(age * 0.85F)) * 0.06F, 0.0F);
            }
            case SPIN_TAUNT -> {
                poseStack.mulPose(Axis.YP.rotationDegrees((age * 24.0F) % 360.0F));
                poseStack.translate(0.0F, Mth.abs(Mth.sin(age * 0.45F)) * 0.18F, 0.0F);
            }
            default -> {}
        }
    }
}
