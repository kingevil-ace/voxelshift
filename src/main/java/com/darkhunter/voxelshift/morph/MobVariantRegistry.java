package com.darkhunter.voxelshift.morph;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.chicken.ChickenVariant;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.cow.CowVariant;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.CatVariant;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.fish.Salmon;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.FrogVariant;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.pig.PigVariant;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerDataHolder;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WeatheringCopper;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class MobVariantRegistry {

    public static final int TROPICAL_CUSTOM_OFFSET = 100;

    @SuppressWarnings("unchecked")
    public static final ResourceKey<VillagerProfession>[] VILLAGER_PROFESSIONS = new ResourceKey[]{
            VillagerProfession.NONE,
            VillagerProfession.FARMER,
            VillagerProfession.LIBRARIAN,
            VillagerProfession.ARMORER,
            VillagerProfession.WEAPONSMITH,
            VillagerProfession.TOOLSMITH,
            VillagerProfession.CLERIC,
            VillagerProfession.BUTCHER,
            VillagerProfession.CARTOGRAPHER,
            VillagerProfession.FISHERMAN,
            VillagerProfession.FLETCHER,
            VillagerProfession.LEATHERWORKER,
            VillagerProfession.MASON,
            VillagerProfession.SHEPHERD,
            VillagerProfession.NITWIT
    };

    @SuppressWarnings("unchecked")
    public static final ResourceKey<VillagerType>[] VILLAGER_BIOMES = new ResourceKey[]{
            VillagerType.PLAINS,
            VillagerType.DESERT,
            VillagerType.SAVANNA,
            VillagerType.SNOW,
            VillagerType.TAIGA,
            VillagerType.JUNGLE,
            VillagerType.SWAMP
    };

    private static final String[] TROPICAL_PRESET_NAMES = {
            "Anemone", "Black Tang", "Blue Tang", "Butterflyfish", "Cichlid",
            "Clownfish", "Cotton Candy Betta", "Dottyback", "Emperor Red Snapper",
            "Goatfish", "Moorish Idol", "Ornate Butterflyfish", "Parrotfish",
            "Queen Angelfish", "Red Cichlid", "Red Lipped Blenny", "Red Snapper",
            "Threadfin", "Tomato Clownfish", "Triggerfish", "Yellowtail Parrotfish",
            "Yellow Tang"
    };

    private static final String[] AXOLOTL_NAMES = {"Lucy", "Wild", "Gold", "Cyan", "Blue"};
    private static final String[] PARROT_NAMES = {"Red & Blue", "Blue", "Green", "Yellow & Blue", "Gray"};
    private static final String[] RABBIT_NAMES = {"Brown", "White", "Black", "White Splotched", "Gold", "Salt", "Killer Bunny"};
    private static final String[] COPPER_NAMES = {"Unaffected", "Exposed", "Weathered", "Oxidized"};
    private static final String[] PUFFER_NAMES = {"Deflated (Small)", "Half-Puffed", "Fully Inflated (Spiky!)"};
    private static final String[] MARKING_NAMES = {"Plain", "White Socks", "White Field", "White Dots", "Black Dots"};

    public static boolean hasVariants(EntityType<?> type) {
        if (type == null) return false;
        return type == EntityTypes.VILLAGER || type == EntityTypes.ZOMBIE_VILLAGER
                || type == EntityTypes.TROPICAL_FISH || type == EntityTypes.SALMON
                || type == EntityTypes.HORSE
                || type == EntityTypes.CAT || type == EntityTypes.WOLF || type == EntityTypes.FROG
                || type == EntityTypes.PIG || type == EntityTypes.COW || type == EntityTypes.CHICKEN
                || type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA
                || type == EntityTypes.PANDA || type == EntityTypes.SHULKER
                || type == EntityTypes.SHEEP || type == EntityTypes.FOX || type == EntityTypes.AXOLOTL
                || type == EntityTypes.PARROT || type == EntityTypes.RABBIT || type == EntityTypes.MOOSHROOM
                || type == EntityTypes.PUFFERFISH || type == EntityTypes.COPPER_GOLEM
                || type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE
                || type == EntityTypes.CREEPER || type == EntityTypes.SNOW_GOLEM || type == EntityTypes.GOAT;
    }

    public static int defaultVariantFor(EntityType<?> type) {
        if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) {
            return 2;
        }
        return 0;
    }

    public static int getVariantCount(EntityType<?> type, Level level) {
        if (type == null) return 0;
        if (type == EntityTypes.VILLAGER || type == EntityTypes.ZOMBIE_VILLAGER) {
            return listVillagerProfessions(level).size() * listVillagerBiomes(level).size();
        }
        if (type == EntityTypes.TROPICAL_FISH) return Math.max(1, TropicalFish.COMMON_VARIANTS.size());
        if (type == EntityTypes.SALMON) return Salmon.Variant.values().length;
        if (type == EntityTypes.HORSE) return Variant.values().length * Markings.values().length;
        if (type == EntityTypes.CAT) return Math.max(1, listSortedHolders(level, Registries.CAT_VARIANT).size());
        if (type == EntityTypes.WOLF) return Math.max(1, listSortedHolders(level, Registries.WOLF_VARIANT).size());
        if (type == EntityTypes.FROG) return Math.max(1, listSortedHolders(level, Registries.FROG_VARIANT).size());
        if (type == EntityTypes.PIG) return Math.max(1, listSortedHolders(level, Registries.PIG_VARIANT).size());
        if (type == EntityTypes.COW) return Math.max(1, listSortedHolders(level, Registries.COW_VARIANT).size());
        if (type == EntityTypes.CHICKEN) return Math.max(1, listSortedHolders(level, Registries.CHICKEN_VARIANT).size());
        if (type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA) return Llama.Variant.values().length;
        if (type == EntityTypes.PANDA) return Panda.Gene.values().length;
        if (type == EntityTypes.SHULKER) return DyeColor.values().length + 1;
        if (type == EntityTypes.SHEEP) return DyeColor.values().length;
        if (type == EntityTypes.FOX || type == EntityTypes.MOOSHROOM || type == EntityTypes.CREEPER
                || type == EntityTypes.SNOW_GOLEM || type == EntityTypes.GOAT) return 2;
        if (type == EntityTypes.AXOLOTL) return Axolotl.Variant.values().length;
        if (type == EntityTypes.PARROT) return Parrot.Variant.values().length;
        if (type == EntityTypes.RABBIT) return Rabbit.Variant.values().length;
        if (type == EntityTypes.PUFFERFISH) return 3;
        if (type == EntityTypes.COPPER_GOLEM) return WeatheringCopper.WeatherState.values().length;
        if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) return 3;
        return 0;
    }

    public static MorphData stepVariant(MorphData data, Level level, int step) {
        if (data == null || !data.isMob()) return data;
        EntityType<?> type = data.resolveEntityType();
        if (type == null || !hasVariants(type)) return data;
        int dir = step < 0 ? -1 : 1;

        if (type == EntityTypes.CREEPER || type == EntityTypes.SNOW_GOLEM) {
            return data.withSpecialToggle(!data.specialToggle());
        }
        if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) {
            int curSz = data.variantIndex() == 0 ? 2 : data.variantIndex();
            int nextSz;
            if (dir > 0) {
                nextSz = curSz == 1 ? 2 : (curSz == 2 ? 4 : 1);
            } else {
                nextSz = curSz == 1 ? 4 : (curSz == 4 ? 2 : 1);
            }
            return data.withVariant(nextSz);
        }
        if (type == EntityTypes.PUFFERFISH) {
            int nextPuff = Math.floorMod(data.variantIndex() + dir, 3);
            return data.withVariantAndToggle(nextPuff, nextPuff > 0);
        }
        int count = getVariantCount(type, level);
        if (count <= 1) return data;
        int baseIdx = data.variantIndex();
        if (type == EntityTypes.TROPICAL_FISH && baseIdx >= TROPICAL_CUSTOM_OFFSET) {
            baseIdx = dir > 0 ? -1 : 0;
        }
        int nextIdx = Math.floorMod(baseIdx + dir, count);
        return data.withVariant(nextIdx);
    }

    public static String describeVariant(EntityType<?> type, int variantIndex, boolean specialToggle, Level level) {
        if (type == null) return "";
        if (type == EntityTypes.CREEPER) return specialToggle ? "Charged ⚡" : "Normal";
        if (type == EntityTypes.SNOW_GOLEM) return specialToggle ? "Sheared" : "Pumpkin";
        if (type == EntityTypes.SLIME || type == EntityTypes.MAGMA_CUBE || type == EntityTypes.SULFUR_CUBE) {
            int sz = variantIndex == 0 ? 2 : variantIndex;
            return sz == 1 ? "Small" : (sz == 4 ? "Large" : "Medium");
        }
        if (type == EntityTypes.VILLAGER || type == EntityTypes.ZOMBIE_VILLAGER) {
            List<ResourceKey<VillagerProfession>> allProfs = listVillagerProfessions(level);
            List<ResourceKey<VillagerType>> allBiomes = listVillagerBiomes(level);
            int profIdx = Math.floorMod(variantIndex, allProfs.size());
            int biomeIdx = Math.floorMod(variantIndex / allProfs.size(), allBiomes.size());
            String biome = prettyId(allBiomes.get(biomeIdx).identifier().getPath());
            ResourceKey<VillagerProfession> pKey = allProfs.get(profIdx);
            String prof = VillagerProfession.NONE.equals(pKey) ? "Unemployed" : prettyId(pKey.identifier().getPath());
            return biome + " " + prof;
        }
        if (type == EntityTypes.TROPICAL_FISH) {
            if (variantIndex >= TROPICAL_CUSTOM_OFFSET) {
                TropicalFish.Variant tv = resolveTropicalFishVariant(variantIndex);
                return prettyId(tv.baseColor().getName()) + " " + tv.pattern().displayName().getString();
            }
            int idx = Math.floorMod(variantIndex, Math.max(1, TropicalFish.COMMON_VARIANTS.size()));
            if (idx < TROPICAL_PRESET_NAMES.length) return TROPICAL_PRESET_NAMES[idx];
            TropicalFish.Variant tv = TropicalFish.COMMON_VARIANTS.get(idx);
            return prettyId(tv.baseColor().getName()) + " " + tv.pattern().displayName().getString();
        }
        if (type == EntityTypes.SALMON) {
            Salmon.Variant[] vals = Salmon.Variant.values();
            return prettyId(vals[Math.floorMod(variantIndex, vals.length)].getSerializedName());
        }
        if (type == EntityTypes.HORSE) {
            Variant[] colors = Variant.values();
            Markings[] marks = Markings.values();
            Variant c = colors[Math.floorMod(variantIndex, colors.length)];
            int mIdx = Math.floorMod(variantIndex / colors.length, marks.length);
            String cName = prettyId(c.getSerializedName());
            return mIdx == 0 ? cName : (cName + " • " + MARKING_NAMES[mIdx]);
        }
        if (type == EntityTypes.CAT) return describeRegistryVariant(level, Registries.CAT_VARIANT, variantIndex, "Tabby");
        if (type == EntityTypes.WOLF) return describeRegistryVariant(level, Registries.WOLF_VARIANT, variantIndex, "Pale");
        if (type == EntityTypes.FROG) return describeRegistryVariant(level, Registries.FROG_VARIANT, variantIndex, "Temperate");
        if (type == EntityTypes.PIG) return describeRegistryVariant(level, Registries.PIG_VARIANT, variantIndex, "Temperate");
        if (type == EntityTypes.COW) return describeRegistryVariant(level, Registries.COW_VARIANT, variantIndex, "Temperate");
        if (type == EntityTypes.CHICKEN) return describeRegistryVariant(level, Registries.CHICKEN_VARIANT, variantIndex, "Temperate");
        if (type == EntityTypes.LLAMA || type == EntityTypes.TRADER_LLAMA) {
            Llama.Variant[] vals = Llama.Variant.values();
            return prettyId(vals[Math.floorMod(variantIndex, vals.length)].getSerializedName());
        }
        if (type == EntityTypes.PANDA) {
            Panda.Gene[] vals = Panda.Gene.values();
            return prettyId(vals[Math.floorMod(variantIndex, vals.length)].getSerializedName());
        }
        if (type == EntityTypes.SHULKER) {
            int idx = Math.floorMod(variantIndex, DyeColor.values().length + 1);
            return idx == 0 ? "Default Purple" : prettyId(DyeColor.byId(idx - 1).getName());
        }
        if (type == EntityTypes.SHEEP) {
            return prettyId(DyeColor.byId(Math.floorMod(variantIndex, DyeColor.values().length)).getName());
        }
        if (type == EntityTypes.FOX) return Math.floorMod(variantIndex, 2) == 0 ? "Red Fox" : "Snow Fox";
        if (type == EntityTypes.MOOSHROOM) return Math.floorMod(variantIndex, 2) == 0 ? "Red" : "Brown";
        if (type == EntityTypes.GOAT) return Math.floorMod(variantIndex, 2) == 0 ? "Normal" : "Screaming";
        if (type == EntityTypes.AXOLOTL) return AXOLOTL_NAMES[Math.floorMod(variantIndex, AXOLOTL_NAMES.length)];
        if (type == EntityTypes.PARROT) return PARROT_NAMES[Math.floorMod(variantIndex, PARROT_NAMES.length)];
        if (type == EntityTypes.RABBIT) return RABBIT_NAMES[Math.floorMod(variantIndex, RABBIT_NAMES.length)];
        if (type == EntityTypes.PUFFERFISH) return PUFFER_NAMES[Math.floorMod(variantIndex, PUFFER_NAMES.length)];
        if (type == EntityTypes.COPPER_GOLEM) return COPPER_NAMES[Math.floorMod(variantIndex, COPPER_NAMES.length)];
        return "#" + variantIndex;
    }

    public static int extractVariantIndex(LivingEntity entity) {
        if (entity == null) return 0;
        Level level = entity.level();
        if (entity instanceof VillagerDataHolder vdh) {
            VillagerData vd = vdh.getVillagerData();
            if (vd != null) {
                List<ResourceKey<VillagerProfession>> allProfs = listVillagerProfessions(level);
                List<ResourceKey<VillagerType>> allBiomes = listVillagerBiomes(level);
                int pIdx = findKeyIndex(allProfs, resolveProfessionKey(level, vd.profession()));
                int bIdx = findKeyIndex(allBiomes, resolveBiomeKey(level, vd.type()));
                return bIdx * allProfs.size() + pIdx;
            }
        }
        if (entity instanceof TropicalFish tf) {
            TropicalFish.Pattern pat = tf.getPattern();
            DyeColor base = tf.getBaseColor();
            DyeColor pCol = tf.getPatternColor();
            for (int i = 0; i < TropicalFish.COMMON_VARIANTS.size(); i++) {
                TropicalFish.Variant v = TropicalFish.COMMON_VARIANTS.get(i);
                if (v.pattern() == pat && v.baseColor() == base && v.patternColor() == pCol) {
                    return i;
                }
            }
            return TROPICAL_CUSTOM_OFFSET + (pat.ordinal() + (base.getId() << 4) + (pCol.getId() << 8));
        }
        if (entity instanceof Salmon sal) {
            return sal.getVariant().ordinal();
        }
        if (entity instanceof Horse h) {
            return h.getMarkings().ordinal() * Variant.values().length + h.getVariant().ordinal();
        }
        if (entity instanceof Cat cat) {
            return indexOfHolder(level, Registries.CAT_VARIANT, cat.getVariant());
        }
        if (entity instanceof Wolf wolf) {
            Holder<WolfVariant> wv = wolf.get(DataComponents.WOLF_VARIANT);
            return indexOfHolder(level, Registries.WOLF_VARIANT, wv);
        }
        if (entity instanceof Frog frog) {
            return indexOfHolder(level, Registries.FROG_VARIANT, frog.getVariant());
        }
        if (entity instanceof Pig pig) {
            return indexOfHolder(level, Registries.PIG_VARIANT, pig.getVariant());
        }
        if (entity instanceof Cow cow) {
            return indexOfHolder(level, Registries.COW_VARIANT, cow.getVariant());
        }
        if (entity instanceof Chicken chk) {
            return indexOfHolder(level, Registries.CHICKEN_VARIANT, chk.getVariant());
        }
        if (entity instanceof Llama ll) {
            return ll.getVariant().ordinal();
        }
        if (entity instanceof Panda pd) {
            return pd.getVariant().ordinal();
        }
        if (entity instanceof Shulker sh) {
            DyeColor c = sh.getColor();
            return c == null ? 0 : (c.getId() + 1);
        }
        if (entity instanceof Sheep sh) {
            return sh.getColor().getId();
        }
        if (entity instanceof Fox fx) {
            return fx.getVariant().ordinal();
        }
        if (entity instanceof Axolotl ax) {
            return ax.getVariant().ordinal();
        }
        if (entity instanceof Parrot pa) {
            return pa.getVariant().ordinal();
        }
        if (entity instanceof Rabbit rb) {
            return rb.getVariant().ordinal();
        }
        if (entity instanceof MushroomCow mc) {
            return mc.getVariant().ordinal();
        }
        if (entity instanceof Pufferfish pf) {
            return pf.getPuffState();
        }
        if (entity instanceof CopperGolem cg) {
            return cg.getWeatherState().ordinal();
        }
        if (entity instanceof AbstractCubeMob cube) {
            int sz = cube.getSize();
            return sz <= 1 ? 1 : (sz >= 4 ? 4 : 2);
        }
        if (entity instanceof Goat goat) {
            return goat.isScreamingGoat() ? 1 : 0;
        }
        return defaultVariantFor(entity.getType());
    }

    public static VillagerData resolveVillagerData(int variantIndex, Level level) {
        if (level == null) return Villager.createDefaultVillagerData();
        try {
            List<ResourceKey<VillagerProfession>> allProfs = listVillagerProfessions(level);
            List<ResourceKey<VillagerType>> allBiomes = listVillagerBiomes(level);
            int profIdx = Math.floorMod(variantIndex, allProfs.size());
            int biomeIdx = Math.floorMod(variantIndex / allProfs.size(), allBiomes.size());
            var types = level.registryAccess().lookupOrThrow(Registries.VILLAGER_TYPE);
            var profs = level.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
            Holder<VillagerType> biomeHolder = types.getOrThrow(allBiomes.get(biomeIdx));
            Holder<VillagerProfession> profHolder = profs.getOrThrow(allProfs.get(profIdx));
            return new VillagerData(biomeHolder, profHolder, 1);
        } catch (Throwable ignored) {
            return Villager.createDefaultVillagerData();
        }
    }

    private static List<ResourceKey<VillagerProfession>> listVillagerProfessions(Level level) {
        java.util.ArrayList<ResourceKey<VillagerProfession>> out = new java.util.ArrayList<>(java.util.Arrays.asList(VILLAGER_PROFESSIONS));
        if (level != null) {
            try {
                Optional<Registry<VillagerProfession>> opt = level.registryAccess().lookup(Registries.VILLAGER_PROFESSION);
                if (opt.isPresent()) {
                    opt.get().listElements()
                            .map(Holder.Reference::key)
                            .sorted(Comparator.comparing(k -> k.identifier().toString()))
                            .forEach(k -> { if (!out.contains(k)) out.add(k); });
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static List<ResourceKey<VillagerType>> listVillagerBiomes(Level level) {
        java.util.ArrayList<ResourceKey<VillagerType>> out = new java.util.ArrayList<>(java.util.Arrays.asList(VILLAGER_BIOMES));
        if (level != null) {
            try {
                Optional<Registry<VillagerType>> opt = level.registryAccess().lookup(Registries.VILLAGER_TYPE);
                if (opt.isPresent()) {
                    opt.get().listElements()
                            .map(Holder.Reference::key)
                            .sorted(Comparator.comparing(k -> k.identifier().toString()))
                            .forEach(k -> { if (!out.contains(k)) out.add(k); });
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private static ResourceKey<VillagerProfession> resolveProfessionKey(Level level, Holder<VillagerProfession> holder) {
        if (holder == null) return VillagerProfession.NONE;
        Optional<ResourceKey<VillagerProfession>> k = holder.unwrapKey();
        if (k.isPresent()) return k.get();
        if (level != null) {
            try {
                Optional<Registry<VillagerProfession>> opt = level.registryAccess().lookup(Registries.VILLAGER_PROFESSION);
                if (opt.isPresent()) return opt.get().getResourceKey(holder.value()).orElse(VillagerProfession.NONE);
            } catch (Throwable ignored) {
            }
        }
        return VillagerProfession.NONE;
    }

    private static ResourceKey<VillagerType> resolveBiomeKey(Level level, Holder<VillagerType> holder) {
        if (holder == null) return VillagerType.PLAINS;
        Optional<ResourceKey<VillagerType>> k = holder.unwrapKey();
        if (k.isPresent()) return k.get();
        if (level != null) {
            try {
                Optional<Registry<VillagerType>> opt = level.registryAccess().lookup(Registries.VILLAGER_TYPE);
                if (opt.isPresent()) return opt.get().getResourceKey(holder.value()).orElse(VillagerType.PLAINS);
            } catch (Throwable ignored) {
            }
        }
        return VillagerType.PLAINS;
    }

    private static <T> int findKeyIndex(List<ResourceKey<T>> list, ResourceKey<T> target) {
        if (target == null) return 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equals(target)) return i;
        }
        return 0;
    }

    public static TropicalFish.Variant resolveTropicalFishVariant(int variantIndex) {
        if (variantIndex >= TROPICAL_CUSTOM_OFFSET) {
            int packed = variantIndex - TROPICAL_CUSTOM_OFFSET;
            TropicalFish.Pattern[] pats = TropicalFish.Pattern.values();
            TropicalFish.Pattern pat = pats[Math.floorMod(packed & 0xF, pats.length)];
            DyeColor base = DyeColor.byId((packed >>> 4) & 0xF);
            DyeColor pCol = DyeColor.byId((packed >>> 8) & 0xF);
            return new TropicalFish.Variant(pat, base, pCol);
        }
        if (!TropicalFish.COMMON_VARIANTS.isEmpty()) {
            return TropicalFish.COMMON_VARIANTS.get(Math.floorMod(variantIndex, TropicalFish.COMMON_VARIANTS.size()));
        }
        return TropicalFish.DEFAULT_VARIANT;
    }

    public static Variant resolveHorseColor(int variantIndex) {
        Variant[] vals = Variant.values();
        return vals[Math.floorMod(variantIndex, vals.length)];
    }

    public static Markings resolveHorseMarkings(int variantIndex) {
        Markings[] marks = Markings.values();
        int idx = Math.floorMod(variantIndex / Variant.values().length, marks.length);
        return marks[idx];
    }

    public static DyeColor resolveShulkerColor(int variantIndex) {
        int idx = Math.floorMod(variantIndex, DyeColor.values().length + 1);
        return idx == 0 ? null : DyeColor.byId(idx - 1);
    }

    public static <T> T resolveRegistryVariant(Level level, ResourceKey<Registry<T>> key, int variantIndex) {
        List<Holder.Reference<T>> list = listSortedHolders(level, key);
        if (list.isEmpty()) return null;
        return list.get(Math.floorMod(variantIndex, list.size())).value();
    }

    private static <T> List<Holder.Reference<T>> listSortedHolders(Level level, ResourceKey<Registry<T>> key) {
        if (level == null) return List.of();
        try {
            Optional<Registry<T>> opt = level.registryAccess().lookup(key);
            if (opt.isEmpty()) return List.of();
            return opt.get().listElements()
                    .sorted(Comparator.comparing(ref -> ref.key().identifier().toString()))
                    .toList();
        } catch (Throwable ignored) {
            return List.of();
        }
    }

    private static <T> int indexOfHolder(Level level, ResourceKey<Registry<T>> key, Holder<T> target) {
        if (level == null || target == null) return 0;
        Optional<ResourceKey<T>> targetKey = target.unwrapKey();
        if (targetKey.isEmpty()) return 0;
        List<Holder.Reference<T>> list = listSortedHolders(level, key);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).key().equals(targetKey.get())) return i;
        }
        return 0;
    }

    private static <T> String describeRegistryVariant(Level level, ResourceKey<Registry<T>> key, int variantIndex, String fallback) {
        List<Holder.Reference<T>> list = listSortedHolders(level, key);
        if (list.isEmpty()) return fallback;
        Identifier id = list.get(Math.floorMod(variantIndex, list.size())).key().identifier();
        return prettyId(id.getPath());
    }

    public static String prettyId(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String[] parts = raw.replace('-', '_').split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }
}
