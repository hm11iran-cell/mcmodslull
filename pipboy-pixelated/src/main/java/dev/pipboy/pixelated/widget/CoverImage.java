package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;

/** Generated pixel cover placeholder (checker dither + cover icon), tinted by a station color. Real covers arrive in the Radio stage. */
public final class CoverImage extends Widget {
    public int tintSlot = Theme.SLOT_C2;

    public CoverImage(int x, int y, int size) { super(x, y, size, size); }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        int tint = Theme.slot(tintSlot);
        PixelFrame.slice9(c, x, y, w, h, Theme.C0, tint);
        int cell = 4;
        for (int cy = 0; cy < (h - 4) / cell; cy++) {
            for (int cx = 0; cx < (w - 4) / cell; cx++) {
                if (((cx + cy) & 1) == 0) c.fill(x + 2 + cx * cell, y + 2 + cy * cell, cell, cell, Theme.BG);
            }
        }
        int is = w >= 32 ? 16 : 8;
        int ix = x + (w - is) / 2, iy = y + (h - is) / 2;
        c.fill(ix - 2, iy - 2, is + 4, is + 4, Theme.BG);
        if (is == 16) c.icon2x(Icon.COVER, ix, iy, tint); else c.icon(Icon.COVER, ix, iy, tint);
    }
}
