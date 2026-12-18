package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.theme.Theme;

import java.util.function.IntConsumer;

/** Segmented block slider (integer steps 0..segments). */
public final class Slider extends Widget {
    public String label;
    public int segments;
    public int value;
    private final IntConsumer onChange;
    private boolean dragging;

    public Slider(int x, int y, int w, String label, int segments, int value, IntConsumer onChange) {
        super(x, y, w, 12); this.label = label; this.segments = segments; this.value = value; this.onChange = onChange;
    }

    private int barX() { return x + 52; }
    private int barW() { return w - 52 - 22; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        c.text(label, x + 2, y + 2, Theme.C3);
        int bx = barX(), bw = barW();
        int seg = Math.max(1, bw / segments);
        for (int i = 0; i < segments; i++) {
            int sx = bx + i * seg;
            c.fill(sx, y + 2, seg - 1, 8, i < value ? Theme.C3 : Theme.C0);
        }
        String v = Integer.toString(value * 100 / segments) + "%";
        c.text(v, x + w - c.textWidth(v) - 2, y + 2, Theme.C2);
    }

    private void setFromMouse(int mx) {
        int bx = barX(), bw = barW();
        int seg = Math.max(1, bw / segments);
        int nv = Math.max(0, Math.min(segments, (mx - bx + seg - 1) / seg));
        if (nv != value) { value = nv; if (onChange != null) onChange.accept(value); }
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b == 0 && enabled && contains(mx, my)) { dragging = true; setFromMouse(mx); return true; }
        return false;
    }
    @Override public boolean mouseDragged(int mx, int my, int b) {
        if (dragging) { setFromMouse(mx); return true; }
        return false;
    }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean was = dragging; dragging = false; return was;
    }
}
