package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.color.PipColors;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * HSV square + hue slider, validated hex field, RGB number fields, before/after swatch, copy/paste,
 * recent colors (last 8), presets and reset. Colors apply live through {@code onApply}.
 * Cell-based (4px) square so it stays pixel-stepped and costs 576 fills; colors are cached until the hue changes.
 */
public final class ColorPicker extends Widget {
    private static final int SQ = 24, CELL = 4, SQ_PX = SQ * CELL;   // 96x96 square
    private enum Focus { NONE, HEX, R, G, B }

    private final IntConsumer onApply;
    private int defaultRgb;
    private int before, current;
    private float hue, sat, val;
    private final int[] cache = new int[SQ * SQ];
    private float cachedHue = -1;
    private Focus focus = Focus.NONE;
    private final StringBuilder buf = new StringBuilder();
    private boolean hexInvalid;
    private int drag;   // 0 none, 1 square, 2 hue

    public ColorPicker(int x, int y, int initial, int defaultRgb, IntConsumer onApply) {
        super(x, y, 268, 128);
        this.onApply = onApply; this.defaultRgb = defaultRgb;
        setColor(initial);
    }

    /** Switches the picker to another target color; this value becomes the "before" swatch. */
    public void setColor(int rgb, int defaultRgb) { this.defaultRgb = defaultRgb; setColor(rgb); }

    public void setColor(int rgb) {
        before = current = rgb & 0xFFFFFF;
        float[] hsv = PipColors.rgbToHsv(current);
        hue = hsv[0]; sat = hsv[1]; val = hsv[2];
        focus = Focus.NONE; hexInvalid = false;
    }

    public boolean capturesKeys() { return focus != Focus.NONE; }

    @Override public boolean focusable() { return true; }
    @Override public void setFocused(boolean f) { if (!f) commitField(); if (!f) focus = Focus.NONE; }

    private void apply(int rgb, boolean fromHsv) {
        current = rgb & 0xFFFFFF;
        if (!fromHsv) { float[] hsv = PipColors.rgbToHsv(current); if (hsv[1] > 0 && hsv[2] > 0) hue = hsv[0]; sat = hsv[1]; val = hsv[2]; }
        hexInvalid = false;
        onApply.accept(current);
    }

    private void remember() {
        List<String> r = PipConfig.get().recentColors;
        String hx = PipColors.toHex(current);
        r.remove(hx); r.add(0, hx);
        while (r.size() > 8) r.remove(r.size() - 1);
        PipConfig.markDirty();
    }

    // ------------------------------------------------------------------ layout
    private int sqX() { return x + 4; }
    private int sqY() { return y + 4; }
    private int hueX() { return x + 4 + SQ_PX + 6; }
    private int colX() { return hueX() + 12 + 8; }   // right column

