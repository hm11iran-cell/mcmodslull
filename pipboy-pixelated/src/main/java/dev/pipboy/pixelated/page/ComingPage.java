package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;

/** Honest stand-in for a tab whose stage has not been built yet. */
public final class ComingPage extends Page {
    private final String title, stage;
    private final Icon icon;
    private final String[] lines;

    public ComingPage(String title, Icon icon, String stage, String... lines) {
        this.title = title; this.icon = icon; this.stage = stage; this.lines = lines;
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 60, y + 40, w - 120, 180, true);
        c.icon2x(icon, x + 76, y + 56, Theme.C3);
        c.text("MODULE: " + title, x + 102, y + 58, Theme.HI);
        c.text("NOT INSTALLED YET - ARRIVES IN " + stage, x + 102, y + 70, Theme.C2);
        for (int i = 0; i < lines.length; i++) c.text("> " + lines[i], x + 76, y + 98 + i * 11, Theme.C3);
        if (((System.currentTimeMillis() / 500L) & 1L) == 0L) c.fill(x + 76, y + 98 + lines.length * 11, 5, 8, Theme.HI);
    }
}
