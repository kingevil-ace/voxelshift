package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.MobVariantRegistry;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.FrogVariant;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.WolfVariant;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class MorphEntityRenderHandler {
    private static final AtomicInteger DUMMY_ID_COUNTER = new AtomicInteger(1_900_000_000);
    private static final UUID LAB_PREVIEW_UUID = UUID.fromString("00000000-0000-4000-8000-c41a3a000001");
    private static final UUID STUDIO_PREVIEW_UUID = UUID.fromString("00000000-0000-4000-8000-c41a3a000002");

    private static final Map<String, Entity> DUMMY_MOB_CACHE = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> FAILED_ENTITY_TYPES = ConcurrentHashMap.newKeySet();

    public static volatile MorphData studioPreviewOverride = null;

    public static void clearCache() {
        DUMMY_MOB_CACHE.clear();
        FAILED_ENTITY_TYPES.clear();
    }

    public static float[] computePreviewBoxDims(MorphData data) {
        if (data == null || data.isHuman() || data.isPlayerDisguise() || data.mode() == MorphMode.SWARM) {
            return new float[]{0.85F, 1.90F};
        }
        if (data.isBlock() || data.mode() == MorphMode.CUBE) {
            return new float[]{1.15F, 1.15F};
        }
        EntityType<?> type = data.resolveEntityType();
        if (type == null) return new float[]{0.9F, 1.8F};
        EntityDimensions dims = type.getDimensions();
        float w = Mth.clamp(dims.width(), 0.45F, 5.0F);
        float h = Mth.clamp(dims.height(), 0.45F, 5.0F);
        if (type == EntityType.ENDER_DRAGON) {
            w = 5.5F;
            h = 3.8F;
        }
        if (MobVariantRegistry.isBabyVariant(data.variantIndex())) {
            w *= 0.6F;
            h *= 0.6F;
        }
        return new float[]{w, h};
    }

    public static Entity getOrCreateDummy(UUID ownerUuid, EntityType<?> type, ClientLevel level) {
        if (type == null || level == null) return null;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (FAILED_ENTITY_TYPES.contains(id)) return null;
        String key = (ownerUuid != null ? ownerUuid.toString() : "shared") + "|" + id;
        Entity cached = DUMMY_MOB_CACHE.get(key);
        if (cached != null && cached.level() == level) {
            return cached;
        }
        try {
            Entity created = type.create(level);
            if (created == null) {
                FAILED_ENTITY_TYPES.add(id);
                return null;
            }
            created.setId(DUMMY_ID_COUNTER.incrementAndGet());
            DUMMY_MOB_CACHE.put(key, created);
            return created;
        } catch (Throwable t) {
            FAILED_ENTITY_TYPES.add(id);
            return null;
        }
    }

    public static boolean handlePlayerRender(
            AbstractClientPlayer player,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        if (player == null || buffer == null) return false;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc != null ? mc.level : null;
        if (level == null) return false;

        boolean isPreview = false;
        MorphData data;
        UUID ownerUuid;

        if (ChimeraPartRenderer.labPreviewOverride != null) {
            isPreview = true;
            ownerUuid = LAB_PREVIEW_UUID;
            ChimeraSpec spec = ChimeraPartRenderer.labPreviewOverride;
            data = new MorphData(
                    MorphMode.MOB, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    spec.bodyId(), false, 0.0F, false, 0, 0, 0, 0, false,
                    0, 0, 1, "", "", 1.0F, spec.encode(), 0, 0, 0
            );
        } else if (studioPreviewOverride != null) {
            isPreview = true;
            ownerUuid = STUDIO_PREVIEW_UUID;
            data = studioPreviewOverride;
        } else {
            ownerUuid = player.getUUID();
            data = MorphManager.getClient(ownerUuid);
        }

        if (!isPreview) {
            PlayerSkin sk = player.getSkin();
            ResourceLocation skinTex = sk != null ? sk.texture() : null;
            boolean slim = sk != null && sk.model() == PlayerSkin.Model.SLIM;
            VoxelTransferEffectRenderer.submitIfActive(
                    ownerUuid,
                    Mth.lerp(partialTick, player.xOld, player.getX()),
                    Mth.lerp(partialTick, player.yOld, player.getY()),
                    Mth.lerp(partialTick, player.zOld, player.getZ()),
                    skinTex, slim, null, poseStack, buffer, packedLight
            );
        }

        if (!isPreview) {
            VoxelSwarmAnimator.AnimState _eAnim = VoxelSwarmAnimator.getOrUpdate(ownerUuid, data);
            long _eNow = System.currentTimeMillis();
            ItemStack _eChest = player.getItemBySlot(EquipmentSlot.CHEST);
            boolean _eWear = !_eChest.isEmpty() && _eChest.is(net.minecraft.world.item.Items.ELYTRA);
            boolean _eFly = _eWear && player.isFallFlying();
            VoxelSwarmAnimator.updateElytraState(_eAnim, _eWear, _eFly, player.onGround(), _eNow);

            boolean _eFirstPerson = (player == mc.player) && mc.options.getCameraType().isFirstPerson() && mc.screen == null;
            float _eBodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
            float _eYawRate = Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO);
            Vec3 _eVel = player.getDeltaMovement();
            double _eVx = Math.abs(player.getX() - player.xOld) > Math.abs(_eVel.x) ? (player.getX() - player.xOld) : _eVel.x;
            double _eVy = Math.abs(player.getY() - player.yOld) > Math.abs(_eVel.y) ? (player.getY() - player.yOld) : _eVel.y;
            double _eVz = Math.abs(player.getZ() - player.zOld) > Math.abs(_eVel.z) ? (player.getZ() - player.zOld) : _eVel.z;

            if (VoxelSwarmAnimator.isElytraFlightActive(_eAnim, _eFly, _eNow)) {
            PlayerSkin _esk = player.getSkin();
            ResourceLocation _eSkinTex = _esk != null ? _esk.texture() : null;
            boolean _eSlim = _esk != null && _esk.model() == PlayerSkin.Model.SLIM;
                java.util.List<VoxelCubeBatchRenderer.RenderVoxel> _eFlight = VoxelSwarmAnimator.computeElytraParticleFlightVoxels(
                        _eAnim, _eSkinTex, _eSlim, SkinVoxelSampler.NO_ARMOR,
                        _eVx, _eVy, _eVz, _eBodyYaw, _eYawRate, _eFly, _eFirstPerson, _eNow
                );
                poseStack.pushPose();
                if (data.hasCustomScale()) {
                    float _esc = data.morphScale();
                    poseStack.scale(_esc, _esc, _esc);
                }
                VoxelCubeBatchRenderer.submitBatch(poseStack, buffer, _eFlight, packedLight);
                poseStack.popPose();
                if (VoxelSwarmAnimator.shouldHideSolidForElytra(_eAnim, _eFly, _eNow)) {
                    return true;
                }
            } else if (_eWear && !_eFirstPerson) {
                boolean _eKeepWings = data.mode() == MorphMode.SWARM || data.mode() == MorphMode.CUBE || data.isMob();
                if (_eKeepWings || VoxelSwarmAnimator.isElytraEquipDissolving(_eAnim, _eNow)) {
                    java.util.List<VoxelCubeBatchRenderer.RenderVoxel> _eWings = VoxelSwarmAnimator.computeElytraWingOverlayVoxels(
                            _eAnim, _eBodyYaw, player.onGround(), player.walkAnimation.speed(partialTick), (float) _eVy, _eKeepWings, _eNow
                    );
                    poseStack.pushPose();
                    if (data.hasCustomScale()) {
                        float _esc = data.morphScale();
                        poseStack.scale(_esc, _esc, _esc);
                    }
                    VoxelCubeBatchRenderer.submitBatch(poseStack, buffer, _eWings, packedLight);
                    poseStack.popPose();
                }
            }
        }

        if (data.isHuman() || data.isPlayerDisguise()) {
            if (!isPreview) {
                VoxelSwarmAnimator.AnimState anim = VoxelSwarmAnimator.getOrUpdate(ownerUuid, data);
                if (anim.isTransitioning(System.currentTimeMillis())) {
                    renderSwarmOrTransition(player, ownerUuid, data, partialTick, poseStack, buffer, packedLight);
                    return true;
                }
            }
            return false;
        }

        if (data.isSilverfishBurrowed()) {
            return true;
        }

        if (!isPreview) {
            VoxelSwarmAnimator.AnimState anim = VoxelSwarmAnimator.getOrUpdate(ownerUuid, data);
            if (data.isParticleOnly() || anim.isTransitioning(System.currentTimeMillis())) {
                renderSwarmOrTransition(player, ownerUuid, data, partialTick, poseStack, buffer, packedLight);
                float transCutoff = VoxelSwarmAnimator.isFluidBlock(data) ? 0.16F : 0.72F;
                if (data.isParticleOnly() || anim.transitionProgress(System.currentTimeMillis()) < transCutoff) {
                    return true;
                }
            }
        } else if (data.isParticleOnly()) {
            renderSwarmOrTransition(player, ownerUuid, data, partialTick, poseStack, buffer, packedLight);
            return true;
        }

        float scale = isPreview ? 1.0F : data.morphScale();
        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        float headPitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());
        float ageInTicks = player.tickCount + partialTick;

        if (data.isBlock()) {
            renderBlockMorph(player, data, scale, bodyYaw, ageInTicks, isPreview, poseStack, buffer, packedLight);
            return true;
        }

        if (data.isChimera() && data.resolveChimera() != null) {
            float walkPos = player.walkAnimation.position(partialTick);
            float walkSpeed = player.walkAnimation.speed(partialTick);
            boolean ok = ChimeraPartRenderer.submitAssembledChimera(
                    data.resolveChimera(), ownerUuid, level,
                    bodyYaw, Mth.wrapDegrees(headYaw - bodyYaw), headPitch,
                    walkPos, walkSpeed, ageInTicks, scale,
                    player.hurtTime > 0, poseStack, buffer, packedLight
            );
            return ok;
        }

        EntityType<?> mobType = data.resolveEntityType();
        if (mobType == null) return false;
        Entity dummy = getOrCreateDummy(ownerUuid, mobType, level);
        if (dummy == null) return false;

        syncDummyWithPlayer(dummy, player, data, partialTick, isPreview);

        poseStack.pushPose();
        if (Math.abs(scale - 1.0F) > 0.001F) {
            poseStack.scale(scale, scale, scale);
        }
        applyEmoteTransform(data, ageInTicks, poseStack);

        try {
            EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
            if (isPreview) dispatcher.setRenderShadow(false);
            dispatcher.render(dummy, 0.0, 0.0, 0.0, bodyYaw, partialTick, poseStack, buffer, packedLight);
            if (isPreview) dispatcher.setRenderShadow(true);
        } catch (Throwable ignored) {
            poseStack.popPose();
            return false;
        }

        MorphPackRegistry.MorphPack pack = data.resolvePack();
        if (pack != null && pack.isMountedDuo() && pack.riderEntity() != null) {
            Entity riderDummy = getOrCreateDummy(ownerUuid, pack.riderEntity(), level);
            if (riderDummy != null) {
                syncDummyWithPlayer(riderDummy, player, data, partialTick, isPreview);
                if (riderDummy instanceof LivingEntity rlv && pack.riderWeapon() != null) {
                    rlv.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(pack.riderWeapon()));
                }
                poseStack.pushPose();
                poseStack.translate(0.0, dummy.getBbHeight() * 0.72 + pack.riderSeatOffsetY(), 0.0);
                try {
                    mc.getEntityRenderDispatcher().render(riderDummy, 0.0, 0.0, 0.0, bodyYaw, partialTick, poseStack, buffer, packedLight);
                } catch (Throwable ignored) {
                }
                poseStack.popPose();
            }
        }

        poseStack.popPose();
        return true;
    }

    private static void renderBlockMorph(
            AbstractClientPlayer player,
            MorphData data,
            float scale,
            float bodyYaw,
            float ageInTicks,
            boolean isPreview,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        BlockState state = data.blockState();
        if (state == null || state.isAir()) return;

        if (!state.getFluidState().isEmpty()
                && (state.getFluidState().is(FluidTags.WATER) || state.getFluidState().is(FluidTags.LAVA))) {
            boolean isLava = state.getFluidState().is(FluidTags.LAVA);
            poseStack.pushPose();
            if (isPreview) {
                poseStack.scale(0.68F, 0.68F, 0.68F);
                poseStack.translate(0.0, 0.0, -0.35);
                FlowingFluidMorphRenderer.submitPreviewFluid(poseStack, buffer, isLava, packedLight, ageInTicks);
            } else {
                float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
                double ex = Mth.lerp(pt, player.xOld, player.getX());
                double ey = Mth.lerp(pt, player.yOld, player.getY());
                double ez = Mth.lerp(pt, player.zOld, player.getZ());
                Vec3 vel = player.getDeltaMovement();
                VoxelSwarmAnimator.AnimState fAnim = VoxelSwarmAnimator.getOrUpdate(player.getUUID(), data);
                float fluidAppear = VoxelSwarmAnimator.computeFluidAppearBlend(fAnim, data, System.currentTimeMillis());
                FlowingFluidMorphRenderer.submitFlowingFluid(
                        player.getUUID(),
                        ex, ey, ez,
                        vel.x, vel.z,
                        scale,
                        fluidAppear,
                        isLava,
                        Minecraft.getInstance().level,
                        poseStack,
                        buffer,
                        packedLight,
                        ageInTicks
                );
            }
            poseStack.popPose();
            return;
        }

        poseStack.pushPose();
        if (!isPreview && data.gridSnapped()) {
            double px = Mth.lerp(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), player.xOld, player.getX());
            double py = Mth.lerp(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), player.yOld, player.getY());
            double pz = Mth.lerp(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), player.zOld, player.getZ());
            poseStack.translate(data.snapX() - px, data.snapY() - py, data.snapZ() - pz);
        }
        float yaw = data.rotationLocked() ? data.lockedYaw() : bodyYaw;
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (Math.abs(scale - 1.0F) > 0.001F) {
            poseStack.scale(scale, scale, scale);
        }

        if (state.getFluidState().is(FluidTags.WATER)) {
            VoxelCubeBatchRenderer.submitFluidCube(poseStack, buffer, false, packedLight, ageInTicks);
        } else if (state.getFluidState().is(FluidTags.LAVA)) {
            VoxelCubeBatchRenderer.submitFluidCube(poseStack, buffer, true, packedLight, ageInTicks);
        } else if (state.getRenderShape() != RenderShape.INVISIBLE) {
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    state, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY
            );
        }
        poseStack.popPose();
    }

    private static void renderSwarmOrTransition(
            AbstractClientPlayer player,
            UUID ownerUuid,
            MorphData data,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        PlayerSkin sk = player.getSkin();
        ResourceLocation skinTex = sk != null ? sk.texture() : null;
        boolean slim = sk != null && sk.model() == PlayerSkin.Model.SLIM;
        ClientLevel level = Minecraft.getInstance().level;
        Entity dummy = (data.isMob() && level != null) ? getOrCreateDummy(ownerUuid, data.resolveEntityType(), level) : null;
        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        float headPitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());
        float walkPos = player.walkAnimation.position(partialTick);
        float walkSpeed = player.walkAnimation.speed(partialTick);
        Vec3 vel = player.getDeltaMovement();

        VoxelSwarmAnimator.AnimState animState = VoxelSwarmAnimator.getOrUpdate(ownerUuid, data);
        List<VoxelCubeBatchRenderer.RenderVoxel> voxels = VoxelSwarmAnimator.computeFrameVoxels(
                animState, skinTex, slim, null,
                level, player.blockPosition(), dummy, null,
                vel.x, vel.y, vel.z,
                bodyYaw, player.onGround(),
                walkPos, walkSpeed,
                System.currentTimeMillis()
        );
        if (voxels != null && !voxels.isEmpty()) {
            poseStack.pushPose();
            float s = data.morphScale();
            if (Math.abs(s - 1.0F) > 0.001F && data.mode() != MorphMode.SWARM) {
                poseStack.scale(s, s, s);
            }
            VoxelCubeBatchRenderer.submitBatch(poseStack, buffer, voxels, packedLight);
            poseStack.popPose();
        }
    }

    public static void syncDummyWithPlayer(Entity dummy, AbstractClientPlayer player, MorphData data, float partialTick, boolean isPreview) {
        dummy.setPos(player.getX(), player.getY(), player.getZ());
        dummy.xo = player.xo;
        dummy.yo = player.yo;
        dummy.zo = player.zo;
        dummy.xOld = player.xOld;
        dummy.yOld = player.yOld;
        dummy.zOld = player.zOld;
        dummy.tickCount = player.tickCount;

        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        float pitch = Mth.lerp(partialTick, player.xRotO, player.getXRot());
        boolean isDragon = dummy instanceof EnderDragon;
        float adjBodyYaw = isDragon ? bodyYaw + 180.0F : bodyYaw;
        float adjHeadYaw = isDragon ? headYaw + 180.0F : headYaw;

        dummy.setYRot(adjBodyYaw);
        dummy.yRotO = adjBodyYaw;
        dummy.setXRot(pitch);
        dummy.xRotO = pitch;
        dummy.setOnGround(player.onGround());
        dummy.setDeltaMovement(player.getDeltaMovement());

        if (dummy instanceof LivingEntity lv) {
            lv.yBodyRot = adjBodyYaw;
            lv.yBodyRotO = adjBodyYaw;
            lv.yHeadRot = adjHeadYaw;
            lv.yHeadRotO = adjHeadYaw;
            lv.hurtTime = isPreview ? 0 : player.hurtTime;
            lv.deathTime = isPreview ? 0 : player.deathTime;
            lv.swinging = !isPreview && player.swinging;
            lv.swingTime = isPreview ? 0 : player.swingTime;
            lv.attackAnim = isPreview ? 0.0F : player.attackAnim;
            lv.oAttackAnim = isPreview ? 0.0F : player.oAttackAnim;
            lv.setShiftKeyDown(!isPreview && player.isShiftKeyDown());
            lv.setSprinting(!isPreview && player.isSprinting());
            lv.setSwimming(!isPreview && player.isSwimming());

            float speed = isPreview ? 0.0F : player.walkAnimation.speed(partialTick);
            lv.walkAnimation.update(speed, 1.0F);

            if (!isPreview) {
                lv.setItemSlot(EquipmentSlot.MAINHAND, player.getMainHandItem());
                lv.setItemSlot(EquipmentSlot.OFFHAND, player.getOffhandItem());
            } else {
                lv.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                lv.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            }

            applyVariantToDummy(lv, data.variantIndex(), data.specialToggle(), player.level());
        }
    }

    public static void applyVariantToDummy(LivingEntity dummy, int rawVariantIndex, boolean specialToggle, net.minecraft.world.level.Level level) {
        if (dummy == null) return;
        boolean baby = MobVariantRegistry.isBabyVariant(rawVariantIndex);
        int base = MobVariantRegistry.baseVariantIndex(rawVariantIndex);

        if (dummy instanceof AgeableMob am) {
            am.setBaby(baby);
        } else if (dummy instanceof Zombie zb) {
            zb.setBaby(baby);
        }

        try {
            if (dummy instanceof Villager v) {
                v.setVillagerData(MobVariantRegistry.resolveVillagerData(rawVariantIndex, level));
            } else if (dummy instanceof ZombieVillager zv) {
                zv.setVillagerData(MobVariantRegistry.resolveVillagerData(rawVariantIndex, level));
            } else if (dummy instanceof Sheep sh) {
                sh.setColor(DyeColor.byId(Math.floorMod(base, DyeColor.values().length)));
            } else if (dummy instanceof Fox fx) {
                fx.setVariant(Math.floorMod(base, 2) == 0 ? Fox.Type.RED : Fox.Type.SNOW);
            } else if (dummy instanceof MushroomCow mc) {
                mc.setVariant(Math.floorMod(base, 2) == 0 ? MushroomCow.MushroomType.RED : MushroomCow.MushroomType.BROWN);
            } else if (dummy instanceof Axolotl ax) {
                Axolotl.Variant[] vals = Axolotl.Variant.values();
                ax.setVariant(vals[Math.floorMod(base, vals.length)]);
            } else if (dummy instanceof Parrot pa) {
                Parrot.Variant[] vals = Parrot.Variant.values();
                pa.setVariant(vals[Math.floorMod(base, vals.length)]);
            } else if (dummy instanceof Rabbit rb) {
                Rabbit.Variant[] vals = Rabbit.Variant.values();
                rb.setVariant(vals[Math.floorMod(base, vals.length)]);
            } else if (dummy instanceof Panda pd) {
                Panda.Gene[] vals = Panda.Gene.values();
                pd.setMainGene(vals[Math.floorMod(base, vals.length)]);
            } else if (dummy instanceof Llama ll) {
                Llama.Variant[] vals = Llama.Variant.values();
                ll.setVariant(vals[Math.floorMod(base, vals.length)]);
            } else if (dummy instanceof Pufferfish pf) {
                pf.setPuffState(Math.floorMod(base, 3));
            } else if (dummy instanceof SnowGolem sg) {
                sg.setPumpkin(!specialToggle);
            } else if (dummy instanceof Cat cat && level != null) {
                Holder<CatVariant> h = MobVariantRegistry.resolveRegistryHolder(level, Registries.CAT_VARIANT, rawVariantIndex);
                if (h != null) cat.setVariant(h);
            } else if (dummy instanceof Wolf wolf && level != null) {
                Holder<WolfVariant> h = MobVariantRegistry.resolveRegistryHolder(level, Registries.WOLF_VARIANT, rawVariantIndex);
                if (h != null) wolf.setVariant(h);
            } else if (dummy instanceof Frog frog && level != null) {
                Holder<FrogVariant> h = MobVariantRegistry.resolveRegistryHolder(level, Registries.FROG_VARIANT, rawVariantIndex);
                if (h != null) frog.setVariant(h);
            } else if (dummy instanceof TropicalFish tf) {
                TropicalFish.Variant tv = MobVariantRegistry.resolveTropicalFishVariant(rawVariantIndex);
                tf.setVariant(tv.pattern());
            } else if (dummy instanceof Slime sl) {
                int sz = base == 0 ? 2 : (base <= 1 ? 1 : (base >= 4 ? 4 : 2));
                if (sl.getSize() != sz) {
                    sl.setSize(sz, false);
                }
            } else if (dummy instanceof Horse horse) {
                horse.setVariant(MobVariantRegistry.resolveHorseColor(rawVariantIndex));
            } else if (dummy instanceof Creeper cr) {
                if (specialToggle != cr.isPowered()) {
                    net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                    tag.putBoolean("powered", specialToggle);
                    cr.readAdditionalSaveData(tag);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void applyEmoteTransform(MorphData data, float ageInTicks, PoseStack poseStack) {
        if (data == null || data.emoteId() <= 0) return;
        MorphEmote emote = MorphEmote.byId(data.emoteId());
        if (emote == null || emote == MorphEmote.NONE) return;
        switch (emote) {
            case SPIN_TAUNT -> poseStack.mulPose(Axis.YP.rotationDegrees((ageInTicks * 28.0F) % 360.0F));
            case WAVE -> poseStack.mulPose(Axis.XP.rotationDegrees((ageInTicks * 32.0F) % 360.0F));
            case SIT -> poseStack.translate(0.0F, -0.35F, 0.0F);
            case SLEEP -> {
                poseStack.translate(0.0F, 0.25F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
            }
            case PLAY_DEAD -> {
                poseStack.translate(0.0F, 0.20F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
            }
            case DANCE -> {
                float bounce = Math.abs(Mth.sin(ageInTicks * 0.45F)) * 0.22F;
                float sway = Mth.sin(ageInTicks * 0.30F) * 14.0F;
                poseStack.translate(0.0F, bounce, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(sway));
            }
            default -> {
            }
        }
    }
}
