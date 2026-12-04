package dev.donutstats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Theme {
    private Theme() {}

    public static final int GREEN = 0x4ADE80, RED = 0xF87171, SKY = 0x7DD3FC;
    public static final int TEXT = 0xF3F4F6, MUTED = 0x9CA3AF, DIM = 0x6B7280;

    public static int a(int alpha, int rgb) {
        return ((alpha & 0xFF) << 24) | (rgb & 0xFFFFFF);
    }

    /** Rounded rectangle (2px corners) made of non-overlapping rows so alpha stays even. */
    public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + 1, c);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, c);
        g.fill(x, y + 2, x + w, y + h - 2, c);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, c);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
    }

    public static void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + 1, c);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
        g.fill(x, y + 2, x + 1, y + h - 2, c);
        g.fill(x + w - 1, y + 2, x + w, y + h - 2, c);
        g.fill(x + 1, y + 1, x + 2, y + 2, c);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, c);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, c);
        g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, c);
    }

    public static void text(GuiGraphicsExtractor g, String s, int x, int y, int rgb, float scale) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(scale, scale);
        g.text(Minecraft.getInstance().font, s, 0, 0, a(0xFF, rgb), false);
        g.pose().popMatrix();
    }

    public static int width(String s, float scale) {
        return (int) Math.ceil(Minecraft.getInstance().font.width(s) * scale);
    }
}
