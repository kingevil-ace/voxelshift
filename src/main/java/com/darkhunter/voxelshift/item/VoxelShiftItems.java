package com.darkhunter.voxelshift.item;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.EntityDisguiseManager;
import com.darkhunter.voxelshift.morph.EntityTargetHelper;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphEssenceManager;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.morph.PolymorphEngine;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class VoxelShiftItems {
    public static final ResourceKey<Item> VOXEL_SIPHON_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("voxel_siphon"));
    public static final ResourceKey<Item> HIDE_ANCHOR_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("hide_anchor"));
    public static final ResourceKey<Item> MIMIC_MIRROR_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("mimic_mirror"));
    public static final ResourceKey<Item> POLYMORPH_WAND_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("polymorph_wand"));
    public static final ResourceKey<Item> MORPH_ESSENCE_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("morph_essence"));
    public static final ResourceKey<Item> DISGUISE_BRUSH_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("disguise_brush"));
    public static final ResourceKey<Item> UNIVERSAL_REINS_KEY = ResourceKey.create(Registries.ITEM, VoxelShiftMod.id("universal_reins"));

    public static final Item VOXEL_SIPHON = register(VOXEL_SIPHON_KEY,
            new VoxelSiphonItem(new Item.Properties().setId(VOXEL_SIPHON_KEY).stacksTo(1).rarity(Rarity.EPIC)));
    public static final Item HIDE_ANCHOR = register(HIDE_ANCHOR_KEY,
            new HideAnchorItem(new Item.Properties().setId(HIDE_ANCHOR_KEY).stacksTo(1).rarity(Rarity.RARE)));
    public static final Item MIMIC_MIRROR = register(MIMIC_MIRROR_KEY,
            new MimicMirrorItem(new Item.Properties().setId(MIMIC_MIRROR_KEY).stacksTo(1).rarity(Rarity.RARE)));
    public static final Item POLYMORPH_WAND = register(POLYMORPH_WAND_KEY,
            new PolymorphWandItem(new Item.Properties().setId(POLYMORPH_WAND_KEY).stacksTo(1).rarity(Rarity.EPIC)));
    public static final Item MORPH_ESSENCE = register(MORPH_ESSENCE_KEY,
            new MorphEssenceItem(new Item.Properties().setId(MORPH_ESSENCE_KEY).stacksTo(1).rarity(Rarity.EPIC)));
    public static final Item DISGUISE_BRUSH = register(DISGUISE_BRUSH_KEY,
            new DisguiseBrushItem(new Item.Properties().setId(DISGUISE_BRUSH_KEY).stacksTo(1).rarity(Rarity.EPIC)));
    public static final Item UNIVERSAL_REINS = register(UNIVERSAL_REINS_KEY,
            new UniversalReinsItem(new Item.Properties().setId(UNIVERSAL_REINS_KEY).stacksTo(1).rarity(Rarity.RARE)));

    private static Item register(ResourceKey<Item> key, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void init() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
            entries.accept(VOXEL_SIPHON);
            entries.accept(HIDE_ANCHOR);
            entries.accept(MIMIC_MIRROR);
            entries.accept(POLYMORPH_WAND);
            entries.accept(MORPH_ESSENCE);
            entries.accept(DISGUISE_BRUSH);
            entries.accept(UNIVERSAL_REINS);
        });
    }

    public static final class VoxelSiphonItem extends Item {
        public VoxelSiphonItem(Properties props) { super(props); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown() && !(target instanceof Player)) {
                    PossessionManager.possessMob(sp, target);
                    return InteractionResult.SUCCESS;
                }
                if (target instanceof Player other) {
                    copyOtherPlayerMorph(sp, other);
                    spawnBeam(sp.level(), sp.getEyePosition(), target.getEyePosition());
                    return InteractionResult.SUCCESS;
                } else if (target.getType() != EntityTypes.PLAYER) {
                    com.darkhunter.voxelshift.morph.ModCompatEngine.recordObservedMobEquipment(target);
                    var id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
                    int worldVariant = com.darkhunter.voxelshift.morph.MobVariantRegistry.extractVariantIndex(target);
                    MorphManager.morphIntoMob(sp, id, worldVariant);
                    spawnBeam(sp.level(), sp.getEyePosition(), target.getEyePosition());
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            if (!ctx.getLevel().isClientSide() && ctx.getPlayer() instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown()) {
                    MorphManager.morphIntoHuman(sp);
                    return InteractionResult.SUCCESS;
                }
                BlockPos pos = ctx.getClickedPos();
                BlockState state = ctx.getLevel().getBlockState(pos);
                if (!state.isAir()) {
                    MorphManager.morphIntoBlock(sp, state, sp.getYRot());
                    spawnBeam(sp.level(), sp.getEyePosition(), Vec3.atCenterOf(pos));
                }
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown()) {
                    MorphManager.morphIntoHuman(sp);
                    return InteractionResult.SUCCESS;
                }
                Vec3 eye = sp.getEyePosition();
                Vec3 look = sp.getLookAngle();
                Vec3 end = eye.add(look.scale(EntityTargetHelper.DEFAULT_TOOL_RANGE));
                LivingEntity living = EntityTargetHelper.findLookTarget(sp, EntityTargetHelper.DEFAULT_TOOL_RANGE, true);
                if (living != null) {
                    if (living instanceof Player other) {
                        copyOtherPlayerMorph(sp, other);
                        spawnBeam(sp.level(), eye, living.getEyePosition());
                    } else if (living.getType() != EntityTypes.PLAYER) {
                        com.darkhunter.voxelshift.morph.ModCompatEngine.recordObservedMobEquipment(living);
                        var id = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
                        int worldVariant = com.darkhunter.voxelshift.morph.MobVariantRegistry.extractVariantIndex(living);
                        MorphManager.morphIntoMob(sp, id, worldVariant);
                        spawnBeam(sp.level(), eye, living.getEyePosition());
                    }
                    return InteractionResult.SUCCESS;
                }
                BlockHitResult bHit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, sp));
                if (bHit.getType() == HitResult.Type.BLOCK) {
                    BlockState st = level.getBlockState(bHit.getBlockPos());
                    if (!st.isAir()) {
                        MorphManager.morphIntoBlock(sp, st, sp.getYRot());
                        spawnBeam(sp.level(), eye, Vec3.atCenterOf(bHit.getBlockPos()));
                    }
                }
            }
            return InteractionResult.SUCCESS;
        }

        private static void copyOtherPlayerMorph(ServerPlayer sp, Player other) {
            var od = MorphManager.get(other.getUUID(), false);
            if (od.isBlock()) MorphManager.morphIntoBlock(sp, od.blockState(), sp.getYRot());
            else if (od.isChimera() && od.resolveChimera() != null) MorphManager.morphIntoChimera(sp, od.resolveChimera(), od.morphScale());
            else if (od.isPack()) MorphManager.morphIntoPack(sp, od.packId());
            else if (od.isMob()) MorphManager.morphIntoMob(sp, od.entityTypeId());
            else if (od.isPlayerDisguise()) MorphManager.morphIntoPlayer(sp, od.playerName());
            else MorphManager.morphIntoPlayer(sp, other.getGameProfile().name());
        }

        private static void spawnBeam(ServerLevel level, Vec3 from, Vec3 to) {
            Vec3 delta = to.subtract(from);
            int steps = Math.max(6, (int) (delta.length() * 2.0));
            for (int i = 1; i < steps; i++) {
                Vec3 p = from.add(delta.scale(i / (double) steps));
                level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.04, 0.04, 0.04, 0.0);
            }
        }
    }

    public static final class HideAnchorItem extends Item {
        public HideAnchorItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown()) {
                    MorphManager.triggerTauntOrVoice(sp);
                } else {
                    MorphManager.toggleGridSnap(sp, sp.getYRot());
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class MimicMirrorItem extends Item {
        public MimicMirrorItem(Properties props) { super(props); }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown()) {
                    MorphChaosManager.morphRandomChimera(sp);
                } else {
                    MorphManager.morphRandom(sp);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class PolymorphWandItem extends Item {
        public PolymorphWandItem(Properties props) { super(props); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
                if (sp.isShiftKeyDown()) {
                    PolymorphEngine.bodySwapWithMob(sp, target);
                } else {
                    PolymorphEngine.polymorphEntity(sp, target, null);
                }
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                LivingEntity living = EntityTargetHelper.findLookTarget(sp, EntityTargetHelper.DEFAULT_TOOL_RANGE, true);
                if (living != null) {
                    if (sp.isShiftKeyDown()) {
                        PolymorphEngine.bodySwapWithMob(sp, living);
                    } else {
                        PolymorphEngine.polymorphEntity(sp, living, null);
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class MorphEssenceItem extends Item {
        public MorphEssenceItem(Properties props) { super(props); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!player.level().isClientSide() && player instanceof ServerPlayer sp && !(target instanceof Player)) {
                String wire = MorphEssenceManager.readEssenceWire(stack);
                if (!wire.isEmpty()) {
                    MorphPresetManager.MorphPreset pr = MorphPresetManager.MorphPreset.decodeWire(wire);
                    if (pr != null && pr.targetId != null && !pr.targetId.isEmpty()) {
                        var eid = net.minecraft.resources.Identifier.tryParse(pr.targetId);
                        if (eid != null && BuiltInRegistries.ENTITY_TYPE.containsKey(eid)) {
                            PolymorphEngine.fuseTwoCreaturesAndMorph(sp, target.getType(), BuiltInRegistries.ENTITY_TYPE.getValue(eid));
                            return InteractionResult.SUCCESS;
                        }
                    }
                }
            }
            return InteractionResult.PASS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                MorphEssenceManager.useEssenceVial(sp, player.getItemInHand(hand));
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class DisguiseBrushItem extends Item {
        public DisguiseBrushItem(Properties props) { super(props); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!player.level().isClientSide() && player instanceof ServerPlayer sp && !(target instanceof Player)) {
                if (sp.isShiftKeyDown()) {
                    EntityDisguiseManager.applyDisguise(sp, target, EntityDisguiseData.NONE);
                } else {
                    EntityDisguiseData preset = EntityDisguiseManager.readBrushTarget(stack, sp);
                    EntityDisguiseManager.applyDisguise(sp, target, preset);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                ItemStack stack = player.getItemInHand(hand);
                if (sp.isShiftKeyDown()) {
                    EntityDisguiseData mine = EntityDisguiseData.fromPlayerMorph(
                            MorphManager.get(sp.getUUID(), false), sp.getGameProfile().name());
                    EntityDisguiseManager.writeBrushTarget(stack, mine);
                    sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                            "§b🎭 Brush Loaded: §f" + mine.describe() + " §7(Right-Click any Mob!)"));
                    return InteractionResult.SUCCESS;
                }

                LivingEntity mob = EntityTargetHelper.findLookTarget(sp, EntityTargetHelper.DEFAULT_TOOL_RANGE, false);
                if (mob != null) {
                    EntityDisguiseData preset = EntityDisguiseManager.readBrushTarget(stack, sp);
                    EntityDisguiseManager.applyDisguise(sp, mob, preset);
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class UniversalReinsItem extends Item {
        public UniversalReinsItem(Properties props) { super(props); }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (!player.level().isClientSide() && player instanceof ServerPlayer sp) {
                UniversalMountManager.mountTarget(sp, target);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (!level.isClientSide() && player instanceof ServerPlayer sp) {
                LivingEntity living = EntityTargetHelper.findLookTarget(sp, EntityTargetHelper.DEFAULT_TOOL_RANGE, true);
                if (living != null) {
                    UniversalMountManager.mountTarget(sp, living);
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.SUCCESS;
        }
    }
}
