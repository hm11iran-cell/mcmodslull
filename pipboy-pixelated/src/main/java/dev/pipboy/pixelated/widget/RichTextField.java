package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.TextCache;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.text.RichText;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;

/**
 * Shared rich text editor (NOTES, TO-DO, waypoint descriptions, guide notes).
 * Toolbar: B, I, U, S, clear formatting, undo, redo, text color, highlight color (12-color palette, hex field, recent row).
 * Shortcuts: Ctrl+B/I/U, Ctrl+Shift+S, Ctrl+Z/Y/A/C/X/V. Selection: drag, shift+arrows, double-click word, triple-click line.
 * Layout is computed only when the text or width changes and only visible lines are drawn.
 */
public final class RichTextField extends Widget {
    // GLFW key codes
    private static final int K_BACKSPACE = 259, K_DELETE = 261, K_RIGHT = 262, K_LEFT = 263, K_DOWN = 264, K_UP = 265,
            K_HOME = 268, K_END = 269, K_ENTER = 257, K_KPENTER = 335, K_ESC = 256,
            K_A = 65, K_B = 66, K_C = 67, K_I = 73, K_S = 83, K_U = 85, K_V = 86, K_X = 88, K_Y = 89, K_Z = 90;

    public static final int[] PALETTE = {
            0xFFFFFF, 0xC0C0C0, 0x6B6B6B, 0xFF4A3A, 0xFF8A2A, 0xFFC23A,
            0xFFF06A, 0x6BE04A, 0x2ED1B0, 0x4FA0F0, 0x9A6BFF, 0xFF6BC8};
    private static final int[] RECENT = new int[8];
    private static int recentCount;

    private static final int TOOL_H = 14, FOOT_H = 10, LINE_H = 10, MAX_UNDO = 100;

    public final RichText doc = new RichText();
    private int caret, anchor;
    private byte pendFlags;
    private int pendColor, pendHl;
    private boolean focused, changed;

    // undo / redo
    private final ArrayDeque<RichText.Snapshot> undo = new ArrayDeque<>();
    private final ArrayDeque<RichText.Snapshot> redo = new ArrayDeque<>();
    private long lastTypeMs;

    // layout cache
    private int laidRev = -1, laidW = -1, laidPixel = -1;
    private int[] lineStart = new int[32], lineEnd = new int[32], lineW = new int[32];
    private int lineCount;
    private int[] charX = new int[64];
    private Run[][] runs = new Run[32][];
    private final int[] asciiW = new int[256 * 2];
    private int scrollLine;

    private static final class Run {
        Component comp; int x, w, argb, hl; byte flags;
    }

    // mouse
    private boolean dragging;
    private long lastClickMs;
    private int lastClickX, lastClickY, clickCount;

    // palette popup
    private enum Pop { NONE, TEXT, HIGHLIGHT }
    private Pop pop = Pop.NONE;
    private final StringBuilder hex = new StringBuilder();
    private boolean hexFocus, hexInvalid;

    public String limitMessage = "LIMIT REACHED";

    public RichTextField(int x, int y, int w, int h) { super(x, y, w, h); }

    // ------------------------------------------------------------------ document access
    public void setDocument(RichText source) {
        doc.clear();
        doc.maxChars = source.maxChars;
        doc.insert(0, source.toString(), (byte) 0, 0, 0);
        for (int i = 0; i < source.length(); i++) {
            doc.setFlag(i, i + 1, RichText.BOLD, (source.flagsAt(i) & RichText.BOLD) != 0);
            doc.setFlag(i, i + 1, RichText.ITALIC, (source.flagsAt(i) & RichText.ITALIC) != 0);
            doc.setFlag(i, i + 1, RichText.UNDERLINE, (source.flagsAt(i) & RichText.UNDERLINE) != 0);
            doc.setFlag(i, i + 1, RichText.STRIKE, (source.flagsAt(i) & RichText.STRIKE) != 0);
            doc.setColor(i, i + 1, source.colorAt(i));
            doc.setHighlight(i, i + 1, source.highlightAt(i));
        }
        undo.clear(); redo.clear();
        caret = anchor = 0; scrollLine = 0; changed = false; pop = Pop.NONE; hexFocus = false;
        syncPending();
    }

