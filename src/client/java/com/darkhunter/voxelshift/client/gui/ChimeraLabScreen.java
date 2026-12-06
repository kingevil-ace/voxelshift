package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.render.ChimeraPartRenderer;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class ChimeraLabScreen extends Screen {
    public enum Slot {
        BODY("Body (Thân)", "Base torso, hitbox & HP", false, true),
        HEAD("Head (Đầu)", "Replaces head + Vision [B]", true, true),
        ARMS("Arms (Tay)", "Replaces arms + Melee/Carry", true, true),
        LEGS("Legs (Chân)", "Replaces legs + Climb/Step", true, true),
        WINGS("Wings (Cánh)", "Curved 3D wings + Flight", true, true),
        SKILL_Z("Skill [Z]", "Primary active skill donor", true, false),
        SKILL_X("Skill [X]", "Secondary active skill donor", true, false),
        PASSIVE("Passive DNA", "Extra fire/water/fall traits", true, false);

        public final String title;
        public final String hint;
        public final boolean optional;
        public final boolean isAnatomy;

        Slot(String title, String hint, boolean optional, boolean isAnatomy) {
            this.title = title;
            this.hint = hint;
            this.optional = optional;
            this.isAnatomy = isAnatomy;
        }

        public static Slot[] anatomySlots() {
            return new Slot[] { BODY, HEAD, ARMS, LEGS, WINGS };
        }

        public static Slot[] skillSlots() {
            return new Slot[] { SKILL_Z, SKILL_X, PASSIVE };
        }
    }

    private record MobItem(ResourceLocation id, EntityType<?> type, String name, String searchKey, ItemStack icon, MobProfile profile) {}
    private record Rect(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static ChimeraSpec draft = ChimeraSpec.getStarterRecipes().get(0);
    private static float draftScale = 1.0F;
    private static boolean draftVision = false;

    private final List<MobItem> allMobs = new ArrayList<>();
    private final List<MobItem> filteredMobs = new ArrayList<>();
    private final List<Rect> slotRects = new ArrayList<>();
    private final List<Slot> visibleSlots = new ArrayList<>();
    private final List<Rect> recipeRects = new ArrayList<>();
    private final List<ChimeraSpec> starterRecipes = ChimeraSpec.getStarterRecipes();

    private boolean showingSkillsTab = false;
    private Slot activeSlot = Slot.HEAD;
    private boolean smartSlotFilter = false;
    private EditBox nameBox;
    private EditBox searchBox;
    private int scrollRows = 0;

    private static final float[] SCALES = {0.5F, 1.0F, 2.0F, 4.0F};
    private static final String[] SCALE_LABELS = {".5x", "1x", "2x", "4x"};

    private int panelX, panelY, panelW, panelH;
    private int leftX, leftW, midX, midW, rightX, rightW, topBodyY, bottomBarY;
    private int chamY, chamH, statY, statH, recHeaderY;
    private int gridX, gridY, gridW, gridH, cols, cellW, cellH, visibleRows;
    private int hoveredMobIdx = -1;
    private int hoveredSlotIdx = -1;
    private int hoveredRecipeIdx = -1;
    private String statusBanner = "";
    private long statusBannerUntil = 0L;

    private Rect backCatalogRect, partsTabRect, skillsTabRect, visionBtnRect;
    private Rect bestFilterRect, clearSlotRect;
    private Rect morphNowRect, saveComboRect, randBtnRect, resetBtnRect, closeBtnRect;
    private final List<Rect> scaleBtnRects = new ArrayList<>();

    public ChimeraLabScreen() {
        super(Component.literal("VoxelShift Chimera Fusion Lab"));
        buildMobList();
    }

    public ChimeraLabScreen(ChimeraSpec initial) {
        super(Component.literal("VoxelShift Chimera Fusion Lab"));
        if (initial != null) draft = initial;
        buildMobList();
    }

    public ChimeraSpec getCurrentDraft() {
        return draft;
    }

    private void buildMobList() {
        allMobs.clear();
        Minecraft mc = Minecraft.getInstance();
        for (EntityType<?> t : MobProfileRegistry.getAllMorphableCreatures()) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            String name = t.getDescription().getString();
            MobProfile prof = MobProfileRegistry.get(t, mc != null ? mc.level : null);
            String sk = (name + " " + id.getPath() + " " + prof.primarySkillName).toLowerCase(Locale.ROOT);
            allMobs.add(new MobItem(id, t, name, sk, MorphCatalogScreen.resolveMobIcon(t), prof));
        }
        allMobs.sort(Comparator.comparing(MobItem::name));
    }

    private boolean slotHasRecommendedFilter(Slot slot) {
        return slot == Slot.WINGS || slot == Slot.ARMS || slot == Slot.LEGS;
    }

    @Override
    protected void init() {
        super.init();

        panelW = Math.min(this.width - 10, 540);
        panelH = Math.min(this.height - 8, 326);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        topBodyY = panelY + 21;
        bottomBarY = panelY + panelH - 21;
        int availH = Math.max(120, bottomBarY - (topBodyY + 10) - 4);
        int innerW = panelW - 16;

        leftX = panelX + 8;
        leftW = Math.max(120, Math.round(innerW * 0.31F));
        midX = leftX + leftW + 5;
        midW = Math.max(128, Math.round(innerW * 0.34F));
        rightX = midX + midW + 5;
        rightW = Math.max(100, (panelX + panelW - 8) - rightX);

        backCatalogRect = new Rect(panelX + panelW - 60, panelY + 5, 54, 14);

        int contentTop = topBodyY + 10;
        int tabBtnW = (leftW - 3) / 2;
        partsTabRect = new Rect(leftX, contentTop, tabBtnW, 14);
        skillsTabRect = new Rect(leftX + tabBtnW + 3, contentTop, leftW - tabBtnW - 3, 14);

        visibleSlots.clear();
        slotRects.clear();
        Slot[] group = showingSkillsTab ? Slot.skillSlots() : Slot.anatomySlots();
        int slotsTop = contentTop + 17;
        int controlsH = 32;
        int slotAreaH = Math.max(92, availH - 17 - controlsH);
        int slotStep = Math.min(28, slotAreaH / group.length);
        int slotH = Math.max(18, slotStep - 2);
        for (int i = 0; i < group.length; i++) {
            visibleSlots.add(group[i]);
            slotRects.add(new Rect(leftX, slotsTop + i * slotStep, leftW, slotH));
        }

        int nameY = bottomBarY - 33;
        nameBox = new EditBox(this.font, leftX, nameY, leftW, 13, Component.literal("Chimera Name"));
        nameBox.setMaxLength(30);
        nameBox.setValue(draft.name());
        nameBox.setResponder(v -> {
            if (!v.isBlank()) draft = draft.withName(v);
        });
        addRenderableWidget(nameBox);

        int sizeY = nameY + 15;
        scaleBtnRects.clear();
        int btnGap = 2;
        int visW = 24;
        int scaleUnitW = Math.max(18, (leftW - visW - btnGap * 4) / 4);
        int sx = leftX;
        for (int i = 0; i < SCALES.length; i++) {
            scaleBtnRects.add(new Rect(sx, sizeY, scaleUnitW, 14));
            sx += scaleUnitW + btnGap;
        }
        visionBtnRect = new Rect(sx, sizeY, Math.max(20, (leftX + leftW) - sx), 14);

        int recH = 14;
        int recBlockH = 10 + 3 * (recH + 2);
        statH = 34;
        chamY = contentTop;
        chamH = Math.max(58, availH - statH - recBlockH - 7);
        statY = chamY + chamH + 3;
        recHeaderY = statY + statH + 3;

        recipeRects.clear();
        int recStartY = recHeaderY + 9;
        int rw = (midW - 3) / 2;
        for (int i = 0; i < starterRecipes.size(); i++) {
            int col = i % 2;
            int row = i / 2;
            recipeRects.add(new Rect(midX + col * (rw + 3), recStartY + row * (recH + 2), rw, recH));
        }

        int clearW = activeSlot.optional ? 26 : 0;
        int filtW = slotHasRecommendedFilter(activeSlot) ? 32 : 0;
        int sBoxW = Math.max(46, rightW - clearW - filtW - (clearW > 0 ? 2 : 0) - (filtW > 0 ? 2 : 0));
        String prevSearch = searchBox != null ? searchBox.getValue() : "";
        searchBox = new EditBox(this.font, rightX, contentTop, sBoxW, 13, Component.literal("Search"));
        searchBox.setHint(Component.literal("§7Search..."));
        searchBox.setValue(prevSearch);
        searchBox.setResponder(q -> {
            scrollRows = 0;
            rebuildMobFilter();
        });
        addRenderableWidget(searchBox);

        int bx = rightX + sBoxW + 2;
        if (slotHasRecommendedFilter(activeSlot)) {
            bestFilterRect = new Rect(bx, contentTop, filtW, 13);
            bx += filtW + 2;
        } else {
            bestFilterRect = null;
        }
        clearSlotRect = activeSlot.optional ? new Rect(bx, contentTop, clearW, 13) : null;

        gridX = rightX;
        gridY = contentTop + 16;
        gridW = rightW - 6;
        gridH = Math.max(54, bottomBarY - gridY - 4);
        cols = gridW >= 156 ? 2 : 1;
        cellW = gridW / cols;
        cellH = 20;
        visibleRows = Math.max(3, gridH / cellH);

        int ay = bottomBarY + 1;
        int gap = 4;
        int usable = innerW - gap * 4;
        int wMorph = Math.round(usable * 0.25F);
        int wSave = Math.round(usable * 0.29F);
        int wRand = Math.round(usable * 0.17F);
        int wReset = Math.round(usable * 0.15F);
        int wClose = usable - wMorph - wSave - wRand - wReset;

        int ax = panelX + 8;
        morphNowRect = new Rect(ax, ay, wMorph, 16);
        ax += wMorph + gap;
        saveComboRect = new Rect(ax, ay, wSave, 16);
        ax += wSave + gap;
        randBtnRect = new Rect(ax, ay, wRand, 16);
        ax += wRand + gap;
        resetBtnRect = new Rect(ax, ay, wReset, 16);
        ax += wReset + gap;
        closeBtnRect = new Rect(ax, ay, wClose, 16);

        rebuildMobFilter();
    }

    private void saveDraftAsPreset() {
        if (nameBox != null && !nameBox.getValue().isBlank()) {
            draft = draft.withName(nameBox.getValue());
        }
        String label = draft.name() + (Math.abs(draftScale - 1.0F) > 0.05F
                ? String.format(Locale.US, " %.2fx", draftScale) : "");
        MorphPresetManager.MorphPreset preset = new MorphPresetManager.MorphPreset(
                label, label, MorphMode.MOB, draft.bodyId().toString(), draft.encode(),
                draftScale, 0, false, false, draftVision
        );
        MorphPresetManager.MorphPreset saved = MorphPresetManager.saveOrUpdate(preset);
        if (saved != null) {
            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            if (!cfg.isFavorite(saved.favKey())) {
                cfg.toggleFavorite(saved.favKey());
            }
            playClick(1.45F);
            statusBanner = "§a★ Saved \"" + saved.name + "\" to Combos & Quick Wheel [,]!";
            statusBannerUntil = System.currentTimeMillis() + 3500L;
        }
    }

    private boolean isMobUnlockedForLab(ResourceLocation id) {
        if (id == null) return true;
        Minecraft mc = Minecraft.getInstance();
        boolean creative = mc != null && mc.player != null && mc.player.isCreative();
        if (creative || MorphCatalogScreen.isMultiplayerServerClient(mc) || ClientMorphBridge.isLocalMode()) {
            return true;
        }
        return VoxelShiftConfig.get().isUnlocked("mob:" + id);
    }

    private ResourceLocation findLockedDonorInSpec(ChimeraSpec spec) {
        if (spec == null) return null;
        ResourceLocation[] donors = {
                spec.bodyId(), spec.headId(), spec.armsId(), spec.legsId(), spec.wingsId(),
                spec.primarySkillId(), spec.secondarySkillId(), spec.passiveDonorId()
        };
        for (ResourceLocation id : donors) {
            if (id != null && !isMobUnlockedForLab(id)) return id;
        }
        return null;
    }

    private void randomizeChimera() {
        List<MobItem> pool = allMobs.stream().filter(m -> isMobUnlockedForLab(m.id())).toList();
        if (pool.isEmpty()) {
            statusBanner = I18n.get("voxelshift.ui.notice_locked");
            statusBannerUntil = System.currentTimeMillis() + 2600L;
            playClick(0.70F);
            return;
        }
        Random rng = new Random();
        List<ResourceLocation> wings = ChimeraSpec.getRecommendedWingDonors().stream().filter(this::isMobUnlockedForLab).toList();
        List<ResourceLocation> arms = ChimeraSpec.getRecommendedArmDonors().stream().filter(this::isMobUnlockedForLab).toList();
        List<ResourceLocation> legs = ChimeraSpec.getRecommendedLegDonors().stream().filter(this::isMobUnlockedForLab).toList();
        ResourceLocation body = pool.get(rng.nextInt(pool.size())).id();
        ResourceLocation head = pool.get(rng.nextInt(pool.size())).id();
        ResourceLocation arm = (!arms.isEmpty() && rng.nextBoolean()) ? arms.get(rng.nextInt(arms.size())) : null;
        ResourceLocation leg = !legs.isEmpty() ? legs.get(rng.nextInt(legs.size())) : pool.get(rng.nextInt(pool.size())).id();
        ResourceLocation wing = (!wings.isEmpty() && rng.nextBoolean()) ? wings.get(rng.nextInt(wings.size())) : null;
        ResourceLocation z = pool.get(rng.nextInt(pool.size())).id();
        ResourceLocation x = pool.get(rng.nextInt(pool.size())).id();
        ResourceLocation p = pool.get(rng.nextInt(pool.size())).id();
        draft = new ChimeraSpec("", body, head, arm, leg, wing, z, x, p);
        if (nameBox != null) nameBox.setValue(draft.name());
    }

    private void applySlotDonor(ResourceLocation donorId) {
        draft = switch (activeSlot) {
            case BODY -> donorId != null ? draft.withBody(donorId) : draft;
            case HEAD -> draft.withHead(donorId);
            case ARMS -> draft.withArms(donorId);
            case LEGS -> draft.withLegs(donorId);
            case WINGS -> draft.withWings(donorId);
            case SKILL_Z -> draft.withPrimarySkill(donorId);
            case SKILL_X -> draft.withSecondarySkill(donorId);
            case PASSIVE -> draft.withPassiveDonor(donorId);
        };
        if (nameBox != null) nameBox.setValue(draft.name());
    }

    private ResourceLocation getSlotValue(Slot slot) {
        return switch (slot) {
            case BODY -> draft.bodyId();
            case HEAD -> draft.headId();
            case ARMS -> draft.armsId();
            case LEGS -> draft.legsId();
            case WINGS -> draft.wingsId();
            case SKILL_Z -> draft.primarySkillId();
            case SKILL_X -> draft.secondarySkillId();
            case PASSIVE -> draft.passiveDonorId();
        };
    }

    private void rebuildMobFilter() {
        filteredMobs.clear();
        String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        List<ResourceLocation> rec = null;
        if (smartSlotFilter) {
            if (activeSlot == Slot.WINGS) rec = ChimeraSpec.getRecommendedWingDonors();
            else if (activeSlot == Slot.ARMS) rec = ChimeraSpec.getRecommendedArmDonors();
            else if (activeSlot == Slot.LEGS) rec = ChimeraSpec.getRecommendedLegDonors();
        }
        for (MobItem m : allMobs) {
            if (rec != null && !rec.contains(m.id())) continue;
            if (!q.isEmpty() && !m.searchKey().contains(q)) continue;
            filteredMobs.add(m);
        }
        int maxScroll = Math.max(0, (filteredMobs.size() + cols - 1) / cols - visibleRows);
        scrollRows = Mth.clamp(scrollRows, 0, maxScroll);
    }

    private static void playClick(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.55F));
        }
    }

    @Override
    public void renderBackground(GuiGraphics g) {
        g.fill(0, 0, this.width, this.height, EssentialUiTheme.BACKDROP_DIM);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);
        EssentialUiTheme.drawWindow(g, panelX, panelY, panelW, panelH);

        EssentialUiTheme.drawBeveledRect(g, panelX + 4, panelY + 4, panelW - 8, 16,
                EssentialUiTheme.SURFACE_RAIL, EssentialUiTheme.BORDER_SUBTLE);
        g.drawString(this.font, I18n.get("voxelshift.ui.chimera_header"), panelX + 10, panelY + 8, EssentialUiTheme.TEXT_PRIMARY);
        EssentialUiTheme.drawPillButton(g, this.font, backCatalogRect.x, backCatalogRect.y, backCatalogRect.w, backCatalogRect.h,
                I18n.get("voxelshift.ui.chimera_back"), false, false, backCatalogRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);

        g.drawString(this.font, I18n.get("voxelshift.ui.chimera_col1"), leftX, topBodyY, EssentialUiTheme.TEXT_PRIMARY);
        g.drawString(this.font, I18n.get("voxelshift.ui.chimera_col2"), midX, topBodyY, EssentialUiTheme.TEXT_PRIMARY);
        g.drawString(this.font, clip("§b3. " + activeSlot.title, rightW), rightX, topBodyY, EssentialUiTheme.ACCENT_COBALT_HI);

        EssentialUiTheme.drawPillButton(g, this.font, partsTabRect.x, partsTabRect.y, partsTabRect.w, partsTabRect.h,
                I18n.get("voxelshift.ui.chimera_parts"), false, !showingSkillsTab, partsTabRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
        EssentialUiTheme.drawPillButton(g, this.font, skillsTabRect.x, skillsTabRect.y, skillsTabRect.w, skillsTabRect.h,
                I18n.get("voxelshift.ui.chimera_skills"), false, showingSkillsTab, skillsTabRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);

        for (int i = 0; i < SCALES.length && i < scaleBtnRects.size(); i++) {
            Rect r = scaleBtnRects.get(i);
            boolean eq = Math.abs(draftScale - SCALES[i]) < 0.05F;
            EssentialUiTheme.drawPillButton(g, this.font, r.x, r.y, r.w, r.h,
                    SCALE_LABELS[i], false, eq, r.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);
        }
        EssentialUiTheme.drawPillButton(g, this.font, visionBtnRect.x, visionBtnRect.y, visionBtnRect.w, visionBtnRect.h,
                "👁", false, draftVision, visionBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);

        if (bestFilterRect != null) {
            EssentialUiTheme.drawPillButton(g, this.font, bestFilterRect.x, bestFilterRect.y, bestFilterRect.w, bestFilterRect.h,
                    smartSlotFilter ? I18n.get("voxelshift.ui.chimera_best") : I18n.get("voxelshift.ui.chip.all"), false, smartSlotFilter, bestFilterRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);
        }
        if (clearSlotRect != null) {
            EssentialUiTheme.drawPillButton(g, this.font, clearSlotRect.x, clearSlotRect.y, clearSlotRect.w, clearSlotRect.h,
                    I18n.get("voxelshift.ui.chimera_off"), false, false, clearSlotRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_ROSE);
        }

        EssentialUiTheme.drawPillButton(g, this.font, morphNowRect.x, morphNowRect.y, morphNowRect.w, morphNowRect.h,
                I18n.get("voxelshift.ui.cta_morph_now"), true, false, morphNowRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);
        EssentialUiTheme.drawPillButton(g, this.font, saveComboRect.x, saveComboRect.y, saveComboRect.w, saveComboRect.h,
                I18n.get("voxelshift.ui.chimera_save"), false, false, saveComboRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_GOLD);
        EssentialUiTheme.drawPillButton(g, this.font, randBtnRect.x, randBtnRect.y, randBtnRect.w, randBtnRect.h,
                I18n.get("voxelshift.ui.btn_rand"), false, false, randBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_PURPLE);
        EssentialUiTheme.drawPillButton(g, this.font, resetBtnRect.x, resetBtnRect.y, resetBtnRect.w, resetBtnRect.h,
                I18n.get("voxelshift.ui.chimera_reset"), false, false, resetBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_ROSE);
        EssentialUiTheme.drawPillButton(g, this.font, closeBtnRect.x, closeBtnRect.y, closeBtnRect.w, closeBtnRect.h,
                I18n.get("voxelshift.ui.chimera_close"), false, false, closeBtnRect.contains(mouseX, mouseY), EssentialUiTheme.ACCENT_COBALT);

        hoveredSlotIdx = -1;
        for (int i = 0; i < visibleSlots.size(); i++) {
            Slot s = visibleSlots.get(i);
            Rect r = slotRects.get(i);
            boolean hov = r.contains(mouseX, mouseY);
            if (hov) hoveredSlotIdx = i;
            boolean active = (s == activeSlot);
            ResourceLocation val = getSlotValue(s);

            EssentialUiTheme.drawCard(g, r.x(), r.y(), r.w(), r.h(), active, hov, EssentialUiTheme.ACCENT_COBALT);

            ItemStack icon = val != null && BuiltInRegistries.ENTITY_TYPE.containsKey(val)
                    ? MorphCatalogScreen.resolveMobIcon(BuiltInRegistries.ENTITY_TYPE.get(val))
                    : ItemStack.EMPTY;
            if (!icon.isEmpty()) {
                g.renderFakeItem(icon, r.x() + 2, r.y() + Math.max(0, (r.h() - 16) / 2));
            }
            String valName = val != null && BuiltInRegistries.ENTITY_TYPE.containsKey(val)
                    ? BuiltInRegistries.ENTITY_TYPE.get(val).getDescription().getString()
                    : (s == Slot.WINGS || s == Slot.PASSIVE ? "§8(None)" : "§7(Body default)");
            int tx = r.x() + (icon.isEmpty() ? 4 : 20);
            int maxW = r.w() - (tx - r.x()) - 3;
            if (r.h() >= 20) {
                g.drawString(this.font, clip((active ? "§d" : "§b") + s.title, maxW), tx, r.y() + 1, 0xFFFFFFFF);
                g.drawString(this.font, clip(valName, maxW), tx, r.y() + 10, 0xFFE6EDF5);
            } else {
                g.drawString(this.font, clip((active ? "§d" : "§b") + s.title + ": §f" + valName, maxW), tx, r.y() + (r.h() - 8) / 2, 0xFFFFFFFF);
            }
        }

        EssentialUiTheme.drawBeveledRect(g, midX, chamY, midW, chamH, EssentialUiTheme.SURFACE_STAGE, EssentialUiTheme.ACCENT_COBALT);
        g.fill(midX + 18, chamY + chamH - 17, midX + midW - 18, chamY + chamH - 14, 0x332F81F7);

        Minecraft mc = Minecraft.getInstance();
        EntityType<?> bodyType = draft.resolveBody();
        if (mc != null && mc.player != null && mc.level != null && bodyType != null) {
            try {
                MorphData labPrev = new MorphData(MorphMode.MOB, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        draft.bodyId(), false, 0, false, 0, 0, 0, 0, false, 0, 0, 1, "", "", 1.0F, draft.encode(), 0, 0, 0);
                int entityScale = MorphCatalogScreen.computeCenteredPreviewScale(labPrev, midW - 8, chamH - 18);
                float lookX = midX + midW * 0.5F;
                float lookY = chamY + chamH * 0.45F;

                ChimeraPartRenderer.labPreviewOverride = draft;
                try {
                    int cx = midX + midW / 2;
                    int by = chamY + chamH - 18;
                    InventoryScreen.renderEntityInInventoryFollowsMouse(
                            g, cx, by, entityScale,
                            (float) (cx - lookX), (float) (by - entityScale * 1.15F - lookY), mc.player
                    );
                } finally {
                    ChimeraPartRenderer.labPreviewOverride = null;
                }
            } catch (Throwable ignored) {
                ChimeraPartRenderer.labPreviewOverride = null;
            }
        }
        g.drawCenteredString(this.font, "§f" + clip(draft.name(), midW - 8), midX + midW / 2, chamY + chamH - 10, 0xFFFFFFFF);

        EssentialUiTheme.drawBeveledRect(g, midX, statY, midW, statH, EssentialUiTheme.SURFACE_RAIL, EssentialUiTheme.BORDER_SUBTLE);

        MorphData previewMorph = new MorphData(MorphMode.MOB, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                draft.bodyId(), false, 0, false, 0, 0, 0, 0, false, 0, 0, 1, "", "", draftScale, draft.encode(), 0, 0, 0);
        int hp = bodyType != null ? (int) Math.round(MobProfileRegistry.resolveMaxHealth(bodyType)) : 20;
        boolean canFly = MorphPackRegistry.hasEffectiveTrait(previewMorph, MobProfile.Trait.CAN_FLY);
        boolean canClimb = MorphPackRegistry.hasEffectiveTrait(previewMorph, MobProfile.Trait.WALL_CLIMB);
        boolean canCarry = MorphInteractionManager.canCarryEntities(previewMorph);
        EntityType<?> zType = draft.resolvePrimarySkill();
        EntityType<?> xType = draft.resolveSecondarySkill();
        String zSkill = zType != null ? MobProfileRegistry.get(zType).primarySkillName : "-";
        String xSkill = xType != null ? MobProfileRegistry.get(xType).primarySkillName : "-";

        String flags = "§c♥" + hp
                + (canFly ? " §b✈" : "")
                + (canClimb ? " §a🪜" : "")
                + (canCarry ? " §e✋" : "")
                + String.format(Locale.US, " §f%.1fx", draftScale);
        g.drawString(this.font, clip(flags, midW - 6), midX + 3, statY + 3, 0xFFFFFFFF);
        g.drawString(this.font, clip("§a[Z] §f" + zSkill, midW - 6), midX + 3, statY + 13, 0xFFFFFFFF);
        g.drawString(this.font, clip("§b[X] §f" + xSkill, midW - 6), midX + 3, statY + 23, 0xFFFFFFFF);

        g.drawString(this.font, "Starter Hybrids:", midX, recHeaderY, EssentialUiTheme.ACCENT_GOLD);
        hoveredRecipeIdx = -1;
        for (int i = 0; i < recipeRects.size() && i < starterRecipes.size(); i++) {
            Rect r = recipeRects.get(i);
            ChimeraSpec rec = starterRecipes.get(i);
            boolean hov = r.contains(mouseX, mouseY);
            if (hov) hoveredRecipeIdx = i;
            boolean recUnlocked = findLockedDonorInSpec(rec) == null;
            EssentialUiTheme.drawPillButton(g, this.font, r.x(), r.y(), r.w(), r.h(),
                    (recUnlocked ? "" : "🔒 ") + rec.name(), false, false, hov,
                    recUnlocked ? EssentialUiTheme.ACCENT_GOLD : EssentialUiTheme.BORDER_SUBTLE);
        }

        EssentialUiTheme.drawBeveledRect(g, gridX - 1, gridY - 1, gridW + 2, gridH + 2,
                EssentialUiTheme.SURFACE_INPUT, EssentialUiTheme.BORDER_SUBTLE);

        hoveredMobIdx = -1;
        ResourceLocation selectedId = getSlotValue(activeSlot);
        int start = scrollRows * cols;
        int end = Math.min(filteredMobs.size(), start + visibleRows * cols);
        for (int i = start; i < end; i++) {
            MobItem item = filteredMobs.get(i);
            int rel = i - start;
            int row = rel / cols;
            int col = rel % cols;
            int cx = gridX + col * cellW + 1;
            int cy = gridY + row * cellH + 1;
            int cw = cellW - 2;
            int ch = cellH - 2;
            boolean hov = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + ch;
            if (hov) hoveredMobIdx = i;
            boolean sel = item.id().equals(selectedId);
            boolean unlocked = isMobUnlockedForLab(item.id());

            EssentialUiTheme.drawCard(g, cx, cy, cw, ch, sel, hov,
                    unlocked ? EssentialUiTheme.ACCENT_COBALT : EssentialUiTheme.BORDER_SUBTLE);
            g.renderFakeItem(item.icon(), cx + 2, cy + 1);
            g.drawString(this.font, clip(item.name(), cw - (unlocked ? 22 : 31)), cx + 20, cy + 5,
                    unlocked ? EssentialUiTheme.TEXT_PRIMARY : EssentialUiTheme.TEXT_MUTED);
            if (!unlocked) {
                g.drawString(this.font, "🔒", cx + cw - 11, cy + 5, EssentialUiTheme.ACCENT_GOLD);
            }
        }

        int totalRows = (filteredMobs.size() + cols - 1) / cols;
        if (totalRows > visibleRows) {
            int bx = gridX + gridW + 2;
            g.fill(bx, gridY, bx + 2, gridY + gridH, EssentialUiTheme.BORDER_SUBTLE);
            int thumbH = Math.max(14, (int) ((float) visibleRows / totalRows * gridH));
            int maxS = Math.max(1, totalRows - visibleRows);
            int thumbY = gridY + (int) (((float) scrollRows / maxS) * (gridH - thumbH));
            g.fill(bx, thumbY, bx + 2, thumbY + thumbH, EssentialUiTheme.ACCENT_COBALT);
        }

        if (!statusBanner.isEmpty() && System.currentTimeMillis() < statusBannerUntil) {
            int bw = this.font.width(statusBanner) + 12;
            int bx = panelX + (panelW - bw) / 2;
            g.fill(bx, panelY + 19, bx + bw, panelY + 32, 0xEE0B2620);
            g.renderOutline(bx, panelY + 19, bw, 13, 0xFF33F2C4);
            g.drawCenteredString(this.font, statusBanner, panelX + panelW / 2, panelY + 22, 0xFFFFFFFF);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    private String clip(String s, int maxW) {
        if (maxW <= 8) return "";
        if (this.font.width(s) <= maxW) return s;
        String out = s;
        while (out.length() > 1 && this.font.width(out + "..") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "..";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        double mx = mouseX;
        double my = mouseY;

        if (backCatalogRect != null && backCatalogRect.contains(mx, my)) {
            playClick(1.1F);
            Minecraft.getInstance().setScreen(new MorphCatalogScreen());
            return true;
        }
        if (partsTabRect != null && partsTabRect.contains(mx, my)) {
            showingSkillsTab = false;
            if (!activeSlot.isAnatomy) activeSlot = Slot.HEAD;
            smartSlotFilter = activeSlot == Slot.WINGS;
            scrollRows = 0;
            playClick(1.15F);
            rebuildWidgets();
            return true;
        }
        if (skillsTabRect != null && skillsTabRect.contains(mx, my)) {
            showingSkillsTab = true;
            if (activeSlot.isAnatomy) activeSlot = Slot.SKILL_Z;
            smartSlotFilter = false;
            scrollRows = 0;
            playClick(1.15F);
            rebuildWidgets();
            return true;
        }
        for (int i = 0; i < SCALES.length && i < scaleBtnRects.size(); i++) {
            if (scaleBtnRects.get(i).contains(mx, my)) {
                draftScale = SCALES[i];
                playClick(1.2F);
                return true;
            }
        }
        if (visionBtnRect != null && visionBtnRect.contains(mx, my)) {
            draftVision = !draftVision;
            playClick(1.1F);
            return true;
        }
        if (bestFilterRect != null && bestFilterRect.contains(mx, my)) {
            smartSlotFilter = !smartSlotFilter;
            scrollRows = 0;
            rebuildMobFilter();
            playClick(1.15F);
            return true;
        }
        if (clearSlotRect != null && clearSlotRect.contains(mx, my)) {
            applySlotDonor(null);
            playClick(0.9F);
            return true;
        }
        if (morphNowRect != null && morphNowRect.contains(mx, my)) {
            ResourceLocation lockedDonor = findLockedDonorInSpec(draft);
            if (lockedDonor != null) {
                EntityType<?> lt = BuiltInRegistries.ENTITY_TYPE.get(lockedDonor);
                String mobName = lt != null ? lt.getDescription().getString() : lockedDonor.getPath();
                statusBanner = I18n.get("voxelshift.msg.chimera_part_locked", mobName);
                statusBannerUntil = System.currentTimeMillis() + 3000L;
                playClick(0.70F);
                return true;
            }
            if (nameBox != null && !nameBox.getValue().isBlank()) draft = draft.withName(nameBox.getValue());
            ClientMorphBridge.sendAction(MorphActionPayload.morphChimera(draft, draftScale));
            VoxelShiftConfig cfg = VoxelShiftConfig.get();
            if (draftVision != cfg.enableCreatureVision) {
                cfg.enableCreatureVision = draftVision;
                VoxelShiftConfig.save();
            }
            playClick(1.3F);
            onClose();
            return true;
        }
        if (saveComboRect != null && saveComboRect.contains(mx, my)) {
            saveDraftAsPreset();
            return true;
        }
        if (randBtnRect != null && randBtnRect.contains(mx, my)) {
            randomizeChimera();
            playClick(1.35F);
            return true;
        }
        if (resetBtnRect != null && resetBtnRect.contains(mx, my)) {
            draft = new ChimeraSpec("", draft.bodyId(), null, null, null, null, null, null, null);
            draftScale = 1.0F;
            if (nameBox != null) nameBox.setValue(draft.name());
            playClick(0.85F);
            return true;
        }
        if (closeBtnRect != null && closeBtnRect.contains(mx, my)) {
            playClick(0.95F);
            onClose();
            return true;
        }

        if (hoveredSlotIdx >= 0 && hoveredSlotIdx < visibleSlots.size()) {
            activeSlot = visibleSlots.get(hoveredSlotIdx);
            smartSlotFilter = (activeSlot == Slot.WINGS);
            scrollRows = 0;
            playClick(1.18F);
            rebuildWidgets();
            return true;
        }
        if (hoveredRecipeIdx >= 0 && hoveredRecipeIdx < starterRecipes.size()) {
            ChimeraSpec rec = starterRecipes.get(hoveredRecipeIdx);
            ResourceLocation locked = findLockedDonorInSpec(rec);
            if (locked != null) {
                EntityType<?> lt = BuiltInRegistries.ENTITY_TYPE.get(locked);
                String mobName = lt != null ? lt.getDescription().getString() : locked.getPath();
                statusBanner = I18n.get("voxelshift.msg.chimera_part_locked", mobName);
                statusBannerUntil = System.currentTimeMillis() + 2600L;
                playClick(0.70F);
                return true;
            }
            draft = rec;
            if (nameBox != null) nameBox.setValue(draft.name());
            playClick(1.30F);
            return true;
        }
        if (hoveredMobIdx >= 0 && hoveredMobIdx < filteredMobs.size()) {
            MobItem chosen = filteredMobs.get(hoveredMobIdx);
            if (!isMobUnlockedForLab(chosen.id())) {
                statusBanner = I18n.get("voxelshift.msg.chimera_part_locked", chosen.name());
                statusBannerUntil = System.currentTimeMillis() + 2600L;
                playClick(0.70F);
                return true;
            }
            applySlotDonor(chosen.id());
            playClick(1.25F);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double vertical) {
        if (vertical != 0) {
            int maxScroll = Math.max(0, (filteredMobs.size() + cols - 1) / cols - visibleRows);
            scrollRows = Mth.clamp(scrollRows + (vertical > 0 ? -2 : 2), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
