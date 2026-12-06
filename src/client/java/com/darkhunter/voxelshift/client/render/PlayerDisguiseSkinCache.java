package com.darkhunter.voxelshift.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerDisguiseSkinCache {
    private static final Map<String, ResolvableProfile> PROFILE_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ItemStack> HEAD_ICON_CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        PROFILE_CACHE.clear();
        HEAD_ICON_CACHE.clear();
    }

    public static PlayerSkin resolveSkin(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return DefaultPlayerSkin.getDefaultSkin();
        }
        String name = rawName.trim();
        Minecraft mc = Minecraft.getInstance();

        try {
            ClientPacketListener conn = mc.getConnection();
            if (conn != null) {
                for (PlayerInfo info : conn.getOnlinePlayers()) {
                    if (info != null && info.getProfile() != null
                            && name.equalsIgnoreCase(info.getProfile().name())) {
                        PlayerSkin onlineSkin = info.getSkin();
                        if (onlineSkin != null) return onlineSkin;
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            PlayerSkinRenderCache cache = mc.playerSkinRenderCache();
            if (cache != null) {
                ResolvableProfile profile = PROFILE_CACHE.computeIfAbsent(
                        name.toLowerCase(Locale.ROOT),
                        k -> ResolvableProfile.createUnresolved(name)
                );
                PlayerSkinRenderCache.RenderInfo info = cache.getOrDefault(profile);
                if (info != null && info.playerSkin() != null) {
                    return info.playerSkin();
                }
            }
        } catch (Throwable ignored) {
        }

        UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return DefaultPlayerSkin.get(offlineId);
    }

    public static ItemStack createPlayerHeadIcon(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return new ItemStack(Items.PLAYER_HEAD);
        }
        String key = rawName.trim().toLowerCase(Locale.ROOT);
        return HEAD_ICON_CACHE.computeIfAbsent(key, k -> {
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            try {
                ResolvableProfile profile = PROFILE_CACHE.computeIfAbsent(
                        k, ignored -> ResolvableProfile.createUnresolved(rawName.trim()));
                stack.set(DataComponents.PROFILE, profile);
            } catch (Throwable ignored) {
            }
            return stack;
        });
    }
}
