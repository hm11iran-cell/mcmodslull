package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/** Framed container with corner brackets and an optional "[ TITLE ]" header. Children keep absolute coordinates. */
public final class Panel extends Widget {
    public String title;
    public final List<Widget> children = new ArrayList<>();

    public Panel(int x, int y, int w, int h, String title) { super(x, y, w, h); this.title = title; }

    public <T extends Widget> T add(T child) { children.add(child); return child; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        PixelFrame.panel(c, x, y, w, h, true);
        if (title != null && !title.isEmpty()) {
            String t = "[ " + title + " ]";
            int tw = c.textWidth(t);
            c.fill(x + 6, y - 1, tw + 4, 3, Theme.BG);
            c.text(t, x + 8, y - 4, Theme.C3);
        }
        for (int i = 0; i < children.size(); i++) children.get(i).render(c, mx, my);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        for (int i = children.size() - 1; i >= 0; i--) { Widget k = children.get(i); if (k.visible && k.mouseClicked(mx, my, b)) return true; }
        return false;
    }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean any = false;
        for (int i = 0; i < children.size(); i++) any |= children.get(i).mouseReleased(mx, my, b);
        return any;
    }
    @Override public boolean mouseDragged(int mx, int my, int b) {
        for (int i = 0; i < children.size(); i++) if (children.get(i).mouseDragged(mx, my, b)) return true;
        return false;
    }
    @Override public boolean mouseScrolled(int mx, int my, double a) {
        for (int i = children.size() - 1; i >= 0; i--) { Widget k = children.get(i); if (k.visible && k.contains(mx, my) && k.mouseScrolled(mx, my, a)) return true; }
        return false;
    }
}
