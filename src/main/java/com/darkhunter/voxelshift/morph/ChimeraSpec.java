package com.darkhunter.voxelshift.morph;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ChimeraSpec {
    private final String name;
    private final Identifier bodyId;
    private final Identifier headId;
    private final Identifier armsId;
    private final Identifier legsId;
    private final Identifier wingsId;
    private final Identifier primarySkillId;
    private final Identifier secondarySkillId;
    private final Identifier passiveDonorId;

    public ChimeraSpec(
            String name,
            Identifier bodyId,
            Identifier wingsId,
            Identifier headId,
            Identifier primarySkillId,
            Identifier secondarySkillId,
            Identifier passiveDonorId
    ) {
        this(name, bodyId, headId, null, null, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec(
            String name,
            Identifier bodyId,
            Identifier headId,
            Identifier armsId,
            Identifier legsId,
            Identifier wingsId,
            Identifier primarySkillId,
            Identifier secondarySkillId,
            Identifier passiveDonorId
    ) {
        this.bodyId = bodyId != null ? bodyId : BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.SPIDER);
        this.headId = (headId != null && !headId.equals(this.bodyId)) ? headId : null;
        this.armsId = (armsId != null && !armsId.equals(this.bodyId)) ? armsId : null;
        this.legsId = (legsId != null && !legsId.equals(this.bodyId)) ? legsId : null;
        this.wingsId = wingsId;
        this.primarySkillId = primarySkillId;
        this.secondarySkillId = secondarySkillId;
        this.passiveDonorId = passiveDonorId;
        String cleanName = sanitizeName(name);
        this.name = cleanName.isEmpty() ? autoGenerateName(this.bodyId, this.headId, this.armsId, this.legsId, this.wingsId) : cleanName;
    }

    public static String sanitizeName(String raw) {
        if (raw == null) return "";
        String s = raw.replace(';', ' ').replace('=', ' ').replace('|', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        if (s.length() > 34) s = s.substring(0, 34);
        return s;
    }

    private static String autoGenerateName(Identifier body, Identifier head, Identifier arms, Identifier legs, Identifier wings) {
        String bodyName = shortName(body);
        if (head != null) return bodyName + "-" + shortName(head);
        if (legs != null) return shortName(legs) + " " + bodyName;
        if (wings != null && !wings.equals(body)) return shortName(wings) + " " + bodyName;
        if (arms != null) return shortName(arms) + " " + bodyName;
        return "Chimera " + bodyName;
    }

    private static String shortName(Identifier id) {
        if (id == null) return "Mob";
        if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            String desc = BuiltInRegistries.ENTITY_TYPE.getValue(id).getDescription().getString();
            if (!desc.isEmpty()) return desc;
        }
        String p = id.getPath().replace('_', ' ');
        return p.isEmpty() ? "Mob" : Character.toUpperCase(p.charAt(0)) + p.substring(1);
    }

    public String name() { return name; }
    public Identifier bodyId() { return bodyId; }
    public Identifier headId() { return headId; }
    public Identifier armsId() { return armsId; }
    public Identifier legsId() { return legsId; }
    public Identifier wingsId() { return wingsId; }
    public Identifier primarySkillId() { return primarySkillId; }
    public Identifier secondarySkillId() { return secondarySkillId; }
    public Identifier passiveDonorId() { return passiveDonorId; }

    public Identifier effectivePrimarySkillId() {
        return primarySkillId != null ? primarySkillId : bodyId;
    }

    public Identifier effectiveSecondarySkillId() {
        return secondarySkillId != null ? secondarySkillId : bodyId;
    }

    public EntityType<?> resolveBody() { return resolve(bodyId); }
    public EntityType<?> resolveHead() { return resolve(headId); }
    public EntityType<?> resolveArms() { return resolve(armsId); }
    public EntityType<?> resolveLegs() { return resolve(legsId); }
    public EntityType<?> resolveWings() { return resolve(wingsId); }
    public EntityType<?> resolvePrimarySkill() { return resolve(effectivePrimarySkillId()); }
    public EntityType<?> resolveSecondarySkill() { return resolve(effectiveSecondarySkillId()); }
    public EntityType<?> resolvePassiveDonor() { return resolve(passiveDonorId); }

    private static EntityType<?> resolve(Identifier id) {
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) return null;
        EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getValue(id);
        return (t == EntityType.PLAYER) ? null : t;
    }

    public boolean hasHead() { return headId != null; }
    public boolean hasArms() { return armsId != null; }
    public boolean hasLegs() { return legsId != null; }
    public boolean hasWings() { return wingsId != null; }
    public boolean hasCustomPrimary() { return primarySkillId != null && !primarySkillId.equals(bodyId); }
    public boolean hasCustomSecondary() { return secondarySkillId != null && !secondarySkillId.equals(bodyId); }
    public boolean hasPassiveDonor() { return passiveDonorId != null; }

    public boolean hasAnyVisualModification() {
        return hasHead() || hasArms() || hasLegs() || hasWings();
    }

    public ChimeraSpec withName(String newName) {
        return new ChimeraSpec(newName, bodyId, headId, armsId, legsId, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withBody(Identifier id) {
        return new ChimeraSpec("", id, headId, armsId, legsId, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withHead(Identifier id) {
        return new ChimeraSpec("", bodyId, id, armsId, legsId, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withArms(Identifier id) {
        return new ChimeraSpec("", bodyId, headId, id, legsId, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withLegs(Identifier id) {
        return new ChimeraSpec("", bodyId, headId, armsId, id, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withWings(Identifier id) {
        return new ChimeraSpec("", bodyId, headId, armsId, legsId, id, primarySkillId, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withPrimarySkill(Identifier id) {
        return new ChimeraSpec("", bodyId, headId, armsId, legsId, wingsId, id, secondarySkillId, passiveDonorId);
    }

    public ChimeraSpec withSecondarySkill(Identifier id) {
        return new ChimeraSpec("", bodyId, headId, armsId, legsId, wingsId, primarySkillId, id, passiveDonorId);
    }

    public ChimeraSpec withPassiveDonor(Identifier id) {
        return new ChimeraSpec("", bodyId, headId, armsId, legsId, wingsId, primarySkillId, secondarySkillId, id);
    }

    public String encode() {
        StringBuilder sb = new StringBuilder(160);
        sb.append("b=").append(bodyId);
        if (headId != null) sb.append(";h=").append(headId);
        if (armsId != null) sb.append(";a=").append(armsId);
        if (legsId != null) sb.append(";l=").append(legsId);
        if (wingsId != null) sb.append(";w=").append(wingsId);
        if (primarySkillId != null) sb.append(";z=").append(primarySkillId);
        if (secondarySkillId != null) sb.append(";x=").append(secondarySkillId);
        if (passiveDonorId != null) sb.append(";p=").append(passiveDonorId);
        if (!name.isEmpty()) sb.append(";n=").append(name);
        return sb.toString();
    }

    public static ChimeraSpec decode(String raw) {
        if (raw == null || raw.isBlank()) return null;
        Identifier b = null, h = null, a = null, l = null, w = null, z = null, x = null, p = null;
        String n = "";
        for (String part : raw.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0 || eq >= part.length() - 1) continue;
            String k = part.substring(0, eq).trim();
            String v = part.substring(eq + 1).trim();
            switch (k) {
                case "b" -> b = Identifier.tryParse(v);
                case "h" -> h = Identifier.tryParse(v);
                case "a" -> a = Identifier.tryParse(v);
                case "l" -> l = Identifier.tryParse(v);
                case "w" -> w = Identifier.tryParse(v);
                case "z" -> z = Identifier.tryParse(v);
                case "x" -> x = Identifier.tryParse(v);
                case "p" -> p = Identifier.tryParse(v);
                case "n" -> n = v;
            }
        }
        if (b == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(b)) return null;
        return new ChimeraSpec(n, b, h, a, l, w, z, x, p);
    }

    public String describePartsShort() {
        List<String> tags = new ArrayList<>();
        tags.add("Body:" + shortName(bodyId));
        if (headId != null) tags.add("Head:" + shortName(headId));
        if (armsId != null) tags.add("Arms:" + shortName(armsId));
        if (legsId != null) tags.add("Legs:" + shortName(legsId));
        if (wingsId != null) tags.add("Wings:" + shortName(wingsId));
        if (primarySkillId != null) tags.add("[Z]:" + shortName(primarySkillId));
        if (secondarySkillId != null) tags.add("[X]:" + shortName(secondarySkillId));
        return String.join(" • ", tags);
    }

    public static List<Identifier> getRecommendedWingDonors() {
        EntityType<?>[] types = {
                EntityType.ENDER_DRAGON, EntityType.PHANTOM, EntityType.BEE, EntityType.BAT,
                EntityType.PARROT, EntityType.VEX, EntityType.ALLAY, EntityType.CHICKEN,
                EntityType.BLAZE, EntityType.BREEZE, EntityType.GUARDIAN, EntityType.ELDER_GUARDIAN
        };
        List<Identifier> out = new ArrayList<>(types.length);
        for (EntityType<?> t : types) out.add(key(t));
        return out;
    }

    public static List<Identifier> getRecommendedArmDonors() {
        EntityType<?>[] types = {
                EntityType.IRON_GOLEM, EntityType.WARDEN, EntityType.ENDERMAN, EntityType.ZOMBIE,
                EntityType.SKELETON, EntityType.WITHER_SKELETON, EntityType.PIGLIN_BRUTE,
                EntityType.VINDICATOR, EntityType.CREAKING, EntityType.COPPER_GOLEM,
                EntityType.BREEZE, EntityType.SNOW_GOLEM, EntityType.ALLAY, EntityType.VEX
        };
        List<Identifier> out = new ArrayList<>(types.length);
        for (EntityType<?> t : types) out.add(key(t));
        return out;
    }

    public static List<Identifier> getRecommendedLegDonors() {
        EntityType<?>[] types = {
                EntityType.SPIDER, EntityType.CAVE_SPIDER, EntityType.ENDERMAN, EntityType.IRON_GOLEM,
                EntityType.WARDEN, EntityType.CREEPER, EntityType.PIG, EntityType.CHICKEN,
                EntityType.STRIDER, EntityType.HORSE, EntityType.CAMEL, EntityType.RAVAGER,
                EntityType.WOLF, EntityType.FOX, EntityType.FROG, EntityType.RABBIT,
                EntityType.ZOMBIE, EntityType.SKELETON
        };
        List<Identifier> out = new ArrayList<>(types.length);
        for (EntityType<?> t : types) out.add(key(t));
        return out;
    }

    public static List<ChimeraSpec> getStarterRecipes() {
        Map<String, ChimeraSpec> map = new LinkedHashMap<>();
        map.put("spider_pig", new ChimeraSpec(
                "SpiderPig",
                key(EntityType.SPIDER),
                key(EntityType.PIG),
                null,
                null,
                null,
                key(EntityType.SPIDER),
                key(EntityType.PIG),
                key(EntityType.SPIDER)
        ));
        map.put("buff_spider_pig", new ChimeraSpec(
                "8-Leg Buff Pig",
                key(EntityType.PIG),
                null,
                key(EntityType.IRON_GOLEM),
                key(EntityType.SPIDER),
                null,
                key(EntityType.IRON_GOLEM),
                key(EntityType.SPIDER),
                key(EntityType.SPIDER)
        ));
        map.put("dragon_warden", new ChimeraSpec(
                "Dragon Warden",
                key(EntityType.WARDEN),
                null,
                null,
                null,
                key(EntityType.ENDER_DRAGON),
                key(EntityType.CREEPER),
                key(EntityType.WARDEN),
                key(EntityType.BLAZE)
        ));
        map.put("ender_creeper", new ChimeraSpec(
                "Ender Creeper",
                key(EntityType.CREEPER),
                null,
                key(EntityType.WARDEN),
                key(EntityType.ENDERMAN),
                null,
                key(EntityType.CREEPER),
                key(EntityType.ENDERMAN),
                key(EntityType.ENDERMAN)
        ));
        map.put("laser_axolotl", new ChimeraSpec(
                "Laser Axolotl",
                key(EntityType.AXOLOTL),
                null,
                null,
                key(EntityType.CHICKEN),
                key(EntityType.PHANTOM),
                key(EntityType.GUARDIAN),
                key(EntityType.ENDERMAN),
                key(EntityType.AXOLOTL)
        ));
        map.put("golem_chicken", new ChimeraSpec(
                "Golem Chicken",
                key(EntityType.CHICKEN),
                key(EntityType.VILLAGER),
                key(EntityType.IRON_GOLEM),
                key(EntityType.IRON_GOLEM),
                key(EntityType.BLAZE),
                key(EntityType.IRON_GOLEM),
                key(EntityType.BLAZE),
                key(EntityType.BLAZE)
        ));
        return Collections.unmodifiableList(new ArrayList<>(map.values()));
    }

    private static Identifier key(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChimeraSpec other)) return false;
        return Objects.equals(bodyId, other.bodyId)
                && Objects.equals(headId, other.headId)
                && Objects.equals(armsId, other.armsId)
                && Objects.equals(legsId, other.legsId)
                && Objects.equals(wingsId, other.wingsId)
                && Objects.equals(primarySkillId, other.primarySkillId)
                && Objects.equals(secondarySkillId, other.secondarySkillId)
                && Objects.equals(passiveDonorId, other.passiveDonorId)
                && Objects.equals(name, other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, bodyId, headId, armsId, legsId, wingsId, primarySkillId, secondarySkillId, passiveDonorId);
    }
}
