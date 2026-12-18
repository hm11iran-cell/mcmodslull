package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.theme.Theme;

/** Stepped low-frame-rate vertical wipe (Theme.TRANSITION_STEPS steps) instead of a smooth fade. */
public final class Transition {
    private long startMs = -1;

    public void start() { startMs = System.currentTimeMillis(); }

    public boolean active() {
        return startMs >= 0 && step() < Theme.TRANSITION_STEPS;
    }

    private int step() { return (int) ((System.currentTimeMillis() - startMs) / Theme.TRANSITION_STEP_MS); }

    /** Draws a background-colored cover that shrinks in whole steps over the given region. */
    public void render(Canvas c, int x, int y, int w, int h) {
        if (startMs < 0) return;
        int s = step();
        if (s >= Theme.TRANSITION_STEPS) { startMs = -1; return; }
        int remaining = Theme.TRANSITION_STEPS - s;
        int ch = h * remaining / Theme.TRANSITION_STEPS;
        c.fill(x, y, w, ch, Theme.BG);
        c.hline(x, y + ch, w, Theme.C3);
    }
}
