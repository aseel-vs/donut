package dev.donutstats;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** The detailed dashboard. Everything is drawn after super.extractRenderState so it sits on the dimmed background. */
public final class StatsScreen extends Screen {
    private enum Tab {
        OVERVIEW("Overview"), MINING("Mining"), SALES("Sales"), TELEPORTS("Teleports"), MONEY("Money"), HUD("HUD");
        final String label;
        Tab(String l) { label = l; }
    }

    private Tab tab = Tab.OVERVIEW;
    private String status = "";
    private String hover = "";
    private boolean confirmReset;
    private int px, py, pw, ph;

    public StatsScreen() {
        super(Component.literal("DonutStats"));
    }

    private void layout() {
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 16, 272);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
    }

    @Override
    protected void init() {
        layout();
        int tabs = Tab.values().length, bw = (pw - 24) / tabs;
        for (Tab t : Tab.values()) {
            addRenderableWidget(Button.builder(Component.literal(t.label), b -> {
                tab = t;
                confirmReset = false;
                rebuildWidgets();
            }).bounds(px + 12 + t.ordinal() * bw, py + 24, bw - 2, 16).build());
        }
        if (tab == Tab.HUD) hudButtons();
    }

    private static String label(Metric m) {
        return m.title + ": " + (DonutStatsMod.cfg.pos(m).on ? "ON" : "OFF");
    }

    private void hudButtons() {
        Cfg cfg = DonutStatsMod.cfg;
        int cx = px + 12, cw = pw - 24, y0 = py + 46 + 14, cols = 3;
        int bw = (cw - (cols - 1) * 6) / cols;
        int i = 0;
        for (Metric m : Metric.values()) {
            int bx = cx + (i % cols) * (bw + 6), by = y0 + (i / cols) * 18;
            i++;
            addRenderableWidget(Button.builder(Component.literal(label(m)), b -> {
                Cfg.Pos p = cfg.pos(m);
                p.on = !p.on;
                b.setMessage(Component.literal(label(m)));
                cfg.save();
            }).bounds(bx, by, bw, 16).build());
        }
        int ay = y0 + ((Metric.values().length + cols - 1) / cols) * 18 + 8;
        int aw = (cw - 3 * 6) / 4;
        addRenderableWidget(Button.builder(Component.literal("Edit layout"),
                b -> this.minecraft.setScreen(new HudEditScreen(this))).bounds(cx, ay, aw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("HUD: " + (cfg.hudVisible ? "ON" : "OFF")), b -> {
            cfg.hudVisible = !cfg.hudVisible;
            b.setMessage(Component.literal("HUD: " + (cfg.hudVisible ? "ON" : "OFF")));
            cfg.save();
        }).bounds(cx + (aw + 6), ay, aw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Export CSV"), b -> {
            try {
                status = "Saved: " + DonutStatsMod.store.exportCsv();
            } catch (Exception e) {
                status = "Export failed: " + e.getMessage();
            }
        }).bounds(cx + 2 * (aw + 6), ay, aw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Reset stats"), b -> {
            if (!confirmReset) {
                confirmReset = true;
                b.setMessage(Component.literal("Click to confirm"));
            } else {
                DonutStatsMod.store.reset();
                confirmReset = false;
                b.setMessage(Component.literal("Reset stats"));
                status = "All stats cleared.";
            }
        }).bounds(cx + 3 * (aw + 6), ay, aw, 16).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        layout();
        hover = "";
        Store st = DonutStatsMod.store;

        Theme.text(g, "DonutStats", px + 12, py + 8, Theme.TEXT, 1.25f);
        String bal = st.lastBalance < 0 ? "Balance --" : Fmt.money(st.lastBalance);
        Theme.text(g, bal, px + pw - 12 - Theme.width(bal, 1f), py + 10, Theme.GREEN, 1f);

        int tabs = Tab.values().length, bw = (pw - 24) / tabs;
        int ux = px + 12 + tab.ordinal() * bw;
        g.fill(ux, py + 41, ux + bw - 2, py + 42, Theme.a(0xFF, Theme.SKY));

        int cx = px + 12, cy = py + 48, cw = pw - 24, ch = ph - 48 - 18;
        switch (tab) {
            case OVERVIEW -> overview(g, st, mx, my, cx, cy, cw, ch);
            case MINING -> mining(g, st, mx, my, cx, cy, cw, ch);
            case SALES -> sales(g, st, mx, my, cx, cy, cw, ch);
            case TELEPORTS -> teleports(g, st, mx, my, cx, cy, cw, ch);
            case MONEY -> money(g, st, mx, my, cx, cy, cw, ch);
            case HUD -> Theme.text(g, "Choose which cards show on screen, then drag them into place.", cx, cy, Theme.MUTED, 0.85f);
        }
        String foot = hover.isEmpty() ? status : hover;
        Theme.text(g, foot, px + 12, py + ph - 12, Theme.MUTED, 0.85f);
    }

    // ------------------------------------------------------------------ helpers
    private void section(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
        Theme.round(g, x, y, w, h, Theme.a(0x99, 0x0E1116));
        Theme.border(g, x, y, w, h, Theme.a(0x22, 0xFFFFFF));
        Theme.text(g, title, x + 7, y + 6, Theme.MUTED, 0.8f);
    }

    private void kv(GuiGraphicsExtractor g, int x, int y, int w, String label, String value, int rgb) {
        Theme.text(g, label, x, y, Theme.MUTED, 0.9f);
        Theme.text(g, value, x + w - Theme.width(value, 1f), y, rgb, 1f);
    }

    private void topList(GuiGraphicsExtractor g, int x, int y, int w, int h, Map<String, Long> map,
                         int rgb, boolean pretty, Function<Map.Entry<String, Long>, String> right) {
        List<Map.Entry<String, Long>> rows = Store.top(map, Math.max(1, h / 14));
        if (map.isEmpty()) {
            Theme.text(g, "No data yet", x, y, Theme.DIM, 0.9f);
            return;
        }
        long max = Math.max(1, rows.get(0).getValue());
        for (int i = 0; i < rows.size(); i++) {
            Map.Entry<String, Long> e = rows.get(i);
            int ry = y + i * 14;
            int bw = (int) (w * (e.getValue() / (double) max));
            g.fill(x, ry, x + Math.max(1, bw), ry + 12, Theme.a(0x26, rgb));
            Theme.text(g, pretty ? Fmt.pretty(e.getKey()) : e.getKey(), x + 4, ry + 2, Theme.TEXT, 0.9f);
            String r = right.apply(e);
            Theme.text(g, r, x + w - 4 - Theme.width(r, 0.9f), ry + 2, Theme.MUTED, 0.9f);
        }
    }

    private void hourBars(GuiGraphicsExtractor g, Store st, Store.Kind k, int mx, int my,
                          int x, int y, int w, int h, int rgb, boolean money) {
        double[] v = st.hourlyToday(k);
        int hi = Charts.bars(g, x, y, w, h, v, mx, my, false, rgb, rgb);
        if (hi >= 0) hover = String.format("%02d:00   %s", hi, money ? Fmt.money(v[hi]) : Fmt.compact(v[hi]));
    }

    // ------------------------------------------------------------------ tabs
    private void overview(GuiGraphicsExtractor g, Store st, int mx, int my, int cx, int cy, int cw, int ch) {
        Metric[] ms = {Metric.BALANCE, Metric.PROFIT_TODAY, Metric.MINED_TODAY, Metric.SOLD_TODAY,
                       Metric.PROFIT_WEEK, Metric.MINED_WEEK, Metric.TP_WEEK, Metric.PLAY_TODAY};
        int gap = 6, w = (cw - 3 * gap) / 4, h = 44;
        for (int i = 0; i < ms.length; i++) {
            Hud.cardRaw(g, ms[i], cx + (i % 4) * (w + gap), cy + (i / 4) * (h + gap), w, h, 0.6f);
        }
        int sy = cy + 2 * (h + gap), sh = ch - 2 * (h + gap);
        if (sh < 40) return;
        section(g, cx, sy, cw, sh, "Daily profit - last 14 days");
        double[] v = st.dailySeries(Store.Kind.PROFIT, 14);
        int hi = Charts.bars(g, cx + 10, sy + 22, cw - 20, sh - 30, v, mx, my, true, Theme.GREEN, Theme.RED);
        if (hi >= 0) hover = LocalDate.now().minusDays(13 - hi) + "   " + Fmt.signedMoney(v[hi]);
    }

    private void mining(GuiGraphicsExtractor g, Store st, int mx, int my, int cx, int cy, int cw, int ch) {
        int lw = (int) (cw * 0.42), rw = cw - lw - 6;
        section(g, cx, cy, lw, ch, "Blocks mined");
        kv(g, cx + 8, cy + 20, lw - 16, "Today", Fmt.compact(st.total(Store.Kind.MINED, 1)), Theme.SKY);
        kv(g, cx + 8, cy + 32, lw - 16, "7 days", Fmt.compact(st.total(Store.Kind.MINED, 7)), Theme.TEXT);
        kv(g, cx + 8, cy + 44, lw - 16, "All time", Fmt.compact(st.total(Store.Kind.MINED, 0)), Theme.TEXT);
        Theme.text(g, "Today by hour", cx + 8, cy + 62, Theme.MUTED, 0.8f);
        hourBars(g, st, Store.Kind.MINED, mx, my, cx + 8, cy + 74, lw - 16, ch - 74 - 10, Theme.SKY, false);

        section(g, cx + lw + 6, cy, rw, ch, "Top blocks");
        topList(g, cx + lw + 14, cy + 20, rw - 16, ch - 26, st.minedBy, Theme.SKY, true,
                e -> Fmt.compact(e.getValue()));
    }

    private void sales(GuiGraphicsExtractor g, Store st, int mx, int my, int cx, int cy, int cw, int ch) {
        int lw = (int) (cw * 0.42), rw = cw - lw - 6;
        section(g, cx, cy, lw, ch, "Sales");
        kv(g, cx + 8, cy + 20, lw - 16, "Items today", Fmt.compact(st.total(Store.Kind.SOLD, 1)), Theme.TEXT);
        kv(g, cx + 8, cy + 32, lw - 16, "Items 7 days", Fmt.compact(st.total(Store.Kind.SOLD, 7)), Theme.TEXT);
        kv(g, cx + 8, cy + 44, lw - 16, "Money today", Fmt.money(st.total(Store.Kind.SOLD_MONEY, 1)), Theme.GREEN);
        kv(g, cx + 8, cy + 56, lw - 16, "Money 7 days", Fmt.money(st.total(Store.Kind.SOLD_MONEY, 7)), Theme.GREEN);
        kv(g, cx + 8, cy + 68, lw - 16, "Money all time", Fmt.money(st.total(Store.Kind.SOLD_MONEY, 0)), Theme.GREEN);
        Theme.text(g, "Sales - last 14 days", cx + 8, cy + 86, Theme.MUTED, 0.8f);
        double[] v = st.dailySeries(Store.Kind.SOLD_MONEY, 14);
        int hi = Charts.bars(g, cx + 8, cy + 98, lw - 16, ch - 98 - 10, v, mx, my, false, Theme.GREEN, Theme.GREEN);
        if (hi >= 0) hover = LocalDate.now().minusDays(13 - hi) + "   " + Fmt.money(v[hi]);

        section(g, cx + lw + 6, cy, rw, ch, "Top items sold");
        topList(g, cx + lw + 14, cy + 20, rw - 16, ch - 26, st.soldBy, Theme.GREEN, true,
                e -> Fmt.compact(e.getValue()) + "  -  " + Fmt.money(st.soldMoneyBy.getOrDefault(e.getKey(), 0.0)));
    }

    private void teleports(GuiGraphicsExtractor g, Store st, int mx, int my, int cx, int cy, int cw, int ch) {
        int lw = (int) (cw * 0.42), rw = cw - lw - 6;
        section(g, cx, cy, lw, ch, "Teleports");
        kv(g, cx + 8, cy + 20, lw - 16, "Today", Fmt.compact(st.total(Store.Kind.TP, 1)), Theme.SKY);
        kv(g, cx + 8, cy + 32, lw - 16, "7 days", Fmt.compact(st.total(Store.Kind.TP, 7)), Theme.TEXT);
        kv(g, cx + 8, cy + 44, lw - 16, "All time", Fmt.compact(st.total(Store.Kind.TP, 0)), Theme.TEXT);
        Theme.text(g, "Today by hour", cx + 8, cy + 62, Theme.MUTED, 0.8f);
        hourBars(g, st, Store.Kind.TP, mx, my, cx + 8, cy + 74, lw - 16, ch - 74 - 10, Theme.SKY, false);

        section(g, cx + lw + 6, cy, rw, ch, "Most teleported to");
        topList(g, cx + lw + 14, cy + 20, rw - 16, ch - 26, st.tpBy, Theme.SKY, false,
                e -> e.getValue() + "x");
    }

    private void money(GuiGraphicsExtractor g, Store st, int mx, int my, int cx, int cy, int cw, int ch) {
        int lw = (int) (cw * 0.55), rw = cw - lw - 6;
        int topH = (int) (ch * 0.48);
        section(g, cx, cy, lw, topH, "Balance - last 24 hours");
        double[] bs = st.balanceSeries(120, 86400);
        if (bs.length > 1) {
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
            for (double d : bs) { lo = Math.min(lo, d); hi = Math.max(hi, d); }
            int rgb = bs[bs.length - 1] < bs[0] ? Theme.RED : Theme.GREEN;
            Charts.area(g, cx + 8, cy + 20, lw - 16, topH - 28, bs, rgb, 0x40, 0xE0);
            String hs = "High " + Fmt.money(hi), ls = "Low " + Fmt.money(lo);
            Theme.text(g, hs + "   " + ls, cx + lw - 8 - Theme.width(hs + "   " + ls, 0.8f), cy + 6, Theme.DIM, 0.8f);
        } else {
            Theme.text(g, "Waiting for balance data (see config: balancePattern)", cx + 8, cy + 24, Theme.DIM, 0.85f);
        }

        int sy = cy + topH + 6, sh = ch - topH - 6;
        section(g, cx, sy, lw, sh, "Summary");
        double earned = st.total(Store.Kind.EARNED, 1), spent = st.total(Store.Kind.SPENT, 1);
        double p7 = st.total(Store.Kind.PROFIT, 7);
        double best = -Double.MAX_VALUE, worst = Double.MAX_VALUE;
        for (int i = 0; i < 30; i++) {
            double d = st.dayTotal(LocalDate.now().minusDays(i), Store.Kind.PROFIT);
            best = Math.max(best, d);
            worst = Math.min(worst, d);
        }
        int x = cx + 8, w = lw - 16, y = sy + 20;
        kv(g, x, y, w, "Earned today", Fmt.money(earned), Theme.GREEN);
        kv(g, x, y + 12, w, "Spent today", Fmt.money(spent), Theme.RED);
        kv(g, x, y + 24, w, "Net today", Fmt.signedMoney(earned - spent), earned >= spent ? Theme.GREEN : Theme.RED);
        kv(g, x, y + 36, w, "Net 7 days", Fmt.signedMoney(p7), p7 >= 0 ? Theme.GREEN : Theme.RED);
        kv(g, x, y + 48, w, "Avg per day (7d)", Fmt.signedMoney(p7 / 7), Theme.TEXT);
        if (sh > 84) kv(g, x, y + 60, w, "Best / worst day (30d)", Fmt.signedMoney(best) + " / " + Fmt.signedMoney(worst), Theme.TEXT);

        section(g, cx + lw + 6, cy, rw, ch, "Daily profit - 14 days");
        double[] v = st.dailySeries(Store.Kind.PROFIT, 14);
        int hi = Charts.bars(g, cx + lw + 14, cy + 22, rw - 16, ch - 32, v, mx, my, true, Theme.GREEN, Theme.RED);
        if (hi >= 0) hover = LocalDate.now().minusDays(13 - hi) + "   " + Fmt.signedMoney(v[hi]);
    }
}
