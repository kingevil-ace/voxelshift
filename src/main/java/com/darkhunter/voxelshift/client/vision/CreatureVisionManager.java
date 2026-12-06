package com.darkhunter.voxelshift.client.vision;

import com.darkhunter.voxelshift.client.mixin.GameRendererInvoker;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;

public final class CreatureVisionManager {

    public enum VisionKind {
        NONE("Normal Sight", null),
        MOJANG_CREEPER("Creeper Thermal Vision (Mojang)", Identifier.withDefaultNamespace("creeper")),
        MOJANG_SPIDER("Spider 8-Eye Compound Vision (Mojang)", Identifier.withDefaultNamespace("spider")),
        MOJANG_ENDERMAN("Enderman Inverted Void Vision (Mojang)", Identifier.withDefaultNamespace("invert")),
        WARDEN_BLIND_SONAR("Warden Blindness + Sculk Sonar", null),
        BAT_ECHOLOCATION("Bat Ultrasonic Echolocation", null),
        CREAKING_PALE_MIST("Creaking Pale Garden Mist", null),
        SNOW_GOLEM_PUMPKIN("Snow Golem Carved Pumpkin", null),
        SHULKER_SHELL_SLIT("Shulker Shell Visor", null),
        NETHER_THERMAL("Nether Thermal Sight", null),
        DRAGON_VOID("Ender Dragon Void Sight", null),
        WITHER_SOUL("Wither Necrotic Soul Sight", null),
        GUARDIAN_PRISMARINE("Guardian Prismarine Optics", null),
        GLOW_SQUID_BIO("Glow Squid Bioluminescent Sight", null),
        AQUATIC_CLEAR("Aquatic Hydro-Clarity Lens", null),
        BEE_AMBER("Bee Compound Honey Vision", null),
        ZOMBIE_ROT("Undead Rot Vision", null),
        SKELETON_HOLLOW("Skeleton Hollow Sight", null),
        STRAY_FROST("Stray Glacial Sight", null),
        BOGGED_VENOM("Bogged Toxic Swamp Sight", null),
        PARCHED_DESERT("Parched Desert Heat Sight", null),
        PHANTOM_MIDNIGHT("Phantom Midnight Predator Sight", null),
        NOCTURNAL_PREDATOR("Nocturnal Predator Sight", null),
        ARCANE_MYSTIC("Arcane Alchemical Sight", null),
        GOLEM_VISOR("Construct Visor", null),
        BURROW_TUNNEL("Burrower Tunnel Vision", null);

        public final String displayName;
        public final Identifier mojangPostEffect;

        VisionKind(String displayName, Identifier mojangPostEffect) {
            this.displayName = displayName;
            this.mojangPostEffect = mojangPostEffect;
        }
    }

    private static Identifier activeManagedPostEffect = null;

    public static VisionKind resolveVision(MorphData data) {
        if (data == null || !data.isMob()) return VisionKind.NONE;
        EntityType<?> type = data.resolveEntityType();
        if (data.isChimera() && data.resolveChimera() != null) {
            EntityType<?> headDonor = data.resolveChimera().resolveHead();
            if (headDonor != null) {
                type = headDonor;
            }
        }
        if (type == null) return VisionKind.NONE;

        MorphPackRegistry.MorphPack pack = data.resolvePack();

        if (pack != null && pack.baseEntity() == EntityType.SPIDER) {
            return VisionKind.MOJANG_SPIDER;
        }

        if (type == EntityType.CREEPER) return VisionKind.MOJANG_CREEPER;
        if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) return VisionKind.MOJANG_SPIDER;
        if (type == EntityType.ENDERMAN) return VisionKind.MOJANG_ENDERMAN;

        if (type == EntityType.WARDEN) return VisionKind.WARDEN_BLIND_SONAR;
        if (type == EntityType.BAT) return VisionKind.BAT_ECHOLOCATION;
        if (type == EntityType.CREAKING) return VisionKind.CREAKING_PALE_MIST;
        if (type == EntityType.SNOW_GOLEM) {

            return data.specialToggle() ? VisionKind.NONE : VisionKind.SNOW_GOLEM_PUMPKIN;
        }
        if (type == EntityType.SHULKER) return VisionKind.SHULKER_SHELL_SLIT;

        if (type == EntityType.ENDER_DRAGON) return VisionKind.DRAGON_VOID;
        if (type == EntityType.WITHER) return VisionKind.WITHER_SOUL;

