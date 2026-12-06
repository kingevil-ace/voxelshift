package com.darkhunter.voxelshift.morph;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;

public record EntityDisguiseData(
        Kind kind,
        ResourceLocation entityTypeId,
        BlockState blockState,
        String playerName,
        String chimeraSpec,
        float scale
) {
    public enum Kind {
        NONE(0),
        MOB(1),
        BLOCK(2),
        PLAYER(3),
        SKIN_IMPRINT(4),
        CHIMERA(5);

        public final int id;
        Kind(int id) { this.id = id; }

        public static Kind byId(int id) {
            Kind[] vals = values();
            return (id >= 0 && id < vals.length) ? vals[id] : NONE;
        }
    }

    public static final EntityDisguiseData NONE =
            new EntityDisguiseData(Kind.NONE, null, Blocks.AIR.defaultBlockState(), "", "", 1.0F);

    public EntityDisguiseData(Kind kind, ResourceLocation entityTypeId, BlockState blockState, String playerName) {
        this(kind, entityTypeId, blockState, playerName, "", 1.0F);
    }

    public static EntityDisguiseData mob(ResourceLocation entityTypeId) {
        return mob(entityTypeId, 1.0F);
    }

    public static EntityDisguiseData mob(ResourceLocation entityTypeId, float scale) {
        if (entityTypeId == null) return NONE;
        return new EntityDisguiseData(Kind.MOB, entityTypeId, Blocks.AIR.defaultBlockState(), "", "", sanitizeScale(scale));
    }

    public static EntityDisguiseData block(BlockState state) {
        return block(state, 1.0F);
    }

    public static EntityDisguiseData block(BlockState state, float scale) {
        if (state == null || state.isAir()) return NONE;
        return new EntityDisguiseData(Kind.BLOCK, null, state, "", "", sanitizeScale(scale));
    }

    public static EntityDisguiseData player(String username) {
        return player(username, 1.0F);
    }

    public static EntityDisguiseData player(String username, float scale) {
        String clean = MorphData.sanitizePlayerName(username);
        if (clean.isEmpty()) return NONE;
        return new EntityDisguiseData(Kind.PLAYER, null, Blocks.AIR.defaultBlockState(), clean, "", sanitizeScale(scale));
    }

    public static EntityDisguiseData skinImprint(String username) {
        String clean = MorphData.sanitizePlayerName(username);
        if (clean.isEmpty()) return NONE;
        return new EntityDisguiseData(Kind.SKIN_IMPRINT, null, Blocks.AIR.defaultBlockState(), clean, "", 1.0F);
    }

    public static EntityDisguiseData chimera(String encodedSpec, float scale) {
        if (encodedSpec == null || encodedSpec.isBlank()) return NONE;
        ChimeraSpec parsed = ChimeraSpec.decode(encodedSpec);
        if (parsed == null || parsed.resolveBody() == null) return NONE;
        return new EntityDisguiseData(Kind.CHIMERA, parsed.bodyId(), Blocks.AIR.defaultBlockState(),
                "", parsed.encode(), sanitizeScale(scale));
    }

    public static EntityDisguiseData fromPlayerMorph(MorphData morph, String fallbackUsername) {
        if (morph == null || morph.isHuman()) {
            return player(fallbackUsername, morph != null ? morph.morphScale() : 1.0F);
        }
        float sc = sanitizeScale(morph.morphScale());
        if (morph.isChimera() && morph.resolveChimera() != null) {
            return chimera(morph.chimeraSpec(), sc);
        }
        if (morph.isPlayerDisguise()) {
            return player(morph.playerName(), sc);
        }
        if (morph.isBlock()) {
            return block(morph.blockState(), sc);
        }
        if (morph.isMob() && morph.entityTypeId() != null) {
            return mob(morph.entityTypeId(), sc);
        }
        return player(fallbackUsername, sc);
    }

    public static float sanitizeScale(float s) {
        return MorphData.sanitizeScale(s);
    }

    public EntityDisguiseData withScale(float newScale) {
        return new EntityDisguiseData(kind, entityTypeId, blockState, playerName, chimeraSpec, sanitizeScale(newScale));
    }

    public boolean isActive() {
        return kind != Kind.NONE;
    }

    public boolean isNaturalSelfOf(net.minecraft.world.entity.LivingEntity entity) {
        return entity != null
                && kind == Kind.MOB
                && resolveEntityType() == entity.getType()
                && Math.abs(scale - 1.0F) <= 0.00005F;
    }

    public boolean altersHitbox() {
        return kind == Kind.MOB || kind == Kind.BLOCK || kind == Kind.PLAYER || kind == Kind.CHIMERA;
    }

    public EntityType<?> resolveEntityType() {
        if ((kind != Kind.MOB && kind != Kind.CHIMERA) || entityTypeId == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(entityTypeId)) {
            return null;
        }
        EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.get(entityTypeId);
        return t == EntityType.PLAYER ? null : t;
    }

    public ChimeraSpec resolveChimera() {
        if (kind != Kind.CHIMERA || chimeraSpec == null || chimeraSpec.isBlank()) return null;
        return ChimeraSpec.decode(chimeraSpec);
    }

    public EntityDimensions computeDimensions(Pose pose) {
        if (!altersHitbox()) return null;
        float sc = sanitizeScale(scale);
        EntityDimensions base = switch (kind) {
            case PLAYER -> (pose == Pose.CROUCHING
                    ? EntityDimensions.scalable(0.6F, 1.5F).withEyeHeight(1.27F)
                    : EntityDimensions.scalable(0.6F, 1.8F).withEyeHeight(1.62F));
            case BLOCK -> EntityDimensions.scalable(0.94F, 0.96F).withEyeHeight(0.75F);
            case MOB -> {
                EntityType<?> t = resolveEntityType();
                if (t == null) yield null;
                EntityDimensions d = t.getDimensions();
                if (t == EntityType.SLIME || t == EntityType.MAGMA_CUBE ) {
                    yield d.scale(2.0F);
                }
                yield d;
            }
            case CHIMERA -> {
                ChimeraSpec ch = resolveChimera();
                EntityType<?> bt = ch != null ? ch.resolveBody() : resolveEntityType();
                if (bt == null) yield null;
                EntityDimensions bd = bt.getDimensions();
                EntityType<?> lt = ch != null ? ch.resolveLegs() : null;
                if (lt != null) {
                    EntityDimensions ld = lt.getDimensions();
                    float w = Math.max(bd.width(), ld.width() * 0.85F);
                    float h = Math.max(bd.height(), ld.height() * 0.92F);
                    yield EntityDimensions.scalable(w, h).withEyeHeight(h * 0.82F);
                }
                yield bd;
            }
            default -> null;
        };
        if (base == null) return null;
        float phys = MorphData.clampPhysicalScale(sc);
        return Math.abs(phys - 1.0F) > 0.01F ? base.scale(phys) : base;
    }

    public String describe() {
        String sfx = Math.abs(scale - 1.0F) > 0.05F ? String.format(Locale.US, " (%.2fx)", scale) : "";
        return switch (kind) {
            case NONE -> "None";
            case MOB -> {
                EntityType<?> t = resolveEntityType();
                yield (t != null ? t.getDescription().getString() : String.valueOf(entityTypeId)) + sfx;
            }
            case BLOCK -> (blockState != null ? blockState.getBlock().getName().getString() : "Block") + sfx;
            case PLAYER -> "Player: " + playerName + sfx;
            case SKIN_IMPRINT -> "Skin Imprint: " + playerName;
            case CHIMERA -> {
                ChimeraSpec ch = resolveChimera();
                yield "Chimera: " + (ch != null ? ch.name() : "Hybrid") + sfx;
            }
        };
    }

    public String encodeWire() {
        String sfx = Math.abs(scale - 1.0F) > 0.0001F ? String.format(Locale.US, "@%.4f", scale) : "";
        return switch (kind) {
            case NONE -> "";
            case MOB -> "mob:" + (entityTypeId != null ? entityTypeId : "") + sfx;
            case BLOCK -> "block:" + (blockState != null ? BuiltInRegistries.BLOCK.getKey(blockState.getBlock()) : "") + sfx;
            case PLAYER -> "player:" + playerName + sfx;
            case SKIN_IMPRINT -> "skin:" + playerName;
            case CHIMERA -> "chimera:" + (chimeraSpec == null ? "" : chimeraSpec) + sfx;
        };
    }

    public static EntityDisguiseData decodeWire(String raw) {
        if (raw == null || raw.isBlank()) return NONE;
        String s = raw.trim();
        float sc = 1.0F;
        int at = s.lastIndexOf('@');
        if (at > 0) {
            try {
                sc = sanitizeScale(Float.parseFloat(s.substring(at + 1)));
                s = s.substring(0, at);
            } catch (NumberFormatException ignored) {
            }
        }
        int sep = s.indexOf(':');
        if (sep <= 0) return NONE;
        String prefix = s.substring(0, sep).toLowerCase(Locale.ROOT);
        String payload = s.substring(sep + 1).trim();
        if (payload.isEmpty()) return NONE;
        final float finalScale = sc;
        return switch (prefix) {
            case "mob" -> {
                ResourceLocation id = payload.contains(":") ? ResourceLocation.tryParse(payload) : ResourceLocation.withDefaultNamespace(payload);
                yield (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) ? mob(id, finalScale) : NONE;
            }
            case "block" -> {
                ResourceLocation id = payload.contains(":") ? ResourceLocation.tryParse(payload) : ResourceLocation.withDefaultNamespace(payload);
                Block b = (id != null && BuiltInRegistries.BLOCK.containsKey(id)) ? BuiltInRegistries.BLOCK.get(id) : Blocks.AIR;
                yield b != Blocks.AIR ? block(b.defaultBlockState(), finalScale) : NONE;
            }
            case "player" -> player(payload, finalScale);
            case "skin" -> skinImprint(payload);
            case "chimera" -> chimera(payload, finalScale);
            default -> NONE;
        };
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(kind.id);
        buf.writeBoolean(entityTypeId != null);
        if (entityTypeId != null) buf.writeResourceLocation(entityTypeId);
        buf.writeVarInt(Block.getId(blockState == null ? Blocks.AIR.defaultBlockState() : blockState));
        buf.writeUtf(playerName == null ? "" : playerName, 32);
        buf.writeUtf(chimeraSpec == null ? "" : chimeraSpec, 512);
        buf.writeFloat(sanitizeScale(scale));
    }

    public static EntityDisguiseData read(FriendlyByteBuf buf) {
        Kind kind = Kind.byId(buf.readVarInt());
        ResourceLocation eid = buf.readBoolean() ? buf.readResourceLocation() : null;
        BlockState bs = Block.stateById(buf.readVarInt());
        String pName = buf.readUtf(32);
        String chSpec = buf.readUtf(512);
        float sc = sanitizeScale(buf.readFloat());
        return new EntityDisguiseData(kind, eid, bs, pName, chSpec, sc);
    }
}
