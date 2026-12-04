package dev.donutstats;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Charts {
    private Charts() {}

    /** Smooth area chart: soft fill + crisp top line. */
    public static void area(GuiGraphicsExtractor g, int x, int y, int w, int h, double[] s,
                            int rgb, int fillAlpha, int lineAlpha) {
        if (s == null || s.length < 2 || w < 2 || h < 3) return;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double v : s) { min = Math.min(min, v); max = Math.max(max, v); }
        double span = max - min;
        int bottom = y + h, prev = -1;
        for (int c = 0; c < w; c++) {
            double pos = c / (double) (w - 1) * (s.length - 1);
            int i = (int) Math.floor(pos);
            if (i >= s.length - 1) i = s.length - 2;
            double v = s[i] + (s[i + 1] - s[i]) * (pos - i);
            double n = span < 1e-9 ? 0.5 : (v - min) / span;
            int top = bottom - 1 - (int) Math.round(n * (h - 2));
            g.fill(x + c, top, x + c + 1, bottom, Theme.a(fillAlpha, rgb));
            int y0 = prev < 0 ? top : prev;
            g.fill(x + c, Math.min(y0, top), x + c + 1, Math.max(y0, top) + 1, Theme.a(lineAlpha, rgb));
            prev = top;
        }
    }

    /** Bar chart. Returns hovered bar index or -1. */
    public static int bars(GuiGraphicsExtractor g, int x, int y, int w, int h, double[] v,
                           int mx, int my, boolean signed, int posRgb, int negRgb) {
        int n = v.length;
        if (n == 0 || w < n * 2 || h < 4) return -1;
        double max = 0, min = 0;
        for (double d : v) { max = Math.max(max, d); min = Math.min(min, d); }
        if (!signed) min = 0;
        double span = Math.max(max - min, 1e-9);
        int gap = Math.max(1, w / (n * 6));
        int bw = Math.max(2, (w - gap * (n - 1)) / n);
        int x0 = x + (w - (bw * n + gap * (n - 1))) / 2;
        int zero = y + h - (int) Math.round((0 - min) / span * h);
        g.fill(x, zero, x + w, zero + 1, Theme.a(0x30, 0xFFFFFF));
        int hover = -1;
        for (int i = 0; i < n; i++) {
            int bx = x0 + i * (bw + gap);
            int vy = y + h - (int) Math.round((v[i] - min) / span * h);
            int top = Math.min(vy, zero), bot = Math.max(vy, zero);
            if (bot - top < 1) bot = top + 1;
            boolean in = mx >= bx && mx < bx + bw && my >= y && my <= y + h;
            if (in) hover = i;
            g.fill(bx, top, bx + bw, bot, Theme.a(in ? 0xFF : 0xB8, v[i] >= 0 ? posRgb : negRgb));
        }
        return hover;
    }
}
