package dev.pipboy.pixelated.fx;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;

/** Draws the glitch, code streams, compromised panel, fist and flash from a {@link HackDirector}'s state. Nothing is drawn in NORMAL. */
public final class HackOverlay {
    private HackOverlay() {}

    public static final int PANEL_W = 240, PANEL_H = 96;
    public static int panelX() { return (Layout.VIRTUAL_W - PANEL_W) / 2; }
    public static int panelY() { return (Layout.VIRTUAL_H - PANEL_H) / 2 - 20; }
    /** Where the [REBOOT] button lives (the screen creates the widget at this spot). */
    public static int[] rebootRect() { return new int[]{panelX() + (PANEL_W - 110) / 2, panelY() + PANEL_H - 30, 110, 18}; }

    // 14x9 fist, '#' bright, 'o' mid, '.' shadow; drawn at 3x. Original pixel art.
    private static final String[] FIST = {
        "   ####.      ", "  #oooo##.    ", " #oo#oo#oo#.  ", " #oooooooooo#.", " #o#o#o#ooooo#", " #oooooooooo#.", "  #oooooooo#. ", "   ########.  ", "    ......    "};

    /** Hash-based pseudo random in [0,1) so glitch bars are stable within a time bucket. */
    private static float rnd(long seed) { long x = seed * 0x9E3779B97F4A7C15L; x ^= x >>> 29; x *= 0xBF58476D1CE4E5B9L; x ^= x >>> 32; return (x & 0xFFFFFF) / (float) 0x1000000; }

    public static void render(Canvas c, HackDirector d, long now) {
        HackDirector.Phase ph = d.phase();
        float gl = d.glitch();
        if (gl > 0.01f) glitch(c, gl, now);
        float st = d.streams();
        if (st > 0.01f) streams(c, st, now);
        if (d.compromised()) panel(c, d, now);
        if (ph == HackDirector.Phase.PRESS || ph == HackDirector.Phase.SMACK) fist(c, d);
        if (ph == HackDirector.Phase.BOOT) reboot(c, d);
        float fl = d.flash();
        if (fl > 0.01f && PipConfig.get().smackFlash) c.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, ((int) (fl * 200) << 24) | (Theme.HI & 0xFFFFFF));
    }

    private static void glitch(Canvas c, float intensity, long now) {
        long bucket = now / 55;
        int bars = 2 + (int) (intensity * 6);
        for (int i = 0; i < bars; i++) {
            int y = (int) (rnd(bucket * 31 + i) * (Layout.VIRTUAL_H - 10)), h = 1 + (int) (rnd(bucket * 17 + i) * 5 * intensity + 1);
            int off = (int) ((rnd(bucket * 13 + i) - 0.5f) * 40 * intensity);
            int col = rnd(bucket * 7 + i) < 0.3f ? Theme.WARN : Theme.C3;
            c.fill(Math.max(0, off), y, Layout.VIRTUAL_W - Math.abs(off), h, ((int) (70 * intensity + 20) << 24) | (col & 0xFFFFFF));
            c.fill(0, y + h, Layout.VIRTUAL_W, 1, ((int) (40 * intensity) << 24) | (Theme.HI & 0xFFFFFF));
        }
    }

    private static void streams(Canvas c, float amount, long now) {
        int cols = Layout.VIRTUAL_W / 16;
        int alpha = (int) (Math.min(1f, amount) * 150);
        for (int i = 0; i < cols; i++) {
            if (rnd(i * 977L) > 0.35f + 0.65f * amount) continue;       // more columns appear as the hack deepens
            int speed = 30 + (int) (rnd(i * 31L) * 70);
            int scroll = (int) (now * speed / 1000) + i * 37;
            int col = rnd(i * 13L) < 0.15f ? Theme.HI : Theme.C3;
            c.glyphColumn(i * 16 + 4, 0, Layout.VIRTUAL_H, (int) (rnd(i * 5L) * 16), scroll, (alpha << 24) | (col & 0xFFFFFF));
        }
    }

    private static void panel(Canvas c, HackDirector d, long now) {
        int x = panelX(), y = panelY();
        c.fill(x - 2, y - 2, PANEL_W + 4, PANEL_H + 4, Theme.BG);
        PixelFrame.panel(c, x, y, PANEL_W, PANEL_H, true);
        boolean plain = d.plain();
        String title = plain ? "REBOOT REQUIRED" : "SYSTEM COMPROMISED";
        boolean blink = plain || (now / 400) % 2 == 0;
        c.textCentered(title, x + PANEL_W / 2, y + 14, blink ? Theme.WARN : Theme.C2);
        c.textCentered(plain ? "THE DEVICE HAS BEEN OPEN A LONG TIME" : "UNKNOWN PROCESS TOOK CONTROL", x + PANEL_W / 2, y + 32, Theme.C3);
        c.textCentered("CLOSE THE DEVICE ANY TIME WITH ESC", x + PANEL_W / 2, y + 46, Theme.C2);
    }

    private static void fist(Canvas c, HackDirector d) {
        if (!PipConfig.get().showDeviceOnArm || d.plain()) return;       // arm model off or accessible mode: flash and sound only
        boolean fromLeft = !PipConfig.get().deviceArmLeft;                  // the OTHER hand hits: device on the right arm means the left hand
        float p = d.smackProgress();
        int sc = 3, w = FIST[0].length() * sc, h = FIST.length * sc;
        int y = Layout.VIRTUAL_H / 2 + 20;
        int travel = (int) ((w + 18) * p);
        int x = fromLeft ? -w + travel + 4 : Layout.VIRTUAL_W - travel - 4;
        for (int r = 0; r < FIST.length; r++) for (int col = 0; col < FIST[r].length(); col++) {
            char ch = FIST[r].charAt(fromLeft ? col : FIST[r].length() - 1 - col);
            if (ch == ' ') continue;
            c.fill(x + col * sc, y + r * sc, sc, sc, ch == '#' ? Theme.HI : ch == 'o' ? Theme.C3 : Theme.C1);
        }
    }

    private static void reboot(Canvas c, HackDirector d) {
        c.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, Theme.BG);
        int cx = Layout.VIRTUAL_W / 2;
        c.textCentered("REBOOTING", cx, 150, Theme.HI);
        int bw = 160;
        c.fill(cx - bw / 2, 170, bw, 6, Theme.C0);
        c.fill(cx - bw / 2, 170, (int) (bw * d.bootProgress()), 6, Theme.C3);
    }
}
