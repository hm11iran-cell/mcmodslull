package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.theme.Theme;

/** Bevelled pixel button with a pressed state (label shifts 1 pixel) and a click sound. Optional icon and keycap hint. */
public final class Button extends Widget {
    public String label;
    public Icon icon;
    public String keycap;
    public boolean selected;
    private final Runnable onClick;
    private boolean pressed;

    public Button(int x, int y, int w, int h, String label, Runnable onClick) {
        super(x, y, w, h); this.label = label; this.onClick = onClick;
    }

    public Button icon(Icon i) { this.icon = i; return this; }
    public Button keycap(String k) { this.keycap = k; return this; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        boolean hover = enabled && contains(mx, my);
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
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b == 0 && enabled && contains(mx, my)) { pressed = true; return true; }
        return false;
    }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean was = pressed;
        pressed = false;
        if (was && b == 0 && enabled && contains(mx, my)) { UiSounds.click(); if (onClick != null) onClick.run(); return true; }
        return was;
    }
}
