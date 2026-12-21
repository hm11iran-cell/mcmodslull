package dev.pipboy.pixelated.render;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.theme.Theme;

/** Flat front-view pixel preview of a device model (also used by the first-run guide). Draws inside a 72x56 area at (px, py). */
public final class ModelPreview {
    private ModelPreview() {}

    public static void draw(Canvas c, int px, int py, int v, int primary, int secondary, int glow) {
        int pr = 0xFF000000 | primary, se = 0xFF000000 | secondary, gl = 0xFF000000 | glow;
        int cw = new int[]{44, 34, 48}[v], ch = new int[]{30, 26, 32}[v];
        int cxp = px + 36 - cw / 2, cyp = py + 28 - ch / 2;
        c.fill(px + 4, cyp - 12, 64, 10, se); c.fill(px + 4, cyp + ch + 2, 64, 10, se);                       // straps
        c.fill(cxp, cyp, cw, ch, pr); c.outline(cxp - 1, cyp - 1, cw + 2, ch + 2, Theme.C0);
        c.fill(cxp + 4, cyp + 4, cw - 12, ch - 12, 0xFF050A06); c.fill(cxp + 6, cyp + 6, cw - 16, ch - 16, gl);
        if (v == 2) {                                                                                           // OVERSEER: light lines, full glass look
            c.outline(cxp + 2, cyp + 2, cw - 8, ch - 8, gl); c.fill(cxp + 2, cyp + ch - 3, cw - 6, 1, gl);
            c.fill(cxp - 2, cyp + 3, 1, ch - 6, gl); c.fill(cxp + cw + 1, cyp + 3, 1, ch - 6, gl);
        }
        for (int i = 0; i < (v == 1 ? 3 : v == 2 ? 4 : 5); i++) c.fill(cxp + 3 + i * 6, cyp + ch - 6, 4, 3, se);
        if (v == 0) c.fill(cxp + cw - 3, cyp - 12, 2, 12, 0xFFB09246);                                          // 3000: antenna
    }
}
