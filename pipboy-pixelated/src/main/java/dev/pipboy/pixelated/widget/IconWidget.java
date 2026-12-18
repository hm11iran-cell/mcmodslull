package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

/** A single tinted icon at 8x8 or 16x16 (exact 2x). */
public final class IconWidget extends Widget {
    public Icon icon;
    public int slot = Theme.SLOT_C3;
    public boolean large;

    public IconWidget(int x, int y, Icon icon, boolean large) {
        super(x, y, large ? 16 : 8, large ? 16 : 8);
        this.icon = icon; this.large = large;
    }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        if (large) c.icon2x(icon, x, y, Theme.slot(slot)); else c.icon(icon, x, y, Theme.slot(slot));
    }
}
