package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.util.Random;

/**
 * LOCKPICK: a pin-tumbler lock. Pins must be set in a hidden order. Feel the binding pin shake when it is near its sweet spot,
 * hold UP to push the selected pin, press SPACE to turn the cylinder. Original rules and art.
 */
public final class LockpickGame extends ArcadeGame {
    private static final int MAXP = 7, TOP = 1000;
    private final int[] h = new int[MAXP], tgt = new int[MAXP], order = new int[MAXP];
    private final boolean[] set = new boolean[MAXP];
    private int n, sel, next, level, zone, timeMs, slipMs, bonusMs;
    private String msg = "";
    private final Random rnd = new Random();

    public LockpickGame() {
        super("lockpick", "LOCKPICK", "Pick the lock. Find the pin that binds, push it to its sweet spot, then turn the cylinder.", 2, Icon.LOCK,
                "LEFT/RIGHT choose a pin. Hold UP to push it up.",
                "Only one pin binds at a time. It shakes when you are close to its sweet spot.",
                "SPACE turns the cylinder. A correct pin sets; a wrong turn breaks your pick.",
                "Set every pin before the timer runs out. Three picks per run.");
        reset();
    }

    @Override public void reset() { level = 1; score = 0; lives = 3; over = false; newLock(); }

    private void newLock() {
        n = Math.min(MAXP, 3 + level); zone = Math.max(45, 120 - level * 12);
        for (int i = 0; i < n; i++) { h[i] = 0; set[i] = false; tgt[i] = 280 + rnd.nextInt(560); order[i] = i; }
        for (int i = n - 1; i > 0; i--) { int j = rnd.nextInt(i + 1); int t = order[i]; order[i] = order[j]; order[j] = t; }
        sel = 0; next = 0; timeMs = Math.max(25_000, 70_000 - level * 5_000); bonusMs = timeMs; slipMs = 0; msg = "LEVEL " + level;
    }

    @Override public int stepMs() { return 30; }

    private int binding() { return order[next]; }
    /** 0 far .. 1 on the spot, only meaningful for the binding pin. */
    private float closeness() { int d = Math.abs(h[binding()] - tgt[binding()]); return Math.max(0f, 1f - d / (float) (zone * 4)); }

    @Override public void onKey(int k) {
        if (over) return;
        if (isLeft(k)) { sel = (sel + n - 1) % n; }
        else if (isRight(k)) { sel = (sel + 1) % n; }
        else if (k == InputConstants.KEY_SPACE) turn();
    }

    private void turn() {
        int b = binding();
        if (sel == b && !set[b] && Math.abs(h[b] - tgt[b]) <= zone) {
            set[b] = true; h[b] = tgt[b]; next++; sfxBlip = true; msg = "CLICK";
            if (next >= n) {
                score += 100 * level + (int) (timeMs / 100); level++; sfxBlip2 = true; newLock();
            }
        } else {
            lives--; slipMs = 400; msg = "PICK SLIPPED";
            for (int i = 0; i < n; i++) if (!set[i]) h[i] = 0;
            if (lives <= 0) { over = true; sfxOver = true; msg = "PICK BROKEN"; }
        }
    }

    @Override public void step() {
        if (over) return;
        for (int i = 0; i < n; i++) {
            if (set[i]) continue;
            if (i == sel && up) h[i] = Math.min(TOP, h[i] + 22); else h[i] = Math.max(0, h[i] - 16);
        }
        if (slipMs > 0) slipMs -= 30;
        timeMs -= 30;
        if (timeMs <= 0) { lives--; if (lives <= 0) { over = true; sfxOver = true; msg = "TIME UP"; } else { timeMs = bonusMs; msg = "TOO SLOW"; } }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        int colW = Math.min(34, (W - 40) / n), left = x + (W - n * colW) / 2;
        int shear = y + 70, travel = 80;
        c.fill(left - 10, y + 52, n * colW + 20, 100, Theme.C0);            // cylinder
        c.fill(left - 10, shear, n * colW + 20, 2, Theme.C2);               // shear line
        float cl = closeness();
        for (int i = 0; i < n; i++) {
            int px = left + i * colW + colW / 2 - 6;
            int jitter = (i == binding() && i == sel && !set[i] && cl > 0.45f) ? (int) ((ms / 40 % 2 == 0 ? 1 : -1) * (cl * 2.5f)) : 0;
            int top = shear + 12 - (int) (h[i] / (float) TOP * travel);
            c.fill(px + jitter, top, 12, 34, set[i] ? Theme.HI : (i == sel ? Theme.C3 : Theme.C2));
            c.fill(px + 4 + jitter, top + 34, 4, 6, Theme.C1);                    // pin tip
            c.fill(px + 2, y + 40, 8, 10, Theme.C1);                              // housing for the spring
            if (i == sel) c.fill(px - 2, y + 160, 16, 3, Theme.HI);
        }
        c.text("LOCK " + level + "   PINS " + next + "/" + n, x + 8, y + 6, Theme.C3);
        c.text("PICKS", x + W - 70, y + 6, Theme.C2);
        for (int i = 0; i < lives; i++) c.fill(x + W - 34 + i * 9, y + 6, 6, 8, Theme.HI);
        int bw = W - 16; c.fill(x + 8, y + 22, bw, 5, Theme.C0); c.fill(x + 8, y + 22, (int) (bw * Math.max(0, timeMs) / (float) Math.max(1, bonusMs)), 5, timeMs < 8000 ? Theme.WARN : Theme.C3);
        c.textCentered(over ? msg + "  SCORE " + score : msg, x + W / 2, y + 180, slipMs > 0 || over ? Theme.WARN : Theme.C2);
        c.text("UP PUSH   SPACE TURN", x + 8, y + H - 12, Theme.C1);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        int cols = 5, cw = w / (cols + 1);
        c.fill(x + 4, y + h / 2 - 2, w - 8, 2, Theme.C2);
        for (int i = 0; i < cols; i++) {
            int phase = (int) ((ms / 60 + i * 9) % 40); int rise = phase < 20 ? phase : 40 - phase;
            c.fill(x + cw / 2 + i * cw + 2, y + h / 2 - 4 - rise / 2, 6, 16, i == (ms / 800) % cols ? Theme.HI : Theme.C3);
        }
    }
}
