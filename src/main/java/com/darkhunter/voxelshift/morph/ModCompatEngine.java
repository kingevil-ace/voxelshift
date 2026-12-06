package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.io.Reader;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ModCompatEngine {
    public enum SkillArchetype {
        NATIVE_RANGED_PROXY("Modded Ranged Attack", 36),
        NATIVE_GUN_PROXY("Modded Gunfire", 18),
        GUN_BURST("Tactical Gunfire Burst", 16),
        SHOTGUN_BLAST("Scattergun Buckshot", 26),
        SNIPER_SHOT("Precision Sniper Round", 36),
        ROCKET_LAUNCHER("Explosive Rocket Shot", 52),
        TACTICAL_GRENADE_DASH("Combat Roll & Frag Toss", 55),
        BLADE_SLASH("Weapon Cleave Strike", 30),
        FIRE_BARRAGE("Inferno Barrage", 60),
        FROST_NOVA("Cryo Nova", 60),
        LIGHTNING_STRIKE("Storm Surge", 70),
        ENERGY_BEAM("Arcane Energy Beam", 60),
        ARCANE_SPELL("Mystic Hex Volley", 65),
        VENOM_BURST("Venomous Spit Burst", 50),
        CONTROLLED_BLAST("Volatile Detonation", 90),
        SEISMIC_SLAM("Colossus Slam", 65),
        WARP_BLINK("Dimensional Blink", 45),
        PREDATOR_CHARGE("Predator Dash Strike", 40),
        VITALITY_MEND("Vitality Mend", 100),
        SONIC_PULSE("Resonance Wave", 70),
        ADAPTIVE_SURGE("Adaptive Surge", 45);

        public final String defaultLabel;
        public final int defaultCooldown;

        SkillArchetype(String defaultLabel, int defaultCooldown) {
            this.defaultLabel = defaultLabel;
            this.defaultCooldown = defaultCooldown;
        }

        public boolean isBallisticGun() {
            return this == NATIVE_GUN_PROXY || this == GUN_BURST || this == SHOTGUN_BLAST
                    || this == SNIPER_SHOT || this == ROCKET_LAUNCHER;
        }
    }

    public record CompatEntry(
            MobProfile profile,
            SkillArchetype primaryArchetype,
            SkillArchetype secondaryArchetype,
            SkillArchetype gunFallbackArchetype,
            boolean supportsNativeRangedProxy,
            boolean firearmMob,
            boolean fullyIntrospected,
            String summary
    ) {}

    public static final class JsonOverride {
        public String primarySkill;
        public Integer primaryCooldown;
        public String secondarySkill;
        public Integer secondaryCooldown;
        public String primaryArchetype;
        public String secondaryArchetype;
        public Boolean canFly;
        public Boolean fireImmune;
        public Boolean aquatic;
        public Boolean wallClimb;
        public Double health;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path compatConfigPath() {
        return VoxelShiftPlatform.getConfigDir().resolve("voxelshift_compat.json");
    }

    private static final Map<Identifier, CompatEntry> CACHE = new ConcurrentHashMap<>();
    private static final Map<Identifier, ItemStack> OBSERVED_MAINHAND = new ConcurrentHashMap<>();
    private static final Map<Identifier, ItemStack> OBSERVED_OFFHAND = new ConcurrentHashMap<>();
    private static final Map<String, JsonOverride> JSON_OVERRIDES = new HashMap<>();
    private static boolean jsonLoaded = false;

    private static final String[] SNIPER_KEYWORDS = {
            "sniper", "marksman", "awp", "awm", "barrett", "svd", "dmr", "longrifle", "railgun", "kar98", "m24", "cheytac"
    };
    private static final String[] SHOTGUN_KEYWORDS = {
            "shotgun", "scatter", "spas", "pump", "blunderbuss", "double_barrel", "buckshot", "sawed", "mossberg", "remington", "aa12"
    };
    private static final String[] LAUNCHER_KEYWORDS = {
            "rocket", "rpg", "bazooka", "launcher", "grenade_launcher", "mortar", "howitzer", "missile", "cannon", "panzer", "javelin", "at4"
    };
    private static final String[] GUN_KEYWORDS = {
            "gun", "rifle", "pistol", "revolver", "smg", "carbine", "musket", "flintlock", "blaster", "plasma",
            "firearm", "bullet", "ammo", "magazine", "ak47", "ak_47", "ak74", "m4a1", "m16", "glock", "deagle",
            "uzi", "mp5", "p90", "scar", "minigun", "lmg", "machinegun", "turret", "handgun", "submachine",
            "soldier", "bandit", "raider", "commando", "trooper", "marine", "mercenary", "swat", "police",
            "officer", "terrorist", "cowboy", "outlaw", "gunner", "shooter", "infantry", "militia", "sniper",
            "hitman", "gangster", "mafia", "agent", "tacz", "pointblank", "cgm", "scguns", "techguns",
            "musketmod", "gunswithoutroses", "vic", "timeless", "projectileweapon", "rangedgun", "shootgoal"
    };
    private static final String[] MELEE_WEAPON_KEYWORDS = {
            "sword", "blade", "katana", "dagger", "knife", "axe", "halberd", "spear", "lance", "scythe", "hammer", "mace", "claymore", "greatsword"
    };

    public static void loadOptionalOverrides() {
        if (jsonLoaded) return;
        jsonLoaded = true;
        if (!Files.exists(compatConfigPath())) return;
        try (Reader reader = Files.newBufferedReader(compatConfigPath())) {
            Type mapType = new TypeToken<Map<String, JsonOverride>>() {}.getType();
            Map<String, JsonOverride> parsed = GSON.fromJson(reader, mapType);
            if (parsed != null) {
                JSON_OVERRIDES.putAll(parsed);
                VoxelShiftMod.LOGGER.info("VoxelShift loaded {} custom mod-compat overrides from voxelshift_compat.json", parsed.size());
            }
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.warn("VoxelShift could not parse voxelshift_compat.json: {}", t.getMessage());
        }
    }

    public static boolean isModdedEntity(EntityType<?> type) {
        if (type == null) return false;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id != null && !"minecraft".equals(id.getNamespace());
    }

    public static boolean isModdedBlock(net.minecraft.world.level.block.Block block) {
        if (block == null) return false;
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        return id != null && !"minecraft".equals(id.getNamespace());
    }

    public static void recordObservedMobEquipment(LivingEntity target) {
        if (target == null || !isModdedEntity(target.getType())) return;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        if (id == null) return;
        boolean updated = false;
        ItemStack main = target.getItemBySlot(EquipmentSlot.MAINHAND);
        if (main != null && !main.isEmpty()) {
            ItemStack prev = OBSERVED_MAINHAND.get(id);
            if (prev == null || !ItemStack.isSameItem(prev, main)) {
                OBSERVED_MAINHAND.put(id, main.copyWithCount(1));
                updated = true;
            }
        }
        ItemStack off = target.getItemBySlot(EquipmentSlot.OFFHAND);
        if (off != null && !off.isEmpty()) {
            ItemStack prevOff = OBSERVED_OFFHAND.get(id);
            if (prevOff == null || !ItemStack.isSameItem(prevOff, off)) {
                OBSERVED_OFFHAND.put(id, off.copyWithCount(1));
                updated = true;
            }
        }
        if (updated) {

            CACHE.remove(id);
            getOrSynthesize(target.getType(), target.level());
        }
    }

    public static ItemStack getDefaultWeaponFor(EntityType<?> type, Level level) {
        if (type == null || !isModdedEntity(type)) return ItemStack.EMPTY;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null) return ItemStack.EMPTY;
        ItemStack cached = OBSERVED_MAINHAND.get(id);
        if (cached != null && !cached.isEmpty()) return cached.copy();
        if (level != null && !CACHE.containsKey(id)) {
            getOrSynthesize(type, level);
            cached = OBSERVED_MAINHAND.get(id);
            if (cached != null && !cached.isEmpty()) return cached.copy();
        }
        return ItemStack.EMPTY;
    }

    public static boolean isFirearmModdedMob(EntityType<?> type, Level level) {
        if (type == null || !isModdedEntity(type)) return false;
        CompatEntry entry = getOrSynthesize(type, level);
        return entry != null && entry.firearmMob();
    }

    public static CompatEntry getOrSynthesize(EntityType<?> type, Level level) {
        loadOptionalOverrides();
        if (type == null) {
            return new CompatEntry(
                    MobProfile.builder(MobProfile.Category.PASSIVE, MobProfile.Faction.NONE).build(),
                    SkillArchetype.ADAPTIVE_SURGE, null, SkillArchetype.GUN_BURST, false, false, false, "fallback"
            );
        }
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        CompatEntry existing = CACHE.get(id);
        if (existing != null && (existing.fullyIntrospected() || level == null)) {
            return existing;
        }
        CompatEntry built = introspectEntityType(type, id, level);
        CACHE.put(id, built);
        return built;
    }

    public static void primeIfModded(EntityType<?> type, Level level) {
        if (type != null && level != null && isModdedEntity(type)) {
            getOrSynthesize(type, level);
        }
    }

    public static SkillArchetype classifyGunArchetype(String signals) {
        if (signals == null || signals.isEmpty()) return null;
        String s = signals.toLowerCase(Locale.ROOT);
        if (containsAny(s, LAUNCHER_KEYWORDS)) return SkillArchetype.ROCKET_LAUNCHER;
        if (containsAny(s, SNIPER_KEYWORDS)) return SkillArchetype.SNIPER_SHOT;
        if (containsAny(s, SHOTGUN_KEYWORDS)) return SkillArchetype.SHOTGUN_BLAST;
        if (containsAny(s, GUN_KEYWORDS)) return SkillArchetype.GUN_BURST;
        return null;
    }

    public static CompatEntry introspectEntityType(EntityType<?> type, Identifier id, Level level) {
        double hp = MobProfileRegistry.resolveMaxHealth(type);
        double attrSpeed = MobProfileRegistry.resolveAttribute(type, Attributes.MOVEMENT_SPEED, 0.25);
        double attrDmg = MobProfileRegistry.resolveAttribute(type, Attributes.ATTACK_DAMAGE, 0.0);
        double attrArmor = MobProfileRegistry.resolveAttribute(type, Attributes.ARMOR, 0.0);
        double attrKb = MobProfileRegistry.resolveAttribute(type, Attributes.KNOCKBACK_RESISTANCE, 0.0);
        double attrStep = MobProfileRegistry.resolveAttribute(type, Attributes.STEP_HEIGHT, 0.6);
        double flySpeed = MobProfileRegistry.resolveAttribute(type, Attributes.FLYING_SPEED, -1.0);

        MobProfile.Category cat = switch (type.getCategory()) {
            case MONSTER -> hp >= 80.0 ? MobProfile.Category.BOSS : MobProfile.Category.HOSTILE;
            case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> MobProfile.Category.AQUATIC;
            default -> hp >= 100.0 ? MobProfile.Category.BOSS : MobProfile.Category.PASSIVE;
        };

        MobProfile.Faction faction = MobProfile.Faction.NONE;
        MobProfile.Respiration resp = (cat == MobProfile.Category.AQUATIC)
                ? MobProfile.Respiration.AMPHIBIOUS_FULL
                : MobProfile.Respiration.AIR_BREATHER;
        EnumSet<MobProfile.Trait> traits = EnumSet.noneOf(MobProfile.Trait.class);

        if (type.fireImmune()) traits.add(MobProfile.Trait.FIRE_IMMUNE);
        if (cat == MobProfile.Category.AQUATIC) {
            traits.add(MobProfile.Trait.WATER_BREATHING);
            traits.add(MobProfile.Trait.FAST_SWIM);
        }
        if (flySpeed > 0.0) {
            traits.add(MobProfile.Trait.CAN_FLY);
            traits.add(MobProfile.Trait.NO_FALL_DAMAGE);
        }
        var holder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type);
        if (holder.is(EntityTypeTags.UNDEAD)) {
            faction = MobProfile.Faction.UNDEAD;
            traits.add(MobProfile.Trait.UNDEAD_HEAL_INVERT);
            traits.add(MobProfile.Trait.POISON_IMMUNE);
        } else if (holder.is(EntityTypeTags.ARTHROPOD)) {
            faction = MobProfile.Faction.ARTHROPOD;
        }

        boolean nativeRanged = false;
        boolean hasCustomShootMethod = false;
        boolean introspected = false;
        boolean holdsProjectileWeapon = false;
        boolean holdsMeleeWeapon = false;
        String weaponLabel = "";

        StringBuilder signals = new StringBuilder();
        if (id != null) {
            signals.append(id.getNamespace().toLowerCase(Locale.ROOT)).append(' ');
            signals.append(id.getPath().toLowerCase(Locale.ROOT)).append(' ');
        }

        ItemStack observedMain = id != null ? OBSERVED_MAINHAND.get(id) : null;
        ItemStack observedOff = id != null ? OBSERVED_OFFHAND.get(id) : null;

        if (level != null) {
            try {
                Entity sample = type.create(level, EntitySpawnReason.COMMAND);
                if (sample != null) {
                    introspected = true;

                    Class<?> cls = sample.getClass();
                    while (cls != null && cls != Entity.class && cls != Object.class) {
                        signals.append(cls.getSimpleName().toLowerCase(Locale.ROOT)).append(' ');
                        for (Class<?> iface : cls.getInterfaces()) {
                            String iname = iface.getSimpleName().toLowerCase(Locale.ROOT);
                            signals.append(iname).append(' ');
                            if (iname.contains("flying")) {
                                traits.add(MobProfile.Trait.CAN_FLY);
                                traits.add(MobProfile.Trait.NO_FALL_DAMAGE);
                            }
                            if (iname.contains("gun") || iname.contains("shooter") || iname.contains("firearm")) {
                                signals.append("gun ");
                            }
                        }
                        cls = cls.getSuperclass();
                    }
                    if (findCustomShootMethod(sample.getClass()) != null) {
                        hasCustomShootMethod = true;
                        signals.append("shoot ");
                    }
                    if (sample.fireImmune()) traits.add(MobProfile.Trait.FIRE_IMMUNE);
                    if (sample instanceof RangedAttackMob) {
                        nativeRanged = true;
                        signals.append("ranged ");
                    }
                    if (sample instanceof SpellcasterIllager) {
                        signals.append("spell magic ");
                    }
                    if (sample instanceof AbstractFish) {
                        resp = MobProfile.Respiration.PURE_AQUATIC;
                        traits.add(MobProfile.Trait.WATER_BREATHING);
                        traits.add(MobProfile.Trait.FAST_SWIM);
                        traits.add(MobProfile.Trait.AQUATIC_ONLY);
                    } else if (sample instanceof WaterAnimal) {
                        resp = MobProfile.Respiration.AMPHIBIOUS_FULL;
                        traits.add(MobProfile.Trait.WATER_BREATHING);
                        traits.add(MobProfile.Trait.FAST_SWIM);
                    }
                    if (sample instanceof LivingEntity le) {
                        if (le.canBreatheUnderwater()) {
                            traits.add(MobProfile.Trait.WATER_BREATHING);
                            if (resp == MobProfile.Respiration.AIR_BREATHER) resp = MobProfile.Respiration.AMPHIBIOUS_FULL;
                        }
                        if (le.isInvertedHealAndHarm()) {
                            traits.add(MobProfile.Trait.UNDEAD_HEAL_INVERT);
                            traits.add(MobProfile.Trait.POISON_IMMUNE);
                            faction = MobProfile.Faction.UNDEAD;
                        }
                    }
                    if (sample instanceof Mob mob) {

                        if (level instanceof ServerLevel sl && mob.getMainHandItem().isEmpty() && isModdedEntity(type)) {
                            try {
                                mob.setPos(0, 64, 0);
                                mob.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.ZERO), EntitySpawnReason.COMMAND, null);
                            } catch (Throwable ignored) {
                            }
                        }
                        ItemStack sMain = mob.getMainHandItem();
                        if (sMain != null && !sMain.isEmpty() && id != null && isModdedEntity(type)) {
                            OBSERVED_MAINHAND.putIfAbsent(id, sMain.copyWithCount(1));
                            if (observedMain == null || observedMain.isEmpty()) observedMain = sMain;
                        }
                        ItemStack sOff = mob.getOffhandItem();
                        if (sOff != null && !sOff.isEmpty() && id != null && isModdedEntity(type)) {
                            OBSERVED_OFFHAND.putIfAbsent(id, sOff.copyWithCount(1));
                            if (observedOff == null || observedOff.isEmpty()) observedOff = sOff;
                        }

                        String mcName = mob.getMoveControl().getClass().getSimpleName().toLowerCase(Locale.ROOT);
                        String navName = mob.getNavigation().getClass().getSimpleName().toLowerCase(Locale.ROOT);
                        signals.append(mcName).append(' ').append(navName).append(' ');
                        if (mcName.contains("fly") || mcName.contains("hover") || navName.contains("fly")) {
                            traits.add(MobProfile.Trait.CAN_FLY);
                            traits.add(MobProfile.Trait.NO_FALL_DAMAGE);
                        }
                        if (navName.contains("water") || navName.contains("swim")) {
                            traits.add(MobProfile.Trait.WATER_BREATHING);
                            traits.add(MobProfile.Trait.FAST_SWIM);
                        }
                        if (navName.contains("wall") || navName.contains("climb")) {
                            traits.add(MobProfile.Trait.WALL_CLIMB);
                        }
                        java.lang.reflect.Field gsField = Mob.class.getDeclaredField("goalSelector");
                        gsField.setAccessible(true);
                        net.minecraft.world.entity.ai.goal.GoalSelector gs = (net.minecraft.world.entity.ai.goal.GoalSelector) gsField.get(mob);
                        if (gs != null) {
                        for (WrappedGoal wg : gs.getAvailableGoals()) {
                            if (wg != null && wg.getGoal() != null) {
                                String gName = wg.getGoal().getClass().getSimpleName().toLowerCase(Locale.ROOT);
                                signals.append(gName).append(' ');
                                if (containsAny(gName, "gun", "firearm", "rifle", "pistol", "shotgun", "sniper", "bullet", "shootgoal", "shootgun")) {
                                    signals.append("gun ");
                                }
                            }
                        }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        for (ItemStack weapon : new ItemStack[]{observedMain, observedOff}) {
            if (weapon == null || weapon.isEmpty()) continue;
            Item item = weapon.getItem();
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId != null) {
                signals.append(itemId.getNamespace().toLowerCase(Locale.ROOT)).append(' ');
                signals.append(itemId.getPath().toLowerCase(Locale.ROOT)).append(' ');
            }
            Class<?> ic = item.getClass();
            while (ic != null && ic != Item.class && ic != Object.class) {
                signals.append(ic.getSimpleName().toLowerCase(Locale.ROOT)).append(' ');
                ic = ic.getSuperclass();
            }
            if (item instanceof ProjectileWeaponItem || item instanceof BowItem || item instanceof CrossbowItem) {
                holdsProjectileWeapon = true;
                signals.append("projectileweapon ");
            }
            if (weaponLabel.isEmpty()) {
                weaponLabel = weapon.getHoverName().getString();
            }
        }

        String sig = signals.toString();
        if (containsAny(sig, "spider", "climb", "wallclimb")) {
            traits.add(MobProfile.Trait.WALL_CLIMB);
            traits.add(MobProfile.Trait.NO_WEB_SLOW);
        }
        if (containsAny(sig, "frost", "ice", "snow", "cryo", "glacier", "blizzard")) {
            traits.add(MobProfile.Trait.FREEZE_IMMUNE);
        }
        if (containsAny(sig, "venom", "poison", "toxic", "acid")) {
            traits.add(MobProfile.Trait.POISON_IMMUNE);
            traits.add(MobProfile.Trait.POISON_MELEE);
        }
        if (containsAny(sig, "wither", "decay", "necrot")) {
            traits.add(MobProfile.Trait.WITHER_IMMUNE);
            traits.add(MobProfile.Trait.WITHER_MELEE);
        }
        if (containsAny(sig, "dragon", "wyvern", "griffin", "phoenix", "bird", "angel", "moth", "wasp", "fairy")) {
            traits.add(MobProfile.Trait.CAN_FLY);
            traits.add(MobProfile.Trait.NO_FALL_DAMAGE);
        }
        if (containsAny(sig, MELEE_WEAPON_KEYWORDS)) {
            holdsMeleeWeapon = true;
        }

        SkillArchetype detectedGun = classifyGunArchetype(sig);
        boolean isFirearm = detectedGun != null || holdsProjectileWeapon;
        SkillArchetype gunFallback = detectedGun != null ? detectedGun : SkillArchetype.GUN_BURST;

        SkillArchetype primary;
        if (isFirearm) {

            primary = (nativeRanged || hasCustomShootMethod) ? SkillArchetype.NATIVE_GUN_PROXY : gunFallback;
        } else if (nativeRanged) {
            primary = SkillArchetype.NATIVE_RANGED_PROXY;
        } else if (containsAny(sig, "fireball", "flame", "pyro", "inferno", "lava", "magma", "dragon", "phoenix")) {
            primary = SkillArchetype.FIRE_BARRAGE;
        } else if (containsAny(sig, "frost", "ice", "snow", "cryo", "blizzard", "freeze")) {
            primary = SkillArchetype.FROST_NOVA;
        } else if (containsAny(sig, "lightning", "thunder", "storm", "volt", "shock", "electric")) {
            primary = SkillArchetype.LIGHTNING_STRIKE;
        } else if (containsAny(sig, "beam", "laser", "ray", "guardian")) {
            primary = SkillArchetype.ENERGY_BEAM;
        } else if (containsAny(sig, "sonic", "warden", "scream", "shriek", "sculk")) {
            primary = SkillArchetype.SONIC_PULSE;
        } else if (containsAny(sig, "spell", "magic", "cast", "wizard", "mage", "witch", "necromancer", "curse")) {
            primary = SkillArchetype.ARCANE_SPELL;
        } else if (containsAny(sig, "poison", "venom", "acid", "spit", "toxic")) {
            primary = SkillArchetype.VENOM_BURST;
        } else if (containsAny(sig, "explode", "swell", "bomb", "creeper", "detonate")) {
            primary = SkillArchetype.CONTROLLED_BLAST;
        } else if (holdsMeleeWeapon) {
            primary = SkillArchetype.BLADE_SLASH;
        } else if (hp >= 60.0 || attrDmg >= 9.0 || containsAny(sig, "golem", "giant", "titan", "boss", "ravager", "slam", "stomp")) {
            primary = SkillArchetype.SEISMIC_SLAM;
        } else if (containsAny(sig, "leap", "pounce", "dash", "charge", "lunge", "ram", "wolf", "tiger", "raptor")) {
            primary = SkillArchetype.PREDATOR_CHARGE;
        } else {
            primary = SkillArchetype.ADAPTIVE_SURGE;
        }

        SkillArchetype secondary = null;
        if (isFirearm) {
            secondary = SkillArchetype.TACTICAL_GRENADE_DASH;
        } else if (containsAny(sig, "teleport", "blink", "warp", "ender", "phase", "shadow")) {
            secondary = SkillArchetype.WARP_BLINK;
        } else if (containsAny(sig, "heal", "regen", "cleric", "fairy", "spirit", "holy", "allay")) {
            secondary = SkillArchetype.VITALITY_MEND;
        } else if (primary != SkillArchetype.PREDATOR_CHARGE && (cat == MobProfile.Category.HOSTILE || cat == MobProfile.Category.BOSS)) {
            secondary = hp >= 60.0 ? SkillArchetype.SEISMIC_SLAM : SkillArchetype.PREDATOR_CHARGE;
        } else if (primary == SkillArchetype.PREDATOR_CHARGE && hp >= 40.0) {
            secondary = SkillArchetype.SEISMIC_SLAM;
        }

        String pName;
        if (primary == SkillArchetype.NATIVE_GUN_PROXY) {
            pName = !weaponLabel.isEmpty() ? ("Fire " + weaponLabel) : gunFallback.defaultLabel;
        } else if (primary == SkillArchetype.NATIVE_RANGED_PROXY) {
            pName = "Native " + type.getDescription().getString() + " Shot";
        } else if (primary.isBallisticGun() && !weaponLabel.isEmpty()) {
            pName = "Fire " + weaponLabel;
        } else {
            pName = primary.defaultLabel;
        }
        int pCd = (primary == SkillArchetype.NATIVE_GUN_PROXY) ? gunFallback.defaultCooldown : primary.defaultCooldown;
        String sName = secondary != null ? secondary.defaultLabel : "";
        int sCd = secondary != null ? secondary.defaultCooldown : 60;

        JsonOverride ov = id != null ? JSON_OVERRIDES.get(id.toString()) : null;
        if (ov != null) {
            if (ov.primarySkill != null && !ov.primarySkill.isBlank()) pName = ov.primarySkill;
            if (ov.primaryCooldown != null && ov.primaryCooldown > 0) pCd = ov.primaryCooldown;
            if (ov.secondarySkill != null) sName = ov.secondarySkill;
            if (ov.secondaryCooldown != null && ov.secondaryCooldown > 0) sCd = ov.secondaryCooldown;
            if (ov.primaryArchetype != null) {
                try { primary = SkillArchetype.valueOf(ov.primaryArchetype.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ignored) {}
            }
            if (ov.secondaryArchetype != null) {
                try { secondary = SkillArchetype.valueOf(ov.secondaryArchetype.toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException ignored) {}
            }
            if (Boolean.TRUE.equals(ov.canFly)) { traits.add(MobProfile.Trait.CAN_FLY); traits.add(MobProfile.Trait.NO_FALL_DAMAGE); }
            if (Boolean.TRUE.equals(ov.fireImmune)) traits.add(MobProfile.Trait.FIRE_IMMUNE);
            if (Boolean.TRUE.equals(ov.aquatic)) { traits.add(MobProfile.Trait.WATER_BREATHING); traits.add(MobProfile.Trait.FAST_SWIM); }
            if (Boolean.TRUE.equals(ov.wallClimb)) traits.add(MobProfile.Trait.WALL_CLIMB);
            if (ov.health != null && ov.health >= 1.0) hp = ov.health;
        }

        double speedMult = Math.max(0.70, Math.min(1.45, attrSpeed / 0.25));
        MobProfile.Builder b = MobProfile.builder(cat, faction)
                .resp(resp)
                .traits(traits)
                .primary(pName, pCd)
                .hp(hp)
                .speed(speedMult)
                .damage(Math.max(0.0, attrDmg - 1.0))
                .armor(attrArmor)
                .kbRes(attrKb)
                .step(Math.max(0.6, attrStep));
        if (!sName.isEmpty()) {
            b.secondary(sName, sCd);
        }
        float bbH = type.getDimensions().height();
        if (bbH > 2.4F) {
            b.cam(Math.min(12.0, 4.0 + bbH * 0.9));
        }

        String summary = id + " [hp=" + Math.round(hp) + ", firearm=" + isFirearm
                + ", rangedProxy=" + nativeRanged + ", Z=" + primary.name()
                + (secondary != null ? ", X=" + secondary.name() : "") + "]";
        return new CompatEntry(b.build(), primary, secondary, gunFallback, nativeRanged || hasCustomShootMethod, isFirearm, introspected, summary);
    }

    public static boolean executeModdedSkill(ServerPlayer player, EntityType<?> type, boolean secondary) {
        if (player == null || type == null) return false;
        ServerLevel level = player.level();
        CompatEntry entry = getOrSynthesize(type, level);
        SkillArchetype arch = secondary ? entry.secondaryArchetype() : entry.primaryArchetype();
        if (arch == null) return false;

        if ((arch == SkillArchetype.NATIVE_RANGED_PROXY || arch == SkillArchetype.NATIVE_GUN_PROXY)
                && entry.supportsNativeRangedProxy()) {
            if (tryInvokeNativeRangedProxy(player, level, type)) {
                return true;
            }

            arch = (arch == SkillArchetype.NATIVE_GUN_PROXY || entry.firearmMob())
                    ? entry.gunFallbackArchetype()
                    : SkillArchetype.ARCANE_SPELL;
        }

        executeArchetype(player, level, arch);
        return true;
    }

    public static boolean tryInvokeNativeRangedProxy(ServerPlayer player, ServerLevel level, EntityType<?> type) {
        Entity rawProxy = null;
        ArmorStand tempTarget = null;
        try {
            rawProxy = type.create(level, EntitySpawnReason.COMMAND);
            if (!(rawProxy instanceof LivingEntity proxyLiving)) {
                return false;
            }

            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();

            proxyLiving.setPos(player.getX() + look.x * 0.85, player.getY(), player.getZ() + look.z * 0.85);
            proxyLiving.setYRot(player.getYRot());
            proxyLiving.yHeadRot = player.getYRot();
            proxyLiving.yBodyRot = player.getYRot();
            proxyLiving.setXRot(player.getXRot());
            proxyLiving.setInvisible(true);

            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            ItemStack mainWep = id != null ? OBSERVED_MAINHAND.get(id) : null;
            ItemStack offWep = id != null ? OBSERVED_OFFHAND.get(id) : null;
            if ((mainWep == null || mainWep.isEmpty()) && proxyLiving.getMainHandItem().isEmpty() && proxyLiving instanceof Mob pm) {
                try {
                    pm.finalizeSpawn(level, level.getCurrentDifficultyAt(player.blockPosition()), EntitySpawnReason.COMMAND, null);
                } catch (Throwable ignored) {
                }
            }
            if (mainWep != null && !mainWep.isEmpty()) {
                proxyLiving.setItemSlot(EquipmentSlot.MAINHAND, mainWep.copy());
            } else if (!player.getMainHandItem().isEmpty() && proxyLiving.getMainHandItem().isEmpty()) {
                proxyLiving.setItemSlot(EquipmentSlot.MAINHAND, player.getMainHandItem().copy());
            }
            if (offWep != null && !offWep.isEmpty()) {
                proxyLiving.setItemSlot(EquipmentSlot.OFFHAND, offWep.copy());
            }

            LivingEntity target = MobSkillExecutor.findSmartAimTarget(player, level, 40.0);
            if (target == null) {
                tempTarget = new ArmorStand(EntityType.ARMOR_STAND, level);
                Vec3 aimPos = eye.add(look.scale(20.0));
                tempTarget.setPos(aimPos.x, aimPos.y - 0.9, aimPos.z);
                tempTarget.setInvisible(true);
                target = tempTarget;
            }
            if (proxyLiving instanceof Mob pm) {
                pm.setTarget(target);
                pm.setAggressive(true);
            }

            float targetHpBefore = target.getHealth();
            int targetHurtBefore = target.hurtTime;

            AABB scanBox = player.getBoundingBox().inflate(12.0);
            Set<Integer> existingIds = new HashSet<>();
            for (Entity e : level.getEntities(player, scanBox)) {
                existingIds.add(e.getId());
            }

            boolean invoked = false;
            if (proxyLiving instanceof RangedAttackMob rangedMob) {
                rangedMob.performRangedAttack(target, 1.0F);
                invoked = true;
            } else {
                Method customShoot = findCustomShootMethod(proxyLiving.getClass());
                if (customShoot != null) {
                    invoked = invokeCustomShoot(customShoot, proxyLiving, target);
                }
            }
            if (!invoked) return false;

            int captured = 0;
            for (Entity e : level.getEntities(player, scanBox)) {
                if (existingIds.contains(e.getId()) || e == proxyLiving || e == tempTarget) continue;
                if (e instanceof Projectile proj) {
                    proj.setOwner(player);
                    captured++;
                } else if (e instanceof Mob summoned) {
                    summoned.addTag(CompanionManager.TAG_COMPANION);
                    summoned.addTag(CompanionManager.TAG_OWNER_PREFIX + player.getUUID());
                    captured++;
                } else if (!(e instanceof LivingEntity)) {

                    captured++;
                }
            }

            boolean hitscanHit = target != tempTarget
                    && (target.getHealth() < targetHpBefore - 0.01F || target.hurtTime > targetHurtBefore);
            return captured > 0 || hitscanHit;
        } catch (Throwable t) {
            VoxelShiftMod.LOGGER.debug("ModCompat native ranged proxy fallback for {}: {}", type, t.toString());
            return false;
        } finally {
            if (rawProxy != null && !rawProxy.isRemoved()) rawProxy.discard();
            if (tempTarget != null && !tempTarget.isRemoved()) tempTarget.discard();
        }
    }

    private static Method findCustomShootMethod(Class<?> clazz) {
        if (clazz == null) return null;
        try {
            for (Method m : clazz.getMethods()) {
                String n = m.getName().toLowerCase(Locale.ROOT);
                if (!n.equals("shoot") && !n.equals("fire") && !n.equals("firegun") && !n.equals("shootgun")
                        && !n.equals("fireweapon") && !n.equals("performgunattack") && !n.equals("attackranged")
                        && !n.equals("shootat")) {
                    continue;
                }
                Class<?>[] p = m.getParameterTypes();
                if (p.length == 0
                        || (p.length == 1 && LivingEntity.class.isAssignableFrom(p[0]))
                        || (p.length == 2 && LivingEntity.class.isAssignableFrom(p[0])
                        && (p[1] == float.class || p[1] == double.class))) {
                    return m;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean invokeCustomShoot(Method m, LivingEntity proxy, LivingEntity target) {
        try {
            Class<?>[] p = m.getParameterTypes();
            if (p.length == 0) {
                m.invoke(proxy);
                return true;
            } else if (p.length == 1) {
                m.invoke(proxy, target);
                return true;
            } else if (p.length == 2) {
                if (p[1] == double.class) m.invoke(proxy, target, 1.0D);
                else m.invoke(proxy, target, 1.0F);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static void tryApplyModdedMeleeEffect(ServerPlayer player, LivingEntity victim, EntityType<?> type) {
        if (player == null || victim == null || type == null || !isModdedEntity(type)) return;
        CompatEntry entry = getOrSynthesize(type, player.level());
        MobProfile p = entry.profile();
        if (p.has(MobProfile.Trait.FIRE_IMMUNE) && entry.primaryArchetype() == SkillArchetype.FIRE_BARRAGE) {
            victim.igniteForSeconds(4.0F);
        }
        if (p.has(MobProfile.Trait.FREEZE_IMMUNE) && entry.primaryArchetype() == SkillArchetype.FROST_NOVA) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
        }
    }

    public static void executeArchetype(ServerPlayer player, ServerLevel level, SkillArchetype arch) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        MorphData cur = MorphManager.get(player.getUUID(), false);
        float dm = MobSkillExecutor.scaleDamageMult(cur);
        float rm = MobSkillExecutor.scaleRangeMult(cur);
        float lm = MobSkillExecutor.scaleLeapMult(cur);
        float sp = MobSkillExecutor.scalePitch(cur);

        switch (arch) {
            case GUN_BURST, NATIVE_GUN_PROXY -> {

                LivingEntity smart = MobSkillExecutor.findSmartAimTarget(player, level, 40.0 * rm);
                Vec3 aimDir = smart != null
                        ? smart.getEyePosition().subtract(eye).normalize()
                        : look;
                Vec3 muzzle = eye.add(aimDir.scale(0.85));
                level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.08, 0.08, 0.08, 0.04);
                level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 8, 0.12, 0.12, 0.12, 0.03);

                for (int shot = 0; shot < 3; shot++) {
                    double spread = shot == 0 ? 0.0 : 0.025;
                    Vec3 dir = applySpread(aimDir, level, spread);
                    fireBallisticRay(player, level, eye, dir, 40.0 * rm, 5.2F * dm, 0.28, false);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1.0F, 1.65F * sp);
                level.playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.65F, 1.85F * sp);
            }
            case SHOTGUN_BLAST -> {

                Vec3 muzzle = eye.add(look.scale(0.85));
                level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 12, 0.15, 0.15, 0.15, 0.06);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, 6, 0.14, 0.14, 0.14, 0.04);
                for (int pellet = 0; pellet < 7; pellet++) {
                    Vec3 dir = applySpread(look, level, pellet == 0 ? 0.015 : 0.115);
                    fireBallisticRay(player, level, eye, dir, 18.0 * rm, 3.0F * dm, 0.42, false);
                }

                player.setDeltaMovement(player.getDeltaMovement().add(look.scale(-0.28)));
                player.hurtMarked = true;
                level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.15F, 0.85F * sp);
                level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.35F, 1.55F * sp);
            }
            case SNIPER_SHOT -> {

                LivingEntity smart = MobSkillExecutor.findSmartAimTarget(player, level, 64.0 * rm);
                Vec3 aimDir = smart != null
                        ? smart.getEyePosition().subtract(eye).normalize()
                        : look;
                Vec3 muzzle = eye.add(aimDir.scale(0.95));
                level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 8, 0.06, 0.06, 0.06, 0.03);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 8, 0.08, 0.08, 0.08, 0.08);
                fireBallisticRay(player, level, eye, aimDir, 64.0 * rm, 16.0F * dm, 0.65, true);
                player.setDeltaMovement(player.getDeltaMovement().add(aimDir.scale(-0.22)));
                player.hurtMarked = true;
                level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.25F, 1.45F * sp);
                level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.45F, 1.85F * sp);
            }
            case ROCKET_LAUNCHER -> {

                Vec3 end = raycastImpact(player, level, eye, look, 48.0 * rm);
                Vec3 delta = end.subtract(eye);
                int steps = Mth.clamp((int) (delta.length() * 2.0), 8, 96);
                for (int i = 1; i <= steps; i++) {
                    Vec3 p = eye.add(delta.scale(i / (double) steps));
                    level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.01);
                    if (i % 2 == 0) level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
                }
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, end.x, end.y, end.z, 1, 0, 0, 0, 0);
                double blastR = 4.5 * rm;
                AABB box = new AABB(end.x - blastR, end.y - blastR, end.z - blastR, end.x + blastR, end.y + blastR, end.z + blastR);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                    double dist = Math.max(0.5, e.position().distanceTo(end));
                    float falloff = (float) Mth.clamp(1.0 - (dist / (blastR + 1.5)), 0.35, 1.0);
                    e.hurtServer(level, level.damageSources().explosion(player, player), 16.0F * dm * falloff);
                    e.igniteForSeconds(3.0F);
                    Vec3 push = e.position().subtract(end).normalize();
                    e.setDeltaMovement(push.x * 1.15 * lm, 0.55 * lm, push.z * 1.15 * lm);
                    e.hurtMarked = true;
                }
                level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.1F, 0.75F * sp);
                level.playSound(null, BlockPos.containing(end), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.3F, 0.95F * sp);
            }
            case TACTICAL_GRENADE_DASH -> {

                Vec3 backOrSide = new Vec3(-look.x, 0, -look.z);
                if (backOrSide.lengthSqr() > 1e-4) {
                    backOrSide = backOrSide.normalize();
                    player.setDeltaMovement(backOrSide.x * 0.75 * lm, 0.32 * lm, backOrSide.z * 0.75 * lm);
                    player.hurtMarked = true;
                }
                Vec3 land = raycastImpact(player, level, eye, look, 14.0 * rm);
                level.sendParticles(ParticleTypes.EXPLOSION, land.x, land.y + 0.3, land.z, 3, 0.6, 0.4, 0.6, 0.05);
                level.sendParticles(ParticleTypes.SMOKE, land.x, land.y + 0.4, land.z, 26, 1.1, 0.6, 1.1, 0.08);
                double rad = 4.2 * rm;
                AABB box = new AABB(land.x - rad, land.y - rad, land.z - rad, land.x + rad, land.y + rad, land.z + rad);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                    e.hurtServer(level, level.damageSources().explosion(player, player), 9.0F * dm);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
                }
                level.playSound(null, BlockPos.containing(land), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.95F, 1.25F * sp);
            }
            case BLADE_SLASH -> {
                Vec3 center = eye.add(look.scale(2.4 * rm));
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 3, 0.5 * rm, 0.25, 0.5 * rm, 0.0);
                AABB box = new AABB(center.x - 2.6 * rm, center.y - 1.5, center.z - 2.6 * rm,
                        center.x + 2.6 * rm, center.y + 1.5, center.z + 2.6 * rm);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, en -> en != player && en.isAlive())) {
                    e.hurtServer(level, level.damageSources().playerAttack(player), 9.5F * dm);
                    e.setDeltaMovement(look.x * 0.85 * lm, 0.32 * lm, look.z * 0.85 * lm);
                    e.hurtMarked = true;
                }
                level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.05F * sp);
            }
            case FIRE_BARRAGE -> {
                int half = cur.morphScale() >= 2.0F ? 2 : 1;
                for (int i = -half; i <= half; i++) {
                    Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(i * 0.12);
                    Vec3 dir = look.add(side).normalize();
                    SmallFireball fb = new SmallFireball(level, player, dir.scale(1.25));
                    fb.setPos(eye.add(dir.scale(0.8 * rm)));
                    level.addFreshEntity(fb);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9F, sp);
            }
            case FROST_NOVA -> {
                blastArea(player, level, 5.5 * rm, 6.0F * dm, 1.1 * lm, 0.35 * lm, ParticleTypes.SNOWFLAKE, new MobEffectInstance(MobEffects.SLOWNESS, 120, 2));
                level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 1.35F * sp);
            }
            case LIGHTNING_STRIKE -> {
                LivingEntity target = MobSkillExecutor.findSmartAimTarget(player, level, 24.0 * rm);
                if (target != null) {
                    target.hurtServer(level, level.damageSources().lightningBolt(), 9.0F * dm);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + 1.0, target.getZ(), (int) (24 * rm), 0.4 * rm, 0.8 * rm, 0.4 * rm, 0.15);
                } else {
                    blastArea(player, level, 6.0 * rm, 7.0F * dm, 1.2 * lm, 0.4 * lm, ParticleTypes.ELECTRIC_SPARK, null);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.75F, 1.4F * sp);
            }
            case ENERGY_BEAM, SONIC_PULSE -> {
                ParticleOptions pt = arch == SkillArchetype.SONIC_PULSE ? ParticleTypes.SONIC_BOOM : ParticleTypes.END_ROD;
                int len = Math.min(54, Math.max(10, Math.round(18 * rm)));
                double hitR = 1.1 * rm;
                for (int i = 1; i <= len; i++) {
                    Vec3 p = eye.add(look.scale(i));
                    level.sendParticles(pt, p.x, p.y, p.z, arch == SkillArchetype.SONIC_PULSE ? 1 : 2, 0.08 * rm, 0.08 * rm, 0.08 * rm, 0.0);
                    AABB hit = new AABB(p.x - hitR, p.y - hitR, p.z - hitR, p.x + hitR, p.y + hitR, p.z + hitR);
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hit, en -> en != player && en.isAlive())) {
                        e.hurtServer(level, level.damageSources().indirectMagic(player, player), 8.5F * dm);
                    }
                }
                level.playSound(null, player.blockPosition(), SoundEvents.GUARDIAN_ATTACK, SoundSource.PLAYERS, 1.0F, 1.2F * sp);
            }
            case ARCANE_SPELL -> {
                LivingEntity target = MobSkillExecutor.findSmartAimTarget(player, level, 20.0 * rm);
                Vec3 center = target != null ? target.position() : eye.add(look.scale(10.0 * rm));
                double r = 3.5 * rm;
                AABB aoe = new AABB(center.x - r, center.y - 2.0 * rm, center.z - r, center.x + r, center.y + 2.5 * rm, center.z + r);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, aoe, en -> en != player && en.isAlive())) {
                    e.hurtServer(level, level.damageSources().indirectMagic(player, player), 7.5F * dm);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                }
                level.sendParticles(ParticleTypes.WITCH, center.x, center.y + 0.8, center.z, (int) (28 * rm), 1.2 * rm, 0.8 * rm, 1.2 * rm, 0.12);
                level.playSound(null, BlockPos.containing(center), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.15F * sp);
            }
            case VENOM_BURST -> {
                blastArea(player, level, 5.0 * rm, 5.5F * dm, 1.0 * lm, 0.3 * lm, ParticleTypes.SNEEZE, new MobEffectInstance(MobEffects.POISON, 120, 1));
                level.playSound(null, player.blockPosition(), SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1.0F, 0.85F * sp);
            }
            case CONTROLLED_BLAST -> {
                player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 12, 4, true, false, false));
                level.explode(player, player.getX(), player.getY() + 0.5 * cur.morphScale(), player.getZ(), Math.min(10.0F, 3.0F * rm), Level.ExplosionInteraction.NONE);
            }
            case SEISMIC_SLAM -> {
                blastArea(player, level, 6.0 * rm, 10.0F * dm, 1.45 * lm, 0.65 * lm, ParticleTypes.CLOUD, null);
                level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.0F, 0.9F * sp);
            }
            case WARP_BLINK -> {
                Vec3 dest = eye.add(look.scale(14.0 * rm));
                level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.4 * rm, 0.8 * rm, 0.4 * rm, 0.25);
                player.teleportTo(dest.x, dest.y, dest.z);
                player.fallDistance = 0.0F;
                level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.1F * sp);
            }
            case VITALITY_MEND -> {
                player.heal(8.0F * dm);
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.0 * cur.morphScale(), player.getZ(), 14, 0.5 * rm, 0.6 * rm, 0.5 * rm, 0.05);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.3F * sp);
            }
            case PREDATOR_CHARGE, ADAPTIVE_SURGE, NATIVE_RANGED_PROXY -> {
                player.setDeltaMovement(look.scale(1.25 * lm).add(0, 0.32 * lm, 0));
                player.hurtMarked = true;
                blastArea(player, level, 4.0 * rm, 6.0F * dm, 1.0 * lm, 0.35 * lm, ParticleTypes.END_ROD, null);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.1F * sp);
            }
        }
    }

    private static boolean fireBallisticRay(
            ServerPlayer shooter, ServerLevel level, Vec3 origin, Vec3 dir,
            double maxRange, float damage, double knockback, boolean headshotBonus
    ) {
        Vec3 blockEnd = origin.add(dir.scale(maxRange));
        BlockHitResult bHit = level.clip(new ClipContext(origin, blockEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        Vec3 stopPoint = bHit.getType() == HitResult.Type.BLOCK ? bHit.getLocation() : blockEnd;
        double limitSq = origin.distanceToSqr(stopPoint);

        LivingEntity bestTarget = null;
        Vec3 bestHitPos = stopPoint;
        double bestDistSq = limitSq;

        AABB search = shooter.getBoundingBox().expandTowards(dir.scale(maxRange)).inflate(1.2);
        for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, search,
                e -> e != shooter && e.isAlive() && !CompanionManager.isOwnedBy(e, shooter.getUUID()))) {
            var hit = cand.getBoundingBox().inflate(0.28).clip(origin, stopPoint);
            if (hit.isPresent()) {
                double dSq = origin.distanceToSqr(hit.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestTarget = cand;
                    bestHitPos = hit.get();
                }
            }
        }

        Vec3 travel = bestHitPos.subtract(origin);
        double dist = travel.length();
        int tracerSteps = Mth.clamp((int) (dist * 0.75), 3, 28);
        for (int i = 1; i <= tracerSteps; i++) {
            Vec3 p = origin.add(travel.scale(i / (double) tracerSteps));
            level.sendParticles(headshotBonus ? ParticleTypes.END_ROD : ParticleTypes.CRIT,
                    p.x, p.y, p.z, 1, 0.01, 0.01, 0.01, 0.0);
        }

        if (bestTarget != null) {
            boolean isHeadshot = headshotBonus && bestHitPos.y >= (bestTarget.getY() + bestTarget.getBbHeight() * 0.72);
            float finalDmg = isHeadshot ? damage * 1.5F : damage;
            bestTarget.invulnerableTime = 0;
            bestTarget.hurtServer(level, level.damageSources().playerAttack(shooter), finalDmg);
            bestTarget.setDeltaMovement(bestTarget.getDeltaMovement().add(dir.x * knockback, 0.12, dir.z * knockback));
            bestTarget.hurtMarked = true;
            level.sendParticles(isHeadshot ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.CRIT,
                    bestHitPos.x, bestHitPos.y, bestHitPos.z, isHeadshot ? 12 : 5, 0.12, 0.12, 0.12, 0.08);
            if (isHeadshot) {
            }
            return true;
        } else if (bHit.getType() == HitResult.Type.BLOCK) {
            level.sendParticles(ParticleTypes.SMOKE, bestHitPos.x, bestHitPos.y, bestHitPos.z, 3, 0.05, 0.05, 0.05, 0.02);
        }
        return false;
    }

    private static Vec3 applySpread(Vec3 dir, ServerLevel level, double spread) {
        if (spread <= 1e-4) return dir;
        var rng = level.getRandom();
        return dir.add(
                (rng.nextDouble() - 0.5) * 2.0 * spread,
                (rng.nextDouble() - 0.5) * 2.0 * spread,
                (rng.nextDouble() - 0.5) * 2.0 * spread
        ).normalize();
    }

    private static Vec3 raycastImpact(ServerPlayer shooter, ServerLevel level, Vec3 origin, Vec3 dir, double maxRange) {
        Vec3 end = origin.add(dir.scale(maxRange));
        BlockHitResult bHit = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        Vec3 stop = bHit.getType() == HitResult.Type.BLOCK ? bHit.getLocation() : end;
        double bestSq = origin.distanceToSqr(stop);
        AABB search = shooter.getBoundingBox().expandTowards(dir.scale(maxRange)).inflate(1.2);
        for (LivingEntity cand : level.getEntitiesOfClass(LivingEntity.class, search,
                e -> e != shooter && e.isAlive() && !CompanionManager.isOwnedBy(e, shooter.getUUID()))) {
            var hit = cand.getBoundingBox().inflate(0.35).clip(origin, stop);
            if (hit.isPresent()) {
                double dSq = origin.distanceToSqr(hit.get());
                if (dSq < bestSq) {
                    bestSq = dSq;
                    stop = hit.get();
                }
            }
        }
        return stop;
    }

    private static void blastArea(ServerPlayer player, ServerLevel level, double radius, float dmg, double kbH, double kbY,
                                  ParticleOptions particle, MobEffectInstance effect) {
        level.sendParticles(particle, player.getX(), player.getY() + 0.6, player.getZ(), 24, radius * 0.35, 0.4, radius * 0.35, 0.1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), en -> en != player && en.isAlive())) {
            e.hurtServer(level, level.damageSources().mobAttack(player), dmg);
            if (effect != null) e.addEffect(new MobEffectInstance(effect));
            Vec3 push = e.position().subtract(player.position());
            if (push.lengthSqr() < 1e-4) push = new Vec3(1, 0, 0);
            push = push.normalize();
            e.setDeltaMovement(push.x * kbH, Math.max(e.getDeltaMovement().y, kbY), push.z * kbH);
            e.hurtMarked = true;
        }
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    public static List<EntityType<?>> getDetectedModdedCreatures() {
        return MobProfileRegistry.getAllMorphableCreatures().stream()
                .filter(ModCompatEngine::isModdedEntity)
                .toList();
    }

    public static long countDetectedModdedBlocks() {
        long count = 0;
        for (var b : BuiltInRegistries.BLOCK) {
            if (isModdedBlock(b)) count++;
        }
        return count;
    }

    public static String describeCompatSummary(ServerLevel level) {
        List<EntityType<?>> moddedMobs = getDetectedModdedCreatures();
        long moddedBlocks = countDetectedModdedBlocks();
        if (moddedMobs.isEmpty() && moddedBlocks == 0) {
            return "§b✦ Universal Mod Compat Active: §aReady §7(0 external mods loaded — auto-detects ANY modded Blocks, Spawn Egg Mobs, Guns & Native Ranged skills!)";
        }
        StringBuilder sb = new StringBuilder("§b✦ Universal Mod Compat: §a" + moddedBlocks + " modded blocks, " + moddedMobs.size() + " modded creatures");
        int shown = 0;
        for (EntityType<?> t : moddedMobs) {
            CompatEntry ce = getOrSynthesize(t, level);
            if (shown < 4) {
                sb.append("\n §8• §f").append(ce.summary());
            }
            shown++;
        }
        return sb.toString();
    }
}
