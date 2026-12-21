package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.util.Random;

/** SKY SWARM: a formation of drones marches across the sky and drops bombs. Move the cannon, shoot them down, hide behind the barriers. Original rules and art. */
public final class SwarmGame extends ArcadeGame {
    private static final int COLS = 9, ROWS = 4, CW = 24, RH = 16, MAXB = 3, MAXS = 2;
    private static final int SH_N = 3, SH_W = 16, SH_H = 6, SH_CELL = 3;
    private static final String[][] SPR = {      // original 9x6 drone shapes, 2 animation frames each
        {"  #####  ", " ####### ", "## # # ##", "#########", " #  #  # ", "#  # #  #"}, {"  #####  ", " ####### ", "## # # ##", "#########", "  #   #  ", " #     # "},
        {"   ###   ", "  #####  ", " ## # ## ", "#########", "# #   # #", "  #   #  "}, {"   ###   ", "  #####  ", " ## # ## ", "#########", " ## # ## ", "#  # #  #"},
        {" # ### # ", "#########", "## ### ##", " ####### ", " #     # ", "##     ##"}, {" # ### # ", "#########", "## ### ##", " ####### ", "  #   #  ", " ##   ## "}};

    private final boolean[] alive = new boolean[COLS * ROWS];
    private final boolean[][] shield = new boolean[SH_N][SH_W * SH_H];
    private final int[] bulX = new int[MAXS], bulY = new int[MAXS], bmbX = new int[MAXB], bmbY = new int[MAXB];
    private final boolean[] bulOn = new boolean[MAXS], bmbOn = new boolean[MAXB];
    private int fx, fy, dir, px, wave, remaining, tick, cool, hit;
    private final Random rnd = new Random();

    public SwarmGame() {
        super("sky_swarm", "SKY SWARM", "A swarm of drones is marching down on your cannon. Shoot them, dodge their bombs and use the barriers.", 2, Icon.ARCADE,
                "LEFT/RIGHT or A/D move the cannon.", "SPACE fires. Only two shots can be in the air at once.",
                "Drones speed up as their numbers drop. Bombs chip the barriers.", "Do not let the swarm reach the ground. Three lives.");
        reset();
    }

    @Override public void reset() { score = 0; lives = 3; over = false; wave = 0; px = W / 2; newWave(); }

    private void newWave() {
        wave++; remaining = COLS * ROWS; java.util.Arrays.fill(alive, true);
        fx = 20; fy = 28 + Math.min(4, wave - 1) * 8; dir = 1; tick = 0; cool = 0;
        java.util.Arrays.fill(bulOn, false); java.util.Arrays.fill(bmbOn, false);
        for (boolean[] s : shield) java.util.Arrays.fill(s, true);
    }

    @Override public int stepMs() { return 24; }

    @Override public void onKey(int k) {
        if (over || k != InputConstants.KEY_SPACE) return;
        for (int i = 0; i < MAXS; i++) if (!bulOn[i]) { bulOn[i] = true; bulX[i] = px; bulY[i] = H - 24; sfxBlip = true; return; }
    }

    private int shieldX(int s) { return 30 + s * ((W - 60 - SH_W * SH_CELL) / (SH_N - 1)); }
    private int shieldY() { return H - 60; }

    private boolean hitShield(int x, int y) {
        for (int s = 0; s < SH_N; s++) {
            int cx = (x - shieldX(s)) / SH_CELL, cy = (y - shieldY()) / SH_CELL;
            if (x >= shieldX(s) && y >= shieldY() && cx < SH_W && cy < SH_H && shield[s][cy * SH_W + cx]) {
                shield[s][cy * SH_W + cx] = false;
                if (cx > 0) shield[s][cy * SH_W + cx - 1] &= rnd.nextInt(3) != 0;
                if (cx < SH_W - 1) shield[s][cy * SH_W + cx + 1] &= rnd.nextInt(3) != 0;
                return true;
            }
        }
        return false;
    }