    /** True once after the content changed (use to save). */
    public boolean consumeChanged() { boolean c = changed; changed = false; return c; }
    public boolean isFocused() { return focused; }
    @Override public boolean focusable() { return true; }
    @Override public void setFocused(boolean f) { focused = f; if (!f) { hexFocus = false; pop = Pop.NONE; } }
    public boolean wantsKeys() { return focused; }

    private int selStart() { return Math.min(caret, anchor); }
    private int selEnd() { return Math.max(caret, anchor); }
    private boolean hasSel() { return caret != anchor; }

    // ------------------------------------------------------------------ editing helpers
    private void pushUndo() {
        undo.addLast(doc.snapshot(caret, anchor));
        if (undo.size() > MAX_UNDO) undo.removeFirst();
        redo.clear();
    }

    private void edited() { changed = true; }

    private void syncPending() {
        int n = doc.length();
        if (n == 0) { pendFlags = 0; pendColor = 0; pendHl = 0; return; }
        int i = Math.max(0, Math.min(n - 1, caret > 0 ? caret - 1 : 0));
        pendFlags = doc.flagsAt(i); pendColor = doc.colorAt(i); pendHl = doc.highlightAt(i);
    }

    private void deleteSelection() {
        if (!hasSel()) return;
        int s = selStart(), e = selEnd();
        doc.delete(s, e);
        caret = anchor = s;
    }

    private void typeText(String s, boolean burst) {
        long now = System.currentTimeMillis();
        boolean newBurst = !burst || hasSel() || now - lastTypeMs > 900;
        if (newBurst) pushUndo();
        lastTypeMs = now;
        deleteSelection();
        int n = doc.insert(caret, s, pendFlags, pendColor, pendHl);
        if (n == 0 && !s.isEmpty()) { UiSounds.error(); }
        caret += n; anchor = caret;
        edited(); ensureCaretVisible = true;
    }

    private boolean ensureCaretVisible;

    private void applyFormat(byte flag) {
        boolean on;
        if (hasSel()) {
            pushUndo();
            on = !doc.allHave(selStart(), selEnd(), flag);
            doc.setFlag(selStart(), selEnd(), flag, on);
            edited();
        } else {
            on = (pendFlags & flag) == 0;
        }
        pendFlags = on ? (byte) (pendFlags | flag) : (byte) (pendFlags & ~flag);
    }

    private void applyColor(int rgb, boolean highlight) {
        if (hasSel()) {
            pushUndo();
            if (highlight) doc.setHighlight(selStart(), selEnd(), rgb); else doc.setColor(selStart(), selEnd(), rgb);
            edited();
        }
        if (highlight) pendHl = rgb; else pendColor = rgb;
        if (rgb != 0) {
            int k = -1;
            for (int i = 0; i < recentCount; i++) if (RECENT[i] == rgb) { k = i; break; }
            if (k < 0) { k = Math.min(recentCount, RECENT.length - 1); if (recentCount < RECENT.length) recentCount++; }
            for (int i = k; i > 0; i--) RECENT[i] = RECENT[i - 1];
            RECENT[0] = rgb;
        }
    }

    private void clearFormatting() {
        if (hasSel()) { pushUndo(); doc.clearFormat(selStart(), selEnd()); edited(); }
        pendFlags = 0; pendColor = 0; pendHl = 0;
    }

    private void doUndo() {
        if (undo.isEmpty()) return;
        redo.addLast(doc.snapshot(caret, anchor));
        RichText.Snapshot s = undo.removeLast();
        doc.restore(s); caret = s.caret; anchor = s.anchor; edited(); syncPending(); ensureCaretVisible = true;
    }

    private void doRedo() {
        if (redo.isEmpty()) return;
        undo.addLast(doc.snapshot(caret, anchor));
        RichText.Snapshot s = redo.removeLast();
        doc.restore(s); caret = s.caret; anchor = s.anchor; edited(); syncPending(); ensureCaretVisible = true;
    }

    private void copySel() {
        if (!hasSel()) return;
        Minecraft.getInstance().keyboardHandler.setClipboard(doc.toString().substring(selStart(), selEnd()));
    }

