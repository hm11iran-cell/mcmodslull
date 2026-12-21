package dev.pipboy.pixelated.widget;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import org.lwjgl.glfw.GLFW;

/** Virtualized list with a 16x16 icon per row, a second dim line and a favorite star. Only visible rows are drawn. */
public final class IconList extends Widget {
    public interface Source {
        int size();
        String label(int i);
        String sub(int i);
        void icon(Canvas c, int i, int x, int y);
        boolean favorite(int i);
        void toggleFavorite(int i);
    }

    public static final int ROW_H = 20;

    public final Source source;
    public int selected = -1;
    public int offset;
    public String emptyText = "NO MATCHES";
    public java.util.function.IntConsumer onActivate;
    /** Called when the keyboard moves the highlight (no click), so callers can preview without recording history. */
    public java.util.function.IntConsumer onMove;
    private boolean focused, dragging;

    public IconList(int x, int y, int w, int h, Source source) { super(x, y, w, h); this.source = source; }

    private int rows() { return Math.max(1, (h - 4) / ROW_H); }
    private int maxOffset() { return Math.max(0, source.size() - rows()); }
    public void clampOffset() { offset = Math.max(0, Math.min(offset, maxOffset())); }
    public void ensureVisible() {
        if (selected < 0) return;
        if (selected < offset) offset = selected; else if (selected >= offset + rows()) offset = selected - rows() + 1;
        clampOffset();
    }

    @Override public boolean focusable() { return true; }
    @Override public void setFocused(boolean f) { focused = f; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        PixelFrame.inset(c, x, y, w, h, focused);
        int n = source.size();
        if (n == 0) { c.textCentered(emptyText, x + w / 2, y + h / 2 - 4, Theme.C2); return; }
        clampOffset();
        int rows = rows(), listW = w - Theme.SCROLLBAR_W - 4;
        for (int r = 0; r < rows; r++) {
            int i = offset + r;
            if (i >= n) break;
            int ry = y + 2 + r * ROW_H;
            boolean sel = i == selected;
            boolean hover = contains(mx, my) && mx < x + listW + 2 && my >= ry && my < ry + ROW_H;
            if (sel) c.fill(x + 2, ry, listW, ROW_H, Theme.C1);
            else if (hover) c.fill(x + 2, ry, listW, ROW_H, Theme.C0);
            if (sel) PixelFrame.selectionBrackets(c, x + 2, ry, listW, ROW_H, Theme.HI);
            source.icon(c, i, x + 5, ry + 2);
            String label = source.label(i), sub = source.sub(i);
            int tx = x + 25, maxW = listW - 40;
            c.text(fit(c, label, maxW), tx, ry + 2, sel ? Theme.HI : Theme.C3);
            c.text(fit(c, sub, maxW), tx, ry + 11, sel ? Theme.C3 : Theme.C2);
            boolean fav = source.favorite(i);
            c.icon(fav ? Icon.STAR : Icon.CHECK_OFF, x + listW - 9, ry + 6, fav ? Theme.AMBER_CAUTION : Theme.C1);
        }
        int tx = x + w - Theme.SCROLLBAR_W - 1, th = h - 4;
        c.fill(tx, y + 2, Theme.SCROLLBAR_W, th, Theme.C0);
        if (n > rows) {
            int thumbH = Math.max(10, th * rows / n), travel = th - thumbH;
            int ty = y + 2 + (maxOffset() == 0 ? 0 : travel * offset / maxOffset());
            c.fill(tx, ty, Theme.SCROLLBAR_W, thumbH, Theme.C2);
            int mid = ty + thumbH / 2;
            c.hline(tx + 1, mid - 2, Theme.SCROLLBAR_W - 2, Theme.C0);
            c.hline(tx + 1, mid, Theme.SCROLLBAR_W - 2, Theme.C0);
            c.hline(tx + 1, mid + 2, Theme.SCROLLBAR_W - 2, Theme.C0);
        }
    }

    /** Trims text to a pixel width with ".." at the end. Allocates only when trimming is needed. */
    public static String fit(Canvas c, String s, int maxW) {
        if (s == null) return "";
        if (c.textWidth(s) <= maxW) return s;
        int end = s.length();
        while (end > 1 && c.textWidth(s.substring(0, end) + "..") > maxW) end--;
        return s.substring(0, end) + "..";
    }

    private void dragTo(int my) {
        int th = h - 4, n = source.size(), rows = rows();
        if (n <= rows) return;
        int thumbH = Math.max(10, th * rows / n), travel = Math.max(1, th - thumbH);
        int rel = Math.max(0, Math.min(travel, my - (y + 2) - thumbH / 2));
        offset = rel * maxOffset() / travel;
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0 || !contains(mx, my)) return false;
        int tx = x + w - Theme.SCROLLBAR_W - 1;
        if (mx >= tx) { dragging = true; dragTo(my); return true; }
        int r = (my - (y + 2)) / ROW_H, i = offset + r;
        if (r >= 0 && r < rows() && i < source.size()) {
            int listW = w - Theme.SCROLLBAR_W - 4;
            if (mx >= x + listW - 10 && mx < x + listW + 1) { source.toggleFavorite(i); return true; }
            selected = i;
            if (onActivate != null) onActivate.accept(i);
        }
        return true;
    }
    @Override public boolean mouseDragged(int mx, int my, int b) { if (dragging) { dragTo(my); return true; } return false; }
    @Override public boolean mouseReleased(int mx, int my, int b) { boolean was = dragging; dragging = false; return was; }
    @Override public boolean mouseScrolled(int mx, int my, double amount) { offset -= (int) Math.signum(amount) * 3; clampOffset(); return true; }

    private void moved() { ensureVisible(); if (onMove != null) onMove.accept(selected); }

    @Override public boolean keyPressed(int key) {
        int n = source.size();
        if (n == 0) return false;
        if (key == InputConstants.KEY_DOWN) { selected = Math.min(n - 1, selected + 1); moved(); return true; }
        if (key == InputConstants.KEY_UP) { selected = Math.max(0, selected < 0 ? 0 : selected - 1); moved(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN) { selected = Math.min(n - 1, Math.max(0, selected) + rows()); moved(); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP) { selected = Math.max(0, Math.max(0, selected) - rows()); moved(); return true; }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && selected >= 0 && onActivate != null) { onActivate.accept(selected); return true; }
        return false;
    }
}