    @Override public void step() {
        if (over) return;
        if (left) px = Math.max(10, px - 3);
        if (right) px = Math.min(W - 10, px + 3);
        if (hit > 0) hit--;
        // formation moves every few ticks, faster when fewer drones remain
        int period = Math.max(2, 2 + remaining * 22 / (COLS * ROWS));
        if (++tick >= period) {
            tick = 0;
            int minC = COLS, maxC = -1;
            for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) if (alive[r * COLS + c]) { minC = Math.min(minC, c); maxC = Math.max(maxC, c); }
            int lx = fx + minC * CW, rx = fx + maxC * CW + 9;
            if ((dir > 0 && rx + 4 >= W - 4) || (dir < 0 && lx - 4 <= 4)) { dir = -dir; fy += 8; } else fx += dir * 4;
            int bottom = -1;
            for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) if (alive[r * COLS + c]) bottom = Math.max(bottom, r);
            if (bottom >= 0 && fy + bottom * RH + 6 >= H - 28) { lives = 0; over = true; sfxOver = true; return; }
        }
        // bombs: a random living drone from a random column's lowest row
        if (remaining > 0 && rnd.nextInt(Math.max(10, 36 - wave * 2)) == 0) {
            int c = rnd.nextInt(COLS), r = ROWS - 1;
            while (r >= 0 && !alive[r * COLS + c]) r--;
            if (r >= 0) for (int i = 0; i < MAXB; i++) if (!bmbOn[i]) { bmbOn[i] = true; bmbX[i] = fx + c * CW + 4; bmbY[i] = fy + r * RH + 6; break; }
        }
        for (int i = 0; i < MAXS; i++) if (bulOn[i]) {
            bulY[i] -= 6;
            if (bulY[i] < 0 || hitShield(bulX[i], bulY[i])) { bulOn[i] = false; continue; }
            for (int r = 0; r < ROWS && bulOn[i]; r++) for (int c = 0; c < COLS; c++) {
                if (!alive[r * COLS + c]) continue;
                int dx = fx + c * CW, dy = fy + r * RH;
                if (bulX[i] >= dx && bulX[i] < dx + 9 && bulY[i] >= dy && bulY[i] < dy + 6) {
                    alive[r * COLS + c] = false; remaining--; bulOn[i] = false; score += (ROWS - r) * 10; sfxBlip2 = remaining == 0; sfxBlip = true; break;
                }
            }
        }
        for (int i = 0; i < MAXB; i++) if (bmbOn[i]) {
            bmbY[i] += 3;
            if (bmbY[i] >= H || hitShield(bmbX[i], bmbY[i] + 2)) { bmbOn[i] = false; continue; }
            if (bmbY[i] >= H - 22 && Math.abs(bmbX[i] - px) < 8) {
                bmbOn[i] = false; lives--; hit = 20;
                if (lives <= 0) { over = true; sfxOver = true; }
            }
        }
        if (remaining == 0) { score += 50 * wave; newWave(); }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        for (int i = 0; i < 24; i++) c.px(x + (i * 53 + 17) % W, y + (i * 29 + 5) % (H - 40), Theme.C0);
        boolean frame = (tick / 1 + (int) (ms / 300)) % 2 == 0;
        for (int r = 0; r < ROWS; r++) for (int c2 = 0; c2 < COLS; c2++) {
            if (!alive[r * COLS + c2]) continue;
            String[] sp = SPR[(r % 3) * 2 + (frame ? 0 : 1)];
            int bx = x + fx + c2 * CW, by = y + fy + r * RH;
            for (int sy = 0; sy < 6; sy++) for (int sx = 0; sx < 9; sx++) if (sp[sy].charAt(sx) == '#') c.fill(bx + sx, by + sy, 1, 1, r == 0 ? Theme.HI : Theme.C3);
        }
        for (int s = 0; s < SH_N; s++) for (int cy = 0; cy < SH_H; cy++) for (int cx = 0; cx < SH_W; cx++)
            if (shield[s][cy * SH_W + cx]) c.fill(x + shieldX(s) + cx * SH_CELL, y + shieldY() + cy * SH_CELL, SH_CELL, SH_CELL, Theme.C2);
        for (int i = 0; i < MAXS; i++) if (bulOn[i]) c.fill(x + bulX[i], y + bulY[i], 1, 5, Theme.HI);
        for (int i = 0; i < MAXB; i++) if (bmbOn[i]) { c.fill(x + bmbX[i], y + bmbY[i], 2, 4, Theme.AMBER_CAUTION); }
        int py = y + H - 22;
        boolean blink = hit > 0 && (hit / 3) % 2 == 0;
        if (!blink) { c.fill(x + px - 8, py + 6, 16, 6, Theme.C3); c.fill(x + px - 3, py + 2, 6, 5, Theme.HI); c.fill(x + px - 1, py - 2, 2, 5, Theme.HI); }
        c.text("WAVE " + wave, x + 6, y + 4, Theme.C3);
        c.text("LEFT " + remaining, x + W - 50, y + 4, Theme.C2);
        c.hline(x, y + H - 8, W, Theme.C1);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        int off = (int) (ms / 200 % 8) * 3 - 12; boolean f = ms / 400 % 2 == 0;
        for (int r = 0; r < 2; r++) for (int i = 0; i < 5; i++) {
            String[] sp = SPR[r * 2 + (f ? 0 : 1)];
            for (int sy = 0; sy < 6; sy++) for (int sx = 0; sx < 9; sx++) if (sp[sy].charAt(sx) == '#') c.fill(x + 10 + off + i * 16 + sx, y + 6 + r * 10 + sy, 1, 1, r == 0 ? Theme.HI : Theme.C3);
        }
        c.fill(x + w / 2 - 6, y + h - 8, 12, 4, Theme.C3);
        if ((ms / 120) % 8 < 4) c.fill(x + w / 2, y + h - 20 - (int) (ms / 120 % 4) * 5, 1, 4, Theme.HI);
    }
}
