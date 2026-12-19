package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

/** ORIGINAL SIGNAL RUNNER: an original rhythm-platform runner built around readable jump timing. */
public final class GeometryRunnerGame extends ArcadeGame {
    private static final int FLOOR = 176, PLAYER_X = 42, PLAYER = 10, MAX = 18;
    private final int[] ox = new int[MAX], ow = new int[MAX], oh = new int[MAX], kind = new int[MAX];
    private final boolean[] alive = new boolean[MAX];
    private double py, vy, speed;
    private int spawn, ticks, checkpoint, level;
    private boolean grounded, practice;

    public GeometryRunnerGame() {
        super("geometry_runner", "GEOMETRY RUNNER", "A rhythm platform run: read the course, jump cleanly and reach the signal gate.", 2, Icon.PLAY,
                "SPACE or UP jumps. The runner moves automatically.", "Clear spikes, blocks and low overhead gates.", "Reach a checkpoint every 500 distance units.", "Press P after a crash to resume from your latest checkpoint in practice mode.");
        reset();
    }

    @Override public void reset() {
        java.util.Arrays.fill(alive, false);
        py = FLOOR - PLAYER; vy = 0; speed = 3.0; spawn = 28; ticks = 0; checkpoint = 0; level = 1;
        score = 0; lives = 1; over = false; grounded = true; practice = false;
    }

    @Override public int stepMs() { return 16; }

    @Override public void onKey(int key) {
        if ((key == InputConstants.KEY_SPACE || key == InputConstants.KEY_UP || key == InputConstants.KEY_W) && grounded && !over) {
            vy = -7.2; grounded = false; sfxBlip = true;
        }
        if (key == InputConstants.KEY_R && over) { practice = false; reset(); }
        if (key == InputConstants.KEY_P && over) { practice = true; restartCheckpoint(); }
    }

    private void restartCheckpoint() {
        java.util.Arrays.fill(alive, false);
        py = FLOOR - PLAYER; vy = 0; grounded = true; spawn = 24; over = false; score = checkpoint;
        ticks = checkpoint * 4; speed = Math.min(5.2, 3.0 + checkpoint / 700.0);
    }

    @Override public void step() {
        if (over) return;
        ticks++;
        speed = Math.min(5.2, 3.0 + ticks / 1800.0);
        score = ticks / 4;
        level = 1 + score / 500;
        if (score > 0 && score % 500 == 0) { checkpoint = score; sfxBlip2 = true; }
        vy += 0.34;
        py += vy;
        if (py >= FLOOR - PLAYER) { py = FLOOR - PLAYER; vy = 0; grounded = true; }
        if (--spawn <= 0) {
            int slot = -1;
            for (int i = 0; i < MAX; i++) if (!alive[i]) { slot = i; break; }
            if (slot >= 0) {
                alive[slot] = true; ox[slot] = ArcadeGame.W + 8;
                kind[slot] = (ticks / 280 + slot) % 3;
                ow[slot] = kind[slot] == 0 ? 13 : kind[slot] == 1 ? 14 : 18;
                oh[slot] = kind[slot] == 0 ? 13 : kind[slot] == 1 ? 20 : 8;
            }
            spawn = Math.max(34, 76 - level * 2);
        }
        for (int i = 0; i < MAX; i++) {
            if (!alive[i]) continue;
            ox[i] -= (int) Math.ceil(speed);
            int oy = FLOOR - oh[i];
            boolean hitX = PLAYER_X + PLAYER - 2 > ox[i] && PLAYER_X + 2 < ox[i] + ow[i];
            boolean hitY = (int) py + PLAYER - 1 > oy && (int) py + 1 < FLOOR;
            if (hitX && hitY) { over = true; sfxOver = true; return; }
            if (ox[i] + ow[i] < 0) alive[i] = false;
        }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        for (int i = 0; i < 12; i++) c.fill(x + (i * 31 - ticks * 2 % 31), y + 22 + (i % 3) * 17, 2, 2, Theme.C0);
        c.hline(x, y + FLOOR, W, Theme.C2);
        c.hline(x, y + FLOOR + 2, W, Theme.C0);
        for (int i = 0; i < MAX; i++) if (alive[i]) {
            int oy = FLOOR - oh[i];
            if (kind[i] == 0) {
                c.fill(x + ox[i], y + oy + 5, ow[i], oh[i] - 5, Theme.WARN);
                c.fill(x + ox[i] + 6, y + oy, 2, 5, Theme.WARN);
            } else if (kind[i] == 1) {
                c.fill(x + ox[i], y + oy, ow[i], oh[i], Theme.AMBER_CAUTION);
                c.outline(x + ox[i], y + oy, ow[i], oh[i], Theme.HI);
            } else {
                c.fill(x + ox[i], y + oy, ow[i], oh[i], Theme.C2);
                c.fill(x + ox[i] + 3, y + oy + 3, ow[i] - 6, 2, Theme.BG);
            }
        }
        int playerY = y + (int) py;
        c.fill(x + PLAYER_X, playerY, PLAYER, PLAYER, Theme.HI);
        c.fill(x + PLAYER_X + 2, playerY + 2, 2, 2, Theme.BG);
        c.fill(x + PLAYER_X + 6, playerY + 2, 2, 2, Theme.BG);
        c.text("DIST " + score + "  LV " + level + "  CHECK " + checkpoint, x + 8, y + 8, Theme.C3);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        int ground = y + h - 7;
        c.hline(x, ground, w, Theme.C2);
        int phase = (int) (ms / 45);
        int px = x + 15, py = ground - 8 - (int) (Math.abs(Math.sin(phase / 5.0)) * 10);
        c.fill(px, py, 8, 8, Theme.HI);
        for (int i = 0; i < 4; i++) {
            int ox = x + w - ((phase * 2 + i * 31) % (w + 12));
            c.fill(ox, ground - 8, 6, 8, Theme.WARN);
        }
    }
}