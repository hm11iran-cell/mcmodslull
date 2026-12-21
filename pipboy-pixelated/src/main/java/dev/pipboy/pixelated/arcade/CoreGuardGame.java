package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.util.Random;

/** CORE GUARD: a turret in the middle of the screen rotates and shoots incoming objects from every side. Protect the core. Original rules and art. */
public final class CoreGuardGame extends ArcadeGame {
    private static final int MAXB = 12, MAXE = 40, CX = W / 2, CY = H / 2, CORE_R = 12;
    private final float[] bx = new float[MAXB], by = new float[MAXB], bvx = new float[MAXB], bvy = new float[MAXB];
    private final boolean[] bOn = new boolean[MAXB];
    private final float[] ex = new float[MAXE], ey = new float[MAXE], evx = new float[MAXE], evy = new float[MAXE];
    private final int[] ehp = new int[MAXE], etype = new int[MAXE];
    private final boolean[] eOn = new boolean[MAXE];
    private float angle;          // degrees, 0 = up, clockwise
    private int cool, spawnIn, kills, flash, shake;
    private final Random rnd = new Random();

    public CoreGuardGame() {
        super("core_guard", "CORE GUARD", "Your turret sits at the heart of the core. Spin it and shoot everything that comes flying in.", 2, Icon.LED,
                "LEFT/RIGHT or A/D rotate the turret.", "SPACE fires. You can have 12 shots in the air at once.",
                "Objects fly in from every side. Big ones take three hits.", "The core has 5 hit points. Survive as long as you can.");
        reset();
    }

    @Override public void reset() {
        java.util.Arrays.fill(bOn, false); java.util.Arrays.fill(eOn, false);
        angle = 0; cool = 0; spawnIn = 20; kills = 0; score = 0; lives = 5; over = false; flash = 0; shake = 0;
    }

    @Override public int stepMs() { return 24; }

    @Override public void onKey(int k) {
        if (over || k != InputConstants.KEY_SPACE || cool > 0) return;
        for (int i = 0; i < MAXB; i++) if (!bOn[i]) {
            double a = Math.toRadians(angle);
            bOn[i] = true; bx[i] = CX + (float) Math.sin(a) * 14; by[i] = CY - (float) Math.cos(a) * 14;
            bvx[i] = (float) Math.sin(a) * 6.5f; bvy[i] = (float) -Math.cos(a) * 6.5f;
            cool = 5; flash = 3; sfxBlip = true; return;
        }
    }

    private void spawn() {
        for (int i = 0; i < MAXE; i++) if (!eOn[i]) {
            double a = rnd.nextDouble() * Math.PI * 2;                     // spawn on a ring just outside the screen
            float sx = CX + (float) Math.cos(a) * (W / 2f + 14), sy = CY + (float) Math.sin(a) * (H / 2f + 14);
            boolean big = rnd.nextInt(5) == 0 && kills > 6;
            boolean fast = !big && rnd.nextInt(4) == 0;
            float speed = (big ? 0.5f : fast ? 1.6f : 0.9f) + Math.min(1.2f, kills * 0.012f);
            float dx = CX - sx, dy = CY - sy, len = (float) Math.sqrt(dx * dx + dy * dy);
            eOn[i] = true; ex[i] = sx; ey[i] = sy; evx[i] = dx / len * speed; evy[i] = dy / len * speed;
            ehp[i] = big ? 3 : 1; etype[i] = big ? 2 : fast ? 1 : 0; return;
        }
    }

    @Override public void step() {
        if (over) return;
        if (left) angle -= 4.2f;
        if (right) angle += 4.2f;
        angle = ((angle % 360) + 360) % 360;
        if (cool > 0) cool--;
        if (flash > 0) flash--;
        if (shake > 0) shake--;
        if (--spawnIn <= 0) { spawn(); spawnIn = Math.max(8, 40 - kills / 2) + rnd.nextInt(12); }
        for (int i = 0; i < MAXB; i++) if (bOn[i]) {
            bx[i] += bvx[i]; by[i] += bvy[i];
            if (bx[i] < -4 || by[i] < -4 || bx[i] > W + 4 || by[i] > H + 4) bOn[i] = false;
        }
        for (int e = 0; e < MAXE; e++) if (eOn[e]) {
            ex[e] += evx[e]; ey[e] += evy[e];
            float rr = etype[e] == 2 ? 8 : 5;
            float dxc = ex[e] - CX, dyc = ey[e] - CY;
            if (dxc * dxc + dyc * dyc < (CORE_R + rr - 2) * (CORE_R + rr - 2)) {
                eOn[e] = false; lives--; shake = 8; sfxBlip2 = false;
                if (lives <= 0) { over = true; sfxOver = true; }
                continue;
            }
            for (int i = 0; i < MAXB; i++) if (bOn[i]) {
                float dx = bx[i] - ex[e], dy = by[i] - ey[e];
                if (dx * dx + dy * dy < (rr + 1.5f) * (rr + 1.5f)) {
                    bOn[i] = false; ehp[e]--;
                    if (ehp[e] <= 0) { eOn[e] = false; kills++; score += etype[e] == 2 ? 30 : etype[e] == 1 ? 15 : 10; sfxBlip2 = kills % 10 == 0; }
                    sfxBlip = true; break;
                }
            }
        }
    }