        if (type == EntityType.BLAZE || type == EntityType.GHAST || type == EntityType.MAGMA_CUBE
                || type == EntityType.STRIDER || type == EntityType.WITHER_SKELETON
                || type == EntityType.ZOMBIFIED_PIGLIN || type == EntityType.PIGLIN
                || type == EntityType.PIGLIN_BRUTE || type == EntityType.HOGLIN) {
            return VisionKind.NETHER_THERMAL;
        }

        if (type == EntityType.GUARDIAN || type == EntityType.ELDER_GUARDIAN) return VisionKind.GUARDIAN_PRISMARINE;
        if (type == EntityType.GLOW_SQUID) return VisionKind.GLOW_SQUID_BIO;
        if (type == EntityType.DOLPHIN || type == EntityType.DROWNED || type == EntityType.NAUTILUS
                || type == EntityType.ZOMBIE_NAUTILUS || type == EntityType.AXOLOTL || type == EntityType.SQUID
                || type == EntityType.PUFFERFISH || type == EntityType.COD || type == EntityType.SALMON
                || type == EntityType.TROPICAL_FISH || type == EntityType.TADPOLE
                || type == EntityType.TURTLE || type == EntityType.FROG) {
            return VisionKind.AQUATIC_CLEAR;
        }

        if (type == EntityType.BEE) return VisionKind.BEE_AMBER;
        if (type == EntityType.STRAY) return VisionKind.STRAY_FROST;
        if (type == EntityType.BOGGED) return VisionKind.BOGGED_VENOM;
        if (type == EntityType.PARCHED) return VisionKind.PARCHED_DESERT;
        if (type == EntityType.SKELETON || type == EntityType.SKELETON_HORSE) return VisionKind.SKELETON_HOLLOW;
        if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.HUSK
                || type == EntityType.CAMEL_HUSK || type == EntityType.ZOMBIE_HORSE
                || type == EntityType.ZOGLIN || type == EntityType.GIANT) {
            return VisionKind.ZOMBIE_ROT;
        }
        if (type == EntityType.PHANTOM) return VisionKind.PHANTOM_MIDNIGHT;
        if (type == EntityType.CAT || type == EntityType.OCELOT || type == EntityType.WOLF || type == EntityType.FOX) {
            return VisionKind.NOCTURNAL_PREDATOR;
        }
        if (type == EntityType.WITCH || type == EntityType.ILLUSIONER || type == EntityType.EVOKER
                || type == EntityType.VEX || type == EntityType.ALLAY) {
            return VisionKind.ARCANE_MYSTIC;
        }
        if (type == EntityType.IRON_GOLEM || type == EntityType.COPPER_GOLEM) return VisionKind.GOLEM_VISOR;
        if (type == EntityType.SILVERFISH || type == EntityType.ENDERMITE) return VisionKind.BURROW_TUNNEL;

        MobProfile profile = MobProfileRegistry.get(type);
        if (profile.category == MobProfile.Category.AQUATIC) return VisionKind.AQUATIC_CLEAR;
        if (profile.has(MobProfile.Trait.FIRE_IMMUNE)) return VisionKind.NETHER_THERMAL;
        if (profile.has(MobProfile.Trait.NIGHT_VISION)) return VisionKind.NOCTURNAL_PREDATOR;
        return VisionKind.NONE;
    }

    public static VisionKind getActiveLocalVision() {
        if (!VoxelShiftConfig.get().enableCreatureVision) return VisionKind.NONE;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return VisionKind.NONE;
        return resolveVision(MorphManager.getClient(mc.player.getUUID()));
    }

    public static void tickPostEffect(Minecraft mc) {
        if (mc == null || mc.gameRenderer == null) return;
        GameRenderer gr = mc.gameRenderer;

        if (mc.player == null || mc.level == null || !VoxelShiftConfig.get().enableCreatureVision) {
            clearManagedPostEffect(gr);
            return;
        }

        VisionKind kind = getActiveLocalVision();
        Identifier desired = kind.mojangPostEffect;

        if (desired != null) {
            if (!Objects.equals(gr.currentPostEffect(), desired)) {
                ((GameRendererInvoker) gr).voxelshift$setPostEffect(desired);
            }
            activeManagedPostEffect = desired;
        } else {
            clearManagedPostEffect(gr);
        }
    }

    public static void clearManagedPostEffect(GameRenderer gr) {
        if (activeManagedPostEffect != null && gr != null) {
            if (Objects.equals(gr.currentPostEffect(), activeManagedPostEffect)) {
                gr.clearPostEffect();
            }
            activeManagedPostEffect = null;
        }
    }

    public static void onDisconnect() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gameRenderer != null) {
            clearManagedPostEffect(mc.gameRenderer);
        }
        activeManagedPostEffect = null;
    }

    public static void applyVisionFog(FogData data, Camera camera, ClientLevel level) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !VoxelShiftConfig.get().enableCreatureVision) return;

        Player player = mc.player;
        MorphData morph = MorphManager.getClient(player.getUUID());
        if (!morph.isMob()) return;
        VisionKind kind = resolveVision(morph);
        float time = (player.tickCount) * 0.06F;

        switch (kind) {
            case WARDEN_BLIND_SONAR -> {

                float pulse = 0.75F * Mth.sin(time * 1.4F);
                data.environmentalStart = 0.0F;
                data.environmentalEnd = 5.4F + pulse;
                data.renderDistanceStart = 0.0F;
                data.renderDistanceEnd = 6.8F + pulse;
                data.skyEnd = 5.5F;
                data.cloudEnd = 5.5F;
                data.color.set(0.012F, 0.028F, 0.036F, 1.0F);
            }
            case BAT_ECHOLOCATION -> {

                data.environmentalStart = 1.5F;
                data.environmentalEnd = Math.min(data.environmentalEnd, 15.0F);
                data.renderDistanceEnd = Math.min(data.renderDistanceEnd, 18.0F);
                data.color.set(0.035F, 0.045F, 0.075F, 1.0F);
            }
            case CREAKING_PALE_MIST -> {

                data.environmentalStart = 2.0F;
                data.environmentalEnd = Math.min(data.environmentalEnd, 20.0F);
                data.color.set(0.42F, 0.44F, 0.46F, 1.0F);
            }
            case AQUATIC_CLEAR, GUARDIAN_PRISMARINE, GLOW_SQUID_BIO -> {

                if (player.isEyeInFluid(FluidTags.WATER)) {
                    data.environmentalStart = 4.0F;
                    data.environmentalEnd = Math.max(data.environmentalEnd, 78.0F);
                    data.renderDistanceEnd = Math.max(data.renderDistanceEnd, 78.0F);
                }
            }
            case NETHER_THERMAL -> {

                if (player.isEyeInFluid(FluidTags.LAVA)) {
                    data.environmentalStart = 2.0F;
                    data.environmentalEnd = Math.max(data.environmentalEnd, 40.0F);
                    data.renderDistanceEnd = Math.max(data.renderDistanceEnd, 40.0F);
                    data.color.set(0.68F, 0.24F, 0.05F, 1.0F);
                }
            }
            case BURROW_TUNNEL -> {
                data.environmentalEnd = Math.min(data.environmentalEnd, 22.0F);
            }
            default -> {

                if (player.isEyeInFluid(FluidTags.LAVA) && MorphPackRegistry.hasEffectiveTrait(morph, MobProfile.Trait.FIRE_IMMUNE)) {
                    data.environmentalEnd = Math.max(data.environmentalEnd, 36.0F);
                } else if (player.isEyeInFluid(FluidTags.WATER) && MorphPackRegistry.hasEffectiveTrait(morph, MobProfile.Trait.WATER_BREATHING)) {
                    data.environmentalEnd = Math.max(data.environmentalEnd, 64.0F);
                }
            }
        }
    }

    public static boolean shouldHighlightEntityForVision(Entity target) {
        if (target == null || !target.isAlive() || !(target instanceof LivingEntity)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || target == mc.player) return false;
        if (!VoxelShiftConfig.get().enableCreatureVision) return false;

        VisionKind kind = getActiveLocalVision();
        if (kind == VisionKind.WARDEN_BLIND_SONAR) {
            double dSq = target.distanceToSqr(mc.player);
            if (dSq > 26.0 * 26.0) return false;

            boolean moving = target.getDeltaMovement().lengthSqr() > 0.0012
                    || target.getX() != target.xOld || target.getZ() != target.zOld;
            return moving || dSq < 7.5 * 7.5;
        }
        if (kind == VisionKind.BAT_ECHOLOCATION) {
            return target.distanceToSqr(mc.player) <= 22.0 * 22.0;
        }
        if (kind == VisionKind.GUARDIAN_PRISMARINE && mc.player.isInWater()) {
            return target.isInWater() && target.distanceToSqr(mc.player) <= 28.0 * 28.0;
        }
        return false;
    }
}
