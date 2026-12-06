package com.darkhunter.voxelshift.morph;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

public final class MorphData {
    public static final float MIN_SCALE = 0.0001F;
    public static final float MAX_SCALE = 1024.0F;
    public static final float SLIDER_MIN_SCALE = 0.001F;
    public static final float SLIDER_MAX_SCALE = 256.0F;
    public static final float PHYSICAL_MIN_SCALE = 0.0625F;
    public static final float PHYSICAL_MAX_SCALE = 16.0F;

    public static final MorphData HUMAN = new MorphData(
            MorphMode.HUMAN,
            Blocks.AIR.defaultBlockState(),
            null,
            false,
            0.0F,
            false,
            0.0, 0.0, 0.0,
            0,
            false,
            0,
            0,
            0,
            "",
            "",
            1.0F,
            "",
            0,
            0,
            0
    );

    private final MorphMode mode;
    private final BlockState blockState;
    private final ResourceLocation entityTypeId;
    private final boolean rotationLocked;
    private final float lockedYaw;
    private final boolean gridSnapped;
    private final double snapX;
    private final double snapY;
    private final double snapZ;
    private final int variantIndex;
    private final boolean specialToggle;
    private final int primaryCooldownTicks;
    private final int secondaryCooldownTicks;
    private final int transitionEpoch;
    private final String packId;
    private final String playerName;
    private final float morphScale;
    private final String chimeraSpec;
    private final int emoteId;
    private final int emoteTicks;
    private final int carriedEntityId;
    private final ResourceLocation possessedHostTypeId;

    private transient ChimeraSpec cachedChimera;
    private transient boolean chimeraParsed;

    public MorphData(
            MorphMode mode,
            BlockState blockState,
            ResourceLocation entityTypeId,
            boolean rotationLocked,
            float lockedYaw,
            boolean gridSnapped,
            double snapX,
            double snapY,
            double snapZ,
            int variantIndex,
            boolean specialToggle,
            int primaryCooldownTicks,
            int secondaryCooldownTicks,
            int transitionEpoch
    ) {
        this(mode, blockState, entityTypeId, rotationLocked, lockedYaw, gridSnapped,
                snapX, snapY, snapZ, variantIndex, specialToggle,
                primaryCooldownTicks, secondaryCooldownTicks, transitionEpoch,
                "", "", 1.0F, "", 0, 0, 0);
    }

    public MorphData(
            MorphMode mode,
            BlockState blockState,
            ResourceLocation entityTypeId,
            boolean rotationLocked,
            float lockedYaw,
            boolean gridSnapped,
            double snapX,
            double snapY,
            double snapZ,
            int variantIndex,
            boolean specialToggle,
            int primaryCooldownTicks,
            int secondaryCooldownTicks,
            int transitionEpoch,
            String packId
    ) {
        this(mode, blockState, entityTypeId, rotationLocked, lockedYaw, gridSnapped,
                snapX, snapY, snapZ, variantIndex, specialToggle,
                primaryCooldownTicks, secondaryCooldownTicks, transitionEpoch,
                packId, "", 1.0F, "", 0, 0, 0);
    }

    public MorphData(
            MorphMode mode,
            BlockState blockState,
            ResourceLocation entityTypeId,
            boolean rotationLocked,
            float lockedYaw,
            boolean gridSnapped,
            double snapX,
            double snapY,
            double snapZ,
            int variantIndex,
            boolean specialToggle,
            int primaryCooldownTicks,
            int secondaryCooldownTicks,
            int transitionEpoch,
            String packId,
            String playerName,
            float morphScale
    ) {
        this(mode, blockState, entityTypeId, rotationLocked, lockedYaw, gridSnapped,
                snapX, snapY, snapZ, variantIndex, specialToggle,
                primaryCooldownTicks, secondaryCooldownTicks, transitionEpoch,
                packId, playerName, morphScale, "", 0, 0, 0);
    }

    public MorphData(
            MorphMode mode,
            BlockState blockState,
            ResourceLocation entityTypeId,
            boolean rotationLocked,
            float lockedYaw,
            boolean gridSnapped,
            double snapX,
            double snapY,
            double snapZ,
            int variantIndex,
            boolean specialToggle,
            int primaryCooldownTicks,
            int secondaryCooldownTicks,
            int transitionEpoch,
            String packId,
            String playerName,
            float morphScale,
            String chimeraSpec,
            int emoteId,
            int emoteTicks,
            int carriedEntityId
    ) {
        this(mode, blockState, entityTypeId, rotationLocked, lockedYaw, gridSnapped,
                snapX, snapY, snapZ, variantIndex, specialToggle,
                primaryCooldownTicks, secondaryCooldownTicks, transitionEpoch,
                packId, playerName, morphScale, chimeraSpec, emoteId, emoteTicks, carriedEntityId, null);
    }

