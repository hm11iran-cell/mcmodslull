package dev.pipboy.pixelated.gfx;

/**
 * Update scheduler and CPU cost meter for the UI.
 * due() gates live-data sampling to a capped rate (default 4 Hz) and the dirty flag lets pages skip layout work.
 * Note: the full UI is drawn straight through the GUI pipeline in Stage 1; a GPU-cached screen texture is introduced
 * with the in-world device model (Stage 4), where the same texture must be shared by several consumers.
 */
public final class ScreenSurface {
    private boolean dirty = true;
    private long lastDueMs;
    private double avgMs;

    public void markDirty() { dirty = true; }
    public boolean consumeDirty() { boolean d = dirty; dirty = false; return d; }

    /** True at most hz times per second. */
    public boolean due(long nowMs, int hz) {
        if (nowMs - lastDueMs >= 1000L / Math.max(1, hz)) { lastDueMs = nowMs; return true; }
        return false;
    }

    /** Exponential moving average of the UI's CPU time per frame, in milliseconds. */
    public void recordFrameNanos(long nanos) { avgMs = avgMs * 0.95 + (nanos / 1_000_000.0) * 0.05; }
    public double avgFrameMs() { return avgMs; }
}
