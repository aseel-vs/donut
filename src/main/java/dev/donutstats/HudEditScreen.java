package dev.donutstats;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Drag the HUD cards around. Dragging is polled from the mouse state so no input overrides are needed. */
public final class HudEditScreen extends Screen {
    private final Screen parent;
    private Metric dragging;
    private int offX, offY;
    private boolean wasDown;

    public HudEditScreen(Screen parent) {
        super(Component.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Cfg cfg = DonutStatsMod.cfg;
        int bw = 64, gap = 4, n = 5;
        int x0 = (width - (n * bw + (n - 1) * gap)) / 2, y = height - 24;
        addRenderableWidget(Button.builder(Component.literal("Scale -"), b ->
                cfg.scale = Math.max(0.6f, Math.round((cfg.scale - 0.1f) * 10) / 10f)).bounds(x0, y, bw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Scale +"), b ->
                cfg.scale = Math.min(2.0f, Math.round((cfg.scale + 0.1f) * 10) / 10f)).bounds(x0 + (bw + gap), y, bw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Opacity -"), b ->
                cfg.opacity = Math.max(20, cfg.opacity - 10)).bounds(x0 + 2 * (bw + gap), y, bw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Opacity +"), b ->
                cfg.opacity = Math.min(100, cfg.opacity + 10)).bounds(x0 + 3 * (bw + gap), y, bw, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x0 + 4 * (bw + gap), y, bw, 16).build());
    }

    @Override
    public void onClose() {
        DonutStatsMod.cfg.save();
        this.minecraft.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        Cfg cfg = DonutStatsMod.cfg;
        int cw = (int) (Hud.W * cfg.scale), ch = (int) (Hud.H * cfg.scale);

        boolean down = this.minecraft.mouseHandler.isLeftPressed();
        Metric[] all = Metric.values();
        if (down && !wasDown) {
            for (int i = all.length - 1; i >= 0; i--) {
                Cfg.Pos p = cfg.pos(all[i]);
                if (p.on && mx >= p.x && mx < p.x + cw && my >= p.y && my < p.y + ch) {
                    dragging = all[i];
                    offX = mx - p.x;
                    offY = my - p.y;
                    break;
                }
            }
        }
        if (down && dragging != null) {
            Cfg.Pos p = cfg.pos(dragging);
            p.x = Math.max(0, Math.min(width - cw, Math.round((mx - offX) / 2f) * 2));
            p.y = Math.max(0, Math.min(height - ch - 28, Math.round((my - offY) / 2f) * 2));
        }
        if (!down && dragging != null) {
            dragging = null;
            cfg.save();
        }
        wasDown = down;

        boolean any = false;
        for (Metric m : all) {
            Cfg.Pos p = cfg.pos(m);
            if (!p.on) continue;
            any = true;
            Hud.card(g, m, p.x, p.y);
            if (m == dragging) g.outline(p.x, p.y, cw, ch, Theme.a(0xFF, Theme.SKY));
        }
        String hint = any ? "Drag the cards  -  ESC or Done to finish"
                          : "No cards enabled. Turn some on in the HUD tab.";
        Theme.text(g, hint, (width - Theme.width(hint, 1f)) / 2, height - 40, Theme.MUTED, 1f);
    }
}
