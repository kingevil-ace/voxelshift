package com.darkhunter.voxelshift.morph;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;

public final class BoundWeaponManager {
    public static final String TAG_BOUND_WEAPON = "voxelshift_bound_weapon";
    public static final String TAG_BOUND_SPECIES = "voxelshift_bound_species";

    private BoundWeaponManager() {}

    public static boolean isBoundWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBooleanOr(TAG_BOUND_WEAPON, false);
    }

    public static EntityType<?> resolveRangedSource(MorphData data) {
        if (data == null || !data.hasGameplayMob()) return null;
        if (data.hasPossessedHost()) {
            return data.resolvePossessedHostType();
        }
        if (data.isChimera() && data.resolveChimera() != null) {
            EntityType<?> p = data.resolveChimera().resolvePrimarySkill();
            if (p != null) return p;
        }
        MorphPackRegistry.MorphPack pack = data.resolvePack();
        if (pack != null && pack.riderEntity() != null) {
            return pack.riderEntity();
        }
        return data.resolveEntityType();
    }

    public static ItemStack createBoundWeaponFor(MorphData data) {
        EntityType<?> type = resolveRangedSource(data);
        if (type == null) return ItemStack.EMPTY;
        return createBoundWeaponForType(type);
    }

    public static ItemStack createBoundWeaponForType(EntityType<?> type) {
        if (type == null) return ItemStack.EMPTY;
        ItemStack stack = ItemStack.EMPTY;
        String labelKey = null;
        int count = 1;

        if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY
                || type == EntityTypes.BOGGED || type == EntityTypes.PARCHED
                || type == EntityTypes.ILLUSIONER) {
            stack = new ItemStack(Items.BOW);
            labelKey = "voxelshift.bound.bow";
        } else if (type == EntityTypes.PILLAGER || type == EntityTypes.PIGLIN) {
            stack = new ItemStack(Items.CROSSBOW);
            labelKey = "voxelshift.bound.crossbow";
        } else if (type == EntityTypes.DROWNED) {
            stack = new ItemStack(Items.TRIDENT);
            labelKey = "voxelshift.bound.trident";
        } else if (type == EntityTypes.SNOW_GOLEM) {
            stack = new ItemStack(Items.SNOWBALL, 16);
            count = 16;
            labelKey = "voxelshift.bound.snowball";
        } else if (type == EntityTypes.WITCH) {
            stack = PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HARMING);
            labelKey = "voxelshift.bound.potion";
        } else if (type == EntityTypes.BREEZE) {
            stack = new ItemStack(Items.WIND_CHARGE, 16);
            count = 16;
            labelKey = "voxelshift.bound.wind_charge";
        } else if (type == EntityTypes.CHICKEN) {
            stack = new ItemStack(Items.EGG, 16);
            count = 16;
            labelKey = "voxelshift.bound.egg";
        }

        if (stack.isEmpty()) return ItemStack.EMPTY;
        stack.setCount(count);
        if (stack.isDamageableItem()) {
            stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        }
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(TAG_BOUND_WEAPON, true);
        tag.putString(TAG_BOUND_SPECIES, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        if (labelKey != null) {
            stack.set(DataComponents.CUSTOM_NAME, Component.translatable(labelKey));
        }
        return stack;
    }

    public static void stripAllBoundWeapons(ServerPlayer player) {
        if (player == null) return;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (isBoundWeapon(inv.getItem(i))) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        if (player.containerMenu != null && isBoundWeapon(player.containerMenu.getCarried())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
    }

    public static void syncBoundWeapon(ServerPlayer player, MorphData next) {
        if (player == null) return;
        stripAllBoundWeapons(player);
        ItemStack desired = createBoundWeaponFor(next);
        if (desired.isEmpty()) return;
        placeInBestSlot(player, desired);
    }

    public static void tickMaintainBoundWeapon(ServerPlayer player, MorphData cur) {
        if (player == null || !player.isAlive()) return;
        if (player.containerMenu != null) {
            if (isBoundWeapon(player.containerMenu.getCarried()) && player.containerMenu != player.inventoryMenu) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
            }
            if (player.containerMenu != player.inventoryMenu) {
                for (var slot : player.containerMenu.slots) {
                    if (slot.container != player.getInventory() && isBoundWeapon(slot.getItem())) {
                        slot.set(ItemStack.EMPTY);
                    }
                }
            }
        }
        ItemStack desired = createBoundWeaponFor(cur);
        if (desired.isEmpty()) {
            if (player.tickCount % 10 == 0) {
                stripAllBoundWeapons(player);
            }
            return;
        }
        Inventory inv = player.getInventory();
        Item desiredItem = desired.getItem();
        int foundSlot = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (isBoundWeapon(st)) {
                if (foundSlot < 0 && st.is(desiredItem)) {
                    foundSlot = i;
                    if (desired.getCount() > 1 && st.getCount() < desired.getCount()) {
                        st.setCount(desired.getCount());
                    }
                } else {
                    inv.setItem(i, ItemStack.EMPTY);
                }
            }
        }
        if (foundSlot < 0 && player.tickCount % 5 == 0) {
            placeInBestSlot(player, desired);
        }
    }

    public static void restoreBoundStackAfterUse(ServerPlayer player, MorphData cur, Item item) {
        if (player == null || cur == null) return;
        ItemStack desired = createBoundWeaponFor(cur);
        if (desired.isEmpty() || !desired.is(item)) return;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (isBoundWeapon(st) && st.is(item)) {
                st.setCount(desired.getCount());
                return;
            }
        }
        placeInBestSlot(player, desired);
    }

    private static void placeInBestSlot(ServerPlayer player, ItemStack stack) {
        Inventory inv = player.getInventory();
        int selected = inv.getSelectedSlot();
        if (selected >= 0 && selected < 9 && inv.getItem(selected).isEmpty()) {
            inv.setItem(selected, stack);
            return;
        }
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setItem(i, stack);
                return;
            }
        }
        for (int i = 9; i < 36; i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setItem(i, stack);
                return;
            }
        }
    }
}
