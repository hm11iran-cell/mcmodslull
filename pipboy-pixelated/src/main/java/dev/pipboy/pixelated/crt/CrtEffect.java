package dev.pipboy.pixelated.crt;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Toasts;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;

/**
 * One lightweight overlay pass drawn in virtual pixels (no shader): grid-aligned scanlines, stepped vignette/curvature,
 * faint phosphor glow, flicker with a slow roll bar, rare horizontal tearing and (HIGH) scrolling static tiles.
 * Costs: LOW about 95 fills, HIGH about 230 fills + 48 blits. Off in performance mode.
 */
public final class CrtEffect {
    private static final CrtGovernor GOV = new CrtGovernor();

    private CrtEffect() {}

    public static void resetGovernor() { GOV.reset(); }

    private static int a(float alpha01) { return Math.max(0, Math.min(255, Math.round(alpha01 * 255f))); }
    private static int rgba(int alpha, int rgb) { return (alpha << 24) | (rgb & 0xFFFFFF); }

    /** @param frameMs smoothed device frame time, used for the automatic fallback */
    public static void render(Canvas c, long now, double frameMs) {
        PipConfig cfg = PipConfig.get();
        if (cfg.performanceMode) return;
        int configured = Math.max(0, Math.min(2, cfg.crtQuality));
        if (GOV.update(configured, frameMs, now)) Toasts.push("CRT: AUTO LOW (SLOW FRAMES)");
        int q = GOV.effective(configured);
        if (q == CrtGovernor.OFF) return;
        boolean still = cfg.reducedMotion;          // accessibility: no flicker / tearing / static
        boolean high = q == CrtGovernor.HIGH;
        int W = Layout.VIRTUAL_W, H = Layout.VIRTUAL_H;

        // scanlines: every 4th row (LOW) or every 2nd row (HIGH), aligned to the virtual pixel grid
        float sl = cfg.crtScanlines / 10f;
        if (sl > 0) {
            int step = high ? 2 : 4, col = rgba(a(0.30f * sl), 0x000000);
            for (int y = 1; y < H; y += step) c.fill(0, y, W, 1, col);
        }

        // faint phosphor glow (stand-in for bloom): a whisper of the glow color over everything
        float gl = cfg.crtGlow / 10f;
        if (gl > 0 && high) c.fill(0, 0, W, H, rgba(a(0.045f * gl), Theme.C3));

        // flicker: brief global dimming, plus a slow rolling band
        float fl = cfg.crtFlicker / 10f;
        if (fl > 0 && !still) {
            int slot = (int) (now / 70);
            int h = CrtGovernor.hash(slot, 7);
            if ((h & 7) == 0) c.fill(0, 0, W, H, rgba(a(0.10f * fl * (1 + ((h >>> 4) & 3)) / 4f), 0x000000));
            if (high) {
                int roll = (int) ((now % 4200) * (H + 40) / 4200) - 40;
                int y0 = Math.max(0, roll), y1 = Math.min(H, roll + 28);
                if (y1 > y0) c.fill(0, y0, W, y1 - y0, rgba(a(0.035f * fl), Theme.C3));
            }
        }

        // tearing: a couple of offset bright rows now and then
        if (high && fl > 0 && !still) {
            long cyc = now / 5000, ph = now % 5000;
            if (ph < 110 && (CrtGovernor.hash((int) cyc, 3) % 3) == 0) {
                int y = 24 + Math.floorMod(CrtGovernor.hash((int) cyc, 5), H - 60), sh = 3 + (int) (ph / 20);
                for (int r = 0; r < 4; r++) c.fill(sh * (r % 2 == 0 ? 1 : -1) + 4, y + r, W - 8, 1, rgba(a(0.16f * fl), Theme.HI));
            }
        }

        // static: scrolling tiles of the pre-generated noise texture
        float nz = cfg.crtNoise / 10f;
        if (high && nz > 0 && !still) {
            int slot = (int) (now / 90);
            int col = rgba(a(0.9f * nz), 0xFFFFFF);
            for (int ty = 0, row = 0; ty < H; ty += 64, row++)
                for (int tx = 0, cl = 0; tx < W; tx += 64, cl++) {
                    int v = Math.floorMod(CrtGovernor.hash(slot * 31 + cl, row), 4);
                    c.noise(tx, ty, (v & 1) * 64, (v >> 1) * 64, Math.min(64, W - tx), Math.min(64, H - ty), col);
                }
        }

        // curvature: stepped vignette bands plus stepped rounded corners
        float cv = cfg.crtCurvature / 10f;
        if (cv > 0) {
            int bands = high ? 6 : 3;
            for (int i = 0; i < bands; i++) {
                int t = (bands - i) * 2, col = rgba(a(0.10f * cv * (bands - i) / bands * 1.6f), 0x000000);
                int off = i * 2;
                c.fill(off, off, W - off * 2, 2, col); c.fill(off, H - off - 2, W - off * 2, 2, col);
                c.fill(off, off + 2, 2, H - off * 2 - 4, col); c.fill(W - off - 2, off + 2, 2, H - off * 2 - 4, col);
            }
            int[] r = {6, 4, 3, 2, 1, 1};
            for (int i = 0; i < r.length; i++) {
                c.fill(0, i, r[i], 1, 0xFF000000); c.fill(W - r[i], i, r[i], 1, 0xFF000000);
                c.fill(0, H - 1 - i, r[i], 1, 0xFF000000); c.fill(W - r[i], H - 1 - i, r[i], 1, 0xFF000000);
            }
        }
    }
}
