package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.theme.Theme;

/** Text label. Optional whole-step scale (large text) and UPPERCASE title mode. */
public final class Label extends Widget {
    public String text;
    public int slot = Theme.SLOT_C3;
    public int scale = 1;
    public boolean dim;

    public Label(int x, int y, String text) { super(x, y, 0, Theme.FONT_H); this.text = text; }

    public Label slot(int s) { this.slot = s; return this; }
    public Label scale(int s) { this.scale = s; this.h = Theme.FONT_H * s; return this; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        c.textScaled(text, x, y, dim ? Theme.C1 : Theme.slot(slot), scale);
    }
}
