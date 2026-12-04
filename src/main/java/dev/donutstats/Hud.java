package dev.donutstats;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Hud {
    private Hud() {}

    public static final int W = 96, H = 38;

    public static void extract(GuiGraphicsExtractor g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        Cfg cfg = DonutStatsMod.cfg;
        if (cfg == null || !cfg.hudVisible || mc.player == null || mc.options.hideGui) return;
        if (mc.screen instanceof StatsScreen || mc.screen instanceof HudEditScreen) return;
        for (Metric m : Metric.values()) {
            Cfg.Pos p = cfg.pos(m);
            if (p.on) card(g, m, p.x, p.y);
        }
    }

    /** Card at screen position, using the configured scale + opacity. */
    public static void card(GuiGraphicsExtractor g, Metric m, int x, int y) {
        Cfg cfg = DonutStatsMod.cfg;
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(cfg.scale, cfg.scale);
        cardRaw(g, m, 0, 0, W, H, cfg.opacity / 100f);
        g.pose().popMatrix();
    }

    /** The card itself: faint graph in the background, big number in front. */
    public static void cardRaw(GuiGraphicsExtractor g, Metric m, int x, int y, int w, int h, float opacity) {
        Store st = DonutStatsMod.store;
        int rgb = m.accent(st);
        Theme.round(g, x, y, w, h, Theme.a((int) (255 * opacity), 0x0B0E13));
        Charts.area(g, x + 3, y + h / 3, w - 6, h - h / 3 - 3, m.series(st), rgb, 0x34, 0xB0);
        Theme.border(g, x, y, w, h, Theme.a(0x28, 0xFFFFFF));
        Theme.text(g, m.title, x + 6, y + 5, Theme.MUTED, 0.75f);
        Theme.text(g, m.text(st), x + 6, y + 13 + (h - 38) / 4, m.numberColor(st), 1.4f);
    }
}
