package dev.pipboy.pixelated.arcade;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.util.Random;

/** DEBRIS DODGE: slide across twelve lanes and avoid the falling debris. One hit ends the run. */
public final class DodgeGame extends ArcadeGame {
    private static final int LANES = 12, LW = W / LANES, MAX = 28, PSIZE = 14;

    private final int[] lane = new int[MAX];
    private final float[] fy = new float[MAX];
    private final float[] fv = new float[MAX];
    private final boolean[] alive = new boolean[MAX];
    private int player, spawnTimer, ticks;
    private final Random rnd = new Random();

    public DodgeGame() {
        super("dodge", "DEBRIS DODGE", "Debris is falling across twelve lanes. Slide left and right and stay alive as long as you can.", 3, Icon.WARNING,
                "LEFT/RIGHT or A/D change lane, one lane per press.", "Every piece of debris you dodge scores 1 point.", "Debris falls faster the longer you survive.", "One hit ends the run.");
        reset();
    }

    @Override public void reset() { java.util.Arrays.fill(alive, false); player = LANES / 2; spawnTimer = 0; ticks = 0; score = 0; over = false; lives = 1; }

    @Override public int stepMs() { return 33; }

    @Override public void onKey(int k) {
        if (over) return;
        if (isLeft(k)) player = Math.max(0, player - 1);
        else if (isRight(k)) player = Math.min(LANES - 1, player + 1);
    }

    @Override public void step() {
        if (over) return;
        ticks++;
        float speed = 2.2f + Math.min(5f, ticks / 450f);
        if (--spawnTimer <= 0) {
            spawnTimer = Math.max(5, 16 - ticks / 300);
            for (int i = 0; i < MAX; i++) if (!alive[i]) { alive[i] = true; lane[i] = rnd.nextInt(LANES); fy[i] = -LW; fv[i] = speed + rnd.nextFloat() * 1.2f; break; }
        }
        int py = H - PSIZE - 4;
        for (int i = 0; i < MAX; i++) {
            if (!alive[i]) continue;
            fy[i] += fv[i];
            if (lane[i] == player && fy[i] + LW - 4 >= py && fy[i] <= py + PSIZE) { over = true; sfxOver = true; return; }
            if (fy[i] > H) { alive[i] = false; score++; if (score % 10 == 0) sfxBlip2 = true; else sfxBlip = true; }
        }
    }

    @Override public void render(Canvas c, int x, int y, long ms) {
        c.fill(x, y, W, H, Theme.BG);
        for (int l = 1; l < LANES; l++) c.vline(x + l * LW, y, H, Theme.C0);
        for (int i = 0; i < MAX; i++) if (alive[i]) c.fill(x + lane[i] * LW + 3, y + (int) fy[i], LW - 6, LW - 6, Theme.C2);
        c.fill(x + player * LW + (LW - PSIZE) / 2, y + H - PSIZE - 4, PSIZE, PSIZE, Theme.HI);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        int lw = w / 8, t = (int) (ms / 125);
        for (int i = 0; i < 6; i++) {
            int ln = (i * 5 + 3) % 8, ph = i * 17;
            int fy = (t * 5 + ph * 3) % (h + 10) - 6;
            c.fill(x + ln * lw + 2, y + fy, lw - 4, lw - 4, Theme.C2);
        }
        int pl = (int) ((Math.sin(t / 4.0) + 1) * 3.5);
        c.fill(x + pl * lw + 2, y + h - 10, lw - 4, 8, Theme.HI);
    }
}
