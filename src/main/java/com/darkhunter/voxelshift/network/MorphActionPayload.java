package com.darkhunter.voxelshift.network;

import com.darkhunter.voxelshift.VoxelShiftMod;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public record MorphActionPayload(
        Action action,
        int blockStateId,
        ResourceLocation entityTypeId,
        float floatParam,
        String stringParam
) implements CustomPacketPayload {

    public enum Action {
        UNMORPH,
        SET_SWARM,
        SET_CUBE,
        MORPH_BLOCK,
        MORPH_MOB,
        MORPH_PACK,
        MORPH_PLAYER,
        MORPH_CHIMERA,
        APPLY_PRESET,
        SET_SCALE,
        TRIGGER_EMOTE,
        CARRY_OR_THROW,
        TOGGLE_ROTATION_LOCK,
        TOGGLE_GRID_SNAP,
        RELEASE_GRID_SNAP,
        ROTATE_OR_VARIANT,
        PRIMARY_SKILL,
        RELEASE_CHARGED_SKILL,
        SECONDARY_SKILL,
        TAUNT_VOICE,
        RANDOM_MORPH,
        RANDOM_CHIMERA,
        TOGGLE_CHAOS,
        SPAWN_DECOY,
        FLIP_PREVIOUS,
        EVOLVE_NEXT,
        ACTIVATE_OVERDRIVE,
        CHAMELEON_CAMO,
        ECHO_TOGGLE,
        SET_BRUSH_DISGUISE,
        TOOL_SHAPE_SWAP,
        TOOL_BODY_SWAP,
        TOOL_POSSESS_OR_EJECT,
        TOOL_UNIVERSAL_RIDE,
        TOOL_DISGUISE_MOB,
        TOOL_FUSE_MOB;

        public static Action byId(int id) {
            Action[] vals = values();
            return (id >= 0 && id < vals.length) ? vals[id] : UNMORPH;
        }
    }

    public static final Type<MorphActionPayload> TYPE = new Type<>(VoxelShiftMod.id("morph_action"));
    public static final StreamCodec<FriendlyByteBuf, MorphActionPayload> CODEC = StreamCodec.ofMember(
            MorphActionPayload::write,
            MorphActionPayload::read
    );

    public static MorphActionPayload simple(Action action) {
        return new MorphActionPayload(action, Block.getId(Blocks.AIR.defaultBlockState()), null, 0.0F, "");
    }

    public static MorphActionPayload morphBlock(BlockState state, float yaw) {
        return new MorphActionPayload(Action.MORPH_BLOCK, Block.getId(state), null, yaw, "");
    }

    public static MorphActionPayload morphMob(ResourceLocation entityTypeId) {
        return new MorphActionPayload(Action.MORPH_MOB, -1, entityTypeId, 0.0F, "");
    }

    public static MorphActionPayload morphMob(ResourceLocation entityTypeId, int variantIndex) {
        return new MorphActionPayload(Action.MORPH_MOB, variantIndex, entityTypeId, 0.0F, "");
    }

    public static MorphActionPayload cycleVariant(int step) {
        return new MorphActionPayload(Action.ROTATE_OR_VARIANT, step, null, 0.0F, "");
    }

    public static MorphActionPayload morphPack(String packId) {
        return new MorphActionPayload(Action.MORPH_PACK, 0, VoxelShiftMod.id(packId), 0.0F, packId == null ? "" : packId);
    }

    public static MorphActionPayload morphPlayer(String username) {
        return new MorphActionPayload(Action.MORPH_PLAYER, 0, null, 0.0F, username == null ? "" : username.trim());
    }

    public static MorphActionPayload morphChimera(ChimeraSpec spec, float scale) {
        return new MorphActionPayload(Action.MORPH_CHIMERA, 0, spec != null ? spec.bodyId() : null,
                scale, spec != null ? spec.encode() : "");
    }

    public static MorphActionPayload applyPreset(MorphPresetManager.MorphPreset preset, float yaw) {
        return new MorphActionPayload(Action.APPLY_PRESET, 0, null, yaw,
                preset != null ? preset.encodeWire() : "");
    }

    public static MorphActionPayload triggerEmote(MorphEmote emote) {
        return new MorphActionPayload(Action.TRIGGER_EMOTE, emote == null ? 0 : emote.id, null, 0.0F,
                emote == null ? "" : emote.key);
    }

    public static MorphActionPayload carryOrThrow(int targetEntityId) {
        return new MorphActionPayload(Action.CARRY_OR_THROW, targetEntityId, null, 0.0F, "");
    }

    public static MorphActionPayload setScale(float scale) {
        return new MorphActionPayload(Action.SET_SCALE, 0, null, scale, "");
    }

    public static MorphActionPayload releaseCharge(float chargeRatio) {
        return new MorphActionPayload(Action.RELEASE_CHARGED_SKILL, 0, null, chargeRatio, "");
    }

    public static MorphActionPayload withYaw(Action action, float yaw) {
        return new MorphActionPayload(action, 0, null, yaw, "");
    }

    public static MorphActionPayload setBrushDisguise(String disguiseWire) {
        return new MorphActionPayload(Action.SET_BRUSH_DISGUISE, 0, null, 0.0F, disguiseWire == null ? "" : disguiseWire);
    }

    public static MorphActionPayload toolAction(Action action, int targetEntityId, String param) {
        return new MorphActionPayload(action, targetEntityId, null, 0.0F, param == null ? "" : param);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(action.ordinal());
        buf.writeVarInt(blockStateId);
        buf.writeBoolean(entityTypeId != null);
        if (entityTypeId != null) {
            buf.writeResourceLocation(entityTypeId);
        }
        buf.writeFloat(floatParam);
        buf.writeUtf(stringParam == null ? "" : stringParam, 512);
    }

    public static MorphActionPayload read(FriendlyByteBuf buf) {
        Action action = Action.byId(buf.readVarInt());
        int stateId = buf.readVarInt();
        ResourceLocation entityId = buf.readBoolean() ? buf.readResourceLocation() : null;
        float param = buf.readFloat();
        String str = buf.readUtf(512);
        return new MorphActionPayload(action, stateId, entityId, param, str);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
