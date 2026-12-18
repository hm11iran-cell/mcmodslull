package dev.pipboy.pixelated.arcade;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.util.Random;

/** CIRCUIT SNAKE: steer a data line around the board, eat nodes, do not hit the walls or yourself. */
public final class SnakeGame extends ArcadeGame {
    private static final int COLS = 24, ROWS = 18, CELL = 12, N = COLS * ROWS;

    private final int[] bx = new int[N], by = new int[N];
    private final boolean[] occ = new boolean[N];
    private int head, len, dx, dy, ndx, ndy, ax, ay, grow;
    private final Random rnd = new Random();

    public SnakeGame() {
        super("snake", "CIRCUIT SNAKE", "Steer a glowing data line around the board. Eat nodes to grow. Do not bite yourself.", 2, Icon.COMPASS,
                "ARROWS or WASD steer the line.", "Eat the blinking node to grow and score 10.", "Hitting a wall or yourself ends the run.", "The line speeds up as it grows.");
        reset();
    }

    @Override public void reset() {
        java.util.Arrays.fill(occ, false);
        len = 4; head = 0; dx = 1; dy = 0; ndx = 1; ndy = 0; grow = 0; score = 0; over = false; lives = 1;
        // body stored so that index (head - i) is the i-th segment behind the head
        for (int i = 0; i < len; i++) { int idx = ((head - i) % N + N) % N; bx[idx] = 8 - i; by[idx] = ROWS / 2; occ[by[idx] * COLS + bx[idx]] = true; }
        placeApple();
    }

    private void placeApple() {
        for (int tries = 0; tries < 400; tries++) {
            int x = rnd.nextInt(COLS), y = rnd.nextInt(ROWS);
            if (!occ[y * COLS + x]) { ax = x; ay = y; return; }
        }
        ax = 0; ay = 0;
    }

    @Override public int stepMs() { return Math.max(55, 125 - len * 2); }

    @Override public void onKey(int k) {
        if (isLeft(k) && dx == 0) { ndx = -1; ndy = 0; }
        else if (isRight(k) && dx == 0) { ndx = 1; ndy = 0; }
        else if (isUp(k) && dy == 0) { ndx = 0; ndy = -1; }
        else if (isDown(k) && dy == 0) { ndx = 0; ndy = 1; }
    }

    @Override public void step() {
        if (over) return;
        dx = ndx; dy = ndy;
        int nx = bx[head] + dx, ny = by[head] + dy;
        if (nx < 0 || ny < 0 || nx >= COLS || ny >= ROWS) { die(); return; }
        // tail leaves its cell this step unless growing
        int tail = ((head - (len - 1)) % N + N) % N;
        boolean willGrow = grow > 0 || (nx == ax && ny == ay);
        if (!willGrow) occ[by[tail] * COLS + bx[tail]] = false;
        if (occ[ny * COLS + nx]) { die(); return; }
        head = (head + 1) % N;
        bx[head] = nx; by[head] = ny; occ[ny * COLS + nx] = true;
        if (nx == ax && ny == ay) { score += 10; grow += 1; sfxBlip = true; placeApple(); }
        if (grow > 0) { len++; grow--; }
    }

    private void die() { over = true; sfxOver = true; }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        for (int gy = 0; gy < ROWS; gy++) for (int gx = 0; gx < COLS; gx++)
            if (((gx + gy) & 1) == 0) c.fill(x + gx * CELL, y + gy * CELL, CELL, CELL, Theme.C0);
        for (int i = 0; i < len; i++) {
            int idx = ((head - i) % N + N) % N;
            c.fill(x + bx[idx] * CELL + 1, y + by[idx] * CELL + 1, CELL - 2, CELL - 2, i == 0 ? Theme.HI : Theme.C3);
        }
        if (((ms / 250) & 1) == 0 || over) c.fill(x + ax * CELL + 2, y + ay * CELL + 2, CELL - 4, CELL - 4, Theme.AMBER_CAUTION);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        int cell = 6, cols = w / cell, rows = h / cell;
        int t = (int) (ms / 125);
        int perim = 2 * (cols - 4) + 2 * (rows - 4);
        for (int i = 0; i < 9; i++) {
            int p = ((t - i) % perim + perim) % perim;
            int px, py;
            if (p < cols - 4) { px = 2 + p; py = 2; }
            else if (p < cols - 4 + rows - 4) { px = cols - 3; py = 2 + (p - (cols - 4)); }
            else if (p < 2 * (cols - 4) + rows - 4) { px = cols - 3 - (p - (cols - 4 + rows - 4)); py = rows - 3; }
            else { px = 2; py = rows - 3 - (p - (2 * (cols - 4) + rows - 4)); }
            c.fill(x + px * cell, y + py * cell, cell - 1, cell - 1, i == 0 ? Theme.HI : Theme.C3);
        }
        if (((ms / 250) & 1) == 0) c.fill(x + (cols / 2) * cell, y + (rows / 2) * cell, cell - 1, cell - 1, Theme.AMBER_CAUTION);
    }
}
