package com.darkhunter.voxelshift.morph;

import java.util.EnumSet;
import java.util.Set;

public final class MobProfile {
    public enum Category {
        PASSIVE("Passive"),
        NEUTRAL("Neutral"),
        HOSTILE("Hostile"),
        AQUATIC("Aquatic"),
        NETHER_END("Nether & End"),
        BOSS("Boss");

        public final String displayName;
        Category(String displayName) { this.displayName = displayName; }
    }

    public enum Respiration {
        AIR_BREATHER,
        PURE_AQUATIC,
        MARINE_MAMMAL,
        AMPHIBIOUS_MOIST,
        AMPHIBIOUS_FULL,
        CONSTRUCT_NO_BREATH;

        public boolean canBreatheUnderwater() {
            return this == PURE_AQUATIC || this == AMPHIBIOUS_MOIST || this == AMPHIBIOUS_FULL || this == CONSTRUCT_NO_BREATH;
        }
    }

    public enum Faction {
        NONE,
        UNDEAD,
        ARTHROPOD,
        ILLAGER,
        NETHER,
        ENDER,
        AQUATIC_HOSTILE,
        GOLEM,
        VILLAGER,
        CREEPER,
        SLIME,
        WARDEN,
        ANIMAL
    }

    public enum Trait {
        CAN_FLY,
        SLOW_FALL,
        WATER_BREATHING,
        FAST_SWIM,
        SWIM_SPEED_BOOST,
        AQUATIC_ONLY,
        FIRE_IMMUNE,
        WALK_ON_LAVA,
        SUNLIGHT_BURN,
        WATER_SENSITIVE,
        HOT_BIOME_MELT,
        COLD_SHIVER,
        SNOWBALL_WEAK,
        WALL_CLIMB,
        NO_WEB_SLOW,
        FREEZE_IMMUNE,
        POWDER_SNOW_WALK,
        BERRY_IMMUNE,
        NO_FALL_DAMAGE,
        REDUCED_FALL_DAMAGE,
        POISON_IMMUNE,
        WITHER_IMMUNE,
        MAGIC_RESISTANT,
        DARKNESS_IMMUNE,
        EFFECT_IMMUNE_BOSS,
        NIGHT_VISION,
        SNOW_TRAIL,
        BOUNCY,
        SCARE_CREEPERS,
        SCARE_SKELETONS,
        THORNS_GUARDIAN,
        THORNS_PUFFER,
        THORNS_FIRE,
        UPPERCUT_MELEE,
        POISON_MELEE,
        WITHER_MELEE,
        HUNGER_MELEE,
        SLOWNESS_MELEE,
        WEAKNESS_MELEE,
        FIRE_MELEE,
        VIBRATION_SENSE,
        CREAKING_RESILIENCE,
        UNDEAD_HEAL_INVERT,
        STEP_HIGH,
        HIGH_JUMP,
        NO_DROWN_CONSTRUCT,

        AUTO_WITCH_BREW,
        AUTO_PLAY_DEAD,
        AUTO_INK_ESCAPE,
        AUTO_CROUCH_SHELL,
        AUTO_VANISH_DANGER,
        PARROT_DANGER_ALERT,
        ALLAY_PASSIVE_REGEN,
        LAY_EGGS_PASSIVE,
        GRAZE_GRASS_PASSIVE,
        POLLINATE_PASSIVE,
        GOLD_LOVER,
        PACK_INSTINCT,
        NIGHT_HUNTER,
        STONE_SPEED,
        RAIN_HEAL,
        OVERWORLD_ZOMBIFY,
        CONDUIT_SUBMERGED,
        INFINITE_AMMO,
        CHARGED_WEAPON_SKILL,
        HAS_VARIANTS
    }

    public final Category category;
    public final Faction faction;
    public final Respiration respiration;
    public final EnumSet<Trait> traits;
    public final String primarySkillName;
    public final int primaryCooldownTicks;
    public final String secondarySkillName;
    public final int secondaryCooldownTicks;
    public final double fallbackHealth;
    public final double speedMultiplier;
    public final double bonusMeleeDamage;
    public final double bonusArmor;
    public final double knockbackResistance;
    public final double cameraDistance;
    public final double jumpBonus;
    public final double stepHeight;

    private MobProfile(Builder b) {
        this.category = b.category;
        this.faction = b.faction;
        this.respiration = b.respiration;
        this.traits = b.traits;
        this.primarySkillName = b.primarySkillName;
        this.primaryCooldownTicks = b.primaryCooldownTicks;
        this.secondarySkillName = b.secondarySkillName;
        this.secondaryCooldownTicks = b.secondaryCooldownTicks;
        this.fallbackHealth = b.fallbackHealth;
        this.speedMultiplier = b.speedMultiplier;
        this.bonusMeleeDamage = b.bonusMeleeDamage;
        this.bonusArmor = b.bonusArmor;
        this.knockbackResistance = b.knockbackResistance;
        this.cameraDistance = b.cameraDistance;
        this.jumpBonus = b.jumpBonus;
        this.stepHeight = b.stepHeight;
    }

    public boolean has(Trait trait) {
        return traits.contains(trait);
    }

    public static Builder builder(Category category, Faction faction) {
        return new Builder(category, faction);
    }

    public static final class Builder {
        private final Category category;
        private final Faction faction;
        private Respiration respiration = Respiration.AIR_BREATHER;
        private final EnumSet<Trait> traits = EnumSet.noneOf(Trait.class);
        private String primarySkillName = "Adaptive Pulse";
        private int primaryCooldownTicks = 60;
        private String secondarySkillName = "";
        private int secondaryCooldownTicks = 40;
        private double fallbackHealth = 20.0;
        private double speedMultiplier = 1.0;
        private double bonusMeleeDamage = 0.0;
        private double bonusArmor = 0.0;
        private double knockbackResistance = 0.0;
        private double cameraDistance = 4.0;
        private double jumpBonus = 0.0;
        private double stepHeight = 0.6;

        public Builder(Category category, Faction faction) {
            this.category = category;
            this.faction = faction;
        }

        public Builder resp(Respiration r) { this.respiration = r; return this; }

        public Builder traits(Trait... list) {
            for (Trait t : list) traits.add(t);
            return this;
        }

        public Builder traits(Set<Trait> list) {
            traits.addAll(list);
            return this;
        }

        public Builder primary(String name, int cooldownTicks) {
            this.primarySkillName = name;
            this.primaryCooldownTicks = cooldownTicks;
            return this;
        }

        public Builder secondary(String name, int cooldownTicks) {
            this.secondarySkillName = name;
            this.secondaryCooldownTicks = cooldownTicks;
            return this;
        }

        public Builder hp(double hp) { this.fallbackHealth = hp; return this; }
        public Builder speed(double mult) { this.speedMultiplier = mult; return this; }
        public Builder damage(double bonus) { this.bonusMeleeDamage = bonus; return this; }
        public Builder armor(double armor) { this.bonusArmor = armor; return this; }
        public Builder kbRes(double res) { this.knockbackResistance = res; return this; }
        public Builder cam(double dist) { this.cameraDistance = dist; return this; }
        public Builder jump(double bonus) { this.jumpBonus = bonus; return this; }
        public Builder step(double step) { this.stepHeight = step; return this; }

        public MobProfile build() {
            return new MobProfile(this);
        }
    }
}
