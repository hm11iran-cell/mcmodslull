package dev.pipboy.pixelated.perf;

/**
 * Decides when performance mode should switch on or off by itself. Hysteresis: on above highMs for onAfterMs, off below lowMs for
 * offAfterMs, never more often than minGapMs. Pure Java; time is passed in.
 */
public final class PerfGovernor {
    private final float highMs, lowMs;
    private final long onAfterMs, offAfterMs, minGapMs;
    private long overSince = -1, underSince = -1, lastSwitch = Long.MIN_VALUE / 2;
    private boolean on;

    public PerfGovernor(float highMs, float lowMs, long onAfterMs, long offAfterMs, long minGapMs) {
        this.highMs = highMs; this.lowMs = lowMs; this.onAfterMs = onAfterMs; this.offAfterMs = offAfterMs; this.minGapMs = minGapMs;
    }

    public boolean on() { return on; }
    public void reset() { overSince = underSince = -1; }

    /** @return true when the state changed this call. */
    public boolean update(float avgMs, long nowMs) {
        if (avgMs > highMs) { if (overSince < 0) overSince = nowMs; underSince = -1; }
        else if (avgMs < lowMs) { if (underSince < 0) underSince = nowMs; overSince = -1; }
        else { overSince = -1; underSince = -1; }
        if (nowMs - lastSwitch < minGapMs) return false;
        if (!on && overSince >= 0 && nowMs - overSince >= onAfterMs) { on = true; lastSwitch = nowMs; overSince = -1; return true; }
        if (on && underSince >= 0 && nowMs - underSince >= offAfterMs) { on = false; lastSwitch = nowMs; underSince = -1; return true; }
        return false;
    }
}
