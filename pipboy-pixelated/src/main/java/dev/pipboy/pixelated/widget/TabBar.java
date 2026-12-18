package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.theme.Theme;

import java.util.function.IntConsumer;

/** Tab names in a row, left/right arrows, active tab in a bracket frame with a glow. */
public final class TabBar extends Widget {
    public final String[] labels;
    public final Icon[] icons;
    public int active;
    private final IntConsumer onChange;

    public TabBar(int x, int y, int w, String[] labels, Icon[] icons, IntConsumer onChange) {
        super(x, y, w, 18); this.labels = labels; this.icons = icons; this.onChange = onChange;
    }

    private int tabW() { return (w - 24) / labels.length; }

    public void select(int i) {
        int n = labels.length;
        int ni = ((i % n) + n) % n;
        if (ni != active) { active = ni; UiSounds.tab(); if (onChange != null) onChange.accept(active); }
    }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        c.icon(Icon.ARROW_L, x + 1, y + 5, contains(mx, my) && mx < x + 12 ? Theme.HI : Theme.C2);
        c.icon(Icon.ARROW_R, x + w - 9, y + 5, contains(mx, my) && mx >= x + w - 12 ? Theme.HI : Theme.C2);
        int tw = tabW();
        for (int i = 0; i < labels.length; i++) {
            int tx = x + 12 + i * tw;
            boolean act = i == active;
            if (act) {
                c.fill(tx, y + 1, tw - 1, h - 2, Theme.C0);                 // glow body
                PixelFrame.brackets(c, tx, y + 1, tw - 1, h - 2, Theme.HI);  // bracket frame
            }
            int col = act ? Theme.HI : Theme.C2;
            c.icon(icons[i], tx + 3, y + 5, col);
            if (c.textWidth(labels[i]) + 16 <= tw) c.text(labels[i], tx + 13, y + 5, col);
        }
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0 || !contains(mx, my)) return false;
        if (mx < x + 12) { select(active - 1); return true; }
        if (mx >= x + w - 12) { select(active + 1); return true; }
        int i = (mx - (x + 12)) / tabW();
        if (i >= 0 && i < labels.length) select(i);
        return true;
    }

    @Override public boolean mouseScrolled(int mx, int my, double amount) { select(active + (amount < 0 ? 1 : -1)); return true; }
}
