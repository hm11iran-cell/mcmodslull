package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

/** Segmented bars: block progress bar and a row of segmented icons (hearts, hunger, xp). */
public final class Bars extends Widget {
    public enum Kind { BLOCKS, ICONS }

    public final Kind kind;
    public final Icon icon;
    public int value;        // filled segments
    public final int max;    // total segments
    public int slot = Theme.SLOT_C3;

    private Bars(int x, int y, int w, int h, Kind kind, Icon icon, int value, int max) {
        super(x, y, w, h); this.kind = kind; this.icon = icon; this.value = value; this.max = max;
    }

    public static Bars blocks(int x, int y, int w, int value, int max) { return new Bars(x, y, w, 8, Kind.BLOCKS, null, value, max); }
    public static Bars icons(int x, int y, Icon icon, int value, int max) { return new Bars(x, y, max * 9, 8, Kind.ICONS, icon, value, max); }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        if (kind == Kind.BLOCKS) {
            int seg = Math.max(2, w / max);
            for (int i = 0; i < max; i++) c.fill(x + i * seg, y, seg - 1, h, i < value ? Theme.slot(slot) : Theme.C0);
        } else {
            for (int i = 0; i < max; i++) c.icon(icon, x + i * 9, y, i < value ? Theme.slot(slot) : Theme.C0);
        }
    }
}
