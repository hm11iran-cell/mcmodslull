package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.theme.Theme;

/** Bevelled pixel button with a pressed state (label shifts 1 pixel) and a click sound. Optional icon and keycap hint. */
public final class Button extends Widget {
    public String label;
    public Icon icon;
    public String keycap;
    public boolean selected;
    private final Runnable onClick;
    private boolean pressed, wasHover;
    private long hoverAt, clickedAt, lastRenderAt;
    private static final long SWEEP_MS = 170, FLASH_MS = 150;

    public Button(int x, int y, int w, int h, String label, Runnable onClick) {
        super(x, y, w, h); this.label = label; this.onClick = onClick;
    }

    public Button icon(Icon i) { this.icon = i; return this; }
    public Button keycap(String k) { this.keycap = k; return this; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        boolean hover = enabled && contains(mx, my);
        long now = System.currentTimeMillis();
        // hover edge: a button that was not drawn for a moment (page or UI just opened) does not tick or sweep
        if (hover && !wasHover && now - lastRenderAt < 250) { hoverAt = now; UiSounds.hover(); }
        wasHover = hover; lastRenderAt = now;
        PixelFrame.button(c, x, y, w, h, pressed, hover, enabled);
        int shift = pressed ? 1 : 0;
        int fg = !enabled ? Theme.C1 : (selected ? Theme.HI : Theme.C3);
        int tx = x + 4 + shift;
        int ty = y + (h - Theme.FONT_H) / 2 + shift;
        if (icon != null) { c.icon(icon, tx, y + (h - 8) / 2 + shift, fg); tx += 10; }
        if (label != null && !label.isEmpty()) c.text(label, tx, ty, fg);
        if (keycap != null) {
            int kw = c.textWidth(keycap) + 4;
            int kx = x + w - kw - 2;
            PixelFrame.slice9(c, kx, y + 2, kw, h - 4, Theme.C0, Theme.C1);
            c.text(keycap, kx + 2, ty, Theme.C2);
        }
        if (selected) PixelFrame.selectionBrackets(c, x + 1, y + 1, w - 2, h - 2, Theme.HI);
        animate(c, now);
    }

    /** Hover sweep (a short bright bar glides along the top edge) and a click flash (bright inner outline). Skipped for reduced motion. */
    private void animate(Canvas c, long now) {
        PipConfig cfg = PipConfig.get();
        if (!cfg.buttonAnim || cfg.reducedMotion || !enabled) return;
        long sa = now - hoverAt;
        if (wasHover && sa >= 0 && sa < SWEEP_MS && w > 12) {
            int span = w - 8, px = x + 3 + (int) (span * (sa / (float) SWEEP_MS));
            c.fill(px, y + 1, 5, 1, Theme.HI);
            c.fill(px, y + h - 2, 5, 1, Theme.C2);
        }
        long fa = now - clickedAt;
        if (fa >= 0 && fa < FLASH_MS) {
            int col = fa < 60 ? Theme.HI : fa < 90 ? Theme.C2 : Theme.C3;
            c.hline(x + 1, y + 1, w - 2, col); c.hline(x + 1, y + h - 2, w - 2, col);
            c.vline(x + 1, y + 1, h - 2, col); c.vline(x + w - 2, y + 1, h - 2, col);
        }
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b == 0 && enabled && contains(mx, my)) { pressed = true; return true; }
        return false;
    }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean was = pressed;
        pressed = false;
        if (was && b == 0 && enabled && contains(mx, my)) { clickedAt = System.currentTimeMillis(); UiSounds.click(); if (PipConfig.get().releaseSounds) UiSounds.release(); if (onClick != null) onClick.run(); return true; }
        return was;
    }
}