    public MorphData(
            MorphMode mode,
            BlockState blockState,
            ResourceLocation entityTypeId,
            boolean rotationLocked,
            float lockedYaw,
            boolean gridSnapped,
            double snapX,
            double snapY,
            double snapZ,
            int variantIndex,
            boolean specialToggle,
            int primaryCooldownTicks,
            int secondaryCooldownTicks,
            int transitionEpoch,
            String packId,
            String playerName,
            float morphScale,
            String chimeraSpec,
            int emoteId,
            int emoteTicks,
            int carriedEntityId,
            ResourceLocation possessedHostTypeId
    ) {
        this.mode = mode == null ? MorphMode.HUMAN : mode;
        this.blockState = blockState == null ? Blocks.AIR.defaultBlockState() : blockState;
        this.entityTypeId = entityTypeId;
        this.rotationLocked = rotationLocked;
        this.lockedYaw = wrapYaw(lockedYaw);
        this.gridSnapped = gridSnapped;
        this.snapX = snapX;
        this.snapY = snapY;
        this.snapZ = snapZ;
        this.variantIndex = variantIndex;
        this.specialToggle = specialToggle;
        this.primaryCooldownTicks = Math.max(0, primaryCooldownTicks);
        this.secondaryCooldownTicks = Math.max(0, secondaryCooldownTicks);
        this.transitionEpoch = transitionEpoch;
        this.packId = packId == null ? "" : packId;
        this.playerName = sanitizePlayerName(playerName);
        this.morphScale = sanitizeScale(morphScale);
        this.chimeraSpec = chimeraSpec == null ? "" : (chimeraSpec.length() > 320 ? chimeraSpec.substring(0, 320) : chimeraSpec);
        this.emoteId = emoteId;
        this.emoteTicks = emoteTicks;
        this.carriedEntityId = Math.max(0, carriedEntityId);
        this.possessedHostTypeId = possessedHostTypeId;
    }

    public static float sanitizeScale(float raw) {
        if (!Float.isFinite(raw)) return 1.0F;
        if (raw < MIN_SCALE) return MIN_SCALE;
        return Mth.clamp(raw, MIN_SCALE, MAX_SCALE);
    }

    public static float clampPhysicalScale(float raw) {
        return Mth.clamp(sanitizeScale(raw), PHYSICAL_MIN_SCALE, PHYSICAL_MAX_SCALE);
    }

    public static String formatScale(float raw) {
        float sc = sanitizeScale(raw);
        String s;
        if (sc >= 100.0F) {
            s = String.format(java.util.Locale.US, "%.1f", sc);
        } else if (sc >= 10.0F) {
            s = String.format(java.util.Locale.US, "%.2f", sc);
        } else if (sc >= 0.1F) {
            s = String.format(java.util.Locale.US, "%.2f", sc);
        } else if (sc >= 0.001F) {
            s = String.format(java.util.Locale.US, "%.3f", sc);
        } else {
            s = String.format(java.util.Locale.US, "%.4f", sc);
        }
        if (s.indexOf('.') >= 0) {
            int end = s.length();
            while (end > 0 && s.charAt(end - 1) == '0') end--;
            if (end > 0 && s.charAt(end - 1) == '.') end--;
            s = s.substring(0, end);
        }
        return s;
    }

