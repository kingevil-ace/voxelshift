package com.darkhunter.voxelshift.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

public final class EssentialUiTheme {

    public static final int BACKDROP_DIM       = 0x9C070A10;
    public static final int SURFACE_WINDOW     = 0xF511151D;
    public static final int SURFACE_RAIL       = 0xF7161C27;
    public static final int SURFACE_CARD       = 0xEC1B2230;
    public static final int SURFACE_CARD_HOVER = 0xF6253044;
    public static final int SURFACE_CARD_SEL   = 0xF6173154;
    public static final int SURFACE_INPUT      = 0xF20C1017;
    public static final int SURFACE_STAGE      = 0xF00D121B;

    public static final int BORDER_SUBTLE      = 0xFF263042;
    public static final int BORDER_HOVER       = 0xFF445672;
    public static final int TOP_SHEEN          = 0x1AFFFFFF;
    public static final int SHADOW_OUTER       = 0x55000000;

    public static final int ACCENT_COBALT      = 0xFF2F81F7;
    public static final int ACCENT_COBALT_HI   = 0xFF58A6FF;
    public static final int ACCENT_MINT        = 0xFF3FB950;
    public static final int ACCENT_GOLD        = 0xFFE3B341;
    public static final int ACCENT_PURPLE      = 0xFFA371F7;
    public static final int ACCENT_ROSE        = 0xFFF85149;

    public static final int TEXT_PRIMARY       = 0xFFF0F6FC;
    public static final int TEXT_SECONDARY     = 0xFF9AA5B4;
    public static final int TEXT_MUTED         = 0xFF636E7E;

    public static float easeOutCubic(long openedAtMs, long durationMs) {
        if (openedAtMs <= 0L || durationMs <= 0L) return 1.0F;
        float t = Mth.clamp((System.currentTimeMillis() - openedAtMs) / (float) durationMs, 0.0F, 1.0F);
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv;
    }

    public static void drawWindow(GuiGraphicsExtractor g, int x, int y, int w, int h) {

        g.fill(x + 2, y + 3, x + w + 3, y + h + 4, 0x44000000);
        g.fill(x + 1, y + 2, x + w + 2, y + h + 3, 0x33000000);

        drawBeveledRect(g, x, y, w, h, SURFACE_WINDOW, BORDER_SUBTLE);

        g.fill(x + 2, y + 1, x + w - 2, y + 2, TOP_SHEEN);
    }

    public static void drawBeveledRect(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        if (w < 4 || h < 4) {
            g.fill(x, y, x + w, y + h, fill);
            return;
        }

        g.fill(x + 1, y, x + w - 1, y + h, fill);
        g.fill(x, y + 1, x + w, y + h - 1, fill);

        g.fill(x + 1, y, x + w - 1, y + 1, border);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        g.fill(x, y + 1, x + 1, y + h - 1, border);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    public static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, boolean hovered, int accent) {
        int bg = selected ? SURFACE_CARD_SEL : (hovered ? SURFACE_CARD_HOVER : SURFACE_CARD);
        int border = selected ? accent : (hovered ? BORDER_HOVER : BORDER_SUBTLE);
        drawBeveledRect(g, x, y, w, h, bg, border);
        if (selected) {
            g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, accent);
        } else if (hovered) {
            g.fill(x + 2, y + 1, x + w - 2, y + 2, TOP_SHEEN);
        }
    }

    public static void drawNavItem(
            GuiGraphicsExtractor g, Font font,
            int x, int y, int w, int h,
            String icon, String label,
            boolean active, boolean hovered, int accent
    ) {
        int bg = active ? 0xE81C2E4A : (hovered ? 0xCC212A3A : 0x00000000);
        if (bg != 0) {
            drawBeveledRect(g, x, y, w, h, bg, active ? 0xFF335588 : BORDER_SUBTLE);
        }
        if (active) {
            g.fill(x + 1, y + 3, x + 3, y + h - 3, accent);
        }
        int textCol = active ? TEXT_PRIMARY : (hovered ? 0xFFD5DFEC : TEXT_SECONDARY);
        int ty = y + (h - 8) / 2;
        if (icon != null && !icon.isEmpty()) {
            g.text(font, icon, x + 5, ty, active ? accent : textCol);
            g.text(font, trim(font, label, w - 17), x + 15, ty, textCol);
        } else {
            g.text(font, trim(font, label, w - 8), x + 5, ty, textCol);
        }
    }

    public static void drawPillButton(
            GuiGraphicsExtractor g, Font font,
            int x, int y, int w, int h,
            String label, boolean primary, boolean active, boolean hovered, int accent
    ) {
        int bg;
        int border;
        int txtCol;
        if (primary) {
            bg = hovered ? ACCENT_COBALT_HI : accent;
            border = hovered ? 0xFF79C0FF : ACCENT_COBALT_HI;
            txtCol = 0xFFFFFFFF;
        } else if (active) {
            bg = 0xE81B3355;
            border = accent;
            txtCol = TEXT_PRIMARY;
        } else {
            bg = hovered ? SURFACE_CARD_HOVER : SURFACE_CARD;
            border = hovered ? BORDER_HOVER : BORDER_SUBTLE;
            txtCol = hovered ? TEXT_PRIMARY : TEXT_SECONDARY;
        }
        drawBeveledRect(g, x, y, w, h, bg, border);
        if (primary || hovered) {
            g.fill(x + 2, y + 1, x + w - 2, y + 2, 0x26FFFFFF);
        }
        String fitted = trim(font, label, w - 2);
        int tx = x + (w - font.width(fitted)) / 2;
        int ty = y + (h - 8) / 2;
        g.text(font, fitted, tx, ty, txtCol);
    }

    public static void drawStatusDot(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 4, y + 4, color);
        g.fill(x + 1, y + 1, x + 3, y + 3, 0x55FFFFFF);
    }

    public static String trim(Font font, String text, int maxW) {
        if (text == null || maxW <= 8) return "";
        if (font.width(text) <= maxW) return text;
        String s = text;
        while (s.length() > 1 && font.width(s + "..") > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "..";
    }
}
