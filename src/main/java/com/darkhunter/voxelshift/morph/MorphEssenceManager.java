package com.darkhunter.voxelshift.morph;

import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.item.VoxelShiftItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.Locale;

public final class MorphEssenceManager {
    public static final String TAG_WIRE = "vs_essence_wire";
    public static final String TAG_LABEL = "vs_essence_label";

    public static ItemStack createEssenceVial(MorphData data, boolean visionOn) {
        if (data == null || data.isDefaultHuman()) return ItemStack.EMPTY;
        MorphPresetManager.MorphPreset snap = MorphPresetManager.captureFromCurrent(data, visionOn, "");
        String wire = snap.encodeWire();
        String label = snap.name + (data.hasCustomScale()
                ? String.format(Locale.US, " (%.2fx)", data.morphScale()) : "");

        ItemStack vial = new ItemStack(VoxelShiftItems.MORPH_ESSENCE);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_WIRE, wire);
        tag.putString(TAG_LABEL, label);
        CustomData.set(DataComponents.CUSTOM_DATA, vial, tag);
        vial.set(DataComponents.CUSTOM_NAME, Component.literal("§b⚗ Essence: §f" + label));
        vial.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return vial;
    }

    public static String readEssenceWire(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return "";
        return cd.copyTag().getStringOr(TAG_WIRE, "");
    }

    public static String readEssenceLabel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return "";
        return cd.copyTag().getStringOr(TAG_LABEL, "");
    }

    public static ItemStack bottleCurrentMorph(ServerPlayer player) {
        if (player == null) return ItemStack.EMPTY;
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.isDefaultHuman()) {
            player.sendOverlayMessage(Component.literal("§7⚗ Morph into a creature, Chimera, or block first to bottle its Essence!"));
            return ItemStack.EMPTY;
        }
        ItemStack vial = createEssenceVial(cur, VoxelShiftConfig.get().enableCreatureVision);
        if (vial.isEmpty()) return ItemStack.EMPTY;

        if (!player.getInventory().add(vial.copy())) {
            player.drop(vial.copy(), false);
        }
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL_DRAGONBREATH, SoundSource.PLAYERS, 0.9F, 1.25F);
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getEyeY(), player.getZ(), 18, 0.4, 0.4, 0.4, 0.08);
        player.sendOverlayMessage(Component.literal("§b⚗ Bottled Morph Essence: §f" + readEssenceLabel(vial)));
        return vial;
    }

    public static boolean tryBottleWithGlassBottle(ServerPlayer player, ItemStack handStack) {
        if (player == null || handStack == null || !handStack.is(Items.GLASS_BOTTLE) || !player.isShiftKeyDown()) {
            return false;
        }
        MorphData cur = MorphManager.get(player.getUUID(), false);
        if (cur.isDefaultHuman()) return false;

        ItemStack vial = createEssenceVial(cur, VoxelShiftConfig.get().enableCreatureVision);
        if (vial.isEmpty()) return false;

        if (!player.isCreative()) {
            handStack.shrink(1);
        }
        if (!player.getInventory().add(vial)) {
            player.drop(vial, false);
        }
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL_DRAGONBREATH, SoundSource.PLAYERS, 0.9F, 1.25F);
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getEyeY(), player.getZ(), 18, 0.4, 0.4, 0.4, 0.08);
        player.sendOverlayMessage(Component.literal("§b⚗ Bottled Essence: §f" + readEssenceLabel(vial)));
        return true;
    }

    public static boolean useEssenceVial(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return false;

        if (player.isShiftKeyDown()) {
            MorphData cur = MorphManager.get(player.getUUID(), false);
            if (!cur.isDefaultHuman()) {
                ItemStack fresh = createEssenceVial(cur, VoxelShiftConfig.get().enableCreatureVision);
                CustomData cd = fresh.get(DataComponents.CUSTOM_DATA);
                if (cd != null) {
                    stack.set(DataComponents.CUSTOM_DATA, cd);
                    stack.set(DataComponents.CUSTOM_NAME, fresh.get(DataComponents.CUSTOM_NAME));
                    stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                    player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL_DRAGONBREATH, SoundSource.PLAYERS, 0.85F, 1.3F);
                    player.sendOverlayMessage(Component.literal("§b⚗ Updated Essence Vial → §f" + readEssenceLabel(stack)));
                    return true;
                }
            }
            return false;
        }

        String wire = readEssenceWire(stack);
        if (wire.isEmpty()) {
            player.sendOverlayMessage(Component.literal("§7⚗ Empty Essence Vial — Shift + Right-Click while morphed to fill it!"));
            return false;
        }
        MorphPresetManager.MorphPreset preset = MorphPresetManager.MorphPreset.decodeWire(wire);
        if (preset == null) return false;

        MorphManager.applyPreset(player, preset, player.getYRot());
        ServerLevel level = player.level();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.35F);
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getEyeY(), player.getZ(), 24, 0.5, 0.5, 0.5, 0.35);
        return true;
    }
}
