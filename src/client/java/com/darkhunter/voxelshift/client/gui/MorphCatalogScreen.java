package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.network.LocalPeerSync;
import com.darkhunter.voxelshift.client.render.MorphEntityRenderHandler;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.client.render.ThirdPersonCameraController;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MobVariantRegistry;
import com.darkhunter.voxelshift.morph.ModCompatEngine;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MorphCatalogScreen extends Screen {
    public enum Tab {
        FAVORITES("voxelshift.ui.tab.favorites", "★"),
        OWNED("voxelshift.ui.tab.owned", "✓"),
        PRESETS("voxelshift.ui.tab.combos", "◆"),
        BLOCKS("voxelshift.ui.tab.blocks", "■"),
        ALL_MOBS("voxelshift.ui.tab.mobs", "◈"),
        RIDERS("voxelshift.ui.tab.riders", "⚔"),
        PLAYERS("voxelshift.ui.tab.players", "●"),
        HOSTILE("voxelshift.ui.tab.hostile", "!"),
        PASSIVE("voxelshift.ui.tab.animals", "♥"),
        AQUATIC("voxelshift.ui.tab.aquatic", "~"),
        NETHER_END("voxelshift.ui.tab.nether", "✦"),
        BOSS("voxelshift.ui.tab.boss", "♛");

        final String labelKey;
        final String icon;
        Tab(String labelKey, String icon) {
            this.labelKey = labelKey;
            this.icon = icon;
        }

        String localizedLabel() {
            return I18n.get(labelKey);
        }
    }

    private enum EntryKind { BLOCK, MOB, PACK, PLAYER, PRESET }

    private record Entry(
            String favKey,
            EntryKind kind,
            BlockState blockState,
            EntityType<?> entityType,
            MorphPackRegistry.MorphPack pack,
            String playerName,
            MorphPresetManager.MorphPreset preset,
            Identifier id,
            String displayName,
            String searchKey,
            ItemStack icon,
            MobProfile profile,
            int maxHp,
            boolean modded
    ) {}

    private record Rect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final String[] ICONIC_PLAYERS = {
            "Steve", "Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Sunny", "Zuri", "Notch", "Herobrine"
    };
    private static final Tab[] RAIL_TABS = {
            Tab.FAVORITES, Tab.OWNED, Tab.PRESETS, Tab.BLOCKS, Tab.ALL_MOBS, Tab.RIDERS, Tab.PLAYERS
    };
    private static final Tab[] MOB_SUBFILTERS = {
            Tab.ALL_MOBS, Tab.HOSTILE, Tab.PASSIVE, Tab.AQUATIC, Tab.NETHER_END, Tab.BOSS
    };
    private static final float[] SIZE_PRESETS = { 0.25F, 0.5F, 1.0F, 2.0F, 4.0F };

    private static List<Entry> CACHED_BLOCKS = null;
    private static List<Entry> CACHED_MOBS = null;
    private static List<Entry> CACHED_PACKS = null;
    private static Tab lastTab = Tab.ALL_MOBS;

    private final List<Entry> filtered = new ArrayList<>();
    private final List<Rect> railTabRects = new ArrayList<>();
    private final List<Rect> subFilterRects = new ArrayList<>();
    private final List<Rect> sizePresetRects = new ArrayList<>();

    private Tab currentTab = lastTab;
    private boolean disguiseBrushPickerMode = false;
    private EditBox searchBox;
    private EditBox scaleInputBox;
    private boolean updatingScaleBox = false;
    private boolean draggingScaleSlider = false;
    private boolean draggingCamSlider = false;
    private boolean draggingFovSlider = false;
    private int scrollRows = 0;
    private long openedAtMs = 0L;

    private int panelX, panelY, panelW, panelH;
    private int railX, railW;
    private int centerX, centerW;
    private int rightX, rightW;
    private int gridX, gridY, gridW, gridH;
    private int stageX, stageY, stageW, stageH;
    private int cols, cellW, cellH, visibleRows;

    private Rect chimeraBtnRect, brushModeBtnRect, swarmBtnRect, humanBtnRect;
    private Rect primaryCtaRect, scaleSliderRect, scaleInputRect, saveComboRect, randomBtnRect, swapBtnRect;
    private Rect camSliderRect, camResetRect, fovSliderRect, fovResetRect;
    private Rect toggleVisRect, toggleLocalRect, togglePeerRect, toggleInstRect, toggleModeRect;
    private Rect brushMySkinRect, brushClearRect;
    private Rect variantPrevRect, variantNextRect, variantBabyRect;
    private Rect unownedChipRect;
    private boolean unownedOnly = false;

    private Entry hoveredEntry = null;
    private Entry selectedEntry = null;
    private float pendingScale = 1.0F;
    private boolean scaleInitialized = false;
    private boolean userPickedScale = false;
    private int pendingVariantIndex = 0;
    private boolean pendingSpecialToggle = false;
    private String stageNotice = "";
    private long stageNoticeUntilMs = 0L;
    private int directTransformEntityId = 0;
    private String directTransformTargetName = "";

    public MorphCatalogScreen() {
        super(Component.translatable("voxelshift.ui.studio_title"));
        ensureCatalogBuilt();
    }

    public MorphCatalogScreen(Tab initialTab) {
        super(Component.translatable("voxelshift.ui.studio_title"));
        if (initialTab != null) {
            this.currentTab = initialTab;
            lastTab = initialTab;
        }
        ensureCatalogBuilt();
    }

    public static MorphCatalogScreen forDisguiseBrush() {
        MorphCatalogScreen scr = new MorphCatalogScreen(Tab.ALL_MOBS);
        scr.disguiseBrushPickerMode = true;
        return scr;
    }

    public static MorphCatalogScreen forTargetMobTransform(int entityId, String targetName) {
        MorphCatalogScreen scr = new MorphCatalogScreen(Tab.ALL_MOBS);
        scr.disguiseBrushPickerMode = true;
        scr.directTransformEntityId = entityId;
        scr.directTransformTargetName = targetName != null ? targetName : "Mob";
        return scr;
    }

    public boolean isDisguiseBrushPickerMode() {
        return disguiseBrushPickerMode;
    }

    public static void clearCatalogCache() {
        CACHED_BLOCKS = null;
        CACHED_MOBS = null;
        CACHED_PACKS = null;
    }

    public static int auditZeroFakeGrassBlocks() {
        ensureCatalogBuilt();
        int bad = 0;
        for (Entry e : CACHED_BLOCKS) {
            if (e.icon.is(Items.GRASS_BLOCK) && e.blockState.getBlock() != Blocks.GRASS_BLOCK) {
                bad++;
            }
        }
        return bad;
    }

    public static int getBlockCatalogCount() {
        ensureCatalogBuilt();
        return CACHED_BLOCKS.size();
    }

    private static void ensureCatalogBuilt() {
        if (CACHED_BLOCKS == null) {
            List<Entry> blocks = new ArrayList<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                BlockState state = block.defaultBlockState();
                if (state.isAir()) continue;
                Identifier id = BuiltInRegistries.BLOCK.getKey(block);
                Item item = block.asItem();
                ItemStack icon = resolveAuthenticBlockIcon(block, item);
                if (icon.isEmpty()) continue;
                String name = block.getName().getString();
                boolean modded = !"minecraft".equals(id.getNamespace());
                blocks.add(new Entry(
                        "block:" + id, EntryKind.BLOCK, state, null, null, "", null, id, name,
                        (name + " " + id.getPath() + " @" + id.getNamespace() + (modded ? " modded" : "")).toLowerCase(Locale.ROOT),
                        icon, null, 20, modded
                ));
            }
            blocks.sort(Comparator.comparing(e -> e.displayName));
            CACHED_BLOCKS = blocks;
        }

        if (CACHED_MOBS == null) {
            List<Entry> mobs = new ArrayList<>();
            for (EntityType<?> type : MobProfileRegistry.getAllMorphableCreatures()) {
                Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
                MobProfile profile = MobProfileRegistry.get(type);
                String name = type.getDescription().getString();
                boolean modded = ModCompatEngine.isModdedEntity(type);
                ItemStack icon = resolveMobIcon(type, profile);
                int maxHp = (int) Math.round(MobProfileRegistry.resolveMaxHealth(type));
                String search = (name + " " + id.getPath() + " @" + id.getNamespace() + " " + profile.category.name()
                        + " " + profile.primarySkillName + " " + profile.secondarySkillName
                        + (modded ? " modded mod" : "")).toLowerCase(Locale.ROOT);
                mobs.add(new Entry(
                        "mob:" + id, EntryKind.MOB, null, type, null, "", null, id, name, search, icon, profile, maxHp, modded
                ));
            }
            mobs.sort(Comparator.comparing(e -> e.displayName));
            CACHED_MOBS = mobs;
        }

        if (CACHED_PACKS == null) {
            List<Entry> packs = new ArrayList<>();
            for (MorphPackRegistry.MorphPack pack : MorphPackRegistry.getAll()) {
                ItemStack icon = resolveMobIcon(pack.baseEntity(), MobProfileRegistry.get(pack.baseEntity()));
                String search = (pack.displayName() + " " + pack.id() + " " + pack.subtitle()
                        + " " + pack.primarySkillName() + " " + pack.secondarySkillName() + " rider pack").toLowerCase(Locale.ROOT);
                packs.add(new Entry(
                        "pack:" + pack.id(), EntryKind.PACK, null, pack.baseEntity(), pack, "", null,
                        Identifier.fromNamespaceAndPath("voxelshift", pack.id()),
                        pack.displayName(), search, icon, MobProfileRegistry.get(pack.baseEntity()),
                        (int) Math.round(pack.combinedMaxHealth()), false
                ));
            }
            CACHED_PACKS = packs;
        }
    }

    public static ItemStack resolveBlockIcon(Block block) {
        if (block == null) return ItemStack.EMPTY;
        return resolveAuthenticBlockIcon(block, block.asItem());
    }

    private static ItemStack resolveAuthenticBlockIcon(Block block, Item item) {
        if (item != Items.AIR) return new ItemStack(item);
        if (block == Blocks.WATER) return new ItemStack(Items.WATER_BUCKET);
        if (block == Blocks.LAVA) return new ItemStack(Items.LAVA_BUCKET);
        if (block == Blocks.POWDER_SNOW) return new ItemStack(Items.POWDER_SNOW_BUCKET);
        if (block == Blocks.FIRE) return new ItemStack(Items.FLINT_AND_STEEL);
        if (block == Blocks.SOUL_FIRE) return new ItemStack(Items.SOUL_CAMPFIRE);
        if (block == Blocks.NETHER_PORTAL) return new ItemStack(Items.OBSIDIAN);
        if (block == Blocks.END_PORTAL || block == Blocks.END_GATEWAY) return new ItemStack(Items.ENDER_EYE);
        if (block == Blocks.FROSTED_ICE) return new ItemStack(Items.ICE);
        if (block == Blocks.SWEET_BERRY_BUSH) return new ItemStack(Items.SWEET_BERRIES);
        if (block == Blocks.CARROTS) return new ItemStack(Items.CARROT);
        if (block == Blocks.POTATOES) return new ItemStack(Items.POTATO);
        if (block == Blocks.BEETROOTS) return new ItemStack(Items.BEETROOT);
        if (block == Blocks.WHEAT) return new ItemStack(Items.WHEAT);
        if (block == Blocks.WALL_TORCH) return new ItemStack(Items.TORCH);
        if (block == Blocks.SOUL_WALL_TORCH) return new ItemStack(Items.SOUL_TORCH);
        if (block == Blocks.REDSTONE_WALL_TORCH) return new ItemStack(Items.REDSTONE_TORCH);
        return ItemStack.EMPTY;
    }

    public static ItemStack resolveMobIcon(EntityType<?> type) {
        return resolveMobIcon(type, type != null ? MobProfileRegistry.get(type) : null);
    }

    public static ItemStack resolveMobIcon(EntityType<?> type, MobProfile profile) {
        if (type == EntityTypes.ENDER_DRAGON) return new ItemStack(Items.DRAGON_HEAD);
        if (type == EntityTypes.WITHER) return new ItemStack(Items.NETHER_STAR);
        if (type == EntityTypes.WARDEN) return new ItemStack(Items.SCULK_CATALYST);
        if (type == EntityTypes.IRON_GOLEM) return new ItemStack(Items.IRON_BLOCK);
        if (type == EntityTypes.SNOW_GOLEM) return new ItemStack(Items.CARVED_PUMPKIN);
        if (type == EntityTypes.GIANT) return new ItemStack(Items.ZOMBIE_HEAD);
        if (type == EntityTypes.ILLUSIONER) return new ItemStack(Items.BOW);
        if (type == EntityTypes.COPPER_GOLEM) return new ItemStack(Items.COPPER_INGOT);
        if (type == EntityTypes.CREAKING) return new ItemStack(Items.CREAKING_HEART);

        try {
            var optEgg = SpawnEggItem.byId(type);
            if (optEgg.isPresent() && optEgg.get().value() != Items.AIR) {
                return new ItemStack(optEgg.get().value());
            }
        } catch (Throwable ignored) {
        }
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        Identifier eggId = Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_spawn_egg");
        if (BuiltInRegistries.ITEM.containsKey(eggId)) {
            Item eggItem = BuiltInRegistries.ITEM.getValue(eggId);
            if (eggItem != Items.AIR) return new ItemStack(eggItem);
        }
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof SpawnEggItem) {
                ItemStack st = new ItemStack(item);
                if (SpawnEggItem.getType(st) == type) return st;
            }
        }
        if (profile != null) {
            return switch (profile.category) {
                case BOSS -> new ItemStack(Items.NETHER_STAR);
                case AQUATIC -> new ItemStack(Items.PRISMARINE_CRYSTALS);
                case NETHER_END -> new ItemStack(Items.BLAZE_POWDER);
                case HOSTILE -> new ItemStack(Items.IRON_SWORD);
                default -> new ItemStack(Items.FEATHER);
            };
        }
        return new ItemStack(Items.AMETHYST_SHARD);
    }

    public static ItemStack resolvePresetIcon(MorphPresetManager.MorphPreset pr) {
        if (pr == null) return new ItemStack(Items.AMETHYST_SHARD);
        if (pr.isChimera()) return new ItemStack(Items.DRAGON_BREATH);
        if (pr.mode() == MorphMode.PLAYER) return PlayerDisguiseSkinCache.createPlayerHeadIcon(pr.targetId);
        if (pr.mode() == MorphMode.BLOCK) {
            Identifier bid = Identifier.tryParse(pr.targetId);
            if (bid != null && BuiltInRegistries.BLOCK.containsKey(bid)) {
                Block b = BuiltInRegistries.BLOCK.getValue(bid);
                ItemStack ico = resolveAuthenticBlockIcon(b, b.asItem());
                if (!ico.isEmpty()) return ico;
            }
            return new ItemStack(Items.LANTERN);
        }
        if (pr.isPack()) {
            MorphPackRegistry.MorphPack pk = MorphPackRegistry.get(pr.targetId.substring(5));
            if (pk != null) return resolveMobIcon(pk.baseEntity(), MobProfileRegistry.get(pk.baseEntity()));
        }
        Identifier eid = Identifier.tryParse(pr.targetId);
        if (eid != null && BuiltInRegistries.ENTITY_TYPE.containsKey(eid)) {
            EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getValue(eid);
            return resolveMobIcon(t, MobProfileRegistry.get(t));
        }
        return new ItemStack(Items.NETHER_STAR);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        if (openedAtMs == 0L) openedAtMs = System.currentTimeMillis();
        if (!scaleInitialized) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
                pendingScale = MorphData.sanitizeScale(MorphManager.getClient(mc.player.getUUID()).morphScale());
            } else {
                pendingScale = 1.0F;
            }
            scaleInitialized = true;
        }
        computeLayout();

        String prevQuery = searchBox != null ? searchBox.getValue() : "";
        int searchY = panelY + 10;
        int searchW = Math.max(84, centerW - 56);
        searchBox = new EditBox(this.font, centerX + 4, searchY, searchW, 16, Component.translatable("voxelshift.ui.search"));
        searchBox.setHint(Component.translatable("voxelshift.ui.search_hint"));
        searchBox.setValue(prevQuery);
        searchBox.setResponder(s -> {
            scrollRows = 0;
            rebuildFilter();
        });
        addRenderableWidget(searchBox);

        scaleInputBox = new EditBox(this.font, scaleInputRect.x, scaleInputRect.y, scaleInputRect.w, scaleInputRect.h,
                Component.translatable("voxelshift.ui.scale_input"));
        scaleInputBox.setMaxLength(10);
        syncScaleInputText();
        scaleInputBox.setResponder(s -> {
            if (updatingScaleBox) return;
            String filteredVal = s.replaceAll("[^0-9.,xX\\-]", "");
            if (!filteredVal.equals(s)) {
                updatingScaleBox = true;
                try {
                    scaleInputBox.setValue(filteredVal);
                } finally {
                    updatingScaleBox = false;
                }
            }
            tryPreviewScaleInput(filteredVal);
        });
        addRenderableWidget(scaleInputBox);

        setInitialFocus(searchBox);
        rebuildFilter();
    }

    private static String chipLabel(Tab sub) {
        return switch (sub) {
            case ALL_MOBS -> I18n.get("voxelshift.ui.chip.all");
            case HOSTILE -> I18n.get("voxelshift.ui.chip.hostile");
            case PASSIVE -> I18n.get("voxelshift.ui.chip.animal");
            case AQUATIC -> I18n.get("voxelshift.ui.chip.sea");
            case NETHER_END -> I18n.get("voxelshift.ui.chip.nether");
            case BOSS -> I18n.get("voxelshift.ui.chip.boss");
            default -> sub.localizedLabel();
        };
    }

    private void computeLayout() {
        panelW = Math.min(this.width - 10, 560);
        panelH = Math.min(this.height - 10, 326);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        railW = panelW >= 380 ? 78 : 68;
        rightW = panelW >= 380 ? 124 : 104;
        railX = panelX + 5;
        centerX = railX + railW + 5;
        rightX = panelX + panelW - rightW - 5;
        centerW = Math.max(120, rightX - centerX - 5);

        railTabRects.clear();
        int ry = panelY + 32;
        for (int i = 0; i < RAIL_TABS.length; i++) {
            railTabRects.add(new Rect(railX + 3, ry, railW - 6, 15));
            ry += 17;
        }
        ry += 5;
        chimeraBtnRect = new Rect(railX + 3, ry, railW - 6, 16);
        ry += 18;
        brushModeBtnRect = new Rect(railX + 3, ry, railW - 6, 16);

        int footRailY = panelY + panelH - 23;
        int halfRail = (railW - 8) / 2;
        swarmBtnRect = new Rect(railX + 3, footRailY, halfRail, 16);
        humanBtnRect = new Rect(railX + 5 + halfRail, footRailY, railW - 8 - halfRail, 16);

        subFilterRects.clear();
        unownedChipRect = null;
        boolean showMobChips = isMobCategoryTab(currentTab);
        int chipY = panelY + 31;
        if (showMobChips) {
            int gap = 2;
            String unownedLbl = I18n.get("voxelshift.ui.chip.unowned");
            int totalChips = MOB_SUBFILTERS.length + 1;
            int availW = centerW - 8 - (totalChips - 1) * gap;
            int[] rawW = new int[totalChips];
            int totalRaw = 0;
            for (int i = 0; i < MOB_SUBFILTERS.length; i++) {
                rawW[i] = this.font != null ? this.font.width(chipLabel(MOB_SUBFILTERS[i])) : 22;
                totalRaw += rawW[i];
            }
            rawW[MOB_SUBFILTERS.length] = this.font != null ? this.font.width(unownedLbl) : 32;
            totalRaw += rawW[MOB_SUBFILTERS.length];
            int extraEach = Math.max(1, (availW - totalRaw) / totalChips);
            int cx = centerX + 4;
            for (int i = 0; i < MOB_SUBFILTERS.length; i++) {
                int cw = Math.max(18, rawW[i] + extraEach);
                subFilterRects.add(new Rect(cx, chipY, cw, 14));
                cx += cw + gap;
            }
            int uw = Math.max(24, (centerX + centerW - 4) - cx);
            unownedChipRect = new Rect(cx, chipY, uw, 14);
        }
        if (disguiseBrushPickerMode) {
            int bw = (centerW - 12) / 2;
            brushMySkinRect = new Rect(centerX + 4, showMobChips ? chipY + 18 : chipY, bw, 15);
            brushClearRect = new Rect(centerX + 8 + bw, showMobChips ? chipY + 18 : chipY, bw, 15);
        } else {
            brushMySkinRect = null;
            brushClearRect = null;
        }

        gridX = centerX + 4;
        gridY = panelY + 31 + (showMobChips ? 18 : 0) + (disguiseBrushPickerMode ? 19 : 0);
        gridW = centerW - 11;
        gridH = Math.max(48, (panelY + panelH - 8) - gridY);

        cellW = currentTab == Tab.BLOCKS ? 84 : ((currentTab == Tab.RIDERS || currentTab == Tab.PRESETS) ? 132 : 94);
        cellH = currentTab == Tab.BLOCKS ? 24 : ((currentTab == Tab.RIDERS || currentTab == Tab.PRESETS) ? 32 : 28);
        cols = Math.max(2, gridW / cellW);
        cellW = gridW / cols;
        visibleRows = Math.max(2, gridH / cellH);

        stageX = rightX + 4;
        stageY = panelY + 10;
        stageW = rightW - 8;
        stageH = Math.max(64, panelH - 188);

        int ctrlY = stageY + stageH + 4;
        primaryCtaRect = new Rect(stageX, ctrlY, stageW, 17);
        ctrlY += 20;

        int inputW = Math.min(44, Math.max(36, stageW / 3));
        int sliderW = Math.max(42, stageW - inputW - 3);
        scaleSliderRect = new Rect(stageX, ctrlY, sliderW, 14);
        scaleInputRect = new Rect(stageX + sliderW + 3, ctrlY, stageW - sliderW - 3, 14);
        if (scaleInputBox != null) {
            scaleInputBox.setPosition(scaleInputRect.x, scaleInputRect.y);
            scaleInputBox.setWidth(scaleInputRect.w);
        }
        ctrlY += 17;

        sizePresetRects.clear();
        int spGap = 1;
        int spW = (stageW - (SIZE_PRESETS.length - 1) * spGap) / SIZE_PRESETS.length;
        int spX = stageX;
        for (int i = 0; i < SIZE_PRESETS.length; i++) {
            int w = (i == SIZE_PRESETS.length - 1) ? (stageX + stageW - spX) : spW;
            sizePresetRects.add(new Rect(spX, ctrlY, w, 13));
            spX += w + spGap;
        }
        ctrlY += 15;

        int rstW = 18;
        int camW = Math.max(40, stageW - rstW - 2);
        camSliderRect = new Rect(stageX, ctrlY, camW, 13);
        camResetRect = new Rect(stageX + camW + 2, ctrlY, stageW - camW - 2, 13);
        ctrlY += 15;

        fovSliderRect = new Rect(stageX, ctrlY, camW, 13);
        fovResetRect = new Rect(stageX + camW + 2, ctrlY, stageW - camW - 2, 13);
        ctrlY += 16;

        int actW = (stageW - 4) / 3;
        saveComboRect = new Rect(stageX, ctrlY, actW, 15);
        randomBtnRect = new Rect(stageX + actW + 2, ctrlY, actW, 15);
        swapBtnRect = new Rect(stageX + (actW + 2) * 2, ctrlY, stageW - (actW + 2) * 2, 15);
        ctrlY += 18;

        int tw = (stageW - 3) / 2;
        toggleVisRect = new Rect(stageX, ctrlY, tw, 14);
        toggleLocalRect = new Rect(stageX + tw + 3, ctrlY, stageW - tw - 3, 14);
        ctrlY += 16;
        togglePeerRect = new Rect(stageX, ctrlY, tw, 14);
        toggleInstRect = new Rect(stageX + tw + 3, ctrlY, stageW - tw - 3, 14);
        ctrlY += 16;
        toggleModeRect = new Rect(stageX, ctrlY, stageW, 15);
    }

    public static boolean isMultiplayerServerClient(Minecraft mc) {
        if (mc == null) return false;
        if (mc.getCurrentServer() != null) return true;
        if (mc.getSingleplayerServer() == null) return true;
        return mc.getSingleplayerServer().isPublished();
    }

    private boolean isEntryUnlocked(Entry entry, Minecraft mc, boolean creative, boolean multiplayerServer, VoxelShiftConfig cfg) {
        if (entry == null) return true;
        if (entry.kind == EntryKind.BLOCK || entry.kind == EntryKind.PLAYER || entry.kind == EntryKind.PRESET) {
            return true;
        }
        if (creative || multiplayerServer || ClientMorphBridge.isLocalMode()) {
            return true;
        }
        if (entry.kind == EntryKind.PACK && entry.pack != null) {
            return cfg.isUnlocked(entry.favKey)
                    || cfg.isUnlocked("mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(entry.pack.baseEntity()));
        }
        return cfg.isUnlocked(entry.favKey);
    }

    private static boolean isMobCategoryTab(Tab t) {
        return t == Tab.ALL_MOBS || t == Tab.HOSTILE || t == Tab.PASSIVE
                || t == Tab.AQUATIC || t == Tab.NETHER_END || t == Tab.BOSS;
    }

    private void switchTab(Tab next) {
        if (next == null) return;
        currentTab = next;
        lastTab = next;
        scrollRows = 0;
        computeLayout();
        rebuildFilter();
    }

    private void rebuildFilter() {
        filtered.clear();
        String rawQuery = searchBox == null ? "" : searchBox.getValue().trim();
        String query = rawQuery.toLowerCase(Locale.ROOT);
        VoxelShiftConfig cfg = VoxelShiftConfig.get();

        if (currentTab == Tab.OWNED) {
            for (Entry e : CACHED_MOBS) {
                if (cfg.unlockedMorphs.contains(e.favKey) && (query.isEmpty() || e.searchKey.contains(query))) {
                    filtered.add(e);
                }
            }
            for (Entry e : CACHED_PACKS) {
                boolean ownedPack = cfg.unlockedMorphs.contains(e.favKey)
                        || (e.pack != null && cfg.unlockedMorphs.contains("mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(e.pack.baseEntity())));
                if (ownedPack && (query.isEmpty() || e.searchKey.contains(query))) {
                    filtered.add(e);
                }
            }
        } else if (currentTab == Tab.PRESETS) {
            for (MorphPresetManager.MorphPreset pr : MorphPresetManager.getAll()) {
                Entry pe = makePresetEntry(pr);
                if (query.isEmpty() || pe.searchKey.contains(query)) filtered.add(pe);
            }
        } else if (currentTab == Tab.FAVORITES) {
            for (MorphPresetManager.MorphPreset pr : MorphPresetManager.getAll()) {
                if (cfg.isFavorite(pr.favKey())) {
                    Entry pe = makePresetEntry(pr);
                    if (query.isEmpty() || pe.searchKey.contains(query)) filtered.add(pe);
                }
            }
            for (Entry e : CACHED_PACKS) {
                if (cfg.isFavorite(e.favKey) && (query.isEmpty() || e.searchKey.contains(query))) filtered.add(e);
            }
            for (Entry e : CACHED_MOBS) {
                if (cfg.isFavorite(e.favKey) && (query.isEmpty() || e.searchKey.contains(query))) filtered.add(e);
            }
            for (Entry e : CACHED_BLOCKS) {
                if (cfg.isFavorite(e.favKey) && (query.isEmpty() || e.searchKey.contains(query))) filtered.add(e);
            }
            for (String fav : cfg.favorites) {
                if (fav.startsWith("player:")) {
                    String pn = fav.substring(7);
                    Entry pe = makePlayerEntry(pn, "★ Favorite Player");
                    if (query.isEmpty() || pe.searchKey.contains(query)) filtered.add(pe);
                }
            }
        } else if (currentTab == Tab.RIDERS) {
            for (Entry e : CACHED_PACKS) {
                if (query.isEmpty() || e.searchKey.contains(query)) filtered.add(e);
            }
        } else if (currentTab == Tab.PLAYERS) {
            Set<String> seen = new LinkedHashSet<>();
            if (!rawQuery.isEmpty() && rawQuery.length() <= 16 && !rawQuery.contains(" ")) {
                filtered.add(makePlayerEntry(rawQuery, "Custom Skin"));
                seen.add(rawQuery.toLowerCase(Locale.ROOT));
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getConnection() != null) {
                ClientPacketListener conn = mc.getConnection();
                for (PlayerInfo pi : conn.getOnlinePlayers()) {
                    if (pi == null || pi.getProfile() == null) continue;
                    String pn = pi.getProfile().name();
                    if (pn == null || pn.isBlank() || !seen.add(pn.toLowerCase(Locale.ROOT))) continue;
                    if (query.isEmpty() || pn.toLowerCase(Locale.ROOT).contains(query)) {
                        filtered.add(makePlayerEntry(pn, "● Online"));
                    }
                }
            }
            for (String iconic : ICONIC_PLAYERS) {
                if (!seen.add(iconic.toLowerCase(Locale.ROOT))) continue;
                if (query.isEmpty() || iconic.toLowerCase(Locale.ROOT).contains(query)) {
                    filtered.add(makePlayerEntry(iconic, "Preset Skin"));
                }
            }
        } else {
            List<Entry> source = (currentTab == Tab.BLOCKS) ? CACHED_BLOCKS : CACHED_MOBS;
            for (Entry e : source) {
                if (!matchesTab(e)) continue;
                if (isMobCategoryTab(currentTab) && unownedOnly && cfg.unlockedMorphs.contains(e.favKey)) continue;
                if (!query.isEmpty() && !e.searchKey.contains(query)) continue;
                filtered.add(e);
            }
        }
        scrollRows = Mth.clamp(scrollRows, 0, getMaxScrollRows());
    }

    private static Entry makePlayerEntry(String username, String subtitle) {
        String clean = MorphData.sanitizePlayerName(username);
        return new Entry(
                "player:" + clean, EntryKind.PLAYER, null, null, null, clean, null,
                Identifier.withDefaultNamespace("player"), clean,
                (clean + " " + subtitle + " player").toLowerCase(Locale.ROOT),
                PlayerDisguiseSkinCache.createPlayerHeadIcon(clean), null, 20, false
        );
    }

    private static Entry makePresetEntry(MorphPresetManager.MorphPreset pr) {
        return new Entry(
                pr.favKey(), EntryKind.PRESET, null, null, null, "", pr,
                Identifier.withDefaultNamespace("preset"), pr.name,
                (pr.name + " " + pr.id + " " + pr.describeSummary()).toLowerCase(Locale.ROOT),
                resolvePresetIcon(pr), null, 20, pr.isChimera()
        );
    }

    private boolean matchesTab(Entry e) {
        if (currentTab == Tab.BLOCKS) return e.kind == EntryKind.BLOCK;
        if (e.kind != EntryKind.MOB || e.profile == null) return false;
        return switch (currentTab) {
            case ALL_MOBS -> true;
            case HOSTILE -> e.profile.category == MobProfile.Category.HOSTILE;
            case PASSIVE -> e.profile.category == MobProfile.Category.PASSIVE || e.profile.category == MobProfile.Category.NEUTRAL;
            case AQUATIC -> e.profile.category == MobProfile.Category.AQUATIC;
            case NETHER_END -> e.profile.category == MobProfile.Category.NETHER_END;
            case BOSS -> e.profile.category == MobProfile.Category.BOSS;
            default -> true;
        };
    }

    private int getTotalRows() { return (filtered.size() + cols - 1) / Math.max(1, cols); }
    private int getMaxScrollRows() { return Math.max(0, getTotalRows() - visibleRows); }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, EssentialUiTheme.BACKDROP_DIM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        MorphData current = mc.player != null ? MorphManager.getClient(mc.player.getUUID()) : MorphData.HUMAN;
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        boolean creative = mc.player != null && mc.player.isCreative();

        EssentialUiTheme.drawWindow(graphics, panelX, panelY, panelW, panelH);

        EssentialUiTheme.drawBeveledRect(graphics, railX, panelY + 6, railW, panelH - 12,
                EssentialUiTheme.SURFACE_RAIL, EssentialUiTheme.BORDER_SUBTLE);

        EssentialUiTheme.drawBeveledRect(graphics, railX + 5, panelY + 11, 14, 14,
                EssentialUiTheme.ACCENT_COBALT, EssentialUiTheme.ACCENT_COBALT_HI);
        graphics.text(this.font, "§lV", railX + 9, panelY + 14, 0xFFFFFFFF);
        graphics.text(this.font, "§lVOXEL", railX + 22, panelY + 11, EssentialUiTheme.TEXT_PRIMARY);
        graphics.text(this.font, "§7v4.7.1" + (ClientMorphBridge.isLocalMode() ? " §bLoc" : ""), railX + 22, panelY + 20, EssentialUiTheme.TEXT_MUTED);

        for (int i = 0; i < RAIL_TABS.length && i < railTabRects.size(); i++) {
            Tab t = RAIL_TABS[i];
            Rect r = railTabRects.get(i);
            boolean active = (t == Tab.ALL_MOBS) ? isMobCategoryTab(currentTab) : (currentTab == t);
            int accent = t == Tab.FAVORITES ? EssentialUiTheme.ACCENT_GOLD
                    : (t == Tab.OWNED || t == Tab.PRESETS ? EssentialUiTheme.ACCENT_MINT : EssentialUiTheme.ACCENT_COBALT);
            EssentialUiTheme.drawNavItem(graphics, this.font, r.x, r.y, r.w, r.h,
                    t.icon, t.localizedLabel(), active, r.contains(mouseX, mouseY), accent);
        }

        int divY = chimeraBtnRect.y - 5;
        graphics.fill(railX + 6, divY, railX + railW - 6, divY + 1, EssentialUiTheme.BORDER_SUBTLE);
        EssentialUiTheme.drawNavItem(graphics, this.font, chimeraBtnRect.x, chimeraBtnRect.y, chimeraBtnRect.w, chimeraBtnRect.h,
                "⚗", I18n.get("voxelshift.ui.chimera"), false, chimeraBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
        EssentialUiTheme.drawNavItem(graphics, this.font, brushModeBtnRect.x, brushModeBtnRect.y, brushModeBtnRect.w, brushModeBtnRect.h,
                "🎭", I18n.get("voxelshift.ui.brush"), disguiseBrushPickerMode, brushModeBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);

        EssentialUiTheme.drawPillButton(graphics, this.font, swarmBtnRect.x, swarmBtnRect.y, swarmBtnRect.w, swarmBtnRect.h,
                I18n.get("voxelshift.ui.swarm"), false, current.mode() == MorphMode.SWARM, swarmBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_MINT);
        EssentialUiTheme.drawPillButton(graphics, this.font, humanBtnRect.x, humanBtnRect.y, humanBtnRect.w, humanBtnRect.h,
                I18n.get("voxelshift.ui.human"), false, current.isHuman(), humanBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);

        String countText = I18n.get("voxelshift.ui.items_count", filtered.size());
        int cntW = Math.min(50, Math.max(38, this.font.width(countText) + 8));
        EssentialUiTheme.drawBeveledRect(graphics, centerX + centerW - cntW - 4, panelY + 10, cntW, 16,
                EssentialUiTheme.SURFACE_CARD, EssentialUiTheme.BORDER_SUBTLE);
        graphics.centeredText(this.font, EssentialUiTheme.trim(this.font, countText, cntW - 4),
                centerX + centerW - cntW / 2 - 4, panelY + 14, EssentialUiTheme.TEXT_SECONDARY);

        if (isMobCategoryTab(currentTab)) {
            for (int i = 0; i < MOB_SUBFILTERS.length && i < subFilterRects.size(); i++) {
                Tab sub = MOB_SUBFILTERS[i];
                Rect r = subFilterRects.get(i);
                EssentialUiTheme.drawPillButton(graphics, this.font, r.x, r.y, r.w, r.h,
                        chipLabel(sub), false, currentTab == sub, r.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);
            }
            if (unownedChipRect != null) {
                EssentialUiTheme.drawPillButton(graphics, this.font, unownedChipRect.x, unownedChipRect.y, unownedChipRect.w, unownedChipRect.h,
                        I18n.get("voxelshift.ui.chip.unowned"), false, unownedOnly, unownedChipRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_GOLD);
            }
        }

        if (disguiseBrushPickerMode && brushMySkinRect != null && brushClearRect != null) {
            EssentialUiTheme.drawPillButton(graphics, this.font, brushMySkinRect.x, brushMySkinRect.y, brushMySkinRect.w, brushMySkinRect.h,
                    I18n.get("voxelshift.ui.brush_my_skin"), false, false, brushMySkinRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
            EssentialUiTheme.drawPillButton(graphics, this.font, brushClearRect.x, brushClearRect.y, brushClearRect.w, brushClearRect.h,
                    I18n.get("voxelshift.ui.brush_exit"), false, false, brushClearRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_ROSE);
        }

        EssentialUiTheme.drawBeveledRect(graphics, gridX - 2, gridY - 2, gridW + 4, gridH + 4,
                EssentialUiTheme.SURFACE_INPUT, EssentialUiTheme.BORDER_SUBTLE);

        hoveredEntry = null;
        int startIdx = scrollRows * cols;
        int endIdx = Math.min(filtered.size(), startIdx + visibleRows * cols);
        for (int i = startIdx; i < endIdx; i++) {
            Entry entry = filtered.get(i);
            int rel = i - startIdx;
            int row = rel / cols;
            int col = rel % cols;
            int cx = gridX + col * cellW + 1;
            int cy = gridY + row * cellH + 1;
            int cw = cellW - 2;
            int ch = cellH - 2;

            boolean hovered = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + ch;
            if (hovered) hoveredEntry = entry;

            boolean isCurrent = (entry.kind == EntryKind.BLOCK && current.isBlock() && current.blockState().getBlock() == entry.blockState.getBlock())
                    || (entry.kind == EntryKind.PACK && current.isPack() && entry.pack != null && entry.pack.id().equals(current.packId()))
                    || (entry.kind == EntryKind.MOB && current.isMob() && !current.isPack() && entry.id.equals(current.entityTypeId()))
                    || (entry.kind == EntryKind.PLAYER && current.isPlayerDisguise() && entry.playerName.equalsIgnoreCase(current.playerName()));
            boolean isPicked = selectedEntry != null && selectedEntry.favKey.equals(entry.favKey);
            boolean selected = isPicked || (selectedEntry == null && isCurrent);
            boolean multiplayerServer = isMultiplayerServerClient(mc);
            boolean unlocked = isEntryUnlocked(entry, mc, creative, multiplayerServer, cfg);
            boolean fav = cfg.isFavorite(entry.favKey);

            int cardAccent = isPicked
                    ? (disguiseBrushPickerMode ? EssentialUiTheme.ACCENT_PURPLE : EssentialUiTheme.ACCENT_COBALT_HI)
                    : (disguiseBrushPickerMode ? EssentialUiTheme.ACCENT_PURPLE
                    : (entry.kind == EntryKind.PRESET ? EssentialUiTheme.ACCENT_MINT
                    : (entry.kind == EntryKind.PACK ? EssentialUiTheme.ACCENT_GOLD : EssentialUiTheme.ACCENT_COBALT)));
            EssentialUiTheme.drawCard(graphics, cx, cy, cw, ch, selected, hovered, cardAccent);

            graphics.item(entry.icon, cx + 4, cy + (ch - 16) / 2);
            int textX = cx + 23;
            int maxTextW = cw - 32;
            String title = EssentialUiTheme.trim(this.font, entry.displayName, maxTextW);
            graphics.text(this.font, title, textX, cy + (ch >= 28 ? 4 : 8),
                    unlocked ? EssentialUiTheme.TEXT_PRIMARY : EssentialUiTheme.TEXT_MUTED);

            if (ch >= 28) {
                String sub = !unlocked
                        ? I18n.get("voxelshift.ui.locked_sub")
                        : (entry.kind == EntryKind.PRESET && entry.preset != null ? entry.preset.describeSummary()
                        : (entry.kind == EntryKind.PACK && entry.pack != null ? ("♥" + entry.maxHp + " • " + entry.pack.subtitle())
                        : (entry.kind == EntryKind.PLAYER ? I18n.get("voxelshift.ui.player_skin")
                        : (entry.profile != null ? ("♥" + entry.maxHp + " • " + entry.profile.primarySkillName) : ""))));
                graphics.text(this.font, EssentialUiTheme.trim(this.font, sub, cw - 27), textX, cy + 15,
                        unlocked ? EssentialUiTheme.TEXT_SECONDARY : EssentialUiTheme.ACCENT_GOLD);
            }

            if (!unlocked) {
                graphics.text(this.font, "🔒", cx + cw - 11, cy + 3, EssentialUiTheme.ACCENT_GOLD);
            } else if (fav) {
                graphics.text(this.font, "★", cx + cw - 9, cy + 3, EssentialUiTheme.ACCENT_GOLD);
            } else if (isCurrent && !isPicked) {
                graphics.text(this.font, "●", cx + cw - 9, cy + 3, EssentialUiTheme.ACCENT_MINT);
            }
        }

        int maxScroll = getMaxScrollRows();
        if (maxScroll > 0) {
            int barX = gridX + gridW + 3;
            graphics.fill(barX, gridY, barX + 2, gridY + gridH, EssentialUiTheme.BORDER_SUBTLE);
            int thumbH = Math.max(18, gridH * visibleRows / Math.max(1, getTotalRows()));
            int thumbY = gridY + (gridH - thumbH) * scrollRows / maxScroll;
            graphics.fill(barX, thumbY, barX + 2, thumbY + thumbH, EssentialUiTheme.ACCENT_COBALT);
        }

        EssentialUiTheme.drawBeveledRect(graphics, rightX, panelY + 6, rightW, panelH - 12,
                EssentialUiTheme.SURFACE_RAIL, EssentialUiTheme.BORDER_SUBTLE);
        EssentialUiTheme.drawBeveledRect(graphics, stageX, stageY, stageW, stageH,
                EssentialUiTheme.SURFACE_STAGE, selectedEntry != null ? EssentialUiTheme.ACCENT_COBALT : EssentialUiTheme.BORDER_SUBTLE);

        int pedY = stageY + stageH - 16;
        graphics.fill(stageX + 14, pedY, stageX + stageW - 14, pedY + 4, 0x332F81F7);
        graphics.fill(stageX + 22, pedY + 1, stageX + stageW - 22, pedY + 3, 0x4458A6FF);

        MorphData previewData = selectedEntry != null ? buildPreviewMorphData(selectedEntry) : current.withScale(1.0F);
        if (mc.player != null) {
            int viewX1 = stageX + 4;
            int viewY1 = stageY + 23;
            int viewX2 = stageX + stageW - 4;
            int viewY2 = stageY + stageH - 18;
            int entSize = computeCenteredPreviewScale(previewData, viewX2 - viewX1, viewY2 - viewY1);
            try {
                MorphEntityRenderHandler.studioPreviewOverride = previewData;
                InventoryScreen.extractEntityInInventoryFollowsMouse(
                        graphics,
                        viewX1, viewY1, viewX2, viewY2,
                        entSize, 0.0F, (float) mouseX, (float) mouseY, mc.player
                );
            } catch (Throwable ignored) {
            } finally {
                MorphEntityRenderHandler.studioPreviewOverride = null;
            }
        }

        String stageTitle = selectedEntry != null
                ? selectedEntry.displayName
                : (hoveredEntry != null ? hoveredEntry.displayName : describeCurrentForm(current));
        graphics.centeredText(this.font, EssentialUiTheme.trim(this.font, stageTitle, stageW - 8),
                stageX + stageW / 2, stageY + 4, EssentialUiTheme.TEXT_PRIMARY);

        long nowMs = System.currentTimeMillis();
        boolean showNotice = !stageNotice.isEmpty() && nowMs < stageNoticeUntilMs;
        String subBadge = showNotice
                ? stageNotice
                : (I18n.get("voxelshift.ui.size_badge", MorphData.formatScale(pendingScale))
                + (selectedEntry != null ? (" • " + I18n.get("voxelshift.ui.ready")) : ""));
        graphics.centeredText(this.font, EssentialUiTheme.trim(this.font, subBadge, stageW - 6),
                stageX + stageW / 2, stageY + 13,
                showNotice ? EssentialUiTheme.ACCENT_GOLD : EssentialUiTheme.ACCENT_COBALT_HI);

        EntityType<?> variantMobType = null;
        int variantIdxToShow = 0;
        boolean variantToggleToShow = false;
        if (selectedEntry != null && selectedEntry.kind == EntryKind.MOB && selectedEntry.entityType != null
                && MobVariantRegistry.hasVariants(selectedEntry.entityType)) {
            variantMobType = selectedEntry.entityType;
            variantIdxToShow = pendingVariantIndex;
            variantToggleToShow = pendingSpecialToggle;
        } else if (selectedEntry == null && current.isMob() && !current.isPack() && !current.isChimera()
                && MobVariantRegistry.hasVariants(current.resolveEntityType())) {
            variantMobType = current.resolveEntityType();
            variantIdxToShow = current.variantIndex();
            variantToggleToShow = current.specialToggle();
        }
        if (variantMobType != null) {
            int barY = stageY + stageH - 16;
            int arrowW = 14;
            boolean hasBabyToggle = MobVariantRegistry.canBeBaby(variantMobType) && MobVariantRegistry.hasSpeciesVariants(variantMobType);
            int babyW = hasBabyToggle ? 18 : 0;
            variantPrevRect = new Rect(stageX + 2, barY, arrowW, 14);
            variantNextRect = new Rect(stageX + stageW - arrowW - babyW - (hasBabyToggle ? 4 : 2), barY, arrowW, 14);
            variantBabyRect = hasBabyToggle ? new Rect(stageX + stageW - babyW - 2, barY, babyW, 14) : null;
            EssentialUiTheme.drawPillButton(graphics, this.font, variantPrevRect.x, variantPrevRect.y, variantPrevRect.w, variantPrevRect.h,
                    "◀", false, false, variantPrevRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
            EssentialUiTheme.drawPillButton(graphics, this.font, variantNextRect.x, variantNextRect.y, variantNextRect.w, variantNextRect.h,
                    "▶", false, false, variantNextRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
            if (variantBabyRect != null) {
                boolean isBaby = MobVariantRegistry.isBabyVariant(variantIdxToShow);
                EssentialUiTheme.drawPillButton(graphics, this.font, variantBabyRect.x, variantBabyRect.y, variantBabyRect.w, variantBabyRect.h,
                        "👶", false, isBaby, variantBabyRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_MINT);
            }
            String varTxt = MobVariantRegistry.describeVariant(variantMobType, variantIdxToShow, variantToggleToShow, mc.level);
            int labelCenterX = variantPrevRect.x + variantPrevRect.w + (variantNextRect.x - (variantPrevRect.x + variantPrevRect.w)) / 2;
            int labelMaxW = Math.max(20, variantNextRect.x - (variantPrevRect.x + variantPrevRect.w) - 4);
            graphics.centeredText(this.font, EssentialUiTheme.trim(this.font, varTxt, labelMaxW),
                    labelCenterX, barY + 3, EssentialUiTheme.ACCENT_GOLD);
        } else {
            variantPrevRect = null;
            variantNextRect = null;
            variantBabyRect = null;
            String hint = selectedEntry != null ? I18n.get("voxelshift.ui.hint_morph") : I18n.get("voxelshift.ui.hint_select");
            graphics.centeredText(this.font, EssentialUiTheme.trim(this.font, hint, stageW - 8),
                    stageX + stageW / 2, stageY + stageH - 11, EssentialUiTheme.TEXT_MUTED);
        }

        boolean multiplayerServer = isMultiplayerServerClient(mc);
        boolean selectedUnlocked = selectedEntry == null || isEntryUnlocked(selectedEntry, mc, creative, multiplayerServer, cfg);
        boolean scaleDiffersFromCurrent = userPickedScale && Math.abs(pendingScale - current.morphScale()) > 0.00005F;
        boolean ctaReady = (selectedEntry != null && (disguiseBrushPickerMode || selectedUnlocked))
                || (!disguiseBrushPickerMode && selectedEntry == null && scaleDiffersFromCurrent);
        String ctaLabel;
        if (disguiseBrushPickerMode) {
            if (directTransformEntityId > 0) {
                ctaLabel = selectedEntry != null
                        ? I18n.get("voxelshift.ui.cta_transform_mob", directTransformTargetName)
                        : I18n.get("voxelshift.ui.cta_transform_pick", directTransformTargetName);
            } else {
                ctaLabel = selectedEntry != null ? I18n.get("voxelshift.ui.cta_brush_load") : I18n.get("voxelshift.ui.cta_brush_pick");
            }
        } else if (selectedEntry != null) {
            ctaLabel = selectedUnlocked ? I18n.get("voxelshift.ui.cta_morph_now") : I18n.get("voxelshift.ui.cta_locked");
        } else if (scaleDiffersFromCurrent) {
            ctaLabel = I18n.get("voxelshift.ui.cta_apply_size", MorphData.formatScale(pendingScale));
        } else {
            ctaLabel = I18n.get("voxelshift.ui.cta_select_form");
        }
        EssentialUiTheme.drawPillButton(graphics, this.font, primaryCtaRect.x, primaryCtaRect.y, primaryCtaRect.w, primaryCtaRect.h,
                ctaLabel, ctaReady, false, primaryCtaRect.contains(mouseX, mouseY),
                disguiseBrushPickerMode ? EssentialUiTheme.ACCENT_PURPLE
                        : (!selectedUnlocked ? EssentialUiTheme.ACCENT_GOLD : EssentialUiTheme.ACCENT_COBALT));

        drawScaleSlider(graphics, mouseX, mouseY);

        for (int i = 0; i < SIZE_PRESETS.length && i < sizePresetRects.size(); i++) {
            float sz = SIZE_PRESETS[i];
            Rect r = sizePresetRects.get(i);
            boolean eq = Math.abs(pendingScale - sz) < 0.05F;
            String lbl = sz < 1.0F ? (sz == 0.25F ? ".25" : ".5") : ((int) sz + "x");
            EssentialUiTheme.drawPillButton(graphics, this.font, r.x, r.y, r.w, r.h,
                    lbl, false, eq, r.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);
        }

        drawThirdPersonCameraControls(graphics, mc, current, cfg, mouseX, mouseY);

        EssentialUiTheme.drawPillButton(graphics, this.font, saveComboRect.x, saveComboRect.y, saveComboRect.w, saveComboRect.h,
                I18n.get("voxelshift.ui.btn_save"), false, false, saveComboRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_GOLD);
        EssentialUiTheme.drawPillButton(graphics, this.font, randomBtnRect.x, randomBtnRect.y, randomBtnRect.w, randomBtnRect.h,
                I18n.get("voxelshift.ui.btn_rand"), false, false, randomBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
        EssentialUiTheme.drawPillButton(graphics, this.font, swapBtnRect.x, swapBtnRect.y, swapBtnRect.w, swapBtnRect.h,
                I18n.get("voxelshift.ui.btn_swap"), false, false, swapBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_MINT);

        EssentialUiTheme.drawPillButton(graphics, this.font, toggleVisRect.x, toggleVisRect.y, toggleVisRect.w, toggleVisRect.h,
                (cfg.enableCreatureVision ? "● " : "") + I18n.get("voxelshift.ui.opt_vision"), false, cfg.enableCreatureVision, toggleVisRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);
        EssentialUiTheme.drawPillButton(graphics, this.font, toggleLocalRect.x, toggleLocalRect.y, toggleLocalRect.w, toggleLocalRect.h,
                (cfg.forceLocalOnlyMode ? "● " : "") + I18n.get("voxelshift.ui.opt_local"), false, cfg.forceLocalOnlyMode, toggleLocalRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_GOLD);
        EssentialUiTheme.drawPillButton(graphics, this.font, togglePeerRect.x, togglePeerRect.y, togglePeerRect.w, togglePeerRect.h,
                (cfg.enableLocalPeerSync ? "● " : "") + I18n.get("voxelshift.ui.opt_peer"), false, cfg.enableLocalPeerSync, togglePeerRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_MINT);
        EssentialUiTheme.drawPillButton(graphics, this.font, toggleInstRect.x, toggleInstRect.y, toggleInstRect.w, toggleInstRect.h,
                (cfg.enableAdaptiveInstinct ? "● " : "") + I18n.get("voxelshift.ui.opt_reflex"), false, cfg.enableAdaptiveInstinct, toggleInstRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);

        String modeLabel = multiplayerServer
                ? I18n.get("voxelshift.ui.mode_server")
                : (cfg.survivalUnlockMode ? I18n.get("voxelshift.ui.mode_survival") : I18n.get("voxelshift.ui.mode_creative"));
        int modeAccent = multiplayerServer
                ? EssentialUiTheme.ACCENT_MINT
                : (cfg.survivalUnlockMode ? EssentialUiTheme.ACCENT_GOLD : EssentialUiTheme.ACCENT_COBALT);
        EssentialUiTheme.drawPillButton(graphics, this.font, toggleModeRect.x, toggleModeRect.y, toggleModeRect.w, toggleModeRect.h,
                modeLabel, false, !multiplayerServer && cfg.survivalUnlockMode, toggleModeRect.contains(mouseX, mouseY), modeAccent);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawScaleSlider(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (scaleSliderRect == null) return;
        boolean hovered = draggingScaleSlider || scaleSliderRect.contains(mouseX, mouseY);
        EssentialUiTheme.drawBeveledRect(graphics, scaleSliderRect.x, scaleSliderRect.y, scaleSliderRect.w, scaleSliderRect.h,
                EssentialUiTheme.SURFACE_INPUT, hovered ? EssentialUiTheme.ACCENT_COBALT_HI : EssentialUiTheme.BORDER_SUBTLE);

        int pad = 4;
        int trackX = scaleSliderRect.x + pad;
        int trackW = Math.max(8, scaleSliderRect.w - pad * 2);
        int trackY = scaleSliderRect.y + scaleSliderRect.h / 2 - 1;
        graphics.fill(trackX, trackY, trackX + trackW, trackY + 2, EssentialUiTheme.BORDER_SUBTLE);

        float norm = scaleToSliderNorm(pendingScale);
        int fillW = Math.round(trackW * norm);
        if (fillW > 0) {
            graphics.fill(trackX, trackY, trackX + fillW, trackY + 2, EssentialUiTheme.ACCENT_COBALT);
        }

        int thumbX = trackX + Mth.clamp(fillW, 0, trackW);
        int thumbCol = hovered ? 0xFFFFFFFF : EssentialUiTheme.ACCENT_COBALT_HI;
        graphics.fill(thumbX - 2, scaleSliderRect.y + 2, thumbX + 3, scaleSliderRect.y + scaleSliderRect.h - 2, thumbCol);
    }

    private void drawThirdPersonCameraControls(
            GuiGraphicsExtractor graphics, Minecraft mc, MorphData current, VoxelShiftConfig cfg, int mouseX, int mouseY
    ) {
        if (camSliderRect == null || fovSliderRect == null) return;
        MorphData refData = (selectedEntry != null ? buildPreviewMorphData(selectedEntry) : current);
        if (refData == null) refData = MorphData.HUMAN;
        refData = refData.withScale(pendingScale);
        float autoCamDist = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, refData);
        boolean customCam = cfg.thirdPersonCamDistance > 0.0F;
        float shownCamDist = customCam ? cfg.thirdPersonCamDistance : autoCamDist;

        drawInlineSlider(graphics, camSliderRect,
                ThirdPersonCameraController.camDistToNorm(shownCamDist),
                draggingCamSlider || camSliderRect.contains(mouseX, mouseY),
                customCam ? EssentialUiTheme.ACCENT_MINT : EssentialUiTheme.ACCENT_COBALT,
                customCam
                        ? I18n.get("voxelshift.ui.cam_custom", String.format(Locale.US, "%.1f", shownCamDist))
                        : I18n.get("voxelshift.ui.cam_auto", String.format(Locale.US, "%.1f", autoCamDist)));
        if (camResetRect != null) {
            EssentialUiTheme.drawPillButton(graphics, this.font, camResetRect.x, camResetRect.y, camResetRect.w, camResetRect.h,
                    "↺", false, customCam, camResetRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_GOLD);
        }

        boolean customFov = cfg.thirdPersonFov > 0.0F;
        float baseFov = (mc.options != null) ? mc.options.fov().get().floatValue() : 70.0F;
        float shownFov = customFov ? cfg.thirdPersonFov : baseFov;
        drawInlineSlider(graphics, fovSliderRect,
                ThirdPersonCameraController.fovToNorm(shownFov),
                draggingFovSlider || fovSliderRect.contains(mouseX, mouseY),
                customFov ? EssentialUiTheme.ACCENT_PURPLE : EssentialUiTheme.ACCENT_COBALT,
                customFov
                        ? I18n.get("voxelshift.ui.fov_custom", (int) Math.round(shownFov))
                        : I18n.get("voxelshift.ui.fov_auto"));
        if (fovResetRect != null) {
            EssentialUiTheme.drawPillButton(graphics, this.font, fovResetRect.x, fovResetRect.y, fovResetRect.w, fovResetRect.h,
                    "↺", false, customFov, fovResetRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_GOLD);
        }
    }

    private void drawInlineSlider(
            GuiGraphicsExtractor graphics, Rect r, float norm, boolean hovered, int accent, String label
    ) {
        EssentialUiTheme.drawBeveledRect(graphics, r.x, r.y, r.w, r.h,
                EssentialUiTheme.SURFACE_INPUT, hovered ? EssentialUiTheme.ACCENT_COBALT_HI : EssentialUiTheme.BORDER_SUBTLE);
        int innerW = Math.max(4, r.w - 2);
        int fillW = Math.round(innerW * Mth.clamp(norm, 0.0F, 1.0F));
        if (fillW > 0) {
            int fillCol = (accent & 0x00FFFFFF) | 0x44000000;
            graphics.fill(r.x + 1, r.y + 1, r.x + 1 + fillW, r.y + r.h - 1, fillCol);
        }
        int thumbX = r.x + 1 + Mth.clamp(fillW, 1, innerW - 1);
        graphics.fill(thumbX - 1, r.y + 1, thumbX + 1, r.y + r.h - 1, hovered ? 0xFFFFFFFF : accent);
        graphics.centeredText(this.font, EssentialUiTheme.trim(this.font, label, r.w - 4),
                r.x + r.w / 2, r.y + 3, EssentialUiTheme.TEXT_PRIMARY);
    }

    private void applyCamSliderAtMouseX(double mx) {
        if (camSliderRect == null) return;
        int innerW = Math.max(4, camSliderRect.w - 2);
        float norm = Mth.clamp((float) ((mx - (camSliderRect.x + 1)) / (double) innerW), 0.0F, 1.0F);
        VoxelShiftConfig.get().thirdPersonCamDistance = ThirdPersonCameraController.normToCamDist(norm);
    }

    private void applyFovSliderAtMouseX(double mx) {
        if (fovSliderRect == null) return;
        int innerW = Math.max(4, fovSliderRect.w - 2);
        float norm = Mth.clamp((float) ((mx - (fovSliderRect.x + 1)) / (double) innerW), 0.0F, 1.0F);
        VoxelShiftConfig.get().thirdPersonFov = ThirdPersonCameraController.normToFov(norm);
    }

    public static float scaleToSliderNorm(float scale) {
        float clamped = Mth.clamp(scale, MorphData.SLIDER_MIN_SCALE, MorphData.SLIDER_MAX_SCALE);
        double lo = Math.log(MorphData.SLIDER_MIN_SCALE);
        double hi = Math.log(MorphData.SLIDER_MAX_SCALE);
        return Mth.clamp((float) ((Math.log(clamped) - lo) / (hi - lo)), 0.0F, 1.0F);
    }

    public static float sliderNormToScale(float norm) {
        float t = Mth.clamp(norm, 0.0F, 1.0F);
        if (t <= 0.0005F) return MorphData.SLIDER_MIN_SCALE;
        if (t >= 0.9995F) return MorphData.SLIDER_MAX_SCALE;
        double raw = MorphData.SLIDER_MIN_SCALE * Math.pow(MorphData.SLIDER_MAX_SCALE / MorphData.SLIDER_MIN_SCALE, t);
        if (raw >= 100.0) raw = Math.round(raw);
        else if (raw >= 10.0) raw = Math.round(raw * 10.0) / 10.0;
        else if (raw >= 0.1) raw = Math.round(raw * 100.0) / 100.0;
        else raw = Math.round(raw * 1000.0) / 1000.0;
        return Mth.clamp((float) raw, MorphData.SLIDER_MIN_SCALE, MorphData.SLIDER_MAX_SCALE);
    }

    public static int computeCenteredPreviewScale(MorphData previewData, int boxW, int boxH) {
        float[] dims = MorphEntityRenderHandler.computePreviewBoxDims(previewData);
        int w = Math.max(24, boxW);
        int h = Math.max(24, boxH);
        float fitH = (h * 0.76F) / Math.max(0.55F, dims[1]);
        float fitW = (w * 0.74F) / Math.max(0.55F, dims[0]);
        return Mth.clamp((int) Math.floor(Math.min(fitH, fitW)), 6, 44);
    }

    private void syncScaleInputText() {
        if (scaleInputBox == null) return;
        updatingScaleBox = true;
        try {
            scaleInputBox.setValue(MorphData.formatScale(pendingScale));
        } finally {
            updatingScaleBox = false;
        }
    }

    private void applySliderAtMouseX(double mx) {
        if (scaleSliderRect == null) return;
        int pad = 4;
        int trackX = scaleSliderRect.x + pad;
        int trackW = Math.max(8, scaleSliderRect.w - pad * 2);
        float norm = Mth.clamp((float) ((mx - trackX) / (double) trackW), 0.0F, 1.0F);
        pendingScale = sliderNormToScale(norm);
        userPickedScale = true;
        stageNotice = "";
        syncScaleInputText();
    }

    private void tryPreviewScaleInput(String raw) {
        if (raw == null || raw.isBlank()) return;
        String clean = raw.trim().replace(',', '.').replace("x", "").replace("X", "");
        if (clean.isEmpty() || clean.equals(".") || clean.equals("-")) return;
        try {
            double val = Double.parseDouble(clean);
            if (!Double.isFinite(val)) return;
            if (val >= MorphData.MIN_SCALE && val <= MorphData.MAX_SCALE) {
                pendingScale = (float) val;
                userPickedScale = true;
                stageNotice = "";
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private boolean commitScaleInputText(String raw) {
        if (raw == null || raw.isBlank()) {
            syncScaleInputText();
            return false;
        }
        String clean = raw.trim().replace(',', '.').replace("x", "").replace("X", "");
        try {
            double parsed = Double.parseDouble(clean);
            if (!Double.isFinite(parsed)) {
                syncScaleInputText();
                return false;
            }
            boolean clampedLow = parsed < MorphData.MIN_SCALE;
            boolean clampedHigh = parsed > MorphData.MAX_SCALE;
            float clamped = clampedLow ? MorphData.MIN_SCALE : (clampedHigh ? MorphData.MAX_SCALE : (float) parsed);
            pendingScale = clamped;
            userPickedScale = true;
            syncScaleInputText();
            if (clampedLow || clampedHigh) {
                stageNotice = I18n.get("voxelshift.ui.scale_clamped",
                        MorphData.formatScale(MorphData.MIN_SCALE), MorphData.formatScale(MorphData.MAX_SCALE));
                stageNoticeUntilMs = System.currentTimeMillis() + 2400L;
            } else {
                stageNotice = "";
            }
            return true;
        } catch (NumberFormatException e) {
            syncScaleInputText();
            return false;
        }
    }

    private MorphData buildPreviewMorphData(Entry entry) {
        if (entry == null) return null;
        return switch (entry.kind) {
            case BLOCK -> new MorphData(
                    MorphMode.BLOCK, entry.blockState, null,
                    false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 1, "", "", 1.0F);
            case MOB -> new MorphData(
                    MorphMode.MOB, Blocks.AIR.defaultBlockState(), entry.id,
                    false, 0.0F, false, 0, 0, 0, pendingVariantIndex, pendingSpecialToggle, 0, 0, 1, "", "", 1.0F);
            case PACK -> entry.pack != null
                    ? new MorphData(
                    MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                    BuiltInRegistries.ENTITY_TYPE.getKey(entry.pack.baseEntity()),
                    false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 1, entry.pack.id(), "", 1.0F)
                    : null;
            case PLAYER -> new MorphData(
                    MorphMode.PLAYER, Blocks.AIR.defaultBlockState(), null,
                    false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 1, "", entry.playerName, 1.0F);
            case PRESET -> {
                MorphPresetManager.MorphPreset pr = entry.preset;
                if (pr == null) yield null;
                if (pr.mode() == MorphMode.BLOCK) {
                    Identifier bid = Identifier.tryParse(pr.targetId);
                    Block b = (bid != null && BuiltInRegistries.BLOCK.containsKey(bid)) ? BuiltInRegistries.BLOCK.getValue(bid) : Blocks.STONE;
                    yield new MorphData(MorphMode.BLOCK, b.defaultBlockState(), null,
                            false, 0.0F, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0, 1, "", "", 1.0F);
                }
                if (pr.mode() == MorphMode.PLAYER) {
                    yield new MorphData(MorphMode.PLAYER, Blocks.AIR.defaultBlockState(), null,
                            false, 0.0F, false, 0, 0, 0, 0, false, 0, 0, 1, "", pr.targetId, 1.0F);
                }
                if (pr.isChimera()) {
                    ChimeraSpec ch = ChimeraSpec.decode(pr.chimeraSpec);
                    if (ch != null) {
                        yield new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), ch.bodyId(),
                                false, 0.0F, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0, 1, "", "", 1.0F, ch.encode(), 0, 0, 0);
                    }
                }
                if (pr.isPack()) {
                    MorphPackRegistry.MorphPack pk = MorphPackRegistry.get(pr.targetId.substring(5));
                    if (pk != null) {
                        yield new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(),
                                BuiltInRegistries.ENTITY_TYPE.getKey(pk.baseEntity()),
                                false, 0.0F, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0, 1, pk.id(), "", 1.0F);
                    }
                }
                Identifier eid = Identifier.tryParse(pr.targetId);
                yield (eid != null && BuiltInRegistries.ENTITY_TYPE.containsKey(eid))
                        ? new MorphData(MorphMode.MOB, Blocks.AIR.defaultBlockState(), eid,
                        false, 0.0F, false, 0, 0, 0, pr.variantIndex, pr.specialToggle, 0, 0, 1, "", "", 1.0F)
                        : null;
            }
        };
    }

    private static String describeCurrentForm(MorphData d) {
        if (d == null || d.isHuman()) return I18n.get("voxelshift.form.human");
        if (d.isPlayerDisguise()) return d.playerName();
        if (d.isBlock()) return d.blockState().getBlock().getName().getString();
        if (d.isChimera() && d.resolveChimera() != null) return d.resolveChimera().name();
        if (d.isPack() && d.resolvePack() != null) return d.resolvePack().displayName();
        if (d.isMob() && d.resolveEntityType() != null) return d.resolveEntityType().getDescription().getString();
        return d.mode().name();
    }

    @Override
    public void removed() {
        MorphEntityRenderHandler.studioPreviewOverride = null;
        super.removed();
    }

    private void selectEntry(Entry entry) {
        if (entry == null) return;
        Minecraft mc = Minecraft.getInstance();
        MorphData current = (mc != null && mc.player != null) ? MorphManager.getClient(mc.player.getUUID()) : MorphData.HUMAN;
        selectedEntry = entry;
        stageNotice = "";

        if (entry.kind == EntryKind.MOB && entry.entityType != null) {
            if (current.isMob() && !current.isPack() && entry.id.equals(current.entityTypeId())) {
                pendingVariantIndex = current.variantIndex();
                pendingSpecialToggle = current.specialToggle();
            } else {
                pendingVariantIndex = MobVariantRegistry.defaultVariantFor(entry.entityType);
                pendingSpecialToggle = false;
            }
        } else if (entry.kind == EntryKind.PRESET && entry.preset != null) {
            if (!userPickedScale) {
                pendingScale = MorphData.sanitizeScale(entry.preset.sizeScale);
                syncScaleInputText();
            }
            pendingVariantIndex = entry.preset.variantIndex;
            pendingSpecialToggle = entry.preset.specialToggle;
        } else {
            pendingVariantIndex = 0;
            pendingSpecialToggle = false;
        }
        playClick(1.12F);
    }

    private void stepStagedOrLiveVariant(int step) {
        Minecraft mc = Minecraft.getInstance();
        if (selectedEntry != null && selectedEntry.kind == EntryKind.MOB && selectedEntry.entityType != null
                && MobVariantRegistry.hasVariants(selectedEntry.entityType)) {
            MorphData tmp = buildPreviewMorphData(selectedEntry);
            MorphData stepped = MobVariantRegistry.stepVariant(tmp, mc != null ? mc.level : null, step);
            if (stepped != null) {
                pendingVariantIndex = stepped.variantIndex();
                pendingSpecialToggle = stepped.specialToggle();
            }
            return;
        }
        ClientMorphBridge.sendAction(MorphActionPayload.cycleVariant(step));
    }

    private boolean confirmMorphNow() {
        if (scaleInputBox != null && scaleInputBox.isFocused()) {
            commitScaleInputText(scaleInputBox.getValue());
        }
        Minecraft mc = Minecraft.getInstance();
        MorphData current = (mc != null && mc.player != null) ? MorphManager.getClient(mc.player.getUUID()) : MorphData.HUMAN;

        if (selectedEntry != null) {
            boolean creative = mc != null && mc.player != null && mc.player.isCreative();
            boolean unlocked = isEntryUnlocked(selectedEntry, mc, creative, isMultiplayerServerClient(mc), VoxelShiftConfig.get());
            if (!disguiseBrushPickerMode && !unlocked) {
                playClick(0.70F);
                stageNotice = I18n.get("voxelshift.ui.notice_locked");
                stageNoticeUntilMs = System.currentTimeMillis() + 2600L;
                return false;
            }
            activateEntry(selectedEntry, current);
            return true;
        }

        if (!disguiseBrushPickerMode && userPickedScale && Math.abs(pendingScale - current.morphScale()) > 0.00005F) {
            playClick(1.20F);
            ClientMorphBridge.sendAction(MorphActionPayload.setScale(pendingScale));
            onClose();
            return true;
        }

        playClick(0.75F);
        stageNotice = disguiseBrushPickerMode
                ? I18n.get("voxelshift.ui.notice_pick_target")
                : I18n.get("voxelshift.ui.notice_pick_form");
        stageNoticeUntilMs = System.currentTimeMillis() + 2400L;
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x();
        double my = event.y();
        int btn = event.button();
        Minecraft mc = Minecraft.getInstance();
        VoxelShiftConfig cfg = VoxelShiftConfig.get();

        if (scaleInputBox != null && scaleInputRect != null && !scaleInputRect.contains(mx, my) && scaleInputBox.isFocused()) {
            commitScaleInputText(scaleInputBox.getValue());
            scaleInputBox.setFocused(false);
        }

        if (btn == 0 && scaleSliderRect != null && scaleSliderRect.contains(mx, my)) {
            draggingScaleSlider = true;
            applySliderAtMouseX(mx);
            playClick(1.18F);
            return true;
        }
        if (btn == 0 && camSliderRect != null && camSliderRect.contains(mx, my)) {
            draggingCamSlider = true;
            applyCamSliderAtMouseX(mx);
            playClick(1.15F);
            return true;
        }
        if (btn == 0 && camResetRect != null && camResetRect.contains(mx, my)) {
            ThirdPersonCameraController.resetCameraDistanceToDefault();
            MorphData ref = (selectedEntry != null ? buildPreviewMorphData(selectedEntry)
                    : (mc.player != null ? MorphManager.getClient(mc.player.getUUID()) : MorphData.HUMAN));
            float defCam = ThirdPersonCameraController.computeDefaultCameraDistance(mc.player, (ref != null ? ref : MorphData.HUMAN).withScale(pendingScale));
            stageNotice = I18n.get("voxelshift.ui.cam_reset_notice", String.format(Locale.US, "%.1f", defCam));
            stageNoticeUntilMs = System.currentTimeMillis() + 2200L;
            playClick(1.0F);
            return true;
        }
        if (btn == 0 && fovSliderRect != null && fovSliderRect.contains(mx, my)) {
            draggingFovSlider = true;
            applyFovSliderAtMouseX(mx);
            playClick(1.15F);
            return true;
        }
        if (btn == 0 && fovResetRect != null && fovResetRect.contains(mx, my)) {
            ThirdPersonCameraController.resetThirdPersonFovToDefault();
            stageNotice = I18n.get("voxelshift.ui.fov_reset_notice");
            stageNoticeUntilMs = System.currentTimeMillis() + 2200L;
            playClick(1.0F);
            return true;
        }

        for (int i = 0; i < RAIL_TABS.length && i < railTabRects.size(); i++) {
            if (railTabRects.get(i).contains(mx, my)) {
                playClick(1.2F);
                switchTab(RAIL_TABS[i]);
                return true;
            }
        }
        if (chimeraBtnRect != null && chimeraBtnRect.contains(mx, my)) {
            playClick(1.3F);
            if (mc.gui != null) mc.gui.setScreen(new ChimeraLabScreen());
            return true;
        }
        if (brushModeBtnRect != null && brushModeBtnRect.contains(mx, my)) {
            playClick(1.2F);
            disguiseBrushPickerMode = !disguiseBrushPickerMode;
            computeLayout();
            return true;
        }
        if (swarmBtnRect != null && swarmBtnRect.contains(mx, my)) {
            playClick(1.25F);
            if (userPickedScale) ClientMorphBridge.sendAction(MorphActionPayload.setScale(pendingScale));
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.SET_SWARM));
            onClose();
            return true;
        }
        if (humanBtnRect != null && humanBtnRect.contains(mx, my)) {
            playClick(0.95F);
            if (userPickedScale) ClientMorphBridge.sendAction(MorphActionPayload.setScale(pendingScale));
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
            onClose();
            return true;
        }

        if (isMobCategoryTab(currentTab)) {
            for (int i = 0; i < MOB_SUBFILTERS.length && i < subFilterRects.size(); i++) {
                if (subFilterRects.get(i).contains(mx, my)) {
                    playClick(1.15F);
                    switchTab(MOB_SUBFILTERS[i]);
                    return true;
                }
            }
            if (unownedChipRect != null && unownedChipRect.contains(mx, my)) {
                playClick(1.22F);
                unownedOnly = !unownedOnly;
                scrollRows = 0;
                rebuildFilter();
                return true;
            }
        }
        if (disguiseBrushPickerMode && brushMySkinRect != null && brushMySkinRect.contains(mx, my)) {
            if (mc.player != null) {
                loadDisguiseOntoBrush(EntityDisguiseData.skinImprint(mc.player.getGameProfile().name()));
            }
            return true;
        }
        if (disguiseBrushPickerMode && brushClearRect != null && brushClearRect.contains(mx, my)) {
            disguiseBrushPickerMode = false;
            computeLayout();
            return true;
        }

        if (variantPrevRect != null && variantPrevRect.contains(mx, my)) {
            playClick(0.95F);
            stepStagedOrLiveVariant(-1);
            return true;
        }
        if (variantNextRect != null && variantNextRect.contains(mx, my)) {
            playClick(1.25F);
            stepStagedOrLiveVariant(1);
            return true;
        }
        if (variantBabyRect != null && variantBabyRect.contains(mx, my)) {
            playClick(1.32F);
            stepStagedOrLiveVariant(99);
            return true;
        }
        if (primaryCtaRect != null && primaryCtaRect.contains(mx, my)) {
            confirmMorphNow();
            return true;
        }
        for (int i = 0; i < SIZE_PRESETS.length && i < sizePresetRects.size(); i++) {
            if (sizePresetRects.get(i).contains(mx, my)) {
                playClick(1.15F);
                pendingScale = SIZE_PRESETS[i];
                userPickedScale = true;
                stageNotice = "";
                syncScaleInputText();
                return true;
            }
        }
        if (saveComboRect != null && saveComboRect.contains(mx, my)) {
            saveCurrentAsComboPreset();
            return true;
        }
        if (randomBtnRect != null && randomBtnRect.contains(mx, my)) {
            playClick(1.3F);
            if (userPickedScale) ClientMorphBridge.sendAction(MorphActionPayload.setScale(pendingScale));
            ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.RANDOM_MORPH));
            onClose();
            return true;
        }
        if (swapBtnRect != null && swapBtnRect.contains(mx, my)) {
            playClick(1.25F);
            if (userPickedScale) ClientMorphBridge.sendAction(MorphActionPayload.setScale(pendingScale));
            ClientMorphBridge.triggerLookTargetSwap();
            onClose();
            return true;
        }
        if (toggleVisRect != null && toggleVisRect.contains(mx, my)) {
            playClick(1.1F);
            cfg.enableCreatureVision = !cfg.enableCreatureVision;
            VoxelShiftConfig.save();
            return true;
        }
        if (toggleLocalRect != null && toggleLocalRect.contains(mx, my)) {
            playClick(1.1F);
            cfg.forceLocalOnlyMode = !cfg.forceLocalOnlyMode;
            VoxelShiftConfig.save();
            return true;
        }
        if (togglePeerRect != null && togglePeerRect.contains(mx, my)) {
            playClick(1.1F);
            cfg.enableLocalPeerSync = !cfg.enableLocalPeerSync;
            VoxelShiftConfig.save();
            if (cfg.enableLocalPeerSync) LocalPeerSync.startForCurrentServer(mc);
            else LocalPeerSync.stop();
            return true;
        }
        if (toggleInstRect != null && toggleInstRect.contains(mx, my)) {
            playClick(1.1F);
            cfg.enableAdaptiveInstinct = !cfg.enableAdaptiveInstinct;
            VoxelShiftConfig.save();
            return true;
        }
        if (toggleModeRect != null && toggleModeRect.contains(mx, my)) {
            if (isMultiplayerServerClient(mc)) {
                playClick(1.25F);
                stageNotice = I18n.get("voxelshift.ui.notice_server_free");
                stageNoticeUntilMs = System.currentTimeMillis() + 2200L;
            } else {
                playClick(1.15F);
                cfg.survivalUnlockMode = !cfg.survivalUnlockMode;
                VoxelShiftConfig.save();
                stageNotice = cfg.survivalUnlockMode
                        ? I18n.get("voxelshift.ui.notice_survival")
                        : I18n.get("voxelshift.ui.notice_creative");
                stageNoticeUntilMs = System.currentTimeMillis() + 2200L;
            }
            return true;
        }

        if (hoveredEntry != null) {
            if (btn == 1) {
                boolean added = cfg.toggleFavorite(hoveredEntry.favKey);
                playClick(added ? 1.4F : 0.85F);
                if (currentTab == Tab.FAVORITES) rebuildFilter();
                return true;
            }
            if (btn == 0) {
                boolean sameSelected = selectedEntry != null && selectedEntry.favKey.equals(hoveredEntry.favKey);
                if (doubled && sameSelected) {
                    confirmMorphNow();
                } else {
                    selectEntry(hoveredEntry);
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (draggingScaleSlider && event.button() == 0) {
            applySliderAtMouseX(event.x());
            return true;
        }
        if (draggingCamSlider && event.button() == 0) {
            applyCamSliderAtMouseX(event.x());
            return true;
        }
        if (draggingFovSlider && event.button() == 0) {
            applyFovSliderAtMouseX(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScaleSlider) {
            draggingScaleSlider = false;
            return true;
        }
        if (draggingCamSlider) {
            draggingCamSlider = false;
            VoxelShiftConfig.save();
            return true;
        }
        if (draggingFovSlider) {
            draggingFovSlider = false;
            VoxelShiftConfig.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    private void activateEntry(Entry entry, MorphData current) {
        if (entry == null) return;
        Minecraft mc = Minecraft.getInstance();
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        float chosenScale = MorphData.sanitizeScale(pendingScale);

        if (disguiseBrushPickerMode) {
            EntityDisguiseData d = switch (entry.kind) {
                case BLOCK -> EntityDisguiseData.block(entry.blockState, chosenScale);
                case MOB -> EntityDisguiseData.mob(entry.id, chosenScale);
                case PLAYER -> EntityDisguiseData.player(entry.playerName, chosenScale);
                case PACK -> entry.pack != null
                        ? EntityDisguiseData.mob(BuiltInRegistries.ENTITY_TYPE.getKey(entry.pack.baseEntity()), chosenScale)
                        : EntityDisguiseData.NONE;
                case PRESET -> {
                    if (entry.preset == null) yield EntityDisguiseData.NONE;
                    float psc = userPickedScale ? chosenScale : entry.preset.sizeScale;
                    if (entry.preset.isChimera()) yield EntityDisguiseData.chimera(entry.preset.chimeraSpec, psc);
                    if (entry.preset.mode() == MorphMode.PLAYER) yield EntityDisguiseData.player(entry.preset.targetId, psc);
                    if (entry.preset.mode() == MorphMode.BLOCK) {
                        Identifier bid = Identifier.tryParse(entry.preset.targetId);
                        Block b = (bid != null && BuiltInRegistries.BLOCK.containsKey(bid)) ? BuiltInRegistries.BLOCK.getValue(bid) : Blocks.AIR;
                        yield b != Blocks.AIR ? EntityDisguiseData.block(b.defaultBlockState(), psc) : EntityDisguiseData.NONE;
                    }
                    Identifier eid = Identifier.tryParse(entry.preset.targetId);
                    yield (eid != null && BuiltInRegistries.ENTITY_TYPE.containsKey(eid)) ? EntityDisguiseData.mob(eid, psc) : EntityDisguiseData.NONE;
                }
            };
            if (d.isActive()) {
                loadDisguiseOntoBrush(d);
            }
            return;
        }

        cfg.pushRecent(entry.favKey);
        playClick(1.25F);
        float yaw = mc != null && mc.player != null ? mc.player.getYRot() : 0.0F;
        boolean applyScale = userPickedScale || Math.abs(chosenScale - current.morphScale()) > 0.00005F;

        if (entry.kind == EntryKind.PRESET && entry.preset != null) {
            MorphPresetManager.MorphPreset pr = entry.preset;
            if (userPickedScale && Math.abs(chosenScale - pr.sizeScale) > 0.00005F) {
                pr = new MorphPresetManager.MorphPreset(
                        pr.id, pr.name, pr.mode(), pr.targetId, pr.chimeraSpec,
                        chosenScale, pr.variantIndex, pr.specialToggle, pr.blockHanging, pr.visionEnabled);
            }
            ClientMorphBridge.applyPresetClient(pr);
            onClose();
            return;
        }

        if (applyScale) {
            ClientMorphBridge.sendAction(MorphActionPayload.setScale(chosenScale));
        }
        switch (entry.kind) {
            case BLOCK -> ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(entry.blockState, yaw));
            case MOB -> {
                ClientMorphBridge.sendAction(MorphActionPayload.morphMob(entry.id, pendingVariantIndex));
                if (pendingSpecialToggle && (entry.entityType == EntityTypes.CREEPER || entry.entityType == EntityTypes.SNOW_GOLEM)) {
                    ClientMorphBridge.sendAction(MorphActionPayload.cycleVariant(1));
                }
            }
            case PACK -> ClientMorphBridge.sendAction(MorphActionPayload.morphPack(entry.pack.id()));
            case PLAYER -> ClientMorphBridge.sendAction(MorphActionPayload.morphPlayer(entry.playerName));
            case PRESET -> {}
        }
        onClose();
    }

    public void selectSizePresetForTest(float scale) {
        pendingScale = MorphData.sanitizeScale(scale);
        userPickedScale = true;
        stageNotice = "";
        syncScaleInputText();
    }

    public void setScaleSliderNormForTest(float norm) {
        pendingScale = sliderNormToScale(norm);
        userPickedScale = true;
        stageNotice = "";
        syncScaleInputText();
    }

    public float getScaleSliderNormForTest() {
        return scaleToSliderNorm(pendingScale);
    }

    public boolean submitScaleInputForTest(String raw) {
        return commitScaleInputText(raw);
    }

    public String getScaleInputTextForTest() {
        return scaleInputBox != null ? scaleInputBox.getValue() : MorphData.formatScale(pendingScale);
    }

    public float getPendingScaleForTest() {
        return pendingScale;
    }

    public String getSelectedFavKeyForTest() {
        return selectedEntry != null ? selectedEntry.favKey : "";
    }

    public boolean selectEntryByFavKeyForTest(String favKey) {
        if (favKey == null || favKey.isEmpty()) return false;
        for (Entry e : filtered) {
            if (favKey.equals(e.favKey)) {
                selectEntry(e);
                return true;
            }
        }
        return false;
    }

    public void stepVariantForTest(int step) {
        stepStagedOrLiveVariant(step);
    }

    public int getPendingVariantIndexForTest() {
        return pendingVariantIndex;
    }

    public boolean clickMorphNowForTest() {
        return confirmMorphNow();
    }

    public String getFirstFilteredFavKeyForTest() {
        return filtered.isEmpty() ? "" : filtered.get(0).favKey;
    }

    private void loadDisguiseOntoBrush(EntityDisguiseData disguise) {
        playClick(1.35F);
        if (directTransformEntityId > 0) {
            ClientMorphBridge.transformSpecificMob(directTransformEntityId, disguise);
        } else {
            ClientMorphBridge.setLocalBrushPreset(disguise);
            ClientMorphBridge.sendAction(MorphActionPayload.setBrushDisguise(disguise.encodeWire()));
        }
        onClose();
    }

    private void saveCurrentAsComboPreset() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;
        MorphData cur = MorphManager.getClient(mc.player.getUUID());
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        MorphPresetManager.MorphPreset saved = MorphPresetManager.saveOrUpdate(
                MorphPresetManager.captureFromCurrent(cur, cfg.enableCreatureVision, ""));
        if (saved != null) {
            if (!cfg.isFavorite(saved.favKey())) cfg.toggleFavorite(saved.favKey());
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.45F, 0.5F));
            mc.player.sendOverlayMessage(Component.translatable("voxelshift.msg.saved_combo", saved.name));
            switchTab(Tab.PRESETS);
        }
    }

    private void playClick(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.5F));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = getMaxScrollRows();
        if (max > 0) {
            scrollRows = Mth.clamp(scrollRows - (scrollY > 0 ? 1 : -1), 0, max);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            if (scaleInputBox != null && scaleInputBox.isFocused()) {
                commitScaleInputText(scaleInputBox.getValue());
                scaleInputBox.setFocused(false);
                return true;
            }
            if (selectedEntry != null || userPickedScale) {
                confirmMorphNow();
                return true;
            }
        }
        return super.keyPressed(event);
    }
}
