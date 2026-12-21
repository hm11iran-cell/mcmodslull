package dev.pipboy.pixelated.peek;

/** Pure peek animation and latch logic: ~200 ms eased each way, cancels cleanly mid-animation, optional sticky toggle. */
public final class PeekState {
    public static final float DURATION_MS = 200f;
    private float progress;
    private boolean latched, lastDown;

    /** @param down whether the key is held this frame; @param sticky toggle mode (a press flips the latch) */
    public void update(boolean down, boolean sticky, long dtMs) {
        boolean want;
        if (sticky) { if (down && !lastDown) latched = !latched; want = latched; }
        else { latched = false; want = down; }
        lastDown = down;
        float step = Math.max(0f, Math.min(1f, Math.min(dtMs, 50L) / DURATION_MS));
        progress = want ? Math.min(1f, progress + step) : Math.max(0f, progress - step);
    }

    public float progress() { return progress; }
    public float eased() { return progress * progress * (3f - 2f * progress); }
    public boolean visible() { return progress > 0.001f; }
    public boolean latched() { return latched; }
    public void reset() { progress = 0f; latched = false; lastDown = false; }
}
