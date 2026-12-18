package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Theme;

import java.util.Random;

/** CREEPER DASH: fixed-step side-scrolling runner with hazards and collectible power-ups. */
public final class CreeperDashGame extends ArcadeGame {
    private static final int MAX_OBSTACLES = 28, MAX_PICKUPS = 20, PLAYER_X = 42, FLOOR = H - 28;
    private final float[] ox = new float[MAX_OBSTACLES], oy = new float[MAX_OBSTACLES];
    private final byte[] ot = new byte[MAX_OBSTACLES];
    private final boolean[] oa = new boolean[MAX_OBSTACLES];
    private final float[] px = new float[MAX_PICKUPS], py = new float[MAX_PICKUPS];
    private final byte[] pt = new byte[MAX_PICKUPS];
    private final boolean[] pa = new boolean[MAX_PICKUPS];
    private final Random random = new Random();
    private float playerY, velocityY, speed, distance;
    private int spawn, pickupSpawn, tick, coins, magnetTicks, shieldTicks, slowTicks;
    private boolean grounded, ducking, featherReady, extraJumpUsed;

    public CreeperDashGame() {
        super("creeper_dash", "CREEPER DASH", "Run the cave, vault hazards, and grab supply drops before the tunnel closes.", 2, Icon.WARNING,
            "SPACE / UP: jump. A feather pickup grants one mid-air jump.",
            "DOWN: duck under hanging hazards. Avoid lava and rolling rocks.",
            "Coins add score. Shields protect one collision; crystals slow time.",
            "The cave changes biome as your distance increases.");
        reset();
    }

    @Override public void reset() {
        java.util.Arrays.fill(oa, false);
        java.util.Arrays.fill(pa, false);
        score = 0; over = false; lives = 1; playerY = FLOOR - 18; velocityY = 0;
        speed = 2.4f; distance = 0; spawn = 28; pickupSpawn = 70; tick = 0; coins = 0;
        magnetTicks = shieldTicks = slowTicks = 0; grounded = true; ducking = false;
        featherReady = false; extraJumpUsed = false;
        random.setSeed(System.nanoTime() ^ (System.currentTimeMillis() / 86_400_000L));
    }

    @Override public int stepMs() { return 16; }

    @Override public void onKey(int key) {
        if (key == InputConstants.KEY_SPACE || isUp(key)) {
            if (grounded) { velocityY = -7.2f; grounded = false; extraJumpUsed = false; sfxBlip = true; }
            else if (featherReady && !extraJumpUsed) { velocityY = -6.2f; extraJumpUsed = true; sfxBlip2 = true; }
        }
        if (isDown(key)) ducking = true;
    }

    @Override public void step() {
        if (over) return;
        tick++;
        ducking = down;
        float factor = slowTicks > 0 ? 0.62f : 1f;
        if (slowTicks > 0) slowTicks--;
        if (magnetTicks > 0) magnetTicks--;
        if (shieldTicks > 0) shieldTicks--;
        speed = Math.min(7.5f, 2.4f + distance / 2100f);
        float v = speed * factor;
        distance += v;
        score = (int) (distance / 5f) + coins * 25;

        velocityY += 0.42f;
        playerY += velocityY;
        float h = ducking ? 10f : 18f;
        if (playerY + h >= FLOOR) { playerY = FLOOR - h; velocityY = 0; grounded = true; }

        if (--spawn <= 0) {
            spawn = Math.max(26, 70 - (int) (distance / 900f) * 5) + random.nextInt(18);
            int slot = freeObstacle();
            if (slot >= 0) {
                oa[slot] = true; ox[slot] = W + 6;
                int type = random.nextInt(5);
                ot[slot] = (byte) type;
                oy[slot] = type == 1 ? FLOOR - 34 : FLOOR - (type == 2 ? 8 : 16);
            }
        }
        if (--pickupSpawn <= 0) {
            pickupSpawn = 90 + random.nextInt(95);
            int slot = freePickup();
            if (slot >= 0) {
                pa[slot] = true; px[slot] = W + 6; py[slot] = FLOOR - 18 - random.nextInt(48);
                pt[slot] = (byte) random.nextInt(5);
            }
        }

        for (int i = 0; i < MAX_OBSTACLES; i++) if (oa[i]) {
            ox[i] -= v;
            if (ox[i] < -32) { oa[i] = false; continue; }
            int ow = ot[i] == 1 ? 18 : 14, oh = ot[i] == 1 ? 12 : 16;
            boolean hit = PLAYER_X + 13 > ox[i] && PLAYER_X + 2 < ox[i] + ow && playerY + h > oy[i] && playerY < oy[i] + oh;
            if (hit) {
                if (shieldTicks > 0) { shieldTicks = 0; oa[i] = false; sfxBlip2 = true; }
                else { over = true; sfxOver = true; return; }
            }
        }
        for (int i = 0; i < MAX_PICKUPS; i++) if (pa[i]) {
            px[i] -= v;
            if (magnetTicks > 0 && px[i] < PLAYER_X + 115) py[i] += (playerY + 8 - py[i]) * 0.12f;
            if (px[i] < -10) { pa[i] = false; continue; }
            if (PLAYER_X + 16 > px[i] && PLAYER_X < px[i] + 8 && playerY + h > py[i] && playerY < py[i] + 8) {
                pa[i] = false;
                switch (pt[i]) {
                    case 0 -> { coins++; sfxBlip = true; }
                    case 1 -> { featherReady = true; extraJumpUsed = false; sfxBlip2 = true; }
                    case 2 -> { magnetTicks = 360; sfxBlip2 = true; }
                    case 3 -> { shieldTicks = 360; sfxBlip2 = true; }
                    default -> { slowTicks = 240; sfxBlip2 = true; }
                }
            }
        }
    }

