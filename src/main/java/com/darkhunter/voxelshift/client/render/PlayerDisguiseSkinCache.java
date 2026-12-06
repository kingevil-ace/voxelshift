package com.darkhunter.voxelshift.client.render;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerDisguiseSkinCache {
    private static final Map<String, GameProfile> RESOLVED_PROFILES = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_FETCH = ConcurrentHashMap.newKeySet();
    private static final Map<String, ItemStack> HEAD_ICON_CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        RESOLVED_PROFILES.clear();
        PENDING_FETCH.clear();
        HEAD_ICON_CACHE.clear();
    }

    public static PlayerSkin resolveSkin(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return DefaultPlayerSkin.get(UUID.nameUUIDFromBytes("OfflinePlayer:Steve".getBytes(StandardCharsets.UTF_8)));
        }
        String name = rawName.trim();
        String key = name.toLowerCase(Locale.ROOT);
        Minecraft mc = Minecraft.getInstance();

        try {
            ClientPacketListener conn = mc.getConnection();
            if (conn != null) {
                for (PlayerInfo info : conn.getOnlinePlayers()) {
                    if (info != null && info.getProfile() != null
                            && name.equalsIgnoreCase(info.getProfile().getName())) {
                        PlayerSkin onlineSkin = info.getSkin();
                        if (onlineSkin != null) return onlineSkin;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        GameProfile cached = RESOLVED_PROFILES.get(key);
        if (cached != null) {
            try {
                PlayerSkin sk = mc.getSkinManager().getInsecureSkin(cached);
                if (sk != null) return sk;
            } catch (Throwable ignored) {
            }
        } else if (PENDING_FETCH.add(key)) {
            try {
                SkullBlockEntity.fetchGameProfile(name).thenAccept(opt -> opt.ifPresent(gp -> RESOLVED_PROFILES.put(key, gp)));
            } catch (Throwable ignored) {
            }
        }

        UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return DefaultPlayerSkin.get(offlineId);
    }

    public static ItemStack createPlayerHeadIcon(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return new ItemStack(Items.PLAYER_HEAD);
        }
        String name = rawName.trim();
        String key = name.toLowerCase(Locale.ROOT);
        return HEAD_ICON_CACHE.computeIfAbsent(key, k -> {
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            try {
                stack.set(DataComponents.PROFILE, new ResolvableProfile(Optional.of(name), Optional.empty(), new PropertyMap()));
            } catch (Throwable ignored) {
            }
            return stack;
        });
    }
}
