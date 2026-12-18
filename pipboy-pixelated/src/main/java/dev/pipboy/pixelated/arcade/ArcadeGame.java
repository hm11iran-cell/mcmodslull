package dev.pipboy.pixelated.arcade;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;

/** Base class for the built-in arcade games. Fixed-step simulation, no per-frame allocation, original rules and art. */
public abstract class ArcadeGame {
    public static final int W = 288, H = 216;

    public final String id, name, description;
    public final String[] howTo;
    public final int difficulty;   // 1 easy .. 3 hard
    public final Icon icon;

    // set by the host from key events
    public boolean left, right, up, down;

    protected int score;
    protected boolean over;
    protected int lives;
    /** Sound requests collected during step(); the host plays and clears them. */
    public boolean sfxBlip, sfxBlip2, sfxOver;

    protected ArcadeGame(String id, String name, String description, int difficulty, Icon icon, String... howTo) {
        this.id = id; this.name = name; this.description = description; this.difficulty = difficulty; this.icon = icon; this.howTo = howTo;
    }

    public int score() { return score; }
    public boolean isOver() { return over; }
    public int lives() { return lives; }

    /** Start (or restart) a round. */
    public abstract void reset();
    /** Milliseconds per simulation step. */
    public abstract int stepMs();
    public abstract void step();
    /** A key was pressed (arrows/WASD are also reported through the held flags). */
    public void onKey(int key) {}
    /** Draw the playfield with its top-left corner at (x, y), size W x H. */
    public abstract void render(Canvas c, int x, int y, long ms);
    /** Animated, low-frame-rate card preview. */
    public abstract void preview(Canvas c, int x, int y, int w, int h, long ms);

    protected static boolean isLeft(int k) { return k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A; }
    protected static boolean isRight(int k) { return k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D; }
    protected static boolean isUp(int k) { return k == InputConstants.KEY_UP || k == InputConstants.KEY_W; }
    protected static boolean isDown(int k) { return k == InputConstants.KEY_DOWN || k == InputConstants.KEY_S; }
}
