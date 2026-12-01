package com.darkhunter.voxelshift.morph;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MorphPackRegistry {

    public record MorphPack(
            String id,
            String displayName,
            String subtitle,
            EntityType<?> baseEntity,
            EntityType<?> riderEntity,
            Item riderWeapon,
            EntityType<?> escortEntity,
            int escortCount,
            boolean leashEscorts,
            Item iconItem,
            float extraHitboxHeight,
            float riderSeatOffsetY,
            String primarySkillName,
            int primaryCooldownTicks,
            String secondarySkillName,
            int secondaryCooldownTicks,
            boolean chargedPrimary,
            boolean infiniteAmmo
    ) {
        public boolean isMountedDuo() {
            return riderEntity != null;
        }

        public boolean hasEscorts() {
            return escortEntity != null && escortCount > 0;
        }

        public double combinedMaxHealth() {
            double hp = MobProfileRegistry.resolveMaxHealth(baseEntity);
            if (riderEntity != null) {
                hp += MobProfileRegistry.resolveMaxHealth(riderEntity);
            }
            return hp;
        }
    }

    private static final Map<String, MorphPack> PACKS = new LinkedHashMap<>();
    private static boolean initialized = false;

    public static void init() {
        if (initialized) return;
        initialized = true;

        reg(new MorphPack(
                "wandering_trader_caravan",
                "Wandering Trader Caravan",
                "Wandering Trader + 2 Leashed Trader Llamas",
                EntityTypes.WANDERING_TRADER, null, Items.AIR,
                EntityTypes.TRADER_LLAMA, 2, true,
                Items.LEAD,
                0.0F, 0.0F,
                "Dusk Invisibility Brew", 200,
                "Caravan Llama Spit Volley", 40,
                false, false
        ));

        reg(new MorphPack(
                "camel_husk_raider",
                "Camel Husk Spear Raider",
                "Husk with Iron Spear riding Camel Husk",
                EntityTypes.CAMEL_HUSK, EntityTypes.HUSK, Items.IRON_SPEAR,
                null, 0, false,
                Items.IRON_SPEAR,
                0.65F, -0.32F,
                "Charged Iron Spear Joust", 40,
                "Camel Husk Sandstorm Dash", 55,
                true, false
        ));

        reg(new MorphPack(
                "zombie_nautilus_rider",
                "Abyssal Nautilus Rider",
                "Drowned with Trident riding Zombie Nautilus",
                EntityTypes.ZOMBIE_NAUTILUS, EntityTypes.DROWNED, Items.TRIDENT,
                null, 0, false,
                Items.TRIDENT,
                0.70F, -0.25F,
                "Charged Trident (90% Aim)", 40,
                "Abyssal Shell Jet Surge", 40,
                true, true
        ));

        reg(new MorphPack(
                "nautilus_rider",
                "Ocean Nautilus Rider",
                "Drowned with Trident riding Nautilus",
                EntityTypes.NAUTILUS, EntityTypes.DROWNED, Items.TRIDENT,
                null, 0, false,
                Items.NAUTILUS_SHELL,
                0.70F, -0.25F,
                "Charged Trident (90% Aim)", 40,
                "Shell Jet Propulsion", 40,
                true, true
        ));

        reg(new MorphPack(
                "zombie_horseman",
                "Zombie Horse Spear Rider",
                "Zombie with Iron Spear riding Zombie Horse",
                EntityTypes.ZOMBIE_HORSE, EntityTypes.ZOMBIE, Items.IRON_SPEAR,
                null, 0, false,
                Items.GOLDEN_SPEAR,
                0.65F, -0.24F,
                "Charged Spear Charge", 40,
                "Undead Gallop Surge", 50,
                true, false
        ));

        reg(new MorphPack(
                "spider_jockey",
                "Spider Jockey",
                "Skeleton Archer riding Wall-Climbing Spider",
                EntityTypes.SPIDER, EntityTypes.SKELETON, Items.BOW,
                null, 0, false,
                Items.BOW,
                0.75F, -0.44F,
                "Charged Bone Bow (90% Aim)", 40,
                "Spider Predator Pounce", 40,
                true, true
        ));

        reg(new MorphPack(
                "skeleton_horseman",
                "Skeleton Horseman",
                "Skeleton Archer riding Abyssal Skeleton Horse",
                EntityTypes.SKELETON_HORSE, EntityTypes.SKELETON, Items.BOW,
                null, 0, false,
                Items.BONE,
                0.65F, -0.24F,
                "Charged Bone Bow (90% Aim)", 40,
                "Phantom Gallop Surge", 50,
                true, true
        ));

        reg(new MorphPack(
                "ravager_raider",
                "Ravager Pillager Raider",
                "Pillager Crossbowman riding Ravager Beast",
                EntityTypes.RAVAGER, EntityTypes.PILLAGER, Items.CROSSBOW,
                null, 0, false,
                Items.CROSSBOW,
                0.75F, -0.28F,
                "Charged Crossbow Volley (90%)", 45,
                "Ravager Roar Shockwave", 100,
                true, true
        ));

        reg(new MorphPack(
                "chicken_jockey",
                "Chicken Jockey",
                "Speedy Zombie riding Fluttering Chicken",
                EntityTypes.CHICKEN, EntityTypes.ZOMBIE, Items.AIR,
                null, 0, false,
                Items.FEATHER,
                0.65F, -0.18F,
                "Undead Lunge Bite", 40,
                "Egg Cannon & Flutter", 30,
                false, false
        ));

        reg(new MorphPack(
                "strider_jockey",
                "Strider Piglin Rider",
                "Zombified Piglin riding Lava-Walking Strider",
                EntityTypes.STRIDER, EntityTypes.ZOMBIFIED_PIGLIN, Items.GOLDEN_SWORD,
                null, 0, false,
                Items.WARPED_FUNGUS_ON_A_STICK,
                0.65F, -0.24F,
                "Gold-Blade Frenzy", 80,
                "Magma Stride Surge", 60,
                false, false
        ));

        reg(new MorphPack(
                "hoglin_piglin_rider",
                "Hoglin Piglin Rider",
                "Piglin Marksman riding Charging Hoglin",
                EntityTypes.HOGLIN, EntityTypes.PIGLIN, Items.CROSSBOW,
                null, 0, false,
                Items.GOLD_INGOT,
                0.65F, -0.22F,
                "Charged Gold Crossbow (90%)", 40,
                "Tusk Gore Charge", 40,
                true, true
        ));

        reg(new MorphPack(
                "witch_coven",
                "Witch & Familiar Cat",
                "Witch accompanied by a loyal Familiar Cat",
                EntityTypes.WITCH, null, Items.AIR,
                EntityTypes.CAT, 1, false,
                Items.SPLASH_POTION,
                0.0F, 0.0F,
                "Harming/Poison Potion Toss", 60,
                "Alchemical Self-Brew", 100,
                false, false
        ));
    }

    private static void reg(MorphPack pack) {
        PACKS.put(pack.id(), pack);
    }

    public static MorphPack get(String packId) {
        init();
        if (packId == null || packId.isEmpty()) return null;
        return PACKS.get(packId);
    }

    public static List<MorphPack> getAll() {
        init();
        return Collections.unmodifiableList(new ArrayList<>(PACKS.values()));
    }

    public static boolean isHumanForbiddenMount(Entity vehicle) {
        if (vehicle == null) return false;
        if (CompanionManager.isCompanion(vehicle)) return true;
        EntityType<?> t = vehicle.getType();
        return t == EntityTypes.CAMEL_HUSK
                || t == EntityTypes.ZOMBIE_NAUTILUS
                || t == EntityTypes.NAUTILUS
                || t == EntityTypes.ZOMBIE_HORSE
                || t == EntityTypes.SKELETON_HORSE
                || t == EntityTypes.TRADER_LLAMA
                || t == EntityTypes.RAVAGER
                || t == EntityTypes.STRIDER
                || t == EntityTypes.HOGLIN
                || t == EntityTypes.SPIDER;
    }

    public static boolean hasLocomotionTrait(MorphData data, MobProfile.Trait trait) {
        if (data == null || !data.isMob()) return false;
        EntityType<?> body = data.resolveLocomotionEntityType();
        if (body != null && MobProfileRegistry.get(body).has(trait)) {
            return true;
        }
        MorphPack pack = data.hasPossessedHost() ? null : data.resolvePack();
        if (pack != null && pack.riderEntity() != null && MobProfileRegistry.get(pack.riderEntity()).has(trait)) {
            return true;
        }
        if (data.isChimera()) {
            ChimeraSpec ch = data.resolveChimera();
            if (ch != null) {
                EntityType<?> wings = ch.resolveWings();
                if (wings != null) {
                    MobProfile wp = MobProfileRegistry.get(wings);
                    if (trait == MobProfile.Trait.CAN_FLY && wp.has(MobProfile.Trait.CAN_FLY)) return true;
                    if (trait == MobProfile.Trait.FAST_SWIM && wp.has(MobProfile.Trait.FAST_SWIM)) return true;
                }
                EntityType<?> legs = ch.resolveLegs();
                if (legs != null) {
                    MobProfile lp = MobProfileRegistry.get(legs);
                    if (trait == MobProfile.Trait.WALL_CLIMB && lp.has(MobProfile.Trait.WALL_CLIMB)) return true;
                    if (trait == MobProfile.Trait.WALK_ON_LAVA && lp.has(MobProfile.Trait.WALK_ON_LAVA)) return true;
                }
            }
        }
        return false;
    }

    public static boolean hasEffectiveTrait(MorphData data, MobProfile.Trait trait) {
        if (data == null) return false;

        if (data.hasPossessedHost()) {
            EntityType<?> host = data.resolvePossessedHostType();
            return host != null && MobProfileRegistry.get(host).has(trait);
        }
        if (!data.isMob()) return false;
        EntityType<?> base = data.resolveEntityType();
        if (base != null && MobProfileRegistry.get(base).has(trait)) {
            return true;
        }
        MorphPack pack = data.resolvePack();
        if (pack != null) {
            if (trait == MobProfile.Trait.INFINITE_AMMO && pack.infiniteAmmo()) return true;
            if (trait == MobProfile.Trait.CHARGED_WEAPON_SKILL && pack.chargedPrimary()) return true;
            if (pack.riderEntity() != null && MobProfileRegistry.get(pack.riderEntity()).has(trait)) {
                return true;
            }
        }
        if (data.isChimera()) {
            ChimeraSpec ch = data.resolveChimera();
            if (ch != null) {
                EntityType<?> wings = ch.resolveWings();
                if (wings != null) {
                    MobProfile wp = MobProfileRegistry.get(wings);
                    if (trait == MobProfile.Trait.CAN_FLY && wp.has(MobProfile.Trait.CAN_FLY)) return true;
                    if (trait == MobProfile.Trait.NO_FALL_DAMAGE
                            && (wp.has(MobProfile.Trait.CAN_FLY) || wp.has(MobProfile.Trait.NO_FALL_DAMAGE))) return true;
                    if (trait == MobProfile.Trait.SLOW_FALL && wp.has(MobProfile.Trait.SLOW_FALL)) return true;
                    if (trait == MobProfile.Trait.FIRE_IMMUNE && wings == EntityTypes.BLAZE) return true;
                    if (trait == MobProfile.Trait.FAST_SWIM && wp.has(MobProfile.Trait.FAST_SWIM)) return true;
                }

                EntityType<?> legs = ch.resolveLegs();
                if (legs != null) {
                    MobProfile lp = MobProfileRegistry.get(legs);
                    if (trait == MobProfile.Trait.WALL_CLIMB && lp.has(MobProfile.Trait.WALL_CLIMB)) return true;
                    if (trait == MobProfile.Trait.NO_WEB_SLOW && lp.has(MobProfile.Trait.NO_WEB_SLOW)) return true;
                    if (trait == MobProfile.Trait.WALK_ON_LAVA && lp.has(MobProfile.Trait.WALK_ON_LAVA)) return true;
                    if (trait == MobProfile.Trait.NO_FALL_DAMAGE && lp.has(MobProfile.Trait.NO_FALL_DAMAGE)) return true;
                    if (trait == MobProfile.Trait.REDUCED_FALL_DAMAGE && lp.has(MobProfile.Trait.REDUCED_FALL_DAMAGE)) return true;
                }
                EntityType<?> zSkill = ch.resolvePrimarySkill();
                if (zSkill != null && (trait == MobProfile.Trait.INFINITE_AMMO || trait == MobProfile.Trait.CHARGED_WEAPON_SKILL)) {
                    if (MobProfileRegistry.get(zSkill).has(trait)) return true;
                }
                EntityType<?> passive = ch.resolvePassiveDonor();
                if (passive != null && isPositiveInheritableTrait(trait) && MobProfileRegistry.get(passive).has(trait)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isPositiveInheritableTrait(MobProfile.Trait trait) {
        return trait != MobProfile.Trait.SUNLIGHT_BURN
                && trait != MobProfile.Trait.WATER_SENSITIVE
                && trait != MobProfile.Trait.HOT_BIOME_MELT
                && trait != MobProfile.Trait.SNOWBALL_WEAK
                && trait != MobProfile.Trait.OVERWORLD_ZOMBIFY;
    }
}
