package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;

/** Small framed tooltip with a pixel pointer, shown after a hover delay and clamped inside the device screen. */
public final class Tooltip {
    private Widget target;
    private long hoverStartMs;

    /** Call every frame with the widget under the mouse (or null). */
    public void hover(Widget w) {
        if (w != target) { target = w; hoverStartMs = System.currentTimeMillis(); }
    }

    public void render(Canvas c, int mx, int my, int screenW, int screenH) {
        if (target == null || target.tooltip == null) return;
        if (System.currentTimeMillis() - hoverStartMs < Theme.TOOLTIP_DELAY_MS) return;
        String t = target.tooltip;
        int tw = c.textWidth(t) + 8, th = 14;
        int x = Math.max(2, Math.min(mx + 8, screenW - tw - 2));
        int y = Math.max(2, Math.min(my - th - 6, screenH - th - 6));
        PixelFrame.tooltip(c, x, y, tw, th);
        c.text(t, x + 4, y + 3, Theme.HI);
    }
}
