package dev.pipboy.pixelated.crt;

/** Minecraft-free CRT quality logic: effective quality, deterministic hashing and the 2-second auto-fallback to LOW. */
public final class CrtGovernor {
    public static final int OFF = 0, LOW = 1, HIGH = 2;
    public static final double THRESHOLD_MS = 8.0;
    public static final long HOLD_MS = 2000L;

    private long overSince = -1;
    private boolean downgraded;

    /** Call once per frame with the smoothed device frame time. Returns true on the frame the fallback triggers. */
    public boolean update(int configured, double frameMs, long nowMs) {
        if (configured != HIGH) { overSince = -1; return false; }
        if (downgraded) return false;
        if (frameMs > THRESHOLD_MS) {
            if (overSince < 0) overSince = nowMs;
            if (nowMs - overSince >= HOLD_MS) { downgraded = true; return true; }
        } else overSince = -1;
        return false;
    }

    public int effective(int configured) { return configured == HIGH && downgraded ? LOW : configured; }
    public boolean isDowngraded() { return downgraded; }
    public void reset() { downgraded = false; overSince = -1; }

    public static int hash(int a, int b) {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA6B;
        h ^= h >>> 15; h *= 0x2C1B3C6D; h ^= h >>> 12; h *= 0x297A2D39; h ^= h >>> 15;
        return h;
    }
}