    public static String sanitizePlayerName(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.length() > 16) trimmed = trimmed.substring(0, 16);
        return trimmed;
    }

    public static float wrapYaw(float yaw) {
        float y = yaw % 360.0F;
        if (y < 0.0F) y += 360.0F;
        return y;
    }

    public MorphMode mode() { return mode; }
    public BlockState blockState() { return blockState; }
    public ResourceLocation entityTypeId() { return entityTypeId; }
    public boolean rotationLocked() { return rotationLocked; }
    public float lockedYaw() { return lockedYaw; }
    public boolean gridSnapped() { return gridSnapped; }
    public double snapX() { return snapX; }
    public double snapY() { return snapY; }
    public double snapZ() { return snapZ; }
    public int variantIndex() { return variantIndex; }
    public boolean specialToggle() { return specialToggle; }
    public int primaryCooldownTicks() { return primaryCooldownTicks; }
    public int secondaryCooldownTicks() { return secondaryCooldownTicks; }
    public int transitionEpoch() { return transitionEpoch; }
    public String packId() { return packId; }
    public String playerName() { return playerName; }
    public float morphScale() { return morphScale; }
    public String chimeraSpec() { return chimeraSpec; }
    public int emoteId() { return emoteId; }
    public int emoteTicks() { return emoteTicks; }
    public int carriedEntityId() { return carriedEntityId; }
    public ResourceLocation possessedHostTypeId() { return possessedHostTypeId; }
    public boolean hasPossessedHost() { return possessedHostTypeId != null; }

    public EntityType<?> resolvePossessedHostType() {
        if (possessedHostTypeId == null) return null;
        EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.get(possessedHostTypeId);
        return (t != null && t != EntityType.PLAYER) ? t : null;
    }

    public EntityType<?> resolveGameplayEntityType() {
        EntityType<?> host = resolvePossessedHostType();
        if (host != null) return host;
        return resolveEntityType();
    }

    public EntityType<?> resolveLocomotionEntityType() {
        if (isMob()) return resolveEntityType();
        return null;
    }

    public boolean hasGameplayMob() {
        return resolveGameplayEntityType() != null && (hasPossessedHost() || isMob());
    }

    public MorphEmote activeEmote() {
        return (emoteId > 0 && (emoteTicks < 0 || emoteTicks > 0)) ? MorphEmote.byId(emoteId) : MorphEmote.NONE;
    }

    public boolean hasActiveEmote() {
        return activeEmote() != MorphEmote.NONE;
    }

    public boolean isCarryingEntity() {
        return carriedEntityId > 0;
    }

    public boolean hasCustomScale() { return Math.abs(morphScale - 1.0F) > 0.00005F; }
    public boolean isPack() { return isMob() && !packId.isEmpty(); }
    public MorphPackRegistry.MorphPack resolvePack() { return isPack() ? MorphPackRegistry.get(packId) : null; }

    public boolean isChimera() { return isMob() && !chimeraSpec.isEmpty(); }

    public ChimeraSpec resolveChimera() {
        if (!isChimera()) return null;
        if (!chimeraParsed) {
            cachedChimera = ChimeraSpec.decode(chimeraSpec);
            chimeraParsed = true;
        }
        return cachedChimera;
    }

    public EntityType<?> resolveEntityType() {
        if (entityTypeId == null) return null;
        return BuiltInRegistries.ENTITY_TYPE.get(entityTypeId);
    }

    public boolean isHuman() { return mode == MorphMode.HUMAN; }
    public boolean isDefaultHuman() { return isHuman() && !hasCustomScale() && !hasActiveEmote() && !isCarryingEntity(); }
    public boolean isBlock() { return mode == MorphMode.BLOCK && !blockState.isAir(); }
    public boolean isMob() { return mode == MorphMode.MOB && entityTypeId != null; }
    public boolean isPlayerDisguise() { return mode == MorphMode.PLAYER && !playerName.isEmpty(); }
    public boolean isDisguised() { return isBlock() || isMob() || isPlayerDisguise(); }
    public boolean isParticleOnly() { return mode.isParticleOnly(); }

    public boolean isSilverfishBurrowed() {
        return isMob() && !isChimera() && specialToggle && gridSnapped && resolveEntityType() == EntityType.SILVERFISH;
    }

    public boolean sameFormAs(MorphData other) {
        if (other == null) return false;
        if (this.mode != other.mode) return false;
        if (!Objects.equals(this.possessedHostTypeId, other.possessedHostTypeId)) return false;
        if (this.mode == MorphMode.BLOCK) {
            return Objects.equals(this.blockState, other.blockState);
        }
        if (this.mode == MorphMode.MOB) {
            return Objects.equals(this.entityTypeId, other.entityTypeId)
                    && Objects.equals(this.packId, other.packId)
                    && Objects.equals(this.chimeraSpec, other.chimeraSpec);
        }
        if (this.mode == MorphMode.PLAYER) {
            return this.playerName.equalsIgnoreCase(other.playerName);
        }
        return true;
    }

    public MorphData withPossessionContext(String skinPlayerNameOrKeep, ResourceLocation hostTypeId) {
        String pName = skinPlayerNameOrKeep != null ? skinPlayerNameOrKeep : this.playerName;
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, pName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                hostTypeId
        );
    }

    public MorphData withBlockState(BlockState newState, boolean bumpTransition) {
        return new MorphData(
                MorphMode.BLOCK, newState, null,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                0, false, 0, 0,
                bumpTransition ? this.transitionEpoch + 1 : this.transitionEpoch,
                "", "", this.morphScale, "", 0, 0, 0, this.possessedHostTypeId
        );
    }

    public MorphData withRotationLock(boolean locked, float yaw) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                locked, yaw,
                locked && this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withGridSnap(boolean snapped, double x, double y, double z, float yaw) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                snapped || this.rotationLocked, yaw,
                snapped, x, y, z,
                this.variantIndex, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withVariant(int variant) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                variant, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withSpecialToggle(boolean toggle) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, toggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withVariantAndToggle(int variant, boolean toggle) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                variant, toggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withScale(float scale) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, sanitizeScale(scale),
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withEmote(int newEmoteId, int newEmoteTicks) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, newEmoteId, newEmoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData withCarriedEntity(int entityId) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                this.primaryCooldownTicks, this.secondaryCooldownTicks,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, Math.max(0, entityId),
                this.possessedHostTypeId
        );
    }

    public MorphData withCooldowns(int primary, int secondary) {
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                primary, secondary,
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, this.emoteId, this.emoteTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public MorphData tickCooldowns() {
        boolean cdTick = primaryCooldownTicks > 0 || secondaryCooldownTicks > 0;
        boolean emTick = emoteId > 0 && emoteTicks > 0;
        if (!cdTick && !emTick) return this;
        int nextEmTicks = emTick ? Math.max(0, emoteTicks - 1) : emoteTicks;
        int nextEmId = (emTick && nextEmTicks == 0) ? 0 : emoteId;
        return new MorphData(
                this.mode, this.blockState, this.entityTypeId,
                this.rotationLocked, this.lockedYaw,
                this.gridSnapped, this.snapX, this.snapY, this.snapZ,
                this.variantIndex, this.specialToggle,
                Math.max(0, primaryCooldownTicks - 1), Math.max(0, secondaryCooldownTicks - 1),
                this.transitionEpoch, this.packId, this.playerName, this.morphScale,
                this.chimeraSpec, nextEmId, nextEmTicks, this.carriedEntityId,
                this.possessedHostTypeId
        );
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(mode.id);
        buf.writeVarInt(Block.getId(blockState));
        buf.writeBoolean(entityTypeId != null);
        if (entityTypeId != null) {
            buf.writeResourceLocation(entityTypeId);
        }
        buf.writeBoolean(rotationLocked);
        buf.writeFloat(lockedYaw);
        buf.writeBoolean(gridSnapped);
        buf.writeDouble(snapX);
        buf.writeDouble(snapY);
        buf.writeDouble(snapZ);
        buf.writeVarInt(variantIndex);
        buf.writeBoolean(specialToggle);
        buf.writeVarInt(primaryCooldownTicks);
        buf.writeVarInt(secondaryCooldownTicks);
        buf.writeVarInt(transitionEpoch);
        buf.writeUtf(packId, 64);
        buf.writeUtf(playerName, 32);
        buf.writeFloat(morphScale);
        buf.writeUtf(chimeraSpec, 320);
        buf.writeVarInt(emoteId);
        buf.writeVarInt(emoteTicks);
        buf.writeVarInt(carriedEntityId);
        buf.writeBoolean(possessedHostTypeId != null);
        if (possessedHostTypeId != null) {
            buf.writeResourceLocation(possessedHostTypeId);
        }
    }

    public static MorphData read(FriendlyByteBuf buf) {
        MorphMode mode = MorphMode.byId(buf.readVarInt());
        BlockState state = Block.stateById(buf.readVarInt());
        ResourceLocation entityId = buf.readBoolean() ? buf.readResourceLocation() : null;
        boolean rotLocked = buf.readBoolean();
        float lockedYaw = buf.readFloat();
        boolean snapped = buf.readBoolean();
        double sx = buf.readDouble();
        double sy = buf.readDouble();
        double sz = buf.readDouble();
        int variant = buf.readVarInt();
        boolean special = buf.readBoolean();
        int pCd = buf.readVarInt();
        int sCd = buf.readVarInt();
        int epoch = buf.readVarInt();
        String pack = buf.readUtf(64);
        String pName = buf.readUtf(32);
        float scale = buf.readFloat();
        String chimera = buf.readUtf(320);
        int emId = buf.readVarInt();
        int emTicks = buf.readVarInt();
        int carriedId = buf.readVarInt();
        ResourceLocation hostId = buf.readBoolean() ? buf.readResourceLocation() : null;
        return new MorphData(mode, state, entityId, rotLocked, lockedYaw, snapped, sx, sy, sz,
                variant, special, pCd, sCd, epoch, pack, pName, scale, chimera, emId, emTicks, carriedId, hostId);
    }
}
