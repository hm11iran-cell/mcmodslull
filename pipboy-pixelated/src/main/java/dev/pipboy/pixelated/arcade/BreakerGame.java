package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

/** BLOCK BREAKER: bounce the ball off the paddle and clear every block. Three lives. */
public final class BreakerGame extends ArcadeGame {
    private static final int BC = 12, BR = 5, BW = 24, BH = 10, TOP = 20;
    private static final int PW = 44, PH = 6, PY = H - 14;

    private final boolean[] bricks = new boolean[BC * BR];
    private int remaining, level;
    private float px, bxp, byp, vx, vy;
    private boolean stuck;

    public BreakerGame() {
        super("block_breakers", "BLOCK BREAKERS", "Bounce the ball off your paddle and smash every block on the board. Three lives per run.", 1, Icon.ITEMS,
                "LEFT/RIGHT or A/D move the paddle.", "SPACE or UP launches the ball.", "Hit blocks to score. Clear the board for the next level.", "Miss the ball and you lose a life.");
        reset();
    }

    @Override public void reset() { score = 0; over = false; lives = 3; level = 1; fillBricks(); resetBall(); }

    private void fillBricks() { java.util.Arrays.fill(bricks, true); remaining = bricks.length; }
    private void resetBall() { px = (W - PW) / 2f; stuck = true; bxp = px + PW / 2f - 2; byp = PY - 5; vx = 0; vy = 0; }

    @Override public int stepMs() { return 16; }

    @Override public void onKey(int k) {
        if (stuck && (k == InputConstants.KEY_SPACE || isUp(k))) { stuck = false; vx = 1.6f; vy = -(2.4f + level * 0.3f); }
    }

    @Override public void step() {
        if (over) return;
        if (left) px -= 4.2f;
        if (right) px += 4.2f;
        px = Math.max(0, Math.min(W - PW, px));
        if (stuck) { bxp = px + PW / 2f - 2; byp = PY - 5; return; }
        bxp += vx; byp += vy;
        if (bxp < 0) { bxp = 0; vx = -vx; }
        if (bxp > W - 4) { bxp = W - 4; vx = -vx; }
        if (byp < 0) { byp = 0; vy = -vy; }
        // bricks (ball center against the grid)
        int cx = (int) (bxp + 2), cy = (int) (byp + 2) - TOP;
        if (cy >= 0 && cy < BR * BH) {
            int col = cx / BW, row = cy / BH;
            if (col >= 0 && col < BC && bricks[row * BC + col]) {
                bricks[row * BC + col] = false; remaining--; vy = -vy; score += 10 * (BR - row); sfxBlip = true;
                if (remaining == 0) { level++; fillBricks(); resetBall(); sfxBlip2 = true; return; }
            }
        }
        // paddle
        if (vy > 0 && byp + 4 >= PY && byp + 4 <= PY + PH + 2 && bxp + 4 >= px && bxp <= px + PW) {
            float hit = (bxp + 2 - (px + PW / 2f)) / (PW / 2f);       // -1..1
            float speed = (float) Math.hypot(vx, vy);
            vx = hit * 2.8f; vy = -Math.max(1.8f, (float) Math.sqrt(Math.max(1f, speed * speed - vx * vx)));
            byp = PY - 4; sfxBlip = true;
        }
        if (byp > H) {
            lives--;
            if (lives <= 0) { over = true; sfxOver = true; } else resetBall();
        }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        for (int r = 0; r < BR; r++) for (int col = 0; col < BC; col++) {
            if (!bricks[r * BC + col]) continue;
            c.fill(x + col * BW + 1, y + TOP + r * BH + 1, BW - 2, BH - 2, r % 2 == 0 ? Theme.C3 : Theme.C2);
        }
        c.fill(x + (int) px, y + PY, PW, PH, Theme.HI);
        c.fill(x + (int) bxp, y + (int) byp, 4, 4, Theme.AMBER_CAUTION);
        if (stuck && !over) c.text("SPACE TO LAUNCH", x + W / 2 - 45, y + H / 2, Theme.C2);
        c.text("LV " + level, x + 4, y + 4, Theme.C2);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        for (int r = 0; r < 3; r++) for (int col = 0; col < 8; col++) {
            int bw = w / 8;
            if (((col + r + (int) (ms / 1500)) % 5) != 0) c.fill(x + col * bw + 1, y + 4 + r * 8, bw - 2, 6, r % 2 == 0 ? Theme.C3 : Theme.C2);
        }
        int t = (int) (ms / 125) % 40;
        int tri = t < 20 ? t : 40 - t;
        int bx = x + 6 + tri * (w - 14) / 20;
        int by = y + h - 12 - ((t * 3) % 24 < 12 ? (t * 3) % 24 : 24 - (t * 3) % 24) * 2;
        c.fill(bx, by, 3, 3, Theme.AMBER_CAUTION);
        c.fill(x + Math.max(0, Math.min(w - 20, bx - x - 10)), y + h - 6, 20, 4, Theme.HI);
    }
}
