package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.render.MorphEntityRenderer;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphTraits;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.entity.EntityType;

public final class MorphHudOverlay {
    public static void render(MatrixStack poseStack, float partialTick) {
        if (!MorphEntityRenderer.showHud) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        MorphData data = MorphManager.getClient(mc.player.getUUID());
        if (data.isDefaultHuman()) return;

        FontRenderer font = mc.font;
        EntityType<?> type = data.resolveEntityType();
        String name = type != null ? type.getDescription().getString() : "Human";
        if (data.baby() && type != null) name = "Baby " + name;
        String scaleTxt = data.hasCustomScale() ? (" " + MorphData.formatScale(data.scale()) + "x") : "";
        String line1 = "VoxelShift Lite: " + name + scaleTxt;

        String line2 = "";
        if (type != null) {
            MorphTraits.Profile p = MorphTraits.of(type);
            line2 = data.cooldownTicks() > 0
                    ? ("[Z] " + p.skillName + " (" + ((data.cooldownTicks() + 19) / 20) + "s)")
                    : ("[Z] " + p.skillName + " READY");
        } else {
            line2 = "";
        }

        int w = Math.max(font.width(line1), font.width(line2)) + 14;
        int h = 26;
        int x = 6;
        int y = 6;
        AbstractGui.fill(poseStack, x, y, x + w, y + h, 0xB8111827);
        AbstractGui.fill(poseStack, x, y, x + 2, y + h, 0xFF38BDF8);
        font.drawShadow(poseStack, line1, x + 6, y + 4, 0xFFF8FAFC);
        font.drawShadow(poseStack, line2, x + 6, y + 14, data.cooldownTicks() > 0 ? 0xFFFBBF24 : 0xFF38BDF8);
    }
}
