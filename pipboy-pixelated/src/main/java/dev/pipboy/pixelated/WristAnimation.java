package dev.pipboy.pixelated;

/**
 * Client-only wrist-check animation state shared by the first-person overlay and third-person avatar pose.
 * The arm raises before the full-screen device UI opens, holds while the UI is open, then lowers after close.
 */
public final class WristAnimation {
    public enum Phase { IDLE, RAISING, OPEN, LOWERING }

    private static final long DEFAULT_DURATION_MS = 420L;
    private static volatile Phase phase = Phase.IDLE;
    private static long startedAt;
    private static long duration = DEFAULT_DURATION_MS;
    private static float from;
    private static float to;
    private static float finishedProgress;
    private static boolean openRequest;

    private WristAnimation() {}

    public static synchronized void beginRaise() {
        if (phase == Phase.OPEN || phase == Phase.RAISING) return;
        float current = progress();
        tween(current, 1.0f, Phase.RAISING);
        openRequest = false;
    }

    public static synchronized void markUiOpened() {
        phase = Phase.OPEN;
        from = 1.0f;
        to = 1.0f;
        finishedProgress = 1.0f;
        openRequest = false;
    }

    public static synchronized void beginLower() {
        if (phase == Phase.IDLE || phase == Phase.LOWERING) return;
        tween(progress(), 0.0f, Phase.LOWERING);
        openRequest = false;
    }

    private static void tween(float start, float end, Phase next) {
        from = clamp(start);
        to = clamp(end);
        finishedProgress = from;
        startedAt = System.currentTimeMillis();
        duration = DEFAULT_DURATION_MS;
        phase = next;
    }

    /** Called on the client tick. Returns the animation to a stable state at its endpoint. */
    public static synchronized void tick() {
        if (phase == Phase.RAISING) {
            if (System.currentTimeMillis() - startedAt >= duration) {
                finishedProgress = 1.0f;
                phase = Phase.OPEN;
                openRequest = true;
            }
        } else if (phase == Phase.LOWERING) {
            if (System.currentTimeMillis() - startedAt >= duration) {
                finishedProgress = 0.0f;
                phase = Phase.IDLE;
            }
        }
    }

    public static synchronized boolean consumeOpenRequest() {
        if (!openRequest) return false;
        openRequest = false;
        return true;
    }

    public static synchronized float progress() {
        if (phase == Phase.IDLE) return 0.0f;
        if (phase == Phase.OPEN) return 1.0f;
        float t = clamp((System.currentTimeMillis() - startedAt) / (float) Math.max(1L, duration));
        float eased = t * t * (3.0f - 2.0f * t);
        return clamp(from + (to - from) * eased);
    }

    public static Phase phase() { return phase; }
    public static boolean isTransitioning() { Phase p = phase; return p == Phase.RAISING || p == Phase.LOWERING; }
    public static boolean isRaised() { return phase == Phase.OPEN || phase == Phase.RAISING; }

    public static synchronized void reset() {
        phase = Phase.IDLE;
        from = to = finishedProgress = 0.0f;
        openRequest = false;
    }

    private static float clamp(float v) { return Math.max(0.0f, Math.min(1.0f, v)); }
}