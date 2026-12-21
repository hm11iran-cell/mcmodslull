package dev.pipboy.pixelated.fx;

import java.util.Random;

/**
 * Pure timeline for idle glitches, overload degradation and the reboot smack. No Minecraft classes.
 * NORMAL -> (after overloadMinutes) DEGRADED -> STREAMS -> COMPROMISED -> reboot: PRESS -> SMACK -> FLASH -> BOOT -> NORMAL.
 * Accessible mode (effects off or reduced motion) never flashes, shakes or glitches: it only shows a static banner.
 */
public final class HackDirector {
    public enum Phase { NORMAL, DEGRADED, STREAMS, COMPROMISED, PRESS, SMACK, FLASH, BOOT }
    public enum Event { GLITCH, STREAMS_START, COMPROMISED, REBOOT_PRESS, SMACK, REBOOT_DONE }

    public interface Listener { void on(Event e); }

    public static final long PRESS_MS = 220, SMACK_AT_MS = 520, FLASH_MS = 260, BOOT_MS = 700;
    public static final long STREAMS_AFTER_MS = 30_000, COMPROMISED_AFTER_MS = 60_000;

    private final Random rng;
    private final Listener listener;
    private Phase phase = Phase.NORMAL;
    private long openMs, phaseMs, nextGlitchAt, glitchUntil, glitchStart;
    private boolean fx = true, plainBanner;
    private int minGapS = 20, maxGapS = 60, overloadMin = 5;

    public HackDirector(long seed, Listener l) { rng = new Random(seed); listener = l; }

    /** @param effects glitch effects allowed; @param reduced reduced-motion accessibility. */
    public void configure(int minGapS, int maxGapS, int overloadMinutes, boolean effects, boolean reduced) {
        this.minGapS = Math.max(5, minGapS); this.maxGapS = Math.max(this.minGapS, maxGapS); this.overloadMin = Math.max(0, overloadMinutes);
        this.fx = effects && !reduced; this.plainBanner = !fx;
        if (nextGlitchAt == 0) nextGlitchAt = openMs + gap();
    }

    private long gap() { return (minGapS + rng.nextInt(maxGapS - minGapS + 1)) * 1000L; }

    public void tick(long dtMs) {
        dtMs = Math.max(0, Math.min(100, dtMs));
        openMs += dtMs; phaseMs += dtMs;
        switch (phase) {
            case NORMAL -> {
                if (fx && openMs >= nextGlitchAt) { glitchStart = openMs; glitchUntil = openMs + 200 + rng.nextInt(301); nextGlitchAt = openMs + gap(); emit(Event.GLITCH); }
                if (overloadMin > 0 && openMs >= overloadMin * 60_000L) { to(plainBanner ? Phase.COMPROMISED : Phase.DEGRADED); if (plainBanner) emit(Event.COMPROMISED); }
            }
            case DEGRADED -> {
                // more frequent glitches while degraded
                if (openMs >= nextGlitchAt) { glitchStart = openMs; glitchUntil = openMs + 200 + rng.nextInt(301); nextGlitchAt = openMs + 3000 + rng.nextInt(4000); emit(Event.GLITCH); }
                if (phaseMs >= STREAMS_AFTER_MS) { to(Phase.STREAMS); emit(Event.STREAMS_START); }
            }
            case STREAMS -> { if (phaseMs >= COMPROMISED_AFTER_MS - STREAMS_AFTER_MS) { to(Phase.COMPROMISED); emit(Event.COMPROMISED); } }
            case PRESS -> { if (phaseMs >= SMACK_AT_MS) { to(Phase.SMACK); emit(Event.SMACK); } }
            case SMACK -> { if (phaseMs >= 1) to(Phase.FLASH); }
            case FLASH -> { if (phaseMs >= FLASH_MS) to(Phase.BOOT); }
            case BOOT -> { if (phaseMs >= BOOT_MS) { reset(); emit(Event.REBOOT_DONE); } }
            default -> { }
        }
    }

    /** The [REBOOT] button. Ignored unless compromised. In accessible mode it skips the smack and flash. */
    public boolean pressReboot() {
        if (phase != Phase.COMPROMISED) return false;
        emit(Event.REBOOT_PRESS);
        if (plainBanner) { to(Phase.BOOT); emit(Event.SMACK); } else to(Phase.PRESS);
        return true;
    }

    /** Timer reset: used when the UI is closed or after a reboot. */
    public void reset() { phase = Phase.NORMAL; phaseMs = 0; openMs = 0; nextGlitchAt = 0; glitchUntil = 0; configureNext(); }
    private void configureNext() { nextGlitchAt = gap(); }

    private void to(Phase p) { phase = p; phaseMs = 0; }
    private void emit(Event e) { if (listener != null) listener.on(e); }

    public Phase phase() { return phase; }
    public boolean compromised() { return phase == Phase.COMPROMISED || phase == Phase.PRESS; }
    /** Tabs and pages are locked in these phases; closing the UI always works. */
    public boolean inputLocked() { return compromised() || phase == Phase.SMACK || phase == Phase.FLASH || phase == Phase.BOOT; }
    public boolean plain() { return plainBanner; }
    /** 0..1 intensity of the current idle glitch (a quick up/down ramp), 0 when none. */
    public float glitch() {
        if (!fx) return 0f;
        float base = phase == Phase.DEGRADED ? 0.25f : phase == Phase.STREAMS ? 0.45f : 0f;
        if (openMs < glitchUntil) { float p = (openMs - glitchStart) / (float) Math.max(1, glitchUntil - glitchStart); return Math.max(base, 1f - Math.abs(2f * p - 1f)); }
        return base;
    }
    /** 0..1 how strongly the scrolling code streams cover the screen. */
    public float streams() {
        if (!fx) return 0f;
        return switch (phase) { case STREAMS -> Math.min(1f, 0.3f + phaseMs / 20_000f); case COMPROMISED, PRESS -> 1f; default -> 0f; };
    }
    /** 0..1 progress of the fist travelling towards the device during PRESS. */
    public float smackProgress() {
        if (phase == Phase.PRESS) { float p = Math.min(1f, phaseMs / (float) SMACK_AT_MS); return p * p; }
        return phase == Phase.SMACK ? 1f : 0f;
    }
    /** Screen flash alpha 0..1 (white-hot, fading) around the impact; always 0 in accessible mode. */
    public float flash() { return phase == Phase.FLASH && fx ? 1f - phaseMs / (float) FLASH_MS : phase == Phase.SMACK && fx ? 1f : 0f; }
    /** Shake offset magnitude in pixels, decaying after the smack. */
    public int shakePixels() { return phase == Phase.FLASH && fx ? Math.round(3 * (1f - phaseMs / (float) FLASH_MS)) : phase == Phase.SMACK && fx ? 3 : 0; }
    public float bootProgress() { return phase == Phase.BOOT ? Math.min(1f, phaseMs / (float) BOOT_MS) : phase == Phase.NORMAL ? 1f : 0f; }
    public long openMs() { return openMs; }
}
