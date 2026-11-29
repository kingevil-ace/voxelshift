package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.morph.MobProfile.Category;
import com.darkhunter.voxelshift.morph.MobProfile.Faction;
import com.darkhunter.voxelshift.morph.MobProfile.Respiration;
import com.darkhunter.voxelshift.morph.MobProfile.Trait;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MobProfileRegistry {
    private static final Map<Identifier, MobProfile> PROFILES = new HashMap<>();
    private static boolean initialized = false;

    public static void init() {
        if (initialized) return;
        initialized = true;

        reg(EntityTypes.ENDER_DRAGON, MobProfile.builder(Category.BOSS, Faction.ENDER)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.CAN_FLY, Trait.FIRE_IMMUNE, Trait.NO_FALL_DAMAGE, Trait.FREEZE_IMMUNE,
                        Trait.WITHER_IMMUNE, Trait.POISON_IMMUNE, Trait.EFFECT_IMMUNE_BOSS,
                        Trait.NO_DROWN_CONSTRUCT, Trait.NIGHT_VISION, Trait.UPPERCUT_MELEE)
                .primary("Dragon Acid Fireball", 100)
                .secondary("Dragon Wing Gust", 140)
                .hp(200).speed(1.25).damage(9).armor(8).kbRes(1.0).cam(10.0).step(1.5));

        reg(EntityTypes.WITHER, MobProfile.builder(Category.BOSS, Faction.UNDEAD)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.CAN_FLY, Trait.FIRE_IMMUNE, Trait.NO_FALL_DAMAGE, Trait.FREEZE_IMMUNE,
                        Trait.WITHER_IMMUNE, Trait.POISON_IMMUNE, Trait.NO_DROWN_CONSTRUCT, Trait.UNDEAD_HEAL_INVERT)
                .primary("Wither Skull Volley", 40)
                .secondary("Blue Skull & Wither Nova", 100)
                .hp(300).speed(1.15).damage(7).armor(4).kbRes(0.85).cam(6.5));

        reg(EntityTypes.WARDEN, MobProfile.builder(Category.BOSS, Faction.WARDEN)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.FIRE_IMMUNE, Trait.FREEZE_IMMUNE, Trait.NO_DROWN_CONSTRUCT, Trait.DARKNESS_IMMUNE,
                        Trait.NIGHT_VISION, Trait.VIBRATION_SENSE, Trait.UPPERCUT_MELEE, Trait.STEP_HIGH)
                .primary("Sonic Boom", 100)
                .secondary("Sculk Darkness Pulse", 120)
                .hp(500).speed(1.15).damage(29).armor(6).kbRes(1.0).cam(6.0).step(1.0));

        reg(EntityTypes.ELDER_GUARDIAN, MobProfile.builder(Category.BOSS, Faction.AQUATIC_HOSTILE)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.SWIM_SPEED_BOOST, Trait.THORNS_GUARDIAN, Trait.NIGHT_VISION)
                .primary("Elder Prismarine Beam", 60)
                .secondary("Mining Fatigue Curse", 1200)
                .hp(80).speed(0.95).damage(7).armor(4).kbRes(0.5).cam(5.5));

        reg(EntityTypes.CREEPER, MobProfile.builder(Category.HOSTILE, Faction.CREEPER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.HAS_VARIANTS)
                .primary("Controlled Detonation", 100)
                .secondary("Silent Stalk Sprint", 80)
                .hp(20).speed(0.95));

        reg(EntityTypes.ENDERMAN, MobProfile.builder(Category.NETHER_END, Faction.ENDER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.WATER_SENSITIVE, Trait.NIGHT_VISION, Trait.STEP_HIGH)
                .primary("Ender Blink (32m)", 20)
                .secondary("Pick Up / Place Block", 20)
                .hp(40).speed(1.22).damage(6).cam(5.0).step(1.0));

        reg(EntityTypes.BLAZE, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.CAN_FLY, Trait.SLOW_FALL, Trait.FIRE_IMMUNE, Trait.NO_FALL_DAMAGE,
                        Trait.WATER_SENSITIVE, Trait.SNOWBALL_WEAK, Trait.FIRE_MELEE, Trait.THORNS_FIRE)
                .primary("Triple Fireball Volley", 100)
                .secondary("Inferno Ring", 100)
                .hp(20).speed(1.0).damage(5));

        reg(EntityTypes.GHAST, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.CAN_FLY, Trait.FIRE_IMMUNE, Trait.NO_FALL_DAMAGE)
                .primary("Explosive Ghast Fireball", 60)
                .secondary("Thermal Updraft", 60)
                .hp(10).speed(1.0).cam(8.5));

        reg(EntityTypes.HAPPY_GHAST, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.CAN_FLY, Trait.NO_FALL_DAMAGE, Trait.RAIN_HEAL)
                .primary("Cloud Cushion Blessing", 100)
                .secondary("Toggle Sky Hover Lock", 15)
                .hp(20).speed(1.05).cam(8.5));

        reg(EntityTypes.SKELETON, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.SUNLIGHT_BURN, Trait.POISON_IMMUNE, Trait.NO_DROWN_CONSTRUCT,
                        Trait.UNDEAD_HEAL_INVERT, Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Bone Bow (90%)", 40)
                .hp(20).speed(1.0));

        reg(EntityTypes.STRAY, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.SUNLIGHT_BURN, Trait.FREEZE_IMMUNE, Trait.POISON_IMMUNE, Trait.NO_DROWN_CONSTRUCT,
                        Trait.SLOWNESS_MELEE, Trait.UNDEAD_HEAL_INVERT, Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Frost Bow (90%)", 40)
                .hp(20).speed(1.0));

        reg(EntityTypes.BOGGED, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.SUNLIGHT_BURN, Trait.POISON_IMMUNE, Trait.NO_DROWN_CONSTRUCT, Trait.POISON_MELEE,
                        Trait.UNDEAD_HEAL_INVERT, Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Venom Bow (90%)", 70)
                .hp(16).speed(1.0));

        reg(EntityTypes.PARCHED, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.POISON_IMMUNE, Trait.NO_DROWN_CONSTRUCT, Trait.WEAKNESS_MELEE,
                        Trait.UNDEAD_HEAL_INVERT, Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Desert Bow (90%)", 70)
                .hp(16).speed(1.02));

        reg(EntityTypes.WITHER_SKELETON, MobProfile.builder(Category.NETHER_END, Faction.UNDEAD)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.FIRE_IMMUNE, Trait.WITHER_IMMUNE, Trait.POISON_IMMUNE, Trait.NO_DROWN_CONSTRUCT,
                        Trait.WITHER_MELEE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Necrotic Wither Cleave", 40)
                .hp(20).speed(1.12).damage(7).cam(4.8));

        reg(EntityTypes.ZOMBIE, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.SUNLIGHT_BURN, Trait.POISON_IMMUNE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Undead Lunge Bite", 40)
                .hp(20).speed(0.95).damage(2).armor(2));

        reg(EntityTypes.ZOMBIE_VILLAGER, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.SUNLIGHT_BURN, Trait.POISON_IMMUNE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Infected Lunge", 40)
                .hp(20).speed(0.95).damage(2).armor(2));

        reg(EntityTypes.HUSK, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.POISON_IMMUNE, Trait.HUNGER_MELEE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Desert Hunger Wave", 50)
                .hp(20).speed(0.95).damage(2).armor(2));

        reg(EntityTypes.DROWNED, MobProfile.builder(Category.AQUATIC, Faction.UNDEAD)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.SUNLIGHT_BURN, Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.POISON_IMMUNE,
                        Trait.UNDEAD_HEAL_INVERT, Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Trident (90%)", 40)
                .hp(20).speed(0.95).damage(2).armor(2));

        reg(EntityTypes.ZOMBIFIED_PIGLIN, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.FIRE_IMMUNE, Trait.POISON_IMMUNE, Trait.GOLD_LOVER, Trait.UNDEAD_HEAL_INVERT)
                .primary("Gold-Blade Frenzy", 80)
                .hp(20).speed(1.08).damage(4).armor(2));

        reg(EntityTypes.SPIDER, MobProfile.builder(Category.HOSTILE, Faction.ARTHROPOD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.WALL_CLIMB, Trait.NO_WEB_SLOW, Trait.NIGHT_VISION, Trait.NIGHT_HUNTER)
                .primary("Web Snare Shot", 60)
                .secondary("Predator Pounce", 40)
                .hp(16).speed(1.18).damage(2));

        reg(EntityTypes.CAVE_SPIDER, MobProfile.builder(Category.HOSTILE, Faction.ARTHROPOD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.WALL_CLIMB, Trait.NO_WEB_SLOW, Trait.POISON_IMMUNE, Trait.POISON_MELEE, Trait.NIGHT_VISION, Trait.NIGHT_HUNTER)
                .primary("Venom Web Shot", 60)
                .secondary("Venom Pounce", 40)
                .hp(12).speed(1.22).damage(2));

        reg(EntityTypes.BREEZE, MobProfile.builder(Category.HOSTILE, Faction.NONE)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_FALL_DAMAGE, Trait.HIGH_JUMP, Trait.NO_DROWN_CONSTRUCT)
                .primary("Wind Charge Shot", 40)
                .secondary("Whirlwind Super-Leap", 40)
                .hp(30).speed(1.18).jump(0.28));

        reg(EntityTypes.CREAKING, MobProfile.builder(Category.HOSTILE, Faction.NONE)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_DROWN_CONSTRUCT, Trait.CREAKING_RESILIENCE, Trait.NIGHT_VISION, Trait.STEP_HIGH)
                .primary("Pale Root Snare", 60)
                .secondary("Toggle Heartlink Statue", 20)
                .hp(40).speed(1.15).damage(4).armor(6).kbRes(0.95).cam(5.2).step(1.0));

        reg(EntityTypes.EVOKER, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .primary("Evoker Fang Line", 100)
                .secondary("Fang Ring & Summon Vex", 340)
                .hp(24).speed(1.05));

        reg(EntityTypes.ILLUSIONER, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Mirror Bow (90%)", 40)
                .secondary("Phantom Vanish", 340)
                .hp(32).speed(1.08));

        reg(EntityTypes.PILLAGER, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Crossbow (90%)", 45)
                .hp(24).speed(1.05));

        reg(EntityTypes.VINDICATOR, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .primary("Johnny Berserk Cleave", 60)
                .hp(24).speed(1.15).damage(5));

        reg(EntityTypes.RAVAGER, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.UPPERCUT_MELEE, Trait.STEP_HIGH)
                .primary("Ravager Roar Shockwave", 100)
                .secondary("Stampede Charge", 60)
                .hp(100).speed(1.05).damage(11).armor(4).kbRes(0.75).cam(6.2).step(1.2));

        reg(EntityTypes.WITCH, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.MAGIC_RESISTANT, Trait.POISON_IMMUNE, Trait.AUTO_WITCH_BREW)
                .primary("Harming/Poison Potion Toss", 60)
                .secondary("Alchemical Self-Brew", 100)
                .hp(26).speed(1.0));

        reg(EntityTypes.SHULKER, MobProfile.builder(Category.NETHER_END, Faction.ENDER)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_DROWN_CONSTRUCT, Trait.FIRE_IMMUNE, Trait.AUTO_CROUCH_SHELL)
                .primary("Homing Shulker Bullet", 60)
                .secondary("Toggle Armored Shell", 20)
                .hp(30).speed(0.72).armor(10).kbRes(1.0));

        reg(EntityTypes.GUARDIAN, MobProfile.builder(Category.AQUATIC, Faction.AQUATIC_HOSTILE)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.SWIM_SPEED_BOOST, Trait.THORNS_GUARDIAN, Trait.NIGHT_VISION)
                .primary("Prismarine Laser Zap", 80)
                .hp(30).speed(0.95).damage(5));

        reg(EntityTypes.SLIME, MobProfile.builder(Category.HOSTILE, Faction.SLIME)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.NO_FALL_DAMAGE, Trait.BOUNCY, Trait.HIGH_JUMP, Trait.HAS_VARIANTS)
                .primary("Slime Bounce Slam", 30)
                .secondary("Elastic Mega-Bounce", 40)
                .hp(16).speed(1.0).damage(3).jump(0.22));

        reg(EntityTypes.MAGMA_CUBE, MobProfile.builder(Category.NETHER_END, Faction.SLIME)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.FIRE_IMMUNE, Trait.NO_FALL_DAMAGE, Trait.BOUNCY, Trait.HIGH_JUMP,
                        Trait.FIRE_MELEE, Trait.THORNS_FIRE, Trait.HAS_VARIANTS)
                .primary("Magma Meteor Slam", 35)
                .secondary("Magma Ring Leap", 45)
                .hp(16).speed(1.02).damage(5).armor(6).jump(0.28));

        reg(EntityTypes.SULFUR_CUBE, MobProfile.builder(Category.HOSTILE, Faction.SLIME)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.WATER_BREATHING, Trait.FREEZE_IMMUNE, Trait.NO_FALL_DAMAGE, Trait.BOUNCY,
                        Trait.HIGH_JUMP, Trait.HAS_VARIANTS)
                .primary("Sulfur Ignition Blast", 60)
                .secondary("Sulfur Vapor Leap", 45)
                .hp(16).speed(1.02).damage(4).jump(0.24));

        reg(EntityTypes.PHANTOM, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.CAN_FLY, Trait.SUNLIGHT_BURN, Trait.NO_FALL_DAMAGE, Trait.NIGHT_VISION,
                        Trait.NIGHT_HUNTER, Trait.UNDEAD_HEAL_INVERT)
                .primary("Midnight Swoop Strike", 100)
                .hp(20).speed(1.22).damage(5));

        reg(EntityTypes.VEX, MobProfile.builder(Category.HOSTILE, Faction.ILLAGER)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.CAN_FLY, Trait.NO_FALL_DAMAGE, Trait.FIRE_IMMUNE, Trait.NO_DROWN_CONSTRUCT)
                .primary("Spectral Wall Phase Dash", 60)
                .hp(14).speed(1.2).damage(4));

        reg(EntityTypes.PIGLIN, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.GOLD_LOVER, Trait.OVERWORLD_ZOMBIFY, Trait.INFINITE_AMMO, Trait.CHARGED_WEAPON_SKILL)
                .primary("Charged Gold Crossbow (90%)", 40)
                .hp(16).speed(1.08).damage(4));

        reg(EntityTypes.PIGLIN_BRUTE, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.GOLD_LOVER, Trait.OVERWORLD_ZOMBIFY)
                .primary("Bastion Axe Cleaver", 50)
                .hp(50).speed(1.1).damage(7).armor(4).kbRes(0.3));

        reg(EntityTypes.HOGLIN, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.UPPERCUT_MELEE, Trait.STEP_HIGH, Trait.OVERWORLD_ZOMBIFY)
                .primary("Tusk Gore Charge", 40)
                .hp(40).speed(1.12).damage(6).kbRes(0.6).step(1.0));

        reg(EntityTypes.ZOGLIN, MobProfile.builder(Category.NETHER_END, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.UPPERCUT_MELEE, Trait.STEP_HIGH, Trait.POISON_IMMUNE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Feral Zoglin Gore", 40)
                .hp(40).speed(1.14).damage(6).kbRes(0.6).step(1.0));

        reg(EntityTypes.SILVERFISH, MobProfile.builder(Category.HOSTILE, Faction.ARTHROPOD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.POWDER_SNOW_WALK, Trait.STONE_SPEED)
                .primary("Burrow Into Stone", 20)
                .secondary("Call Infested Swarm", 120)
                .hp(8).speed(1.18).damage(1));

        reg(EntityTypes.ENDERMITE, MobProfile.builder(Category.NETHER_END, Faction.ARTHROPOD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.POWDER_SNOW_WALK, Trait.STONE_SPEED)
                .primary("Void Skitter Warp", 35)
                .hp(8).speed(1.18).damage(2));

        reg(EntityTypes.GIANT, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.UPPERCUT_MELEE, Trait.STEP_HIGH, Trait.POISON_IMMUNE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Titan Earthquake Stomp", 70)
                .hp(100).speed(1.15).damage(16).kbRes(0.9).cam(14.0).step(2.5));

        reg(EntityTypes.IRON_GOLEM, MobProfile.builder(Category.NEUTRAL, Faction.GOLEM)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_FALL_DAMAGE, Trait.NO_DROWN_CONSTRUCT, Trait.UPPERCUT_MELEE, Trait.STEP_HIGH)
                .primary("Seismic Uppercut Slam", 60)
                .secondary("Iron Repair Pulse", 120)
                .hp(100).speed(0.88).damage(14).armor(6).kbRes(1.0).cam(5.5).step(1.0));

        reg(EntityTypes.SNOW_GOLEM, MobProfile.builder(Category.PASSIVE, Faction.GOLEM)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_FALL_DAMAGE, Trait.FREEZE_IMMUNE, Trait.WATER_SENSITIVE, Trait.HOT_BIOME_MELT,
                        Trait.SNOW_TRAIL, Trait.NO_DROWN_CONSTRUCT, Trait.HAS_VARIANTS)
                .primary("Blizzard Snowball Barrage", 20)
                .secondary("Frost Shield Burst", 60)
                .hp(4).speed(1.0));

        reg(EntityTypes.COPPER_GOLEM, MobProfile.builder(Category.PASSIVE, Faction.GOLEM)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_DROWN_CONSTRUCT, Trait.NO_FALL_DAMAGE, Trait.HAS_VARIANTS)
                .primary("Copper Lightning Surge", 60)
                .secondary("Copper Overclock Dash", 60)
                .hp(24).speed(1.05).armor(4).kbRes(0.3));

        reg(EntityTypes.ALLAY, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.CAN_FLY, Trait.NO_FALL_DAMAGE, Trait.ALLAY_PASSIVE_REGEN)
                .primary("Musical Item Magnet", 40)
                .hp(20).speed(1.15));

        reg(EntityTypes.ARMADILLO, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.AUTO_CROUCH_SHELL)
                .primary("Armadillo Roll Dash", 40)
                .secondary("Toggle Armored Ball Curl", 20)
                .hp(12).speed(0.92).armor(4));

        reg(EntityTypes.BAT, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.CAN_FLY, Trait.NO_FALL_DAMAGE, Trait.NIGHT_VISION)
                .primary("Echolocation Sonar", 80)
                .hp(6).speed(1.22));

        reg(EntityTypes.BEE, MobProfile.builder(Category.NEUTRAL, Faction.ARTHROPOD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.CAN_FLY, Trait.NO_FALL_DAMAGE, Trait.POISON_MELEE, Trait.POLLINATE_PASSIVE)
                .primary("Venom Sting Lunge", 40)
                .secondary("Pollinate Crops Burst", 60)
                .hp(10).speed(1.12).damage(2));

        reg(EntityTypes.CAMEL, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP)
                .primary("Desert Super-Dash", 55)
                .hp(32).speed(1.12).cam(5.5).step(1.5).jump(0.12));

        reg(EntityTypes.CAMEL_HUSK, MobProfile.builder(Category.HOSTILE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP, Trait.POISON_IMMUNE, Trait.HUNGER_MELEE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Sandstorm Husk Dash", 55)
                .hp(32).speed(1.14).damage(3).cam(5.5).step(1.5).jump(0.12));

        reg(EntityTypes.CAT, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.NO_FALL_DAMAGE, Trait.NIGHT_VISION, Trait.SCARE_CREEPERS)
                .primary("Feline Pounce & Hiss", 35)
                .hp(10).speed(1.25).jump(0.14));

        reg(EntityTypes.OCELOT, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.NO_FALL_DAMAGE, Trait.NIGHT_VISION, Trait.SCARE_CREEPERS)
                .primary("Jungle Sprint Pounce", 35)
                .hp(10).speed(1.32).jump(0.16));

        reg(EntityTypes.CHICKEN, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.SLOW_FALL, Trait.NO_FALL_DAMAGE, Trait.LAY_EGGS_PASSIVE)
                .primary("Egg Cannon & Flutter", 25)
                .hp(4).speed(1.05));

        reg(EntityTypes.COW, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.GRAZE_GRASS_PASSIVE)
                .primary("Stampede Charge", 45)
                .secondary("Milk Cleanse", 80)
                .hp(10).speed(0.95));

        reg(EntityTypes.MOOSHROOM, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.GRAZE_GRASS_PASSIVE, Trait.HAS_VARIANTS)
                .primary("Spore Charge", 45)
                .secondary("Mushroom Stew & Cleanse", 80)
                .hp(10).speed(0.95));

        reg(EntityTypes.FOX, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.POWDER_SNOW_WALK, Trait.BERRY_IMMUNE, Trait.REDUCED_FALL_DAMAGE,
                        Trait.HIGH_JUMP, Trait.NIGHT_HUNTER, Trait.HAS_VARIANTS)
                .primary("Fox Arcing Pounce", 35)
                .secondary("Night Ambush Dash", 55)
                .hp(10).speed(1.28).damage(2).jump(0.18));

        reg(EntityTypes.FROG, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.REDUCED_FALL_DAMAGE, Trait.HIGH_JUMP)
                .primary("Tongue Snatch & Leap", 40)
                .hp(10).speed(1.05).jump(0.32));

        reg(EntityTypes.GOAT, MobProfile.builder(Category.NEUTRAL, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.POWDER_SNOW_WALK, Trait.REDUCED_FALL_DAMAGE, Trait.HIGH_JUMP, Trait.UPPERCUT_MELEE)
                .primary("Ramming Headbutt", 100)
                .secondary("Goat Horn Shockwave", 140)
                .hp(10).speed(1.12).damage(3).jump(0.35));

        reg(EntityTypes.HORSE, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP, Trait.REDUCED_FALL_DAMAGE)
                .primary("Gallop Surge & Hoof Kick", 45)
                .hp(24).speed(1.42).cam(5.0).step(1.1).jump(0.32));

        reg(EntityTypes.DONKEY, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP)
                .primary("Stubborn Hoof Kick", 45)
                .hp(22).speed(1.22).cam(4.8).step(1.0).jump(0.22));

        reg(EntityTypes.MULE, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP)
                .primary("Mule Sprint & Kick", 45)
                .hp(24).speed(1.28).cam(4.8).step(1.0).jump(0.24));

        reg(EntityTypes.SKELETON_HORSE, MobProfile.builder(Category.PASSIVE, Faction.UNDEAD)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP, Trait.WATER_BREATHING, Trait.POISON_IMMUNE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Phantom Gallop Surge", 45)
                .hp(15).speed(1.38).cam(5.0).step(1.1).jump(0.3));

        reg(EntityTypes.ZOMBIE_HORSE, MobProfile.builder(Category.PASSIVE, Faction.UNDEAD)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH, Trait.HIGH_JUMP, Trait.SUNLIGHT_BURN, Trait.POISON_IMMUNE, Trait.UNDEAD_HEAL_INVERT)
                .primary("Undead Gallop Charge", 45)
                .hp(15).speed(1.32).cam(5.0).step(1.1).jump(0.26));

        reg(EntityTypes.LLAMA, MobProfile.builder(Category.NEUTRAL, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH)
                .primary("Llama Spit Volley", 40)
                .hp(22).speed(1.05).cam(4.8).step(1.0));

        reg(EntityTypes.TRADER_LLAMA, MobProfile.builder(Category.NEUTRAL, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH)
                .primary("Defender Spit Volley", 40)
                .hp(22).speed(1.05).cam(4.8).step(1.0));

        reg(EntityTypes.PANDA, MobProfile.builder(Category.NEUTRAL, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .primary("Somersault Roll", 45)
                .hp(20).speed(0.92).damage(5).kbRes(0.3).cam(4.8));

        reg(EntityTypes.PARROT, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.CAN_FLY, Trait.NO_FALL_DAMAGE, Trait.PARROT_DANGER_ALERT, Trait.HAS_VARIANTS)
                .primary("Wing Updraft & Decoy Cry", 40)
                .secondary("Danger Sonar Pulse", 65)
                .hp(6).speed(1.15));

        reg(EntityTypes.PIG, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .primary("Truffle Dash & Sniff", 45)
                .hp(10).speed(1.02));

        reg(EntityTypes.POLAR_BEAR, MobProfile.builder(Category.NEUTRAL, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.FREEZE_IMMUNE, Trait.FAST_SWIM, Trait.STEP_HIGH)
                .primary("Glacial Maul Swipe", 45)
                .hp(30).speed(1.08).damage(6).kbRes(0.4).cam(5.2).step(1.0));

        reg(EntityTypes.RABBIT, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.POWDER_SNOW_WALK, Trait.HIGH_JUMP, Trait.REDUCED_FALL_DAMAGE, Trait.HAS_VARIANTS)
                .primary("Super Bunny Hop", 28)
                .secondary("Lucky Foot Burst", 60)
                .hp(3).speed(1.26).jump(0.26));

        reg(EntityTypes.SHEEP, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.GRAZE_GRASS_PASSIVE, Trait.HAS_VARIANTS)
                .primary("Graze & Wool Bounce", 45)
                .secondary("Soft Cushion Dash", 45)
                .hp(8).speed(1.0));

        reg(EntityTypes.SNIFFER, MobProfile.builder(Category.PASSIVE, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.STEP_HIGH)
                .primary("Ancient Ground Sniff", 160)
                .hp(14).speed(0.86).kbRes(0.4).cam(5.6).step(1.0));

        reg(EntityTypes.STRIDER, MobProfile.builder(Category.NETHER_END, Faction.NETHER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.FIRE_IMMUNE, Trait.WALK_ON_LAVA, Trait.WATER_SENSITIVE, Trait.COLD_SHIVER, Trait.STEP_HIGH)
                .primary("Magma Stride Surge", 60)
                .hp(20).speed(0.95).step(1.0));

        reg(EntityTypes.VILLAGER, MobProfile.builder(Category.PASSIVE, Faction.VILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .primary("Village Bell Blessing", 100)
                .secondary("Summon Iron Guardian", 300)
                .hp(20).speed(1.0));

        reg(EntityTypes.WANDERING_TRADER, MobProfile.builder(Category.PASSIVE, Faction.VILLAGER)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.AUTO_VANISH_DANGER)
                .primary("Dusk Invisibility Brew", 200)
                .hp(20).speed(1.02));

        reg(EntityTypes.WOLF, MobProfile.builder(Category.NEUTRAL, Faction.ANIMAL)
                .resp(Respiration.AIR_BREATHER)
                .traits(Trait.SCARE_SKELETONS, Trait.PACK_INSTINCT)
                .primary("Pack Howl & Bite Lunge", 60)
                .hp(20).speed(1.26).damage(4));

        reg(EntityTypes.AXOLOTL, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.AMPHIBIOUS_MOIST)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.SWIM_SPEED_BOOST, Trait.AUTO_PLAY_DEAD, Trait.HAS_VARIANTS)
                .primary("Play Dead Regeneration", 200)
                .secondary("Aquatic Ambush Dash", 40)
                .hp(14).speed(1.02).damage(2));

        reg(EntityTypes.DOLPHIN, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.MARINE_MAMMAL)
                .traits(Trait.FAST_SWIM, Trait.SWIM_SPEED_BOOST)
                .primary("Hydro Torpedo Dash", 40)
                .secondary("Ocean Sonar Ping", 100)
                .hp(10).speed(1.1).damage(3));

        reg(EntityTypes.TURTLE, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM)
                .primary("Turtle Master Shell", 120)
                .hp(30).speed(0.76).armor(6));

        reg(EntityTypes.SQUID, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY, Trait.AUTO_INK_ESCAPE)
                .primary("Ink Cloud Escape", 100)
                .hp(10).speed(0.85));

        reg(EntityTypes.GLOW_SQUID, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY, Trait.AUTO_INK_ESCAPE, Trait.NIGHT_VISION)
                .primary("Bioluminescent Flash", 100)
                .hp(10).speed(0.85));

        reg(EntityTypes.PUFFERFISH, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY, Trait.THORNS_PUFFER, Trait.HAS_VARIANTS)
                .primary("Inflate & Toxic Spikes", 45)
                .secondary("Toggle Puff Size (0-2)", 15)
                .hp(3).speed(0.9));

        reg(EntityTypes.COD, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY)
                .primary("Slippery Fin Dart", 25)
                .hp(3).speed(0.9));

        reg(EntityTypes.SALMON, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY)
                .primary("Upstream Leap Dart", 25)
                .hp(3).speed(0.92));

        reg(EntityTypes.TROPICAL_FISH, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY)
                .primary("Reef Flash Dart", 25)
                .hp(3).speed(0.92));

        reg(EntityTypes.TADPOLE, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.AQUATIC_ONLY)
                .primary("Wiggle Jet Dart", 22)
                .hp(6).speed(0.9));

        reg(EntityTypes.NAUTILUS, MobProfile.builder(Category.AQUATIC, Faction.ANIMAL)
                .resp(Respiration.PURE_AQUATIC)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.SWIM_SPEED_BOOST, Trait.AQUATIC_ONLY, Trait.CONDUIT_SUBMERGED)
                .primary("Shell Jet Propulsion", 40)
                .secondary("Conduit Tide Aura", 120)
                .hp(20).speed(0.95).armor(6));

        reg(EntityTypes.ZOMBIE_NAUTILUS, MobProfile.builder(Category.AQUATIC, Faction.UNDEAD)
                .resp(Respiration.AMPHIBIOUS_FULL)
                .traits(Trait.WATER_BREATHING, Trait.FAST_SWIM, Trait.SWIM_SPEED_BOOST, Trait.SUNLIGHT_BURN,
                        Trait.POISON_IMMUNE, Trait.CONDUIT_SUBMERGED, Trait.UNDEAD_HEAL_INVERT)
                .primary("Abyssal Jet Surge", 40)
                .secondary("Sunken Curse Pulse", 120)
                .hp(24).speed(0.95).armor(6));

        reg(EntityTypes.ARMOR_STAND, MobProfile.builder(Category.PASSIVE, Faction.GOLEM)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_DROWN_CONSTRUCT, Trait.POISON_IMMUNE)
                .primary("Statue Freeze", 30)
                .hp(20).speed(0.9).kbRes(0.8));

        reg(EntityTypes.MANNEQUIN, MobProfile.builder(Category.PASSIVE, Faction.GOLEM)
                .resp(Respiration.CONSTRUCT_NO_BREATH)
                .traits(Trait.NO_DROWN_CONSTRUCT)
                .primary("Mannequin Strike", 30)
                .hp(20).speed(1.0));
    }

    private static void reg(EntityType<?> type, MobProfile.Builder builder) {

        if (type != null && type.fireImmune()) {
            builder.traits(Trait.FIRE_IMMUNE);
        }
        if (type != null && MobVariantRegistry.hasVariants(type)) {
            builder.traits(Trait.HAS_VARIANTS);
        }
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        PROFILES.put(id, builder.build());
    }

    public static MobProfile get(EntityType<?> type) {
        return get(type, null);
    }

    public static MobProfile get(EntityType<?> type, net.minecraft.world.level.Level level) {
        init();
        if (type == null) return defaultProfile(null, level);
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        MobProfile p = PROFILES.get(id);
        return p != null ? p : defaultProfile(type, level);
    }

    public static boolean hasExplicitVanillaProfile(EntityType<?> type) {
        init();
        return type != null && PROFILES.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    public static MobProfile get(Identifier id) {
        init();
        if (id == null) return defaultProfile(null, null);
        MobProfile p = PROFILES.get(id);
        if (p != null) return p;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(id);
        return defaultProfile(type, null);
    }

    private static MobProfile defaultProfile(EntityType<?> type, net.minecraft.world.level.Level level) {
        if (type != null) {
            return ModCompatEngine.getOrSynthesize(type, level).profile();
        }
        return MobProfile.builder(Category.PASSIVE, Faction.NONE)
                .primary("Adaptive Surge", 45)
                .hp(20.0)
                .build();
    }

    @SuppressWarnings("unchecked")
    public static double resolveMaxHealth(EntityType<?> type) {
        if (type == null) return 20.0;
        try {
            if (DefaultAttributes.hasSupplier(type)) {
                AttributeSupplier supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
                if (supplier != null && supplier.hasAttribute(Attributes.MAX_HEALTH)) {
                    double val = supplier.getBaseValue(Attributes.MAX_HEALTH);
                    if (val >= 1.0) return val;
                }
            }
        } catch (Throwable ignored) {
        }
        MobProfile p = PROFILES.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
        return p != null ? p.fallbackHealth : 20.0;
    }

    @SuppressWarnings("unchecked")
    public static double resolveAttribute(EntityType<?> type, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double fallback) {
        if (type == null) return fallback;
        try {
            if (DefaultAttributes.hasSupplier(type)) {
                AttributeSupplier supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
                if (supplier != null && supplier.hasAttribute(attr)) {
                    return supplier.getBaseValue(attr);
                }
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    public static List<EntityType<?>> getAllMorphableCreatures() {
        init();
        java.util.LinkedHashSet<EntityType<?>> set = new java.util.LinkedHashSet<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type == EntityTypes.PLAYER) continue;
            if (DefaultAttributes.hasSupplier(type)) {
                set.add(type);
            }
        }

        for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
            if (item instanceof net.minecraft.world.item.SpawnEggItem) {
                try {
                    EntityType<?> eggType = net.minecraft.world.item.SpawnEggItem.getType(new net.minecraft.world.item.ItemStack(item));
                    if (eggType != null && eggType != EntityTypes.PLAYER) {
                        set.add(eggType);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        List<EntityType<?>> list = new ArrayList<>(set);
        list.sort(Comparator.comparing(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath()));
        return list;
    }
}