    private void line(Canvas c, int x, int y, double a, int from, int to, int w, int col) {
        for (int d = from; d <= to; d++) c.fill(x + CX + (int) Math.round(Math.sin(a) * d) - w / 2, y + CY - (int) Math.round(Math.cos(a) * d) - w / 2, w, w, col);
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        int ox = shake > 0 ? (shake % 2 == 0 ? 2 : -2) : 0;
        c.fill(x, y, W, H, Theme.BG);
        for (int r = 40; r < 110; r += 35) for (int d = 0; d < 360; d += 6) c.px(x + CX + (int) (Math.cos(Math.toRadians(d)) * r), y + CY + (int) (Math.sin(Math.toRadians(d)) * r), Theme.C0);
        x += ox;
        for (int dy = -CORE_R; dy <= CORE_R; dy++) for (int dx = -CORE_R; dx <= CORE_R; dx++) {
            int d2 = dx * dx + dy * dy;
            if (d2 <= CORE_R * CORE_R && d2 >= (CORE_R - 2) * (CORE_R - 2)) c.fill(x + CX + dx, y + CY + dy, 1, 1, lives <= 1 && (ms / 150) % 2 == 0 ? Theme.WARN : Theme.C3);
        }
        double a = Math.toRadians(angle);
        for (int d = 22; d < 70; d += 8) c.fill(x + CX + (int) Math.round(Math.sin(a) * d), y + CY - (int) Math.round(Math.cos(a) * d), 1, 1, Theme.C1);   // aim dots
        line(c, x, y, a, 4, 16, 4, flash > 0 ? Theme.HI : Theme.C3);                                                                                          // barrel
        c.fill(x + CX - 5, y + CY - 5, 10, 10, Theme.C2); c.fill(x + CX - 3, y + CY - 3, 6, 6, Theme.HI);                                                   // base
        for (int i = 0; i < MAXB; i++) if (bOn[i]) c.fill(x + (int) bx[i] - 1, y + (int) by[i] - 1, 3, 3, Theme.HI);
        for (int e = 0; e < MAXE; e++) if (eOn[e]) {
            int px = x + (int) ex[e], py = y + (int) ey[e], col = etype[e] == 2 ? Theme.AMBER_CAUTION : etype[e] == 1 ? Theme.HI : Theme.C3;
            int r = etype[e] == 2 ? 8 : 5;
            for (int d = -r; d <= r; d++) { int w = r - Math.abs(d); c.fill(px - w, py + d, 2 * w + 1, 1, col); }       // diamond
            if (etype[e] == 2 && ehp[e] < 3) c.fill(px - 2, py - 1, 5, 2, Theme.BG);
        }
        c.text("SCORE " + score, x + 6, y + 4, Theme.C3);
        c.text("CORE", x + W - 70, y + 4, Theme.C2);
        for (int i = 0; i < lives; i++) c.fill(x + W - 40 + i * 7, y + 5, 5, 7, i < lives ? Theme.HI : Theme.C0);
        c.outline(x - ox, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        int cx = x + w / 2, cy = y + h / 2; double a = ms / 500.0;
        for (int i = 0; i < 4; i++) { double ea = a * 0.3 + i * 1.57, r = 28 - (ms / 40 + i * 9) % 22; c.fill(cx + (int) (Math.cos(ea) * r) - 2, cy + (int) (Math.sin(ea) * r) - 2, 5, 5, Theme.C3); }
        for (int d = 5; d < 16; d++) c.fill(cx + (int) (Math.sin(a) * d) - 1, cy - (int) (Math.cos(a) * d) - 1, 3, 3, Theme.HI);
        c.fill(cx - 4, cy - 4, 8, 8, Theme.C2);
    }
}
