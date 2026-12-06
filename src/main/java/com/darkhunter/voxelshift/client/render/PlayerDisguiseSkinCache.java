package com.darkhunter.voxelshift.client.render;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerDisguiseSkinCache {
    public record SkinInfo(ResourceLocation texture, boolean slim) {}

    private static final Map<String, GameProfile> RESOLVED_PROFILES = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_FETCH = ConcurrentHashMap.newKeySet();
    private static final Map<String, ItemStack> HEAD_ICON_CACHE = new ConcurrentHashMap<>();

    public static void clearCache() {
        RESOLVED_PROFILES.clear();
        PENDING_FETCH.clear();
        HEAD_ICON_CACHE.clear();
    }

    public static SkinInfo ofPlayer(AbstractClientPlayer player) {
        if (player == null) return defaultSkin("Steve");
        return new SkinInfo(player.getSkinTextureLocation(), "slim".equals(player.getModelName()));
    }

    private static SkinInfo defaultSkin(String name) {
        UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        return new SkinInfo(
                DefaultPlayerSkin.getDefaultSkin(offlineId),
                "slim".equals(DefaultPlayerSkin.getSkinModelName(offlineId))
        );
    }

    public static SkinInfo resolveSkin(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return defaultSkin("Steve");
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
                        ResourceLocation loc = info.getSkinLocation();
                        if (loc != null) {
                            return new SkinInfo(loc, "slim".equals(info.getModelName()));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        GameProfile cached = RESOLVED_PROFILES.get(key);
        if (cached != null) {
            try {
                Map<MinecraftProfileTexture.Type, MinecraftProfileTexture> map =
                        mc.getSkinManager().getInsecureSkinInformation(cached);
                if (map.containsKey(MinecraftProfileTexture.Type.SKIN)) {
                    MinecraftProfileTexture tex = map.get(MinecraftProfileTexture.Type.SKIN);
                    ResourceLocation loc = mc.getSkinManager().registerTexture(tex, MinecraftProfileTexture.Type.SKIN);
                    boolean slim = "slim".equals(tex.getMetadata("model"));
                    if (loc != null) return new SkinInfo(loc, slim);
                }
            } catch (Throwable ignored) {
            }
        } else if (PENDING_FETCH.add(key)) {
            try {
                SkullBlockEntity.updateGameprofile(new GameProfile(null, name), gp -> {
                    if (gp != null) RESOLVED_PROFILES.put(key, gp);
                });
            } catch (Throwable ignored) {
            }
        }

        return defaultSkin(name);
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
                stack.getOrCreateTag().putString("SkullOwner", name);
            } catch (Throwable ignored) {
            }
            return stack;
        });
    }
}
