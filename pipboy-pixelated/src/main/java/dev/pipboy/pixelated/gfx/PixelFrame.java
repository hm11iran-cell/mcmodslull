package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.theme.Theme;

/**
 * Procedural 9-slice pixel frame renderer: four stepped (chamfered) corners, four 1-pixel edges and a flat center.
 * Never rounded, never anti-aliased. All colors come from Theme.
 */
public final class PixelFrame {
    private PixelFrame() {}

    /** Panel: dark fill, 1px border with a stepped corner, optional bright corner brackets. */
    public static void panel(Canvas c, int x, int y, int w, int h, boolean brackets) {
        slice9(c, x, y, w, h, Theme.BG, Theme.C1);
        if (brackets) brackets(c, x, y, w, h, Theme.C3);
    }

    /** Inset (sunken) area, used for lists and text fields. */
    public static void inset(Canvas c, int x, int y, int w, int h, boolean focused) {
        slice9(c, x, y, w, h, Theme.BG, focused ? Theme.C3 : Theme.C1);
    }

    /** Bevelled button face. Pressed swaps the light and shadow edges. */
    public static void button(Canvas c, int x, int y, int w, int h, boolean pressed, boolean hover, boolean enabled) {
        int face = pressed ? Theme.C1 : (hover ? Theme.C0 : Theme.BG);
        int light = pressed ? Theme.C0 : Theme.C3;
        int shadow = pressed ? Theme.C3 : Theme.C0;
        if (!enabled) { light = Theme.C0; shadow = Theme.C0; }
        c.fill(x + 1, y + 1, w - 2, h - 2, face);
        // stepped corners: edges stop one pixel short, a single pixel completes the step
        c.hline(x + 2, y, w - 4, light);
        c.vline(x, y + 2, h - 4, light);
        c.hline(x + 2, y + h - 1, w - 4, shadow);
        c.vline(x + w - 1, y + 2, h - 4, shadow);
        c.px(x + 1, y + 1, light);
        c.px(x + w - 2, y + 1, face == Theme.C1 ? Theme.C3 : Theme.C2);
        c.px(x + 1, y + h - 2, face == Theme.C1 ? Theme.C3 : Theme.C2);
        c.px(x + w - 2, y + h - 2, shadow);
    }

    /** Small framed tooltip box with a pixel pointer under it, pointing down-left. */
    public static void tooltip(Canvas c, int x, int y, int w, int h) {
        slice9(c, x, y, w, h, Theme.BG, Theme.C3);
        c.px(x + 4, y + h, Theme.C3);
        c.px(x + 5, y + h, Theme.BG);
        c.px(x + 3, y + h, Theme.C3);
        c.px(x + 4, y + h + 1, Theme.C3);
    }

    /** The shared 9-slice: corners (stepped), edges, center. */
    public static void slice9(Canvas c, int x, int y, int w, int h, int fill, int border) {
        if (w < 5 || h < 5) { c.fill(x, y, w, h, border); return; }
        // center + edge strips (fill covers the interior including the corner step pixels)
        c.fill(x + 1, y + 1, w - 2, h - 2, fill);
        // edges
        c.hline(x + 2, y, w - 4, border);
        c.hline(x + 2, y + h - 1, w - 4, border);
        c.vline(x, y + 2, h - 4, border);
        c.vline(x + w - 1, y + 2, h - 4, border);
        // stepped corners
        c.px(x + 1, y + 1, border);
        c.px(x + w - 2, y + 1, border);
        c.px(x + 1, y + h - 2, border);
        c.px(x + w - 2, y + h - 2, border);
    }

    /** L-shaped corner brackets that sit just outside the border. */
    public static void brackets(Canvas c, int x, int y, int w, int h, int color) {
        int n = Theme.BRACKET_LEN;
        // top-left
        c.hline(x - 1, y - 1, n, color); c.vline(x - 1, y - 1, n, color);
        // top-right
        c.hline(x + w - n + 1, y - 1, n, color); c.vline(x + w, y - 1, n, color);
        // bottom-left
        c.hline(x - 1, y + h, n, color); c.vline(x - 1, y + h - n + 1, n, color);
        // bottom-right
        c.hline(x + w - n + 1, y + h, n, color); c.vline(x + w, y + h - n + 1, n, color);
    }

    /** Bracket marker around a selected item: "[ ... ]" drawn as pixel brackets of given height. */
    public static void selectionBrackets(Canvas c, int x, int y, int w, int h, int color) {
        c.vline(x, y, h, color); c.hline(x, y, 2, color); c.hline(x, y + h - 1, 2, color);
        c.vline(x + w - 1, y, h, color); c.hline(x + w - 2, y, 2, color); c.hline(x + w - 2, y + h - 1, 2, color);
    }
}