    // ------------------------------------------------------------------ layout
    private int charWidth(Canvas c, char ch, boolean bold) {
        int idx = ch < 256 ? ch * 2 + (bold ? 1 : 0) : -1;
        if (idx >= 0 && asciiW[idx] != 0) return asciiW[idx];
        int w = c.componentWidth(TextCache.rich(String.valueOf(ch), bold ? RichText.BOLD : 0));
        if (w <= 0) w = c.componentWidth(TextCache.rich(" ", (byte) 0));
        if (idx >= 0) asciiW[idx] = w;
        return w;
    }

    private int textW() { return w - 10; }
    private int textTop() { return y + TOOL_H + 3; }
    private int visibleLines() { return Math.max(1, (h - TOOL_H - FOOT_H - 6) / LINE_H); }

    private void layout(Canvas c) {
        int pixel = dev.pipboy.pixelated.config.PipConfig.get().pixelFont ? 1 : 2;
        if (laidRev == doc.revision() && laidW == textW() && laidPixel == pixel) return;
        if (laidPixel != pixel) java.util.Arrays.fill(asciiW, 0);
        laidRev = doc.revision(); laidW = textW(); laidPixel = pixel;
        int n = doc.length();
        if (charX.length < n + 2) charX = new int[Math.max(n + 2, charX.length * 2)];
        lineCount = 0;
        int start = 0;
        while (true) {
            int x = 0, j = start, lastSpace = -1, end;
            boolean nl = false;
            while (true) {
                if (j >= n) { end = n; break; }
                char ch = doc.charAt(j);
                if (ch == '\n') { end = j; nl = true; break; }
                int cw = charWidth(c, ch, (doc.flagsAt(j) & RichText.BOLD) != 0);
                if (x + cw > laidW && j > start) {
                    end = lastSpace >= start ? lastSpace + 1 : j;
                    break;
                }
                if (ch == ' ') lastSpace = j;
                x += cw; j++;
            }
            int cx = 0;
            for (int k = start; k < end; k++) {
                charX[k] = cx;
                cx += charWidth(c, doc.charAt(k), (doc.flagsAt(k) & RichText.BOLD) != 0);
            }
            charX[end] = cx;
            addLine(start, end, cx);
            if (nl) { start = end + 1; continue; }
            if (end >= n) break;
            start = end;
        }
        // trailing newline produces an empty last line via the nl branch above
        for (int i = 0; i < lineCount; i++) runs[i] = null;
        int maxScroll = Math.max(0, lineCount - visibleLines());
        if (scrollLine > maxScroll) scrollLine = maxScroll;
    }

    private void addLine(int s, int e, int wpx) {
        if (lineCount == lineStart.length) {
            int nl = lineCount * 2;
            lineStart = java.util.Arrays.copyOf(lineStart, nl);
            lineEnd = java.util.Arrays.copyOf(lineEnd, nl);
            lineW = java.util.Arrays.copyOf(lineW, nl);
            runs = java.util.Arrays.copyOf(runs, nl);
        }
        lineStart[lineCount] = s; lineEnd[lineCount] = e; lineW[lineCount] = wpx; lineCount++;
    }

    private int lineOf(int pos) {
        for (int l = lineCount - 1; l >= 0; l--) if (pos >= lineStart[l]) return l;
        return 0;
    }

    private Run[] runsFor(int l) {
        if (runs[l] != null) return runs[l];
        java.util.ArrayList<Run> out = new java.util.ArrayList<>();
        int s = lineStart[l], e = lineEnd[l];
        int i = s;
        while (i < e) {
            int j = i + 1;
            while (j < e && doc.flagsAt(j) == doc.flagsAt(i) && doc.colorAt(j) == doc.colorAt(i) && doc.highlightAt(j) == doc.highlightAt(i)) j++;
            Run r = new Run();
            r.flags = doc.flagsAt(i);
            r.comp = TextCache.rich(doc.toString().substring(i, j), r.flags);
            r.x = charX[i];
            r.w = (j < e ? charX[j] : lineW[l]) - charX[i];
            int col = doc.colorAt(i);
            r.argb = col == 0 ? -1 : (0xFF000000 | col);
            r.hl = doc.highlightAt(i) == 0 ? 0 : ((0x66 << 24) | doc.highlightAt(i));
            out.add(r);
            i = j;
        }
        runs[l] = out.toArray(new Run[0]);
        return runs[l];
    }

