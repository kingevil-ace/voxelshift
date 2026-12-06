package com.darkhunter.voxelshift.client.vision;

import com.darkhunter.voxelshift.client.vision.CreatureVisionManager.VisionKind;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;

public final class CreatureVisionOverlay {
    private static final Identifier PUMPKIN_BLUR = Identifier.withDefaultNamespace("textures/misc/pumpkinblur.png");

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        if (!VoxelShiftConfig.get().enableCreatureVision) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        MorphData data = MorphManager.getClient(mc.player.getUUID());
        if (!data.isMob()) return;

        VisionKind kind = CreatureVisionManager.resolveVision(data);
        if (kind == VisionKind.NONE) return;

        int w = g.guiWidth();
        int h = g.guiHeight();
        float time = (mc.player.tickCount + deltaTracker.getGameTimeDeltaPartialTick(false)) * 0.08F;

        switch (kind) {
            case SNOW_GOLEM_PUMPKIN -> {

                if (mc.options.getCameraType().isFirstPerson()) {
                    g.blit(RenderPipelines.GUI_TEXTURED, PUMPKIN_BLUR, 0, 0, 0.0F, 0.0F, w, h, w, h);
                } else {
                    drawVignette(g, w, h, 0x771E1205, 0x001E1205, (int) (h * 0.22F), (int) (w * 0.18F));
                }
            }
            case WARDEN_BLIND_SONAR -> {

                float beat = 0.5F + 0.5F * Mth.sin(time * 2.2F);
                int darkAlpha = 0xC8 + (int) (0x22 * beat);
                int darkEdge = (darkAlpha << 24) | 0x020609;
                drawVignette(g, w, h, darkEdge, 0x00020609, (int) (h * 0.40F), (int) (w * 0.34F));

                int sculkAlpha = (int) (0x3A * beat);
                if (sculkAlpha > 4) {
                    int sculkEdge = (sculkAlpha << 24) | 0x16B8C9;
                    drawVignette(g, w, h, sculkEdge, 0x0016B8C9, (int) (h * 0.09F), (int) (w * 0.08F));
                }
            }
            case BAT_ECHOLOCATION -> {
                float pulse = 0.5F + 0.5F * Mth.sin(time * 3.0F);
                drawVignette(g, w, h, 0xAA070B14, 0x00070B14, (int) (h * 0.30F), (int) (w * 0.24F));
                int ping = ((int) (0x36 * pulse) << 24) | 0x62D8FF;
                drawVignette(g, w, h, ping, 0x0062D8FF, (int) (h * 0.08F), (int) (w * 0.07F));
            }
            case SHULKER_SHELL_SLIT -> {
                boolean closed = data.specialToggle() || mc.player.isShiftKeyDown();
                int topBottom = (int) (h * (closed ? 0.36F : 0.14F));
                int side = (int) (w * (closed ? 0.16F : 0.08F));
                int shellCol = closed ? 0xE82A1438 : 0x88321944;
                g.fill(0, 0, w, topBottom / 2, shellCol);
                g.fill(0, h - topBottom / 2, w, h, shellCol);
                drawVignette(g, w, h, shellCol, 0x00321944, topBottom, side);
            }
            case CREAKING_PALE_MIST -> {
                float pulse = 0.5F + 0.5F * Mth.sin(time * 1.6F);
                drawVignette(g, w, h, 0x882B2E33, 0x002B2E33, (int) (h * 0.28F), (int) (w * 0.22F));
                int heart = ((int) (0x48 * pulse) << 24) | 0xFF7B1A;
                drawVignette(g, w, h, heart, 0x00FF7B1A, (int) (h * 0.07F), (int) (w * 0.06F));
            }
            case NETHER_THERMAL -> {
                float shimmer = 0.65F + 0.35F * Mth.sin(time * 2.4F);
                g.fill(0, 0, w, h, 0x12FF5A14);
                int edge = ((int) (0x55 * shimmer) << 24) | 0xD93808;
                drawVignette(g, w, h, edge, 0x00D93808, (int) (h * 0.18F), (int) (w * 0.14F));
            }
            case DRAGON_VOID -> {
                float pulse = 0.6F + 0.4F * Mth.sin(time * 1.8F);
                g.fill(0, 0, w, h, 0x10A832FF);
                int edge = ((int) (0x62 * pulse) << 24) | 0x62149E;
                drawVignette(g, w, h, edge, 0x0062149E, (int) (h * 0.22F), (int) (w * 0.17F));
            }
            case WITHER_SOUL -> {
                g.fill(0, 0, w, h, 0x160C1418);
                drawVignette(g, w, h, 0x8A0A1216, 0x000A1216, (int) (h * 0.24F), (int) (w * 0.18F));
                drawVignette(g, w, h, 0x352AC8D8, 0x002AC8D8, (int) (h * 0.07F), (int) (w * 0.06F));
            }
            case GUARDIAN_PRISMARINE -> {
                g.fill(0, 0, w, h, 0x1418A69E);
                drawVignette(g, w, h, 0x68104F52, 0x00104F52, (int) (h * 0.20F), (int) (w * 0.16F));

                int br = 0xAA3CE6D2;
                int m = 18;
                int len = 14;
                g.fill(m, m, m + len, m + 2, br);
                g.fill(m, m, m + 2, m + len, br);
                g.fill(w - m - len, m, w - m, m + 2, br);
                g.fill(w - m - 2, m, w - m, m + len, br);
                g.fill(m, h - m - 2, m + len, h - m, br);
                g.fill(m, h - m - len, m + 2, h - m, br);
                g.fill(w - m - len, h - m - 2, w - m, h - m, br);
                g.fill(w - m - 2, h - m - len, w - m, h - m, br);
            }
            case GLOW_SQUID_BIO -> {
                float glow = 0.6F + 0.4F * Mth.sin(time * 2.0F);
                g.fill(0, 0, w, h, 0x121AE8D8);
                int edge = ((int) (0x54 * glow) << 24) | 0x1BE0CC;
                drawVignette(g, w, h, edge, 0x001BE0CC, (int) (h * 0.18F), (int) (w * 0.14F));
            }
            case AQUATIC_CLEAR -> {
                g.fill(0, 0, w, h, 0x101868A8);
                drawVignette(g, w, h, 0x4C0D3E6E, 0x000D3E6E, (int) (h * 0.16F), (int) (w * 0.12F));
            }
            case BEE_AMBER -> {
                g.fill(0, 0, w, h, 0x16F2B422);
                drawVignette(g, w, h, 0x5EC98612, 0x00C98612, (int) (h * 0.18F), (int) (w * 0.15F));
            }
            case ZOMBIE_ROT -> {
                g.fill(0, 0, w, h, 0x12446E36);
                drawVignette(g, w, h, 0x541B2E16, 0x001B2E16, (int) (h * 0.18F), (int) (w * 0.14F));
            }
            case SKELETON_HOLLOW -> {
                g.fill(0, 0, w, h, 0x0EBFD0DC);
                drawVignette(g, w, h, 0x58141A22, 0x00141A22, (int) (h * 0.19F), (int) (w * 0.15F));
            }
            case STRAY_FROST -> {
                g.fill(0, 0, w, h, 0x146AD2FF);
                drawVignette(g, w, h, 0x623696CC, 0x003696CC, (int) (h * 0.20F), (int) (w * 0.16F));
            }
            case BOGGED_VENOM -> {
                g.fill(0, 0, w, h, 0x14509630);
                drawVignette(g, w, h, 0x5E285218, 0x00285218, (int) (h * 0.20F), (int) (w * 0.16F));
            }
            case PARCHED_DESERT -> {
                g.fill(0, 0, w, h, 0x14D9A24A);
                drawVignette(g, w, h, 0x5C85581C, 0x0085581C, (int) (h * 0.19F), (int) (w * 0.15F));
            }
            case PHANTOM_MIDNIGHT -> {
                g.fill(0, 0, w, h, 0x12263078);
                drawVignette(g, w, h, 0x6A0B1036, 0x000B1036, (int) (h * 0.21F), (int) (w * 0.16F));
            }
            case NOCTURNAL_PREDATOR -> {
                drawVignette(g, w, h, 0x46101B28, 0x00101B28, (int) (h * 0.16F), (int) (w * 0.14F));
            }
            case ARCANE_MYSTIC -> {
                float glow = 0.6F + 0.4F * Mth.sin(time * 2.0F);
                int edge = ((int) (0x4A * glow) << 24) | 0x8F30D9;
                drawVignette(g, w, h, edge, 0x008F30D9, (int) (h * 0.17F), (int) (w * 0.13F));
            }
            case GOLEM_VISOR -> {
                boolean copper = data.resolveEntityType() == EntityTypes.COPPER_GOLEM;
                int edge = copper ? 0x523E8A74 : 0x4838424D;
                drawVignette(g, w, h, edge, edge & 0x00FFFFFF, (int) (h * 0.15F), (int) (w * 0.12F));
            }
            case BURROW_TUNNEL -> {
                drawVignette(g, w, h, 0x9C0A0C10, 0x000A0C10, (int) (h * 0.30F), (int) (w * 0.26F));
            }
            case MOJANG_CREEPER, MOJANG_SPIDER, MOJANG_ENDERMAN -> {

            }
            case NONE -> {}
        }
    }

    private static void drawVignette(GuiGraphicsExtractor g, int w, int h, int edgeColor, int clearColor, int vBand, int hBand) {
        if (vBand > 0) {
            g.fillGradient(0, 0, w, Math.min(h, vBand), edgeColor, clearColor);
            g.fillGradient(0, Math.max(0, h - vBand), w, h, clearColor, edgeColor);
        }
        if (hBand > 0) {
            int steps = 10;
            int stepW = Math.max(1, hBand / steps);
            int baseA = (edgeColor >>> 24) & 0xFF;
            int rgb = edgeColor & 0x00FFFFFF;
            for (int i = 0; i < steps; i++) {
                float frac = 1.0F - (float) i / steps;
                int a = (int) (baseA * frac * frac);
                if (a <= 1) continue;
                int col = (a << 24) | rgb;
                int lx0 = i * stepW;
                int lx1 = Math.min(w, lx0 + stepW);
                g.fill(lx0, 0, lx1, h, col);
                int rx1 = w - i * stepW;
                int rx0 = Math.max(0, rx1 - stepW);
                g.fill(rx0, 0, rx1, h, col);
            }
        }
    }
}
