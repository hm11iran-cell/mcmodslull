package dev.pipboy.pixelated.widget;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;

/**
 * Single-line text field with placeholder, clear (X) button and a blinking block cursor.
 * Reports changes with a debounce so search can run 150 ms after the last keystroke (see pollDebounced()).
 */
public final class TextField extends Widget {
    public final StringBuilder text = new StringBuilder();
    public String placeholder;
    public int maxLen = 32;
    public int debounceMs = 150;
    private boolean focused;
    private long lastEditMs = -1;
    private int hash;

    public TextField(int x, int y, int w, String placeholder) { super(x, y, w, 14); this.placeholder = placeholder; }

    public void clear() { text.setLength(0); touch(); }
    public void setText(String s) { text.setLength(0); text.append(s); touch(); }

    private void touch() { lastEditMs = System.currentTimeMillis(); }

    /** Returns true exactly once after the text settled for debounceMs. Allocation-free. */
    public boolean pollDebounced() {
        if (lastEditMs >= 0 && System.currentTimeMillis() - lastEditMs >= debounceMs) { lastEditMs = -1; return true; }
        return false;
    }

    @Override public boolean focusable() { return true; }
    @Override public void setFocused(boolean f) { focused = f; }
    public boolean isFocused() { return focused; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        PixelFrame.inset(c, x, y, w, h, focused);
        c.icon(Icon.SEARCH, x + 3, y + 3, Theme.C2);
        int tx = x + 14;
        if (text.length() == 0) {
            c.text(placeholder, tx, y + 3, Theme.C1);
        } else {
            c.text(text.toString(), tx, y + 3, Theme.C3);
        }
        if (focused && ((System.currentTimeMillis() / 500L) & 1L) == 0L) {
            int cw = text.length() == 0 ? 0 : c.textWidth(text.toString());
            c.fill(tx + cw + 1, y + 3, 5, 8, Theme.HI);
        }
        if (text.length() > 0) c.icon(Icon.CLOSE, x + w - 11, y + 3, contains(mx, my) && mx >= x + w - 12 ? Theme.HI : Theme.C2);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0 || !contains(mx, my)) return false;
        if (text.length() > 0 && mx >= x + w - 12) { clear(); return true; }
        return true;
    }

    @Override public boolean keyPressed(int key) {
        if (!focused) return false;
        if (key == InputConstants.KEY_BACKSPACE && text.length() > 0) { text.setLength(text.length() - 1); touch(); return true; }
        return false;
    }

    @Override public boolean charTyped(int cp) {
        if (!focused || cp < 32 || cp == 127 || text.length() >= maxLen) return false;
        text.appendCodePoint(cp); touch(); dev.pipboy.pixelated.gfx.UiSounds.type(); return true;
    }
}
