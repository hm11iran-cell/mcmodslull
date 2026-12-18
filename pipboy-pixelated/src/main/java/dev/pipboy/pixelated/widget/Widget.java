package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;

/** Base widget. All coordinates are absolute virtual pixels on the 480x360 device screen. */
public abstract class Widget {
    public int x, y, w, h;
    public boolean visible = true;
    public boolean enabled = true;
    public String tooltip;

    protected Widget(int x, int y, int w, int h) { this.x = x; this.y = y; this.w = w; this.h = h; }

    public boolean contains(int mx, int my) { return visible && mx >= x && mx < x + w && my >= y && my < y + h; }

    public abstract void render(Canvas c, int mx, int my);

    public boolean mouseClicked(int mx, int my, int button) { return false; }
    public boolean mouseReleased(int mx, int my, int button) { return false; }
    public boolean mouseDragged(int mx, int my, int button) { return false; }
    public boolean mouseScrolled(int mx, int my, double amount) { return false; }
    public boolean keyPressed(int key) { return false; }
    public boolean keyReleased(int key) { return false; }
    public boolean charTyped(int codePoint) { return false; }
    public boolean focusable() { return false; }
    public void setFocused(boolean focused) {}
}
