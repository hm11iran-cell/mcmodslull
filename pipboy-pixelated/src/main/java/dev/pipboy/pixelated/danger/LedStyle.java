package dev.pipboy.pixelated.danger;

import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.theme.Theme;

/** Colour, shape and blink for the danger LED. Colourblind mode adds distinct shapes and blink patterns. */
public final class LedStyle {
    private LedStyle() {}

    public static int color(int level, int greenArgb) {
        return level >= 2 ? Theme.WARN : level == 1 ? Theme.AMBER_CAUTION : greenArgb;
    }

    /** True when the LED should be drawn this frame (red blinks fast, yellow slowly, only in colourblind mode). */
    public static boolean lit(int level) {
        PipConfig c = PipConfig.get();
        if (!c.ledColorblind || c.reducedMotion) return true;
        long t = System.currentTimeMillis();
        return level >= 2 ? (t / 150) % 2 == 0 : level == 1 ? (t / 600) % 4 != 0 : true;
    }

    /** Shape code for colourblind mode: 0 filled square (OK), 1 diamond (caution), 2 triangle (alert). */
    public static int shape(int level) { return PipConfig.get().ledColorblind ? Math.min(2, level) : 0; }

    /** Draws the LED into a w x w box through a fill callback so any renderer can use it. */
    public interface Fill { void fill(int x0, int y0, int x1, int y1, int argb); }

    public static void draw(Fill f, int x, int y, int s, int level, int greenArgb) {
        if (!lit(level)) return;
        int col = color(level, greenArgb);
        switch (shape(level)) {
            case 1 -> { int m = s / 2; for (int i = 0; i < s; i++) { int d = Math.abs(i - m); f.fill(x + d, y + i, x + s - d, y + i + 1, col); } }
            case 2 -> { for (int i = 0; i < s; i++) { int d = (s - 1 - i) / 2; f.fill(x + d, y + i, x + s - d, y + i + 1, col); } }
            default -> f.fill(x, y, x + s, y + s, col);
        }
    }

    public static String label(int level) { return level >= 2 ? "ALERT" : level == 1 ? "CAUTION" : "CLEAR"; }
    public static String reason() { return ClientStatus.dangerLevel() == 0 ? "CLEAR" : DangerScan.reason(); }
}
