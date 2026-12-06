package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.render.MorphEntityRenderer;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import com.darkhunter.voxelshift.network.MorphActionIds;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.inventory.InventoryScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.AgeableEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.monster.ZombieEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public class MorphCatalogScreen extends Screen {
    private static final Set<String> FAVORITES = new HashSet<String>();
    private static final float[] SCALE_PRESETS = {0.1F, 0.25F, 0.5F, 1.0F, 2.0F, 4.0F, 8.0F};
    private static final UUID PREVIEW_UUID = UUID.nameUUIDFromBytes("voxelshift:lite_preview".getBytes());

    private final List<EntityType<?>> allCreatures = MorphTraits.getAllMorphableCreatures();
    private final List<EntityType<?>> filtered = new ArrayList<EntityType<?>>();
    private TextFieldWidget searchBox;
    private int tab = 0;
    private int scrollRow = 0;
    private EntityType<?> selected = null;
    private float draftScale = 1.0F;
    private boolean draftBaby = false;

    private int panelX, panelY, panelW, panelH;
    private int gridX, gridY, gridW, gridH;

    public MorphCatalogScreen() {
        super(new StringTextComponent("VoxelShift Lite"));
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            MorphData cur = MorphManager.getClient(mc.player.getUUID());
            draftScale = cur.scale();
            draftBaby = cur.baby();
            selected = cur.resolveEntityType();
        }
        panelW = Math.min(440, this.width - 24);
        panelH = Math.min(280, this.height - 24);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        int leftW = (int) (panelW * 0.60F);
        gridX = panelX + 8;
        gridY = panelY + 52;
        gridW = leftW - 12;
        gridH = panelH - 60;

        searchBox = new TextFieldWidget(this.font, gridX, panelY + 20, gridW, 14, new StringTextComponent(""));
        searchBox.setResponder(s -> { scrollRow = 0; rebuildList(); });
        this.children.add(searchBox);

        String[] tabKeys = {"voxelshift.ui.tab.all", "voxelshift.ui.tab.hostile", "voxelshift.ui.tab.passive", "voxelshift.ui.tab.boss", "voxelshift.ui.tab.fav"};
        int tx = gridX;
        int tw = Math.max(36, (gridW - 8) / tabKeys.length);
        for (int i = 0; i < tabKeys.length; i++) {
            final int ti = i;
            this.addButton(new Button(tx, panelY + 36, tw - 2, 13, new StringTextComponent(I18n.get(tabKeys[i])), b -> {
                tab = ti;
                scrollRow = 0;
                rebuildList();
            }));
            tx += tw;
        }

        int rx = panelX + leftW + 4;
        int rw = panelW - leftW - 12;
        int btnY = panelY + panelH - 72;

        int px = rx;
        int pw = Math.max(18, rw / SCALE_PRESETS.length);
        for (int i = 0; i < SCALE_PRESETS.length; i++) {
            final float sc = SCALE_PRESETS[i];
            this.addButton(new Button(px, btnY, pw - 1, 14, new StringTextComponent(MorphData.formatScale(sc)), b -> {
                draftScale = sc;
                VoxelShiftPlatform.sendActionToServer(MorphActionIds.SET_SCALE, "", sc, false);
            }));
            px += pw;
        }

        this.addButton(new Button(rx, btnY + 18, rw / 2 - 2, 16, new StringTextComponent(I18n.get("voxelshift.ui.baby")), b -> {
            draftBaby = !draftBaby;
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.TOGGLE_BABY, "", 0.0F, draftBaby);
        }));
        this.addButton(new Button(rx + rw / 2 + 2, btnY + 18, rw / 2 - 2, 16, new StringTextComponent("★ Fav"), b -> {
            if (selected != null) {
                ResourceLocation k = Registry.ENTITY_TYPE.getKey(selected);
                if (k != null) {
                    String ks = k.toString();
                    if (!FAVORITES.remove(ks)) FAVORITES.add(ks);
                    rebuildList();
                }
            }
        }));

        this.addButton(new Button(rx, btnY + 38, rw / 2 - 2, 18, new StringTextComponent(I18n.get("voxelshift.ui.morph")), b -> {
            if (selected != null) {
                ResourceLocation k = Registry.ENTITY_TYPE.getKey(selected);
                if (k != null) {
                    VoxelShiftPlatform.sendActionToServer(MorphActionIds.MORPH_MOB, k.toString(), draftScale, draftBaby);
                    onClose();
                }
            }
        }));
        this.addButton(new Button(rx + rw / 2 + 2, btnY + 38, rw / 2 - 2, 18, new StringTextComponent(I18n.get("voxelshift.ui.human")), b -> {
            VoxelShiftPlatform.sendActionToServer(MorphActionIds.UNMORPH, "", 1.0F, false);
            onClose();
        }));

        rebuildList();
    }

    private void rebuildList() {
        filtered.clear();
        String q = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        for (EntityType<?> t : allCreatures) {
            MorphTraits.Profile p = MorphTraits.of(t);
            ResourceLocation k = Registry.ENTITY_TYPE.getKey(t);
            String ks = k == null ? "" : k.toString();
            if (tab == 1 && p.category != MorphTraits.Category.HOSTILE) continue;
            if (tab == 2 && p.category != MorphTraits.Category.PASSIVE) continue;
            if (tab == 3 && p.category != MorphTraits.Category.BOSS) continue;
            if (tab == 4 && !FAVORITES.contains(ks)) continue;
            String nm = t.getDescription().getString().toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !nm.contains(q) && !ks.toLowerCase(Locale.ROOT).contains(q)) continue;
            filtered.add(t);
        }
        if (selected == null && !filtered.isEmpty()) selected = filtered.get(0);
    }

    @Override
    public void render(MatrixStack poseStack, int mouseX, int mouseY, float partialTick) {
        AbstractGui.fill(poseStack, 0, 0, this.width, this.height, 0x99090D16);
        AbstractGui.fill(poseStack, panelX, panelY, panelX + panelW, panelY + panelH, 0xEE0F172A);
        AbstractGui.fill(poseStack, panelX, panelY, panelX + panelW, panelY + 2, 0xFF38BDF8);

        this.font.drawShadow(poseStack, I18n.get("voxelshift.ui.title") + "  §7(" + filtered.size() + ")", panelX + 8, panelY + 6, 0xFFF8FAFC);
        searchBox.render(poseStack, mouseX, mouseY, partialTick);

        int cols = 2;
        int cellW = gridW / cols;
        int cellH = 18;
        int visRows = Math.max(1, gridH / cellH);
        int startIdx = scrollRow * cols;

        for (int r = 0; r < visRows; r++) {
            for (int c = 0; c < cols; c++) {
                int idx = startIdx + r * cols + c;
                if (idx >= filtered.size()) break;
                EntityType<?> t = filtered.get(idx);
                int cx = gridX + c * cellW;
                int cy = gridY + r * cellH;
                boolean sel = (t == selected);
                boolean hov = mouseX >= cx && mouseX < cx + cellW - 2 && mouseY >= cy && mouseY < cy + cellH - 2;
                int bg = sel ? 0xDD1D4ED8 : (hov ? 0xCC1E293B : 0xAA111827);
                AbstractGui.fill(poseStack, cx, cy, cx + cellW - 2, cy + cellH - 2, bg);
                ResourceLocation k = Registry.ENTITY_TYPE.getKey(t);
                String star = (k != null && FAVORITES.contains(k.toString())) ? "§6★ " : "";
                String label = star + t.getDescription().getString();
                if (this.font.width(label) > cellW - 8) {
                    label = this.font.plainSubstrByWidth(label, cellW - 12) + "..";
                }
                this.font.drawShadow(poseStack, label, cx + 4, cy + 4, 0xFFE2E8F0);
            }
        }

        int leftW = (int) (panelW * 0.60F);
        int rx = panelX + leftW + 4;
        int rw = panelW - leftW - 12;
        int stageY = panelY + 20;
        int stageH = panelH - 98;
        AbstractGui.fill(poseStack, rx, stageY, rx + rw, stageY + stageH, 0xCC0B1120);

        Minecraft mc = Minecraft.getInstance();
        if (selected != null && mc.level != null) {
            LivingEntity preview = MorphEntityRenderer.getOrCreateDummy(PREVIEW_UUID, selected, mc.level);
            if (preview != null) {
                if (preview instanceof AgeableEntity) ((AgeableEntity) preview).setAge(draftBaby ? -24000 : 0);
                else if (preview instanceof ZombieEntity) ((ZombieEntity) preview).setBaby(draftBaby);
                float h = Math.max(0.5F, preview.getBbHeight());
                float w = Math.max(0.5F, preview.getBbWidth());
                int pScale = (int) MathHelper.clamp(Math.min((stageH * 0.52F) / h, (rw * 0.42F) / w), 10.0F, 52.0F);
                int pcx = rx + rw / 2;
                int pcy = stageY + stageH - 18;
                try {
                    InventoryScreen.renderEntityInInventory(pcx, pcy, pScale, (float) (pcx - mouseX), (float) (pcy - pScale - mouseY), preview);
                } catch (Throwable ignored) {
                }
            }
            MorphTraits.Profile prof = MorphTraits.of(selected);
            AbstractGui.drawCenteredString(poseStack, this.font, selected.getDescription().getString(), rx + rw / 2, stageY + 4, 0xFFFFFFFF);
            AbstractGui.drawCenteredString(poseStack, this.font, "§7HP: §c" + Math.round(prof.maxHealth) + "  §7Scale: §b" + MorphData.formatScale(draftScale) + "x", rx + rw / 2, stageY + stageH - 12, 0xFFE2E8F0);
        }

        super.render(poseStack, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (searchBox.mouseClicked(mouseX, mouseY, button)) {
            this.setFocused(searchBox);
            return true;
        }
        int cols = 2;
        int cellW = gridW / cols;
        int cellH = 18;
        int visRows = Math.max(1, gridH / cellH);
        if (mouseX >= gridX && mouseX < gridX + gridW && mouseY >= gridY && mouseY < gridY + gridH) {
            int c = (int) ((mouseX - gridX) / cellW);
            int r = (int) ((mouseY - gridY) / cellH);
            if (c >= 0 && c < cols && r >= 0 && r < visRows) {
                int idx = (scrollRow + r) * cols + c;
                if (idx >= 0 && idx < filtered.size()) {
                    EntityType<?> picked = filtered.get(idx);
                    if (picked == selected && button == 0) {
                        ResourceLocation k = Registry.ENTITY_TYPE.getKey(picked);
                        if (k != null) {
                            VoxelShiftPlatform.sendActionToServer(MorphActionIds.MORPH_MOB, k.toString(), draftScale, draftBaby);
                            onClose();
                            return true;
                        }
                    }
                    selected = picked;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int cols = 2;
        int visRows = Math.max(1, gridH / 18);
        int maxRows = Math.max(0, (filtered.size() + cols - 1) / cols - visRows);
        scrollRow = MathHelper.clamp(scrollRow + (delta > 0 ? -1 : 1), 0, maxRows);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
