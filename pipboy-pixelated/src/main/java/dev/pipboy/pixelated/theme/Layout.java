package dev.pipboy.pixelated.theme;

/** Layout constants for the virtual device screen. Everything inside the screen is drawn at 480x360. */
public final class Layout {
    private Layout() {}

    public static final int VIRTUAL_W = 480;
    public static final int VIRTUAL_H = 360;
    /** Share of the window height the device screen should occupy by default. */
    public static final float SCREEN_HEIGHT_FRACTION = 0.80f;

    public static final int TOP_BAR_H = 22;
    public static final int BOTTOM_BAR_H = 14;
    public static final int MARGIN = 8;

    /** UI scale modes: 0 = Auto, otherwise a fixed integer factor. */
    public static final int[] SCALE_MODES = {0, 1, 2, 3};

    /** Returns the integer scale for the virtual screen inside a gui area, never smaller than 1 (nearest-neighbor only). */
    public static int resolveScale(int mode, int guiW, int guiH) {
        int fitW = Math.max(1, guiW / VIRTUAL_W);
        int fitH = Math.max(1, guiH / VIRTUAL_H);
        int fit = Math.min(fitW, fitH);
        if (mode <= 0) {
            int auto = Math.max(1, (int) (guiH * SCREEN_HEIGHT_FRACTION) / VIRTUAL_H);
            return Math.min(auto, fit);
        }
        return Math.min(mode, fit);
    }
}
