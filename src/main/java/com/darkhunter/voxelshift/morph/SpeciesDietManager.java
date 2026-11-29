package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SpeciesDietManager {

    private record DietOutcome(
            String label,
            float healAmount,
            int nutrition,
            float saturation,
            MobEffectInstance buff1,
            MobEffectInstance buff2,
            SoundEvent sound,
            boolean polishCopper
    ) {}

    public static boolean tryConsumeSpeciesTreat(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;
        MorphData data = MorphManager.get(player.getUUID(), false);
        if (!data.isMob()) return false;

        EntityType<?> bodyType = data.resolveEntityType();
        EntityType<?> headType = (data.isChimera() && data.resolveChimera() != null)
                ? data.resolveChimera().resolveHead() : null;

        DietOutcome outcome = matchDiet(bodyType, stack);
        if (outcome == null && headType != null) {
            outcome = matchDiet(headType, stack);
        }
        if (outcome == null) return false;

        boolean needsHeal = player.getHealth() < player.getMaxHealth() - 0.1F;
        boolean needsFood = player.getFoodData().needsFood();
        boolean hasSpecialEffect = outcome.buff1 != null || outcome.polishCopper;
        if (!needsHeal && !needsFood && !hasSpecialEffect && !player.isCreative()) {
            return false;
        }

        if (!player.isCreative()) {
            stack.shrink(1);
        }

        if (outcome.healAmount > 0.0F) {
            player.heal(outcome.healAmount);
        }
        if (outcome.nutrition > 0) {
            player.getFoodData().eat(outcome.nutrition, outcome.saturation);
        }
        if (outcome.buff1 != null) {
            player.addEffect(outcome.buff1);
        }
        if (outcome.buff2 != null) {
            player.addEffect(outcome.buff2);
        }
        if (outcome.polishCopper && bodyType == EntityTypes.COPPER_GOLEM && data.variantIndex() != 0) {
            MorphManager.updateVariantOrToggle(player, data.withVariant(0), null);
        }

        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), outcome.sound, SoundSource.PLAYERS, 0.95F, 1.05F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getEyeY(), player.getZ(), 10, 0.4, 0.3, 0.4, 0.05);
        player.sendOverlayMessage(Component.literal("§a🍽 " + outcome.label));
        MorphMasteryManager.awardXp(player, data, 4);
        return true;
    }

    private static DietOutcome matchDiet(EntityType<?> type, ItemStack stack) {
        if (type == null || stack == null || stack.isEmpty()) return null;
        Item item = stack.getItem();

        if (type == EntityTypes.IRON_GOLEM && item == Items.IRON_INGOT) {
            return new DietOutcome("Iron Golem Repaired (+25 HP)!", 25.0F, 6, 0.8F,
                    new MobEffectInstance(MobEffects.RESISTANCE, 120, 0), null,
                    SoundEvents.IRON_GOLEM_REPAIR, false);
        }
        if (type == EntityTypes.COPPER_GOLEM && item == Items.COPPER_INGOT) {
            return new DietOutcome("Copper Golem Polished (+15 HP & Speed II)!", 15.0F, 5, 0.7F,
                    new MobEffectInstance(MobEffects.SPEED, 160, 1), null,
                    SoundEvents.COPPER_PLACE, true);
        }
        if (type == EntityTypes.WARDEN && (item == Items.ECHO_SHARD || item == Items.SCULK || item == Items.SCULK_CATALYST || item == Items.SCULK_SENSOR)) {
            return new DietOutcome("Sculk Feast (+20 HP & Strength II)!", 20.0F, 8, 1.0F,
                    new MobEffectInstance(MobEffects.STRENGTH, 200, 1), null,
                    SoundEvents.SCULK_BLOCK_CHARGE, false);
        }
        if ((type == EntityTypes.ZOMBIE || type == EntityTypes.HUSK || type == EntityTypes.DROWNED
                || type == EntityTypes.ZOMBIE_VILLAGER || type == EntityTypes.ZOMBIFIED_PIGLIN)
                && item == Items.ROTTEN_FLESH) {
            return new DietOutcome("Undead Feast — Zero Hunger Debuff (+4 HP)!", 4.0F, 6, 0.6F,
                    new MobEffectInstance(MobEffects.STRENGTH, 120, 0), null,
                    SoundEvents.GENERIC_EAT.value(), false);
        }
        if ((type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) && item == Items.SPIDER_EYE) {
            return new DietOutcome("Arachnid Snack — Zero Poison (+Speed & Regen)!", 4.0F, 5, 0.6F,
                    new MobEffectInstance(MobEffects.SPEED, 160, 0),
                    new MobEffectInstance(MobEffects.REGENERATION, 80, 0),
                    SoundEvents.SPIDER_AMBIENT, false);
        }
        if ((type == EntityTypes.COW || type == EntityTypes.MOOSHROOM || type == EntityTypes.SHEEP
                || type == EntityTypes.GOAT || type == EntityTypes.HORSE || type == EntityTypes.DONKEY
                || type == EntityTypes.MULE || type == EntityTypes.CAMEL || type == EntityTypes.LLAMA
                || type == EntityTypes.TRADER_LLAMA)
                && (item == Items.WHEAT || item == Items.HAY_BLOCK)) {
            boolean hay = item == Items.HAY_BLOCK;
            return new DietOutcome(hay ? "Hay Feast (+8 HP)!" : "Fresh Wheat (+4 HP)!",
                    hay ? 8.0F : 4.0F, hay ? 10 : 5, 0.7F,
                    new MobEffectInstance(MobEffects.SPEED, 100, 0), null,
                    SoundEvents.HORSE_EAT, false);
        }
        if ((type == EntityTypes.WOLF || type == EntityTypes.FOX)
                && (item == Items.BONE || item == Items.BEEF || item == Items.PORKCHOP || item == Items.MUTTON || item == Items.CHICKEN || item == Items.SWEET_BERRIES)) {
            return new DietOutcome("Canine Treat (+4 HP & Strength)!", 4.0F, 6, 0.7F,
                    new MobEffectInstance(MobEffects.STRENGTH, 140, 0), null,
                    SoundEvents.GENERIC_EAT.value(), false);
        }
        if (type == EntityTypes.PANDA && item == Items.BAMBOO) {
            return new DietOutcome("Crunchy Bamboo (+4 HP & Regen)!", 4.0F, 5, 0.6F,
                    new MobEffectInstance(MobEffects.REGENERATION, 100, 0), null,
                    SoundEvents.PANDA_EAT, false);
        }
        if ((type == EntityTypes.BLAZE || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.STRIDER || type == EntityTypes.GHAST)
                && (item == Items.BLAZE_POWDER || item == Items.MAGMA_CREAM || item == Items.COAL || item == Items.CHARCOAL)) {
            return new DietOutcome("Fiery Fuel Recharge (+6 HP & Speed)!", 6.0F, 6, 0.8F,
                    new MobEffectInstance(MobEffects.SPEED, 160, 0),
                    new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0),
                    SoundEvents.BLAZE_BURN, false);
        }
        if (type == EntityTypes.BEE && item instanceof BlockItem bi && bi.getBlock().defaultBlockState().is(BlockTags.FLOWERS)) {
            return new DietOutcome("Flower Nectar (+4 HP & Haste)!", 4.0F, 4, 0.6F,
                    new MobEffectInstance(MobEffects.HASTE, 180, 0),
                    new MobEffectInstance(MobEffects.SPEED, 120, 0),
                    SoundEvents.BEE_POLLINATE, false);
        }
        if ((type == EntityTypes.ENDERMAN || type == EntityTypes.SHULKER)
                && (item == Items.ENDER_PEARL || item == Items.CHORUS_FRUIT)) {
            return new DietOutcome("Void Energy (+8 HP & Speed II)!", 8.0F, 6, 0.8F,
                    new MobEffectInstance(MobEffects.SPEED, 160, 1), null,
                    SoundEvents.ENDERMAN_TELEPORT, false);
        }
        if ((type == EntityTypes.CAT || type == EntityTypes.OCELOT || type == EntityTypes.DOLPHIN
                || type == EntityTypes.AXOLOTL || type == EntityTypes.POLAR_BEAR || type == EntityTypes.GUARDIAN)
                && (item == Items.COD || item == Items.SALMON || item == Items.TROPICAL_FISH)) {
            return new DietOutcome("Fresh Catch (+6 HP & Regen)!", 6.0F, 7, 0.8F,
                    new MobEffectInstance(MobEffects.REGENERATION, 100, 0),
                    new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 140, 0),
                    SoundEvents.GENERIC_EAT.value(), false);
        }
        if ((type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.BOGGED
                || type == EntityTypes.PARCHED || type == EntityTypes.WITHER_SKELETON)
                && (item == Items.BONE || item == Items.BONE_MEAL)) {
            return new DietOutcome("Calcium Boost (+6 HP & Resistance)!", 6.0F, 5, 0.6F,
                    new MobEffectInstance(MobEffects.RESISTANCE, 140, 0), null,
                    SoundEvents.SKELETON_STEP, false);
        }
        if ((type == EntityTypes.PIG || type == EntityTypes.HOGLIN || type == EntityTypes.SNIFFER)
                && (item == Items.CARROT || item == Items.POTATO || item == Items.BEETROOT || item == Items.TORCHFLOWER_SEEDS)) {
            return new DietOutcome("Root Veggie Treat (+5 HP & Speed)!", 5.0F, 6, 0.7F,
                    new MobEffectInstance(MobEffects.SPEED, 120, 0), null,
                    SoundEvents.GENERIC_EAT.value(), false);
        }
        if ((type == EntityTypes.CHICKEN || type == EntityTypes.PARROT)
                && (item == Items.WHEAT_SEEDS || item == Items.MELON_SEEDS || item == Items.PUMPKIN_SEEDS || item == Items.BEETROOT_SEEDS)) {
            return new DietOutcome("Seed Snack (+4 HP & Speed)!", 4.0F, 4, 0.5F,
                    new MobEffectInstance(MobEffects.SPEED, 120, 0), null,
                    SoundEvents.CHICKEN_EGG, false);
        }
        if (type == EntityTypes.TURTLE && (item == Items.SEAGRASS || item == Items.KELP)) {
            return new DietOutcome("Seaweed Snack (+5 HP & Resistance)!", 5.0F, 5, 0.6F,
                    new MobEffectInstance(MobEffects.RESISTANCE, 140, 0), null,
                    SoundEvents.TURTLE_SHAMBLE, false);
        }
        if ((type == EntityTypes.VILLAGER || type == EntityTypes.WANDERING_TRADER
                || type == EntityTypes.PILLAGER || type == EntityTypes.EVOKER) && item == Items.EMERALD) {
            return new DietOutcome("Emerald Vitality (+8 HP & Absorption)!", 8.0F, 6, 0.8F,
                    new MobEffectInstance(MobEffects.ABSORPTION, 240, 0), null,
                    SoundEvents.VILLAGER_CELEBRATE, false);
        }
        if ((type == EntityTypes.ALLAY || type == EntityTypes.VEX || type == EntityTypes.BREEZE) && item == Items.AMETHYST_SHARD) {
            return new DietOutcome("Amethyst Resonance (+8 HP & Swiftness)!", 8.0F, 6, 0.8F,
                    new MobEffectInstance(MobEffects.REGENERATION, 100, 1),
                    new MobEffectInstance(MobEffects.SPEED, 160, 1),
                    SoundEvents.AMETHYST_BLOCK_CHIME, false);
        }
        return null;
    }
}
