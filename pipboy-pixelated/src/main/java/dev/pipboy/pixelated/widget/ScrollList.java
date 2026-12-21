package dev.pipboy.pixelated.widget;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;

/** Virtualized list: only the visible rows are drawn. Chunky scrollbar with a notched thumb. */
public final class ScrollList extends Widget {
    public interface Source { int size(); String get(int index); boolean favorite(int index); void toggleFavorite(int index); }

    public final Source source;
    public int selected = -1;
    public int offset;
    public String emptyText = "NO MATCHES";
    public boolean showStars = true;
    public java.util.function.IntConsumer onActivate;
    private boolean focused;
    private boolean draggingThumb;

    public ScrollList(int x, int y, int w, int h, Source source) { super(x, y, w, h); this.source = source; }

    private int rows() { return Math.max(1, (h - 4) / Theme.ROW_H); }
    private int maxOffset() { return Math.max(0, source.size() - rows()); }

    public void clampOffset() { offset = Math.max(0, Math.min(offset, maxOffset())); }

    @Override public boolean focusable() { return true; }
    @Override public void setFocused(boolean f) { focused = f; }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        PixelFrame.inset(c, x, y, w, h, focused);
        int n = source.size();
        if (n == 0) { c.textCentered(emptyText, x + w / 2, y + h / 2 - 4, Theme.C2); return; }
        clampOffset();
        int rows = rows();
        int listW = w - Theme.SCROLLBAR_W - 4;
        for (int r = 0; r < rows; r++) {
            int i = offset + r;
            if (i >= n) break;
            int ry = y + 2 + r * Theme.ROW_H;
            boolean sel = i == selected;
            boolean hover = contains(mx, my) && mx < x + listW + 2 && my >= ry && my < ry + Theme.ROW_H;
            if (sel) { c.fill(x + 2, ry, listW, Theme.ROW_H, Theme.C3); }
            else if (hover) { c.fill(x + 2, ry, listW, Theme.ROW_H, Theme.C0); }
            int fg = sel ? Theme.BG : Theme.C3;   // selected row inverts colors
            if (showStars) c.icon(source.favorite(i) ? Icon.STAR : Icon.CHECK_OFF, x + listW - 8, ry + 2, sel ? Theme.BG : (source.favorite(i) ? Theme.AMBER_CAUTION : Theme.C1));
            c.text(source.get(i), x + 5, ry + 2, fg);
        }
        // scrollbar: track, notched thumb
        int tx = x + w - Theme.SCROLLBAR_W - 1;
        int th = h - 4;
        c.fill(tx, y + 2, Theme.SCROLLBAR_W, th, Theme.C0);
        if (n > rows) {
            int thumbH = Math.max(10, th * rows / n);
            int travel = th - thumbH;
            int ty = y + 2 + (maxOffset() == 0 ? 0 : travel * offset / maxOffset());
            c.fill(tx, ty, Theme.SCROLLBAR_W, thumbH, Theme.C2);
            int mid = ty + thumbH / 2;
            c.hline(tx + 1, mid - 2, Theme.SCROLLBAR_W - 2, Theme.C0);
            c.hline(tx + 1, mid, Theme.SCROLLBAR_W - 2, Theme.C0);
            c.hline(tx + 1, mid + 2, Theme.SCROLLBAR_W - 2, Theme.C0);
        }
    }

    private void dragTo(int my) {
        int th = h - 4;
        int n = source.size(), rows = rows();
        if (n <= rows) return;
        int thumbH = Math.max(10, th * rows / n);
        int travel = Math.max(1, th - thumbH);
        int rel = Math.max(0, Math.min(travel, my - (y + 2) - thumbH / 2));
        offset = rel * maxOffset() / travel;
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0 || !contains(mx, my)) return false;
        int tx = x + w - Theme.SCROLLBAR_W - 1;
        if (mx >= tx) { draggingThumb = true; dragTo(my); return true; }
        int r = (my - (y + 2)) / Theme.ROW_H;
        int i = offset + r;
        if (r >= 0 && r < rows() && i < source.size()) {
            int listW = w - Theme.SCROLLBAR_W - 4;
            boolean star = showStars && mx >= x + listW - 9 && mx < x + listW + 1;
            if (star) source.toggleFavorite(i);
            selected = i;
            if (!star && onActivate != null) onActivate.accept(i);
        }
        return true;
    }
    @Override public boolean mouseDragged(int mx, int my, int b) { if (draggingThumb) { dragTo(my); return true; } return false; }
    @Override public boolean mouseReleased(int mx, int my, int b) { boolean was = draggingThumb; draggingThumb = false; return was; }

    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        int before = offset;
        offset -= (int) Math.signum(amount) * 3; clampOffset();
        if (offset != before) dev.pipboy.pixelated.gfx.UiSounds.scrollTick();
        return true;
    }

    @Override public boolean keyPressed(int key) {
        if (!focused || source.size() == 0) return false;
        if (key == InputConstants.KEY_DOWN) { selected = Math.min(source.size() - 1, selected + 1); ensureVisible(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { if (selected >= 0 && onActivate != null) onActivate.accept(selected); return true; }
        if (key == InputConstants.KEY_UP) { selected = Math.max(0, selected < 0 ? 0 : selected - 1); ensureVisible(); return true; }
        return false;
    }

    private void ensureVisible() {
        if (selected < offset) offset = selected;
        else if (selected >= offset + rows()) offset = selected - rows() + 1;
        clampOffset();
    }
}
