package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;

/** Single-slot toast shown for three seconds at the bottom of the device screen. */
public final class Toasts {
    private Toasts() {}

    private static String message;
    private static long untilMs;

    public static void push(String text) { message = text; untilMs = System.currentTimeMillis() + 3000L; }

    public static void render(Canvas c) {
        if (message == null) return;
        if (System.currentTimeMillis() > untilMs) { message = null; return; }
        int w = c.textWidth(message) + 14, h = 14;
        int x = (Layout.VIRTUAL_W - w) / 2, y = Layout.VIRTUAL_H - 44;
        PixelFrame.slice9(c, x, y, w, h, Theme.BG, Theme.C3);
        c.text(message, x + 7, y + 3, Theme.HI);
    }
}