    private int freeObstacle() { for (int i = 0; i < MAX_OBSTACLES; i++) if (!oa[i]) return i; return -1; }
    private int freePickup() { for (int i = 0; i < MAX_PICKUPS; i++) if (!pa[i]) return i; return -1; }

    @Override public void render(Canvas c, int x, int y, long ms) {
        int biome = (int) (distance / 1500f) % 4;
        int sky = biome == 1 ? Theme.C0 : biome == 2 ? Theme.WARN_DIM : biome == 3 ? 0xFF1A2B48 : Theme.BG;
        c.fill(x, y, W, H, sky);
        int scroll = (int) (distance * 0.3f) % 64;
        for (int layer = 0; layer < 3; layer++) {
            int yy = 26 + layer * 24;
            int shift = (scroll * (layer + 1)) / 3;
            for (int j = -1; j < 7; j++) {
                int xx = x + j * 64 - shift;
                c.fill(xx, y + yy, 34, 3, layer == 0 ? Theme.C0 : Theme.C1);
                c.fill(xx + 18, y + yy + 3, 10, 4, Theme.C0);
            }
        }
        c.fill(x, y + FLOOR, W, H - FLOOR, Theme.C1);
        c.hline(x, y + FLOOR, W, Theme.C3);
        for (int i = 0; i < W / 24 + 2; i++) {
            int gx = x + ((i * 24 - (int) distance % 24 + W) % (W + 24));
            c.fill(gx, y + FLOOR + 8, 11, 2, Theme.C0);
        }
        for (int i = 0; i < MAX_OBSTACLES; i++) if (oa[i]) {
            int xx = x + (int) ox[i], yy = y + (int) oy[i];
            if (ot[i] == 0) { c.fill(xx, yy, 14, 16, Theme.C3); c.fill(xx + 3, yy + 3, 3, 3, Theme.BG); c.fill(xx + 9, yy + 3, 3, 3, Theme.BG); }
            else if (ot[i] == 1) { c.fill(xx, yy, 18, 12, Theme.C2); c.fill(xx + 3, yy + 2, 12, 3, Theme.HI); }
            else if (ot[i] == 2) { c.fill(xx, yy, 14, 8, Theme.WARN); c.hline(xx + 2, yy + 2, 10, Theme.AMBER_CAUTION); }
            else if (ot[i] == 3) { c.fill(xx, yy, 14, 16, Theme.C2); c.fill(xx + 3, yy - 3, 8, 4, Theme.C3); }
            else { c.fill(xx, yy, 14, 16, Theme.C0); c.hline(xx + 2, yy + 4, 10, Theme.HI); }
        }
        for (int i = 0; i < MAX_PICKUPS; i++) if (pa[i]) {
            int col = pt[i] == 0 ? Theme.AMBER_CAUTION : pt[i] == 1 ? Theme.HI : pt[i] == 2 ? Theme.C3 : pt[i] == 3 ? Theme.WARN : Theme.C2;
            c.fill(x + (int) px[i], y + (int) py[i], 7, 7, col);
        }
        int ph = ducking ? 10 : 18;
        c.fill(x + PLAYER_X, y + (int) playerY, 14, ph, Theme.HI);
        c.fill(x + PLAYER_X + 3, y + (int) playerY + 3, 3, 3, Theme.BG);
        c.fill(x + PLAYER_X + 9, y + (int) playerY + 3, 3, 3, Theme.BG);
        if (shieldTicks > 0) c.outline(x + PLAYER_X - 3, y + (int) playerY - 3, 20, ph + 6, Theme.C3);
        c.text("DIST " + (int) distance + "M  COINS " + coins, x + 5, y + 5, Theme.C3);
        c.text(new String[]{"CAVE", "GLOW CAVE", "LAVA CAVE", "ICE CAVE"}[biome], x + W - 82, y + 5, Theme.C2);
        c.outline(x, y, W, H, Theme.C1);
    }

    @Override public void preview(Canvas c, int x, int y, int w, int h, long ms) {
        c.fill(x, y, w, h, Theme.BG);
        c.hline(x, y + h - 8, w, Theme.C2);
        int p = (int) (ms / 90) % Math.max(1, w - 24);
        c.fill(x + 8 + p, y + h - 21, 8, 13, Theme.HI);
        for (int i = 0; i < 4; i++) {
            int ox = x + w - ((int) (ms / 35) + i * 31) % (w + 10);
            c.fill(ox, y + h - 18, 8, 10, i % 2 == 0 ? Theme.WARN : Theme.C3);
        }
    }
}