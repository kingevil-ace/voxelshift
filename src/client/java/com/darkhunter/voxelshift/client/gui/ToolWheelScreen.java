package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.platform.InputConstants;

public class ToolWheelScreen extends Screen {
    private record ToolSlice(String icon, String labelKey, String hintKey, int accent, boolean opensPicker, Runnable action) {}

    private ToolSlice[] slices;
    private int hoveredSlice = -1;
    private long openedAtMs = 0L;

    public ToolWheelScreen() {
        super(Component.translatable("voxelshift.ui.tools_title"));
    }

    @Override
    protected void init() {
        super.init();
        if (openedAtMs == 0L) openedAtMs = System.currentTimeMillis();
        slices = new ToolSlice[] {
                new ToolSlice("⇄", "voxelshift.ui.tool.swap", "voxelshift.ui.tool.swap_hint", EssentialUiTheme.ACCENT_COBALT, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_SHAPE_SWAP, "")),
                new ToolSlice("⚡", "voxelshift.ui.tool.body", "voxelshift.ui.tool.body_hint", EssentialUiTheme.ACCENT_GOLD, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_BODY_SWAP, "")),
                new ToolSlice("👁", "voxelshift.ui.tool.possess", "voxelshift.ui.tool.possess_hint", EssentialUiTheme.ACCENT_PURPLE, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_POSSESS_OR_EJECT, "")),
                new ToolSlice("🐴", "voxelshift.ui.tool.ride", "voxelshift.ui.tool.ride_hint", EssentialUiTheme.ACCENT_MINT, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_UNIVERSAL_RIDE, "")),
                new ToolSlice("🎭", "voxelshift.ui.tool.disguise", "voxelshift.ui.tool.disguise_hint", EssentialUiTheme.ACCENT_COBALT_HI, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_DISGUISE_MOB, "")),
                new ToolSlice("🎨", "voxelshift.ui.tool.pick", "voxelshift.ui.tool.pick_hint", EssentialUiTheme.ACCENT_PURPLE, true,
                        () -> {
                            Minecraft mc = Minecraft.getInstance();
                            if (mc != null && mc.gui != null) {
                                LivingEntity looked = ClientMorphBridge.findLookTarget(com.darkhunter.voxelshift.morph.EntityTargetHelper.DEFAULT_TOOL_RANGE);
                                if (looked != null && !(looked instanceof net.minecraft.world.entity.player.Player)) {
                                    mc.gui.setScreen(MorphCatalogScreen.forTargetMobTransform(looked.getId(), looked.getName().getString()));
                                } else {
                                    mc.gui.setScreen(MorphCatalogScreen.forDisguiseBrush());
                                }
                            }
                        }),
                new ToolSlice("🧹", "voxelshift.ui.tool.clear", "voxelshift.ui.tool.clear_hint", EssentialUiTheme.ACCENT_ROSE, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_DISGUISE_MOB, "CLEAR")),
                new ToolSlice("🧬", "voxelshift.ui.tool.fuse", "voxelshift.ui.tool.fuse_hint", EssentialUiTheme.ACCENT_MINT, false,
                        () -> ClientMorphBridge.triggerToolAction(MorphActionPayload.Action.TOOL_FUSE_MOB, ""))
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (slices == null || slices.length == 0) return;

        float ease = EssentialUiTheme.easeOutCubic(openedAtMs, 140L);
        int cx = this.width / 2;
        int cy = this.height / 2;
        float rx = Math.min(this.width * 0.34F, 136.0F) * (0.86F + 0.14F * ease);
        float ry = Math.min(this.height * 0.36F, 84.0F) * (0.86F + 0.14F * ease);
        int cardW = 78;
        int cardH = 22;

        double dx = (mouseX - cx) / Math.max(1.0, rx);
        double dy = (mouseY - cy) / Math.max(1.0, ry);
        double normDist = Math.hypot(dx, dy);
        hoveredSlice = -1;
        if (normDist >= 0.32) {
            double angle = Math.atan2(dy, dx) + Math.PI * 0.5;
            if (angle < 0) angle += Math.PI * 2.0;
            hoveredSlice = Mth.floor((angle / (Math.PI * 2.0)) * slices.length + 0.5) % slices.length;
        }

        LivingEntity looked = ClientMorphBridge.findLookTarget(com.darkhunter.voxelshift.morph.EntityTargetHelper.DEFAULT_TOOL_RANGE);
        int hubW = 92;
        int hubH = 28;
        EssentialUiTheme.drawWindow(g, cx - hubW / 2, cy - hubH / 2, hubW, hubH);
        g.centeredText(this.font, "§b§l" + I18n.get("voxelshift.ui.tools_hub"), cx, cy - 9, EssentialUiTheme.TEXT_PRIMARY);
        String targetLbl = looked != null ? ("§a◎ " + looked.getName().getString()) : ("§7" + I18n.get("voxelshift.ui.tools_aim"));
        g.centeredText(this.font, EssentialUiTheme.trim(this.font, targetLbl, hubW - 8), cx, cy + 2, EssentialUiTheme.TEXT_SECONDARY);

        for (int i = 0; i < slices.length; i++) {
            ToolSlice sl = slices[i];
            double ang = (i * Math.PI * 2.0 / slices.length) - Math.PI * 0.5;
            int bx = cx + (int) Math.round(Math.cos(ang) * rx) - cardW / 2;
            int by = cy + (int) Math.round(Math.sin(ang) * ry) - cardH / 2;
            boolean hov = (i == hoveredSlice) || (mouseX >= bx && mouseX < bx + cardW && mouseY >= by && mouseY < by + cardH);
            if (mouseX >= bx && mouseX < bx + cardW && mouseY >= by && mouseY < by + cardH) {
                hoveredSlice = i;
            }
            EssentialUiTheme.drawCard(g, bx, by, cardW, cardH, hov, hov, sl.accent());
            g.centeredText(this.font, EssentialUiTheme.trim(this.font, sl.icon() + " " + I18n.get(sl.labelKey()), cardW - 4), bx + cardW / 2, by + 3,
                    hov ? EssentialUiTheme.TEXT_PRIMARY : 0xFFE2EAF4);
            g.centeredText(this.font, EssentialUiTheme.trim(this.font, I18n.get(sl.hintKey()), cardW - 4), bx + cardW / 2, by + 13,
                    hov ? sl.accent() : EssentialUiTheme.TEXT_MUTED);
        }

        String guidePill = I18n.get("voxelshift.ui.tools_pill");
        int pw = this.font.width(guidePill) + 12;
        int px = this.width - pw - 8;
        int py = 8;
        EssentialUiTheme.drawBeveledRect(g, px, py, pw, 13, 0xD811151D, EssentialUiTheme.BORDER_SUBTLE);
        g.centeredText(this.font, guidePill, px + pw / 2, py + 3, EssentialUiTheme.TEXT_SECONDARY);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() == 0 && hoveredSlice >= 0 && slices != null && hoveredSlice < slices.length) {
            ToolSlice chosen = slices[hoveredSlice];
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getSoundManager() != null) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.25F, 0.55F));
            }
            if (!chosen.opensPicker()) onClose();
            chosen.action().run();
            return true;
        }
        if (event.button() == 1) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_G) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
