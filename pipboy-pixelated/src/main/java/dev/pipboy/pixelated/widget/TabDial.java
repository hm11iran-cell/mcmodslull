package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.theme.Theme;

/**
 * Physical tab scroller wheel drawn beside the device screen (virtual coordinates, left of x=0).
 * A ridged drum scrolls by exactly one ridge per tab step with a ~150 ms eased turn; ridge positions are
 * rounded to whole virtual pixels so the art stays crisp. Click the top/bottom half or use the mouse wheel.
 */
public final class TabDial {
    public static final int X = -18, W = 14, Y = 150, H = 64, RIDGE = 8;
    private static final long TURN_MS = 150L;

    private int lastTab = -1;
    private int dir;               // +1 = drum moves down (next tab), -1 = up
    private long startedAt = -1;

    /** Total virtual pixels this dial needs to the left of the screen. */
    public static int margin() { return -X + 2; }

    public void sync(int activeTab, int tabCount) {
        if (lastTab >= 0 && activeTab != lastTab) {
            int d = activeTab - lastTab;
            if (Math.abs(d) > tabCount / 2) d = -Integer.signum(d);   // wrapped around
            dir = Integer.signum(d);
            startedAt = System.currentTimeMillis();
        }
        lastTab = activeTab;
    }

    private int offset(long now) {
        if (startedAt < 0) return 0;
        PipConfig cfg = PipConfig.get();
        float t = (now - startedAt) / (float) TURN_MS;
        if (t >= 1f || cfg.reducedMotion) { startedAt = -1; return 0; }
        float e = t * t * (3f - 2f * t);
        // drum starts displaced by one ridge opposite to the turn and settles to 0
        return Math.round(-dir * (1f - e) * RIDGE);
    }

    public boolean contains(int mx, int my) { return mx >= X && mx < X + W && my >= Y && my < Y + H; }

    /** Returns -1 (previous), +1 (next) or 0 when the click missed the dial. */
    public int click(int mx, int my) {
        if (!contains(mx, my)) return 0;
        return my < Y + H / 2 ? -1 : 1;
    }

    public void render(Canvas c, int mx, int my, int tab, int count) {
        long now = System.currentTimeMillis();
        int off = offset(now);
        boolean hot = contains(mx, my);
        // housing + drum body
        c.fill(X - 1, Y - 3, W + 2, H + 6, Theme.C0);
        c.outline(X - 1, Y - 3, W + 2, H + 6, hot ? Theme.C3 : Theme.C2);
        c.fill(X + 1, Y, W - 2, H, Theme.BG);
        // ridges, clipped to the drum window
        for (int k = -1; k <= H / RIDGE; k++) {
            int ry = Y + k * RIDGE + off;
            for (int row = 0; row < 3; row++) {
                int yy = ry + row;
                if (yy < Y || yy >= Y + H) continue;
                int col = row == 0 ? Theme.C3 : row == 1 ? Theme.C2 : Theme.C1;
                c.hline(X + 1, yy, W - 2, col);
            }
        }
        // cylinder shading: dark bands at the top/bottom edges, bright stripe down the middle
        c.fill(X + 1, Y, W - 2, 3, Theme.C0);
        c.fill(X + 1, Y + H - 3, W - 2, 3, Theme.C0);
        // direction pips
        c.px(X + W / 2 - 1, Y - 2, Theme.C2); c.px(X + W / 2, Y - 2, Theme.C2);
        c.px(X + W / 2 - 1, Y + H + 1, Theme.C2); c.px(X + W / 2, Y + H + 1, Theme.C2);
        // position readout under the dial
        c.text((tab + 1) + "/" + count, X - 3, Y + H + 6, Theme.C2);
    }
}
