package com.darkhunter.voxelshift.morph;

import net.minecraft.util.registry.Registry;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.attributes.GlobalEntityTypeAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class MorphTraits {
    public enum Category { HOSTILE, PASSIVE, BOSS }

    public static final class Profile {
        public final Category category;
        public final boolean canFly;
        public final boolean waterBreathing;
        public final boolean fireImmune;
        public final boolean noFallDamage;
        public final boolean wallClimb;
        public final boolean bouncyHop;
        public final boolean sunlightBurn;
        public final double maxHealth;
        public final double speedMult;
        public final double attackBonus;
        public final double armorBonus;
        public final float stepHeight;
        public final String skillName;
        public final int skillCooldown;

        public Profile(Category category, boolean canFly, boolean waterBreathing, boolean fireImmune,
                       boolean noFallDamage, boolean wallClimb, boolean bouncyHop, boolean sunlightBurn,
                       double maxHealth, double speedMult, double attackBonus, double armorBonus,
                       float stepHeight, String skillName, int skillCooldown) {
            this.category = category;
            this.canFly = canFly;
            this.waterBreathing = waterBreathing;
            this.fireImmune = fireImmune;
            this.noFallDamage = noFallDamage;
            this.wallClimb = wallClimb;
            this.bouncyHop = bouncyHop;
            this.sunlightBurn = sunlightBurn;
            this.maxHealth = maxHealth;
            this.speedMult = speedMult;
            this.attackBonus = attackBonus;
            this.armorBonus = armorBonus;
            this.stepHeight = stepHeight;
            this.skillName = skillName;
            this.skillCooldown = skillCooldown;
        }
    }

    @SuppressWarnings("unchecked")
    public static double resolveDefaultHealth(EntityType<?> type) {
        if (type == null) return 20.0;
        try {
            if (GlobalEntityTypeAttributes.hasSupplier(type)) {
                AttributeModifierMap sup = GlobalEntityTypeAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
                if (sup != null && sup.hasAttribute(Attributes.MAX_HEALTH)) {
                    double hp = sup.getBaseValue(Attributes.MAX_HEALTH);
                    if (hp >= 1.0) return hp;
                }
            }
        } catch (Throwable ignored) {
        }
        return 20.0;
    }

    public static Profile of(EntityType<?> type) {
        if (type == null) {
            return new Profile(Category.PASSIVE, false, false, false, false, false, false, false,
                    20.0, 1.0, 0.0, 0.0, 0.6F, "", 0);
        }
        double hp = resolveDefaultHealth(type);
        boolean boss = type == EntityType.ENDER_DRAGON || type == EntityType.WITHER
                || type == EntityType.ELDER_GUARDIAN || type == EntityType.RAVAGER || hp >= 100.0;
        Category cat = boss ? Category.BOSS
                : (type.getCategory() == EntityClassification.MONSTER ? Category.HOSTILE : Category.PASSIVE);

        boolean fly = type == EntityType.BAT || type == EntityType.BEE || type == EntityType.BLAZE
                || type == EntityType.ENDER_DRAGON || type == EntityType.GHAST || type == EntityType.PARROT
                || type == EntityType.PHANTOM || type == EntityType.VEX || type == EntityType.WITHER;

        boolean aqua = type.getCategory() == EntityClassification.WATER_CREATURE || type.getCategory() == EntityClassification.WATER_AMBIENT
                || type == EntityType.DROWNED || type == EntityType.GUARDIAN || type == EntityType.ELDER_GUARDIAN
                || type == EntityType.TURTLE;

        boolean fire = type.fireImmune() || type == EntityType.BLAZE || type == EntityType.GHAST
                || type == EntityType.MAGMA_CUBE || type == EntityType.STRIDER || type == EntityType.WITHER
                || type == EntityType.WITHER_SKELETON || type == EntityType.ZOMBIFIED_PIGLIN;

        boolean noFall = fly || type == EntityType.CAT || type == EntityType.OCELOT || type == EntityType.CHICKEN
                || type == EntityType.IRON_GOLEM || type == EntityType.SNOW_GOLEM || type == EntityType.SLIME
                || type == EntityType.MAGMA_CUBE || type == EntityType.SHULKER;

        boolean climb = type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER;
        boolean hop = type == EntityType.SLIME || type == EntityType.MAGMA_CUBE || type == EntityType.RABBIT;
        boolean sunBurn = type == EntityType.ZOMBIE || type == EntityType.SKELETON || type == EntityType.STRAY
                || type == EntityType.DROWNED || type == EntityType.PHANTOM || type == EntityType.ZOMBIE_VILLAGER;

        double speed = 1.0;
        if (type == EntityType.HORSE || type == EntityType.OCELOT || type == EntityType.WOLF || type == EntityType.FOX) speed = 1.25;
        else if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER || type == EntityType.ENDERMAN) speed = 1.15;
        else if (type == EntityType.IRON_GOLEM || type == EntityType.SHULKER) speed = 0.85;

        double dmg = 0.0;
        double arm = 0.0;
        float step = 0.6F;
        if (type == EntityType.IRON_GOLEM) { dmg = 12.0; arm = 6.0; step = 1.0F; }
        else if (type == EntityType.RAVAGER) { dmg = 10.0; arm = 4.0; step = 1.2F; }
        else if (type == EntityType.ENDER_DRAGON || type == EntityType.WITHER) { dmg = 10.0; arm = 6.0; step = 1.2F; }
        else if (type == EntityType.WITHER_SKELETON || type == EntityType.PIGLIN_BRUTE) { dmg = 6.0; arm = 2.0; }
        else if (type == EntityType.HORSE || type == EntityType.DONKEY || type == EntityType.MULE) { step = 1.1F; }

        String skill = "Creature Surge";
        int cd = 40;
        if (type == EntityType.ENDERMAN) { skill = "Ender Blink"; cd = 30; }
        else if (type == EntityType.CREEPER) { skill = "Creeper Blast"; cd = 90; }
        else if (type == EntityType.BLAZE) { skill = "Fireball Volley"; cd = 25; }
        else if (type == EntityType.GHAST) { skill = "Ghast Fireball"; cd = 45; }
        else if (type == EntityType.WITHER) { skill = "Wither Skull"; cd = 25; }
        else if (type == EntityType.ENDER_DRAGON) { skill = "Dragon Breath"; cd = 45; }
        else if (type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.PILLAGER || type == EntityType.ILLUSIONER) { skill = "Arrow Volley"; cd = 20; }
        else if (type == EntityType.WITCH) { skill = "Splash Potion"; cd = 30; }
        else if (type == EntityType.SNOW_GOLEM) { skill = "Snowball Burst"; cd = 12; }
        else if (type == EntityType.SHULKER) { skill = "Homing Bullet"; cd = 35; }
        else if (type == EntityType.IRON_GOLEM || type == EntityType.RAVAGER) { skill = "Seismic Slam"; cd = 60; }
        else if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) { skill = "Predator Leap"; cd = 35; }
        else if (type == EntityType.SLIME || type == EntityType.MAGMA_CUBE || type == EntityType.RABBIT) { skill = "Mega Bounce"; cd = 30; }
        else if (type == EntityType.EVOKER) { skill = "Evoker Fangs"; cd = 60; }

        return new Profile(cat, fly, aqua, fire, noFall, climb, hop, sunBurn,
                hp, speed, dmg, arm, step, skill, cd);
    }

    public static List<EntityType<?>> getAllMorphableCreatures() {
        Set<EntityType<?>> set = new LinkedHashSet<EntityType<?>>();
        for (EntityType<?> type : Registry.ENTITY_TYPE) {
            if (type == EntityType.PLAYER) continue;
            if (GlobalEntityTypeAttributes.hasSupplier(type)) {
                set.add(type);
            }
        }
        for (Item item : Registry.ITEM) {
            if (item instanceof SpawnEggItem) {
                try {
                    EntityType<?> et = ((SpawnEggItem) item).getType(null);
                    if (et != null && et != EntityType.PLAYER) set.add(et);
                } catch (Throwable ignored) {
                }
            }
        }
        List<EntityType<?>> list = new ArrayList<EntityType<?>>(set);
        list.sort(Comparator.comparing(t -> {
            ResourceLocation k = Registry.ENTITY_TYPE.getKey(t);
            return k == null ? "" : k.getPath();
        }));
        return list;
    }
}