    // ------------------------------------------------------------------ rendering
    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        layout(c);
        PixelFrame.inset(c, x, y + TOOL_H + 1, w, h - TOOL_H - 1, focused);
        renderToolbar(c, mx, my);

        int vis = visibleLines();
        int top = textTop();
        if (ensureCaretVisible) {
            int cl = lineOf(caret);
            if (cl < scrollLine) scrollLine = cl; else if (cl >= scrollLine + vis) scrollLine = cl - vis + 1;
            ensureCaretVisible = false;
        }
        int s = selStart(), e = selEnd();
        for (int r = 0; r < vis; r++) {
            int l = scrollLine + r;
            if (l >= lineCount) break;
            int ly = top + r * LINE_H, lx = x + 5;
            // selection background
            if (hasSel() && e > lineStart[l] && s <= lineEnd[l]) {
                int a = Math.max(s, lineStart[l]), b = Math.min(e, lineEnd[l]);
                int x1 = charX[a], x2 = (b >= lineEnd[l]) ? lineW[l] + (e > lineEnd[l] ? 3 : 0) : charX[b];
                if (x2 > x1) c.fill(lx + x1, ly, x2 - x1, LINE_H, Theme.C1);
            }
            Run[] rs = runsFor(l);
            for (int k = 0; k < rs.length; k++) {
                Run run = rs[k];
                if (run.hl != 0) c.fill(lx + run.x, ly, run.w, LINE_H - 1, run.hl);
                c.textComponent(run.comp, lx + run.x, ly + 1, run.argb == -1 ? Theme.C3 : run.argb);
            }
        }
        // caret
        if (focused && ((System.currentTimeMillis() / 500L) & 1L) == 0L) {
            int cl = lineOf(caret);
            if (cl >= scrollLine && cl < scrollLine + vis) {
                c.fill(x + 5 + charX[Math.min(caret, doc.length())], top + (cl - scrollLine) * LINE_H, 1, LINE_H - 1, Theme.HI);
            }
        }
        // scrollbar
        if (lineCount > vis) {
            int th = h - TOOL_H - FOOT_H - 6;
            int thumb = Math.max(6, th * vis / lineCount);
            int ty = top + (th - thumb) * scrollLine / Math.max(1, lineCount - vis);
            c.fill(x + w - 4, top, 2, th, Theme.C0);
            c.fill(x + w - 4, ty, 2, thumb, Theme.C2);
        }
        // footer: counter
        int len = doc.length();
        String cnt = len + "/" + doc.maxChars;
        boolean full = len >= doc.maxChars;
        c.text(full ? limitMessage + "  " + cnt : cnt, x + 4, y + h - FOOT_H + 1, full ? Theme.WARN : Theme.C2);
        if (pop != Pop.NONE) renderPalette(c, mx, my);
    }

    // toolbar button geometry
    private static final int BTN = 13, BGAP = 2;
    private int btnX(int i) { return x + 2 + i * (BTN + BGAP); }
    private static final String[] LABELS = {"B", "I", "U", "S", "X", null, null, "A", "H"};

    private boolean flagActive(byte f) {
        return hasSel() ? doc.allHave(selStart(), selEnd(), f) : (pendFlags & f) != 0;
    }

    private void renderToolbar(Canvas c, int mx, int my) {
        for (int i = 0; i < LABELS.length; i++) {
            int bx = btnX(i), by = y;
            boolean hover = contains(mx, my) && mx >= bx && mx < bx + BTN && my >= by && my < by + TOOL_H;
            boolean active = (i == 0 && flagActive(RichText.BOLD)) || (i == 1 && flagActive(RichText.ITALIC))
                    || (i == 2 && flagActive(RichText.UNDERLINE)) || (i == 3 && flagActive(RichText.STRIKE))
                    || (i == 7 && pop == Pop.TEXT) || (i == 8 && pop == Pop.HIGHLIGHT);
            boolean enabled = !(i == 5 && undo.isEmpty()) && !(i == 6 && redo.isEmpty());
            PixelFrame.button(c, bx, by, BTN, TOOL_H - 1, active, hover, enabled);
            int sh = active ? 1 : 0;
            int fg = enabled ? (active ? Theme.HI : Theme.C3) : Theme.C1;
            if (i == 5) c.icon(Icon.ARROW_L, bx + 3, by + 3 + sh, fg);
            else if (i == 6) c.icon(Icon.ARROW_R, bx + 3, by + 3 + sh, fg);
            else c.text(LABELS[i], bx + 4, by + 3 + sh, fg);
            if (i == 7) c.fill(bx + 2, by + TOOL_H - 4, BTN - 4, 2, pendColor == 0 ? Theme.C3 : (0xFF000000 | pendColor));
            if (i == 8) c.fill(bx + 2, by + TOOL_H - 4, BTN - 4, 2, pendHl == 0 ? Theme.C1 : (0xFF000000 | pendHl));
        }
    }

    // palette popup geometry
    private int popX() { return x + 2; }
    private int popY() { return y + TOOL_H + 1; }
    private static final int POP_W = 112, POP_H = 76;

    private void renderPalette(Canvas c, int mx, int my) {
        int px = popX(), py = popY();
        PixelFrame.panel(c, px, py, POP_W, POP_H, false);
        c.text(pop == Pop.TEXT ? "TEXT COLOR" : "HIGHLIGHT", px + 4, py + 3, Theme.C2);
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = px + 4 + (i % 6) * 17, sy = py + 14 + (i / 6) * 13;
            c.fill(sx, sy, 15, 11, 0xFF000000 | PALETTE[i]);
            c.outline(sx, sy, 15, 11, Theme.C1);
        }
        // recent row
        c.text("RECENT", px + 4, py + 41, Theme.C2);
        for (int i = 0; i < 8; i++) {
            int sx = px + 4 + i * 13, sy = py + 51;
            if (i < recentCount) c.fill(sx, sy, 11, 9, 0xFF000000 | RECENT[i]);
            c.outline(sx, sy, 11, 9, Theme.C1);
        }
        // hex field + none
        int hy = py + 62;
        c.fill(px + 4, hy, 62, 11, Theme.BG);
        c.outline(px + 4, hy, 62, 11, hexInvalid ? Theme.WARN : (hexFocus ? Theme.C3 : Theme.C1));
        String shown = hex.length() == 0 && !hexFocus ? "#RRGGBB" : hex.toString();
        c.text(shown, px + 7, hy + 2, hex.length() == 0 ? Theme.C1 : (hexInvalid ? Theme.WARN : Theme.C3));
        if (hexFocus && ((System.currentTimeMillis() / 500L) & 1L) == 0L) c.fill(px + 7 + c.textWidth(hex.toString()) + 1, hy + 2, 1, 7, Theme.HI);
        PixelFrame.button(c, px + 70, hy, 38, 11, false, mx >= px + 70 && mx < px + 108 && my >= hy && my < hy + 11, true);
        c.text("NONE", px + 75, hy + 2, Theme.C3);
    }

    // ------------------------------------------------------------------ mouse
    private int posAt(int mx, int my) {
        int l = scrollLine + Math.max(0, (my - textTop()) / LINE_H);
        l = Math.max(0, Math.min(lineCount - 1, l));
        int rel = mx - (x + 5);
        int s = lineStart[l], e = lineEnd[l];
        for (int k = s; k < e; k++) {
            int cw = (k + 1 < e ? charX[k + 1] : lineW[l]) - charX[k];
            if (rel < charX[k] + cw / 2) return k;
        }
        boolean soft = e < doc.length() && doc.charAt(e) != '\n';
        return soft ? Math.max(s, e - 1) : e;
    }

    private boolean inPopup(int mx, int my) { return pop != Pop.NONE && mx >= popX() && mx < popX() + POP_W && my >= popY() && my < popY() + POP_H; }

    @Override
    public boolean mouseClicked(int mx, int my, int b) {
        if (!visible || b != 0) return false;
        if (pop != Pop.NONE) {
            if (inPopup(mx, my)) { popupClick(mx, my); return true; }
            pop = Pop.NONE; hexFocus = false;
        }
        if (!contains(mx, my)) return false;
        if (my < y + TOOL_H) { toolbarClick(mx); return true; }
        focused = true;
        long now = System.currentTimeMillis();
        boolean same = now - lastClickMs < 350 && Math.abs(mx - lastClickX) <= 2 && Math.abs(my - lastClickY) <= 2;
        clickCount = same ? Math.min(3, clickCount + 1) : 1;
        lastClickMs = now; lastClickX = mx; lastClickY = my;
        if (lineCount == 0) return true;
        int pos = posAt(mx, my);
        if (clickCount == 1) {
            caret = pos; if (!Modifiers.shift) anchor = pos;
            dragging = true;
        } else if (clickCount == 2) {
            int s = pos, e = pos, n = doc.length();
            while (s > 0 && isWord(doc.charAt(s - 1))) s--;
            while (e < n && isWord(doc.charAt(e))) e++;
            anchor = s; caret = e;
        } else {
            int l = lineOf(pos);
            anchor = lineStart[l]; caret = lineEnd[l];
        }
        syncPending(); ensureCaretVisible = true;
        return true;
    }

    private static boolean isWord(char ch) { return Character.isLetterOrDigit(ch) || ch == '_'; }

    @Override public boolean mouseDragged(int mx, int my, int b) {
        if (!dragging || lineCount == 0) return false;
        caret = posAt(mx, my);
        ensureCaretVisible = true;
        return true;
    }

    @Override public boolean mouseReleased(int mx, int my, int b) { boolean was = dragging; dragging = false; if (was) syncPending(); return was; }

    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (!contains(mx, my)) return false;
        int maxScroll = Math.max(0, lineCount - visibleLines());
        scrollLine = Math.max(0, Math.min(maxScroll, scrollLine - (int) Math.signum(amount) * 2));
        return true;
    }

    private void toolbarClick(int mx) {
        for (int i = 0; i < LABELS.length; i++) {
            if (mx >= btnX(i) && mx < btnX(i) + BTN) {
                UiSounds.click();
                switch (i) {
                    case 0 -> applyFormat(RichText.BOLD);
                    case 1 -> applyFormat(RichText.ITALIC);
                    case 2 -> applyFormat(RichText.UNDERLINE);
                    case 3 -> applyFormat(RichText.STRIKE);
                    case 4 -> clearFormatting();
                    case 5 -> doUndo();
                    case 6 -> doRedo();
                    case 7 -> { pop = pop == Pop.TEXT ? Pop.NONE : Pop.TEXT; hex.setLength(0); hexInvalid = false; hexFocus = false; }
                    default -> { pop = pop == Pop.HIGHLIGHT ? Pop.NONE : Pop.HIGHLIGHT; hex.setLength(0); hexInvalid = false; hexFocus = false; }
                }
                focused = true;
                return;
            }
        }
    }

    private void popupClick(int mx, int my) {
        int px = popX(), py = popY();
        boolean hl = pop == Pop.HIGHLIGHT;
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = px + 4 + (i % 6) * 17, sy = py + 14 + (i / 6) * 13;
            if (mx >= sx && mx < sx + 15 && my >= sy && my < sy + 11) { applyColor(PALETTE[i], hl); UiSounds.click(); pop = Pop.NONE; return; }
        }
        for (int i = 0; i < recentCount; i++) {
            int sx = px + 4 + i * 13, sy = py + 51;
            if (mx >= sx && mx < sx + 11 && my >= sy && my < sy + 9) { applyColor(RECENT[i], hl); UiSounds.click(); pop = Pop.NONE; return; }
        }
        int hy = py + 62;
        if (my >= hy && my < hy + 11) {
            if (mx >= px + 70 && mx < px + 108) { applyColor(0, hl); UiSounds.click(); pop = Pop.NONE; hexFocus = false; }
            else if (mx >= px + 4 && mx < px + 66) { hexFocus = true; }
        }
    }

    // ------------------------------------------------------------------ keyboard
    private void move(int newCaret) {
        caret = Math.max(0, Math.min(doc.length(), newCaret));
        if (!Modifiers.shift) anchor = caret;
        syncPending(); ensureCaretVisible = true;
    }

    @Override
    public boolean keyPressed(int key) {
        if (!focused) return false;
        if (hexFocus) {
            if (key == K_ESC) { hexFocus = false; return true; }
            if (key == K_BACKSPACE && hex.length() > 0) { hex.setLength(hex.length() - 1); hexInvalid = false; return true; }
            if (key == K_ENTER || key == K_KPENTER) {
                int rgb = RichText.parseHex(hex.toString());
                if (rgb < 0) { hexInvalid = true; UiSounds.error(); }
                else { applyColor(rgb, pop == Pop.HIGHLIGHT); pop = Pop.NONE; hexFocus = false; hex.setLength(0); hexInvalid = false; }
                return true;
            }
            return true;
        }
        if (pop != Pop.NONE && key == K_ESC) { pop = Pop.NONE; return true; }
        boolean ctrl = Modifiers.ctrl, shift = Modifiers.shift;
        if (ctrl) {
            switch (key) {
                case K_B -> { applyFormat(RichText.BOLD); return true; }
                case K_I -> { applyFormat(RichText.ITALIC); return true; }
                case K_U -> { applyFormat(RichText.UNDERLINE); return true; }
                case K_S -> { if (shift) { applyFormat(RichText.STRIKE); } return true; }
                case K_Z -> { if (shift) doRedo(); else doUndo(); return true; }
                case K_Y -> { doRedo(); return true; }
                case K_A -> { anchor = 0; caret = doc.length(); return true; }
                case K_C -> { copySel(); return true; }
                case K_X -> { if (hasSel()) { copySel(); pushUndo(); deleteSelection(); edited(); syncPending(); ensureCaretVisible = true; } return true; }
                case K_V -> {
                    String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
                    if (clip != null && !clip.isEmpty()) typeText(clip, false);
                    return true;
                }
                default -> { return false; }
            }
        }
        switch (key) {
            case K_LEFT -> { move(!shift && hasSel() ? selStart() : caret - 1); return true; }
            case K_RIGHT -> { move(!shift && hasSel() ? selEnd() : caret + 1); return true; }
            case K_HOME -> { move(lineStart[lineOf(caret)]); return true; }
            case K_END -> { move(lineEnd[lineOf(caret)]); return true; }
            case K_UP, K_DOWN -> {
                if (lineCount == 0) return true;
                int l = lineOf(caret), nl = key == K_UP ? l - 1 : l + 1;
                if (nl < 0) { move(0); return true; }
                if (nl >= lineCount) { move(doc.length()); return true; }
                int rel = charX[Math.min(caret, doc.length())];
                int best = lineStart[nl];
                for (int k = lineStart[nl]; k <= lineEnd[nl]; k++) {
                    int kx = k < lineEnd[nl] ? charX[k] : lineW[nl];
                    if (kx <= rel) best = k;
                }
                boolean soft = lineEnd[nl] < doc.length() && doc.charAt(lineEnd[nl]) != '\n';
                if (soft && best >= lineEnd[nl]) best = Math.max(lineStart[nl], lineEnd[nl] - 1);
                move(best);
                return true;
            }
            case K_BACKSPACE -> {
                if (hasSel()) { pushUndo(); deleteSelection(); }
                else if (caret > 0) { pushUndo(); doc.delete(caret - 1, caret); caret--; anchor = caret; }
                else return true;
                edited(); syncPending(); ensureCaretVisible = true; return true;
            }
            case K_DELETE -> {
                if (hasSel()) { pushUndo(); deleteSelection(); }
                else if (caret < doc.length()) { pushUndo(); doc.delete(caret, caret + 1); }
                else return true;
                edited(); syncPending(); ensureCaretVisible = true; return true;
            }
            case K_ENTER, K_KPENTER -> { typeText("\n", false); return true; }
            case K_ESC -> { setFocused(false); return true; }
            default -> { return false; }
        }
    }

    @Override
    public boolean charTyped(int cp) {
        if (!focused) return false;
        if (hexFocus) {
            char ch = (char) cp;
            if (hex.length() < 7 && (ch == '#' || Character.digit(ch, 16) >= 0)) { hex.append(Character.toUpperCase(ch)); hexInvalid = false; }
            return true;
        }
        if (Modifiers.ctrl || cp < 32 || cp == 127) return false;
        typeText(new String(Character.toChars(cp)), true);
        return true;
    }
}
