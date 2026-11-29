package com.darkhunter.voxelshift.morph;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MorphTradingManager {

    private record PendingBarter(long finishTick, UUID throwerUuid) {}

    private static final Map<String, MorphMerchant> MERCHANT_CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, PendingBarter> ACTIVE_BARTERS = new ConcurrentHashMap<>();

    public static void clearPlayer(UUID uuid) {
        if (uuid == null) return;
        ACTIVE_BARTERS.remove(uuid);
        String prefix = uuid + "|";
        MERCHANT_CACHE.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public static boolean isTradableVillagerMorph(MorphData data) {
        if (data == null || !data.hasGameplayMob()) return false;
        EntityType<?> t = data.resolveEntityType();
        EntityType<?> g = data.resolveGameplayEntityType();
        return t == EntityTypes.VILLAGER || t == EntityTypes.WANDERING_TRADER
                || g == EntityTypes.VILLAGER || g == EntityTypes.WANDERING_TRADER;
    }

    public static boolean isPiglinMorph(MorphData data) {
        if (data == null || !data.hasGameplayMob()) return false;
        return data.resolveEntityType() == EntityTypes.PIGLIN
                || data.resolveGameplayEntityType() == EntityTypes.PIGLIN;
    }

    public static boolean tryOpenVillagerTrade(ServerPlayer customer, ServerPlayer traderPlayer) {
        if (customer == null || traderPlayer == null || !traderPlayer.isAlive()) return false;
        MorphData data = MorphManager.get(traderPlayer.getUUID(), false);
        if (!isTradableVillagerMorph(data)) return false;

        EntityType<?> type = (data.resolveEntityType() == EntityTypes.WANDERING_TRADER
                || data.resolveGameplayEntityType() == EntityTypes.WANDERING_TRADER)
                ? EntityTypes.WANDERING_TRADER
                : EntityTypes.VILLAGER;

        if (type == EntityTypes.VILLAGER) {
            if (MobVariantRegistry.isBabyVariant(data.variantIndex())) {
                customer.sendOverlayMessage(Component.translatable("voxelshift.msg.trade_need_profession"));
                return false;
            }
            ResourceKey<VillagerProfession> prof = MobVariantRegistry.resolveVillagerProfessionKey(
                    data.variantIndex(), traderPlayer.level());
            if (VillagerProfession.NONE.equals(prof) || VillagerProfession.NITWIT.equals(prof)) {
                customer.sendOverlayMessage(Component.translatable("voxelshift.msg.trade_need_profession"));
                return false;
            }
            String key = traderPlayer.getUUID() + "|" + prof.identifier();
            MorphMerchant merchant = MERCHANT_CACHE.computeIfAbsent(key,
                    k -> new MorphMerchant(traderPlayer, buildProfessionOffers(prof), false));
            merchant.restockIfNeeded(traderPlayer.level().getGameTime());
            if (merchant.getTradingPlayer() != null && merchant.getTradingPlayer() != customer) {
                return false;
            }
            merchant.setTradingPlayer(customer);
            String profTitle = MobVariantRegistry.prettyId(prof.identifier().getPath());
            Component title = Component.literal(traderPlayer.getScoreboardName() + " • " + profTitle);
            merchant.openTradingScreen(customer, title, Math.min(5, 1 + merchant.getVillagerXp() / 25));
            traderPlayer.level().playSound(null, traderPlayer.blockPosition(), SoundEvents.VILLAGER_TRADE,
                    SoundSource.PLAYERS, 0.9F, 1.0F);
            return true;
        }

        String key = traderPlayer.getUUID() + "|wandering_trader";
        MorphMerchant merchant = MERCHANT_CACHE.computeIfAbsent(key,
                k -> new MorphMerchant(traderPlayer, buildWanderingOffers(), true));
        merchant.restockIfNeeded(traderPlayer.level().getGameTime());
        if (merchant.getTradingPlayer() != null && merchant.getTradingPlayer() != customer) {
            return false;
        }
        merchant.setTradingPlayer(customer);
        Component title = Component.literal(traderPlayer.getScoreboardName() + " • Wandering Trader");
        merchant.openTradingScreen(customer, title, 1);
        traderPlayer.level().playSound(null, traderPlayer.blockPosition(), SoundEvents.WANDERING_TRADER_TRADE,
                SoundSource.PLAYERS, 0.9F, 1.0F);
        return true;
    }

    public static boolean tryHandBarterPiglin(ServerPlayer customer, ServerPlayer piglinPlayer, ItemStack held) {
        if (customer == null || piglinPlayer == null || held == null || !held.is(Items.GOLD_INGOT)) return false;
        MorphData data = MorphManager.get(piglinPlayer.getUUID(), false);
        if (!isPiglinMorph(data)) return false;
        if (ACTIVE_BARTERS.containsKey(piglinPlayer.getUUID())) return true;

        if (!customer.isCreative()) {
            held.shrink(1);
        }
        beginBarter(piglinPlayer, customer.getUUID());
        return true;
    }

    public static void tickPiglinBartering(ServerPlayer player, MorphData cur) {
        if (player == null || !player.isAlive()) return;
        ServerLevel level = player.level();
        long now = level.getGameTime();

        PendingBarter pending = ACTIVE_BARTERS.get(player.getUUID());
        if (pending != null) {
            if (!isPiglinMorph(cur)) {
                ACTIVE_BARTERS.remove(player.getUUID());
                return;
            }
            if (now % 5 == 0) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getEyeY(), player.getZ(),
                        2, 0.25, 0.2, 0.25, 0.02);
            }
            if (now >= pending.finishTick()) {
                ACTIVE_BARTERS.remove(player.getUUID());
                finishBarter(player, pending.throwerUuid());
            }
            return;
        }

        if (!isPiglinMorph(cur) || (player.tickCount % 3 != 0)) return;
        AABB scan = player.getBoundingBox().inflate(2.4, 1.2, 2.4);
        List<ItemEntity> ingots = level.getEntitiesOfClass(ItemEntity.class, scan,
                ie -> ie.isAlive() && !ie.isRemoved() && ie.getAge() >= 10 && ie.getItem().is(Items.GOLD_INGOT));
        if (ingots.isEmpty()) return;

        ItemEntity picked = ingots.get(0);
        ItemStack stack = picked.getItem();
        if (stack.isEmpty()) return;
        UUID thrower = picked.getOwner() != null ? picked.getOwner().getUUID() : player.getUUID();
        stack.shrink(1);
        if (stack.isEmpty()) {
            picked.discard();
        } else {
            picked.setItem(stack);
        }
        beginBarter(player, thrower);
    }

    private static void beginBarter(ServerPlayer piglinPlayer, UUID throwerUuid) {
        ServerLevel level = piglinPlayer.level();
        long finish = level.getGameTime() + 24L;
        ACTIVE_BARTERS.put(piglinPlayer.getUUID(), new PendingBarter(finish, throwerUuid));
        level.playSound(null, piglinPlayer.blockPosition(), SoundEvents.PIGLIN_ADMIRING_ITEM,
                SoundSource.PLAYERS, 0.95F, 1.0F);
        level.sendParticles(ParticleTypes.CRIT, piglinPlayer.getX(), piglinPlayer.getEyeY(), piglinPlayer.getZ(),
                8, 0.3, 0.2, 0.3, 0.05);
        piglinPlayer.sendOverlayMessage(Component.translatable("voxelshift.msg.piglin_barter_admire"));
    }

    private static void finishBarter(ServerPlayer piglinPlayer, UUID throwerUuid) {
        ServerLevel level = piglinPlayer.level();
        if (level.getServer() == null) return;
        LootTable table = level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING);
        List<ItemStack> loot = table.getRandomItems(new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, piglinPlayer)
                .create(LootContextParamSets.PIGLIN_BARTER));

        Player target = throwerUuid != null ? level.getPlayerByUUID(throwerUuid) : null;
        Vec3 dir;
        if (target != null && target != piglinPlayer && target.distanceToSqr(piglinPlayer) < 256.0) {
            dir = target.getEyePosition().subtract(piglinPlayer.getEyePosition()).normalize();
        } else {
            dir = piglinPlayer.getLookAngle().normalize();
        }

        Vec3 spawnPos = piglinPlayer.getEyePosition().add(dir.scale(0.65));
        for (ItemStack reward : loot) {
            if (reward == null || reward.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(level, spawnPos.x, spawnPos.y, spawnPos.z, reward.copy());
            drop.setDeltaMovement(dir.x * 0.32, Math.max(0.18, dir.y * 0.25 + 0.18), dir.z * 0.32);
            drop.setPickUpDelay(10);
            level.addFreshEntity(drop);
        }
        level.playSound(null, piglinPlayer.blockPosition(), SoundEvents.PIGLIN_CELEBRATE,
                SoundSource.PLAYERS, 0.95F, 1.05F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spawnPos.x, spawnPos.y, spawnPos.z,
                10, 0.3, 0.3, 0.3, 0.05);
    }

    private static MerchantOffer offer(ItemCost a, ItemStack res, int maxUses, int xp) {
        return new MerchantOffer(a, Optional.empty(), res, maxUses, xp, 0.05F);
    }

    private static MerchantOffer offer(ItemCost a, ItemCost b, ItemStack res, int maxUses, int xp) {
        return new MerchantOffer(a, Optional.of(b), res, maxUses, xp, 0.05F);
    }

    private static MerchantOffers buildProfessionOffers(ResourceKey<VillagerProfession> prof) {
        MerchantOffers list = new MerchantOffers();
        if (VillagerProfession.FARMER.equals(prof)) {
            list.add(offer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.POTATO, 26), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.CARROT, 22), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.PUMPKIN, 6), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.MELON, 4), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.BREAD, 6), 16, 2));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.APPLE, 4), 16, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.GOLDEN_CARROT, 3), 12, 10));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.CAKE, 1), 12, 10));
        } else if (VillagerProfession.LIBRARIAN.equals(prof)) {
            list.add(offer(new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.BOOK, 4), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.INK_SAC, 5), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 9), new ItemStack(Items.BOOKSHELF, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.LANTERN, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.GLASS, 4), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 4), new ItemStack(Items.COMPASS, 1), 12, 8));
            list.add(offer(new ItemCost(Items.EMERALD, 20), new ItemStack(Items.NAME_TAG, 1), 12, 15));
        } else if (VillagerProfession.ARMORER.equals(prof)) {
            list.add(offer(new ItemCost(Items.COAL, 15), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.IRON_INGOT, 4), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.DIAMOND, 1), new ItemStack(Items.EMERALD, 1), 12, 10));
            list.add(offer(new ItemCost(Items.EMERALD, 5), new ItemStack(Items.IRON_HELMET, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 9), new ItemStack(Items.IRON_CHESTPLATE, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 5), new ItemStack(Items.SHIELD, 1), 12, 6));
            list.add(offer(new ItemCost(Items.EMERALD, 14), new ItemStack(Items.DIAMOND_HELMET, 1), 6, 15));
            list.add(offer(new ItemCost(Items.EMERALD, 22), new ItemStack(Items.DIAMOND_CHESTPLATE, 1), 6, 15));
        } else if (VillagerProfession.WEAPONSMITH.equals(prof)) {
            list.add(offer(new ItemCost(Items.COAL, 15), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.IRON_INGOT, 4), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.IRON_AXE, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 7), new ItemStack(Items.IRON_SWORD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 14), new ItemStack(Items.DIAMOND_AXE, 1), 6, 15));
            list.add(offer(new ItemCost(Items.EMERALD, 16), new ItemStack(Items.DIAMOND_SWORD, 1), 6, 15));
        } else if (VillagerProfession.TOOLSMITH.equals(prof)) {
            list.add(offer(new ItemCost(Items.COAL, 15), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.IRON_INGOT, 4), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.IRON_PICKAXE, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 12), new ItemStack(Items.DIAMOND_PICKAXE, 1), 6, 15));
            list.add(offer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.DIAMOND_SHOVEL, 1), 6, 12));
        } else if (VillagerProfession.CLERIC.equals(prof)) {
            list.add(offer(new ItemCost(Items.ROTTEN_FLESH, 32), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.GOLD_INGOT, 3), new ItemStack(Items.EMERALD, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.REDSTONE, 2), 12, 3));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.LAPIS_LAZULI, 1), 12, 3));
            list.add(offer(new ItemCost(Items.EMERALD, 4), new ItemStack(Items.GLOWSTONE, 1), 12, 6));
            list.add(offer(new ItemCost(Items.EMERALD, 5), new ItemStack(Items.ENDER_PEARL, 1), 12, 10));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.EXPERIENCE_BOTTLE, 1), 12, 15));
        } else if (VillagerProfession.BUTCHER.equals(prof)) {
            list.add(offer(new ItemCost(Items.CHICKEN, 14), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.PORKCHOP, 7), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.BEEF, 10), new ItemStack(Items.EMERALD, 1), 16, 3));
            list.add(offer(new ItemCost(Items.SWEET_BERRIES, 10), new ItemStack(Items.EMERALD, 1), 12, 6));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.COOKED_PORKCHOP, 5), 16, 3));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.COOKED_CHICKEN, 8), 16, 3));
        } else if (VillagerProfession.FLETCHER.equals(prof)) {
            list.add(offer(new ItemCost(Items.STICK, 32), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.FLINT, 26), new ItemStack(Items.EMERALD, 1), 12, 4));
            list.add(offer(new ItemCost(Items.STRING, 14), new ItemStack(Items.EMERALD, 1), 16, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.ARROW, 16), 16, 2));
            list.add(offer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.BOW, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.CROSSBOW, 1), 12, 8));
        } else if (VillagerProfession.FISHERMAN.equals(prof)) {
            list.add(offer(new ItemCost(Items.STRING, 20), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.COD, 15), new ItemStack(Items.EMERALD, 1), 16, 3));
            list.add(offer(new ItemCost(Items.SALMON, 13), new ItemStack(Items.EMERALD, 1), 16, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.COD_BUCKET, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.CAMPFIRE, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 6), new ItemStack(Items.FISHING_ROD, 1), 8, 8));
        } else if (VillagerProfession.CARTOGRAPHER.equals(prof)) {
            list.add(offer(new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.GLASS_PANE, 11), new ItemStack(Items.EMERALD, 1), 16, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 7), new ItemStack(Items.MAP, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 7), new ItemStack(Items.ITEM_FRAME, 1), 12, 6));
            list.add(offer(new ItemCost(Items.EMERALD, 8), new ItemStack(Items.GLOBE_BANNER_PATTERN, 1), 12, 12));
        } else if (VillagerProfession.LEATHERWORKER.equals(prof)) {
            list.add(offer(new ItemCost(Items.LEATHER, 6), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.FLINT, 26), new ItemStack(Items.EMERALD, 1), 12, 4));
            list.add(offer(new ItemCost(Items.EMERALD, 6), new ItemStack(Items.LEATHER_HORSE_ARMOR, 1), 12, 6));
            list.add(offer(new ItemCost(Items.EMERALD, 6), new ItemStack(Items.SADDLE, 1), 12, 12));
        } else if (VillagerProfession.MASON.equals(prof)) {
            list.add(offer(new ItemCost(Items.CLAY_BALL, 10), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.STONE, 20), new ItemStack(Items.EMERALD, 1), 16, 3));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.BRICK, 10), 16, 3));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.QUARTZ_BLOCK, 1), 12, 10));
            list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.CHISELED_STONE_BRICKS, 4), 16, 5));
        } else if (VillagerProfession.SHEPHERD.equals(prof)) {
            var whiteWool = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("white_wool"));
            var redBed = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("red_bed"));
            list.add(offer(new ItemCost(whiteWool, 18), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.SHEARS, 1), 12, 3));
            list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(redBed, 1), 12, 5));
            list.add(offer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.PAINTING, 3), 12, 10));
        } else {
            list.add(offer(new ItemCost(Items.WHEAT, 18), new ItemStack(Items.EMERALD, 1), 16, 2));
            list.add(offer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.BREAD, 6), 16, 2));
        }
        return list;
    }

    private static MerchantOffers buildWanderingOffers() {
        MerchantOffers list = new MerchantOffers();
        list.add(offer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.GUNPOWDER, 1), 8, 2));
        list.add(offer(new ItemCost(Items.EMERALD, 4), new ItemStack(Items.SLIME_BALL, 1), 6, 3));
        list.add(offer(new ItemCost(Items.EMERALD, 5), new ItemStack(Items.NAUTILUS_SHELL, 1), 5, 4));
        list.add(offer(new ItemCost(Items.EMERALD, 6), new ItemStack(Items.BLUE_ICE, 1), 6, 4));
        list.add(offer(new ItemCost(Items.EMERALD, 5), new ItemStack(Items.CHERRY_SAPLING, 1), 8, 2));
        list.add(offer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.MOSS_BLOCK, 2), 8, 2));
        list.add(offer(new ItemCost(Items.EMERALD, 2), new ItemStack(Items.GLOWSTONE, 1), 6, 3));
        return list;
    }

    private static final class MorphMerchant implements Merchant {
        private final ServerPlayer owner;
        private MerchantOffers offers;
        private final boolean wandering;
        private Player tradingPlayer;
        private int xp = 0;
        private long lastRestockTick = 0L;

        MorphMerchant(ServerPlayer owner, MerchantOffers offers, boolean wandering) {
            this.owner = owner;
            this.offers = offers;
            this.wandering = wandering;
            this.lastRestockTick = owner.level().getGameTime();
        }

        void restockIfNeeded(long nowTick) {
            if (nowTick - lastRestockTick >= 2400L) {
                for (MerchantOffer o : offers) {
                    o.resetUses();
                }
                lastRestockTick = nowTick;
            }
        }

        @Override
        public void setTradingPlayer(Player player) {
            this.tradingPlayer = player;
        }

        @Override
        public Player getTradingPlayer() {
            return this.tradingPlayer;
        }

        @Override
        public MerchantOffers getOffers() {
            return this.offers;
        }

        @Override
        public void overrideOffers(MerchantOffers offers) {
            if (offers != null) this.offers = offers;
        }

        @Override
        public void notifyTrade(MerchantOffer offer) {
            offer.increaseUses();
            if (offer.shouldRewardExp()) {
                this.xp += offer.getXp();
            }
            owner.level().playSound(null, owner.blockPosition(), getNotifyTradeSound(), SoundSource.PLAYERS, 0.9F, 1.0F);
        }

        @Override
        public void notifyTradeUpdated(ItemStack stack) {
        }

        @Override
        public int getVillagerXp() {
            return this.xp;
        }

        @Override
        public void overrideXp(int xp) {
            this.xp = xp;
        }

        @Override
        public boolean showProgressBar() {
            return !wandering;
        }

        @Override
        public SoundEvent getNotifyTradeSound() {
            return wandering ? SoundEvents.WANDERING_TRADER_YES : SoundEvents.VILLAGER_YES;
        }

        @Override
        public boolean canRestock() {
            return true;
        }

        @Override
        public boolean isClientSide() {
            return false;
        }

        @Override
        public boolean stillValid(Player player) {
            return this.tradingPlayer == player
                    && owner.isAlive()
                    && (player == owner || owner.distanceToSqr(player) <= 64.0);
        }
    }
}