    @Override
    public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x, y, w, h, false);
        if (cachedHue != hue) {
            cachedHue = hue;
            for (int j = 0; j < SQ; j++) for (int i = 0; i < SQ; i++)
                cache[j * SQ + i] = 0xFF000000 | PipColors.hsvToRgb(hue, (i + 0.5f) / SQ, 1f - (j + 0.5f) / SQ);
        }
        int sx = sqX(), sy = sqY();
        for (int j = 0; j < SQ; j++) for (int i = 0; i < SQ; i++) c.fill(sx + i * CELL, sy + j * CELL, CELL, CELL, cache[j * SQ + i]);
        c.outline(sx - 1, sy - 1, SQ_PX + 2, SQ_PX + 2, Theme.C2);
        int cx = sx + Math.round(sat * (SQ_PX - 1)), cy = sy + Math.round((1f - val) * (SQ_PX - 1));
        c.outline(cx - 2, cy - 2, 5, 5, 0xFF000000); c.outline(cx - 1, cy - 1, 3, 3, 0xFFFFFFFF);

        int hx = hueX();
        for (int j = 0; j < SQ; j++) c.fill(hx, sy + j * CELL, 12, CELL, 0xFF000000 | PipColors.hsvToRgb(j * 360f / SQ, 1f, 1f));
        c.outline(hx - 1, sy - 1, 14, SQ_PX + 2, Theme.C2);
        int hy = sy + Math.round(hue / 360f * (SQ_PX - 1));
        c.fill(hx - 3, hy - 1, 18, 3, 0xFFFFFFFF); c.fill(hx - 2, hy, 16, 1, 0xFF000000);

        // right column
        int rx = colX(), ry = y + 4;
        c.text("HEX", rx, ry + 2, Theme.C2);
        boolean hexOn = focus == Focus.HEX;
        field(c, rx + 24, ry, 56, hexOn ? buf.toString() + (blink() ? "_" : "") : PipColors.toHex(current), hexOn, hexOn && hexInvalid);
        String[] ch = {"R", "G", "B"};
        int[] vals = {(current >> 16) & 255, (current >> 8) & 255, current & 255};
        for (int i = 0; i < 3; i++) {
            int fy = ry + 16 + i * 14;
            c.text(ch[i], rx, fy + 2, Theme.C2);
            boolean on = focus.ordinal() == Focus.R.ordinal() + i;
            field(c, rx + 24, fy, 28, on ? buf.toString() + (blink() ? "_" : "") : Integer.toString(vals[i]), on, false);
        }
        // before / after
        int sw = ry + 62;
        c.text("BEFORE", rx, sw, Theme.C1); c.text("AFTER", rx + 44, sw, Theme.C1);
        c.fill(rx, sw + 10, 40, 12, 0xFF000000 | before); c.outline(rx, sw + 10, 40, 12, Theme.C2);
        c.fill(rx + 44, sw + 10, 40, 12, 0xFF000000 | current); c.outline(rx + 44, sw + 10, 40, 12, Theme.C3);
        // buttons
        btn(c, rx + 88, ry, 44, "COPY", mx, my); btn(c, rx + 88, ry + 16, 44, "PASTE", mx, my);
        btn(c, rx + 88, ry + 32, 44, "RESET", mx, my); btn(c, rx + 88, ry + 48, 44, "UNDO", mx, my);

        // presets + recent
        int by = y + 4 + SQ_PX + 6;
        c.text("PRESETS", sx, by + 2, Theme.C1);
        for (int i = 0; i < 4; i++) {
            int px = sx + 48 + i * 22;
            c.fill(px, by, 18, 10, 0xFF000000 | PipColors.PRESET_GLOW[i]); c.outline(px, by, 18, 10, Theme.C2);
        }
        c.text("RECENT", sx + 140, by + 2, Theme.C1);
        List<String> rec = PipConfig.get().recentColors;
        for (int i = 0; i < 8; i++) {
            int px = sx + 180 + i * 6 - 0;
            if (i < rec.size()) { int v = PipColors.parseHex(rec.get(i)); if (v >= 0) c.fill(px - 0, by, 5, 10, 0xFF000000 | v); }
            else c.outline(px, by, 5, 10, Theme.C0);
        }
    }

    private static boolean blink() { return (System.currentTimeMillis() / 400) % 2 == 0; }

    private void field(Canvas c, int fx, int fy, int fw, String t, boolean on, boolean bad) {
        c.fill(fx, fy, fw, 12, Theme.BG);
        c.outline(fx, fy, fw, 12, bad ? Theme.WARN : on ? Theme.HI : Theme.C1);
        c.text(t, fx + 3, fy + 2, bad ? Theme.WARN : Theme.C3);
    }

    private void btn(Canvas c, int bx, int by, int bw, String t, int mx, int my) {
        boolean hot = mx >= bx && mx < bx + bw && my >= by && my < by + 14;
        c.fill(bx, by, bw, 14, hot ? Theme.C1 : Theme.C0);
        c.outline(bx, by, bw, 14, hot ? Theme.C3 : Theme.C1);
        c.text(t, bx + (bw - t.length() * 6) / 2 + 1, by + 3, Theme.C3);
    }

    // ------------------------------------------------------------------ input
    private static boolean in(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override public boolean contains(int mx, int my) { return visible && in(mx, my, x, y, w, h); }

    @Override
    public boolean mouseClicked(int mx, int my, int b) {
        if (!contains(mx, my) || b != 0) return false;
        int sx = sqX(), sy = sqY(), hx = hueX(), rx = colX(), ry = y + 4;
        if (in(mx, my, sx, sy, SQ_PX, SQ_PX)) { commitField(); focus = Focus.NONE; drag = 1; dragTo(mx, my); return true; }
        if (in(mx, my, hx - 2, sy, 16, SQ_PX)) { commitField(); focus = Focus.NONE; drag = 2; dragTo(mx, my); return true; }
        if (in(mx, my, rx + 24, ry, 56, 12)) { startEdit(Focus.HEX, PipColors.toHex(current)); return true; }
        for (int i = 0; i < 3; i++) if (in(mx, my, rx + 24, ry + 16 + i * 14, 28, 12))
            { startEdit(Focus.values()[Focus.R.ordinal() + i], Integer.toString((current >> (16 - 8 * i)) & 255)); return true; }
        if (in(mx, my, rx + 88, ry, 44, 14)) { UiSounds.click(); Minecraft.getInstance().keyboardHandler.setClipboard(PipColors.toHex(current)); return true; }
        if (in(mx, my, rx + 88, ry + 16, 44, 14)) { UiSounds.click(); paste(); return true; }
        if (in(mx, my, rx + 88, ry + 32, 44, 14)) { UiSounds.click(); apply(defaultRgb, false); remember(); return true; }
        if (in(mx, my, rx + 88, ry + 48, 44, 14)) { UiSounds.click(); apply(before, false); return true; }
        int by = y + 4 + SQ_PX + 6;
        for (int i = 0; i < 4; i++) if (in(mx, my, sx + 48 + i * 22, by, 18, 10)) { UiSounds.click(); apply(PipColors.PRESET_GLOW[i], false); remember(); return true; }
        List<String> rec = PipConfig.get().recentColors;
        for (int i = 0; i < Math.min(8, rec.size()); i++) if (in(mx, my, sx + 180 + i * 6, by, 5, 10)) {
            int v = PipColors.parseHex(rec.get(i)); if (v >= 0) { UiSounds.click(); apply(v, false); }
            return true;
        }
        commitField(); focus = Focus.NONE;
        return true;
    }

    private void startEdit(Focus f, String initial) { commitField(); focus = f; buf.setLength(0); buf.append(initial); hexInvalid = false; }

    private void dragTo(int mx, int my) {
        if (drag == 1) {
            sat = clamp01((mx - sqX()) / (float) (SQ_PX - 1));
            val = 1f - clamp01((my - sqY()) / (float) (SQ_PX - 1));
            apply(PipColors.hsvToRgb(hue, sat, val), true);
        } else if (drag == 2) {
            hue = clamp01((my - sqY()) / (float) (SQ_PX - 1)) * 359.99f;
            apply(PipColors.hsvToRgb(hue, sat, val), true);
        }
    }

    private static float clamp01(float v) { return v < 0 ? 0 : Math.min(1, v); }

    @Override public boolean mouseDragged(int mx, int my, int b) { if (drag != 0) { dragTo(mx, my); return true; } return false; }
    @Override public boolean mouseReleased(int mx, int my, int b) { if (drag != 0) { drag = 0; UiSounds.blip(); remember(); return true; } return false; }

    private void paste() {
        String clip;
        try { clip = Minecraft.getInstance().keyboardHandler.getClipboard(); } catch (RuntimeException e) { return; }
        int v = PipColors.parseHex(clip == null ? null : clip.trim());
        if (v >= 0) { apply(v, false); remember(); } else UiSounds.error();
    }

    private void commitField() {
        if (focus == Focus.NONE) return;
        String t = buf.toString();
        if (focus == Focus.HEX) {
            int v = PipColors.parseHex(t);
            if (v >= 0) { apply(v, false); remember(); } else hexInvalid = true;   // invalid: red state, nothing applied
            if (v < 0) { focus = Focus.HEX; return; }
        } else {
            try {
                int n = Math.max(0, Math.min(255, Integer.parseInt(t.isEmpty() ? "0" : t)));
                int sh = 16 - 8 * (focus.ordinal() - Focus.R.ordinal());
                apply((current & ~(255 << sh)) | (n << sh), false);
                remember();
            } catch (NumberFormatException ignored) { }
        }
        focus = Focus.NONE;
    }

    @Override
    public boolean keyPressed(int key) {
        if (focus == Focus.NONE) return false;
        if (key == 257 || key == 335) { commitField(); return true; }        // GLFW_KEY_ENTER / KP_ENTER
        if (key == 256) { focus = Focus.NONE; hexInvalid = false; return true; }  // Esc cancels edit
        if (key == 259 && buf.length() > 0) { buf.setLength(buf.length() - 1); hexInvalid = false; return true; }  // backspace
        if (key == 86 && Modifiers.ctrl) { paste(); focus = Focus.NONE; return true; }  // Ctrl+V
        if (focus != Focus.HEX && (key == 265 || key == 264)) {               // up/down nudges a channel
            int sh = 16 - 8 * (focus.ordinal() - Focus.R.ordinal());
            int n = Math.max(0, Math.min(255, ((current >> sh) & 255) + (key == 265 ? 1 : -1)));
            apply((current & ~(255 << sh)) | (n << sh), false);
            buf.setLength(0); buf.append(n);
        }
        return true;
    }

    @Override
    public boolean charTyped(int cp) {
        if (focus == Focus.NONE) return false;
        char ch = (char) cp;
        if (focus == Focus.HEX) {
            if (buf.length() == 0 && ch != '#') buf.append('#');
            if (buf.length() < 7 && (ch == '#' && buf.length() == 0 || Character.digit(ch, 16) >= 0)) buf.append(Character.toUpperCase(ch));
            hexInvalid = false;
        } else if (Character.isDigit(ch) && buf.length() < 3) buf.append(ch);
        return true;
    }
}
