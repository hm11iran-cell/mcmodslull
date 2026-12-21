package dev.pipboy.pixelated.onboard;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.render.ModelPreview;
import dev.pipboy.pixelated.render.WristDeviceModel;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * First-run guide drawn over the device screen (480x360 virtual): welcome, choose a model (hover shows it on the arm and as a
 * preview), choose a theme (hover recolors everything live), then a short highlighted tour of the UI.
 * Original text and layout. Esc skips; the choices made so far are kept.
 */
public final class Onboarding {
    private static final String[] MODEL_DESC = {"CLASSIC. BULKY, WITH KNOBS AND A SHORT ANTENNA.", "LIGHT AND LOW PROFILE. FEWER BUTTONS.", "SLEEK GLASS FACE WITH THIN LIGHT LINES."};
    private static final String[] TOUR_TEXT = {
            "TABS. CLICK ONE, OR TURN THE MOUSE WHEEL OVER THE SCREEN. NUMBER KEYS JUMP STRAIGHT TO A TAB.",
            "SHORTCUTS. PRESS CTRL+K TO SEARCH EVERYTHING: ITEMS, WAYPOINTS, NOTES, GUIDE PAGES AND SETTINGS. ESC CLOSES THE DEVICE.",
            "PAGES. STAT SHOWS YOUR STATE, ITEMS AND ENCH EXPLAIN THINGS, MAP REMEMBERS WHERE YOU WENT, DATA KEEPS NOTES AND TO-DOS, GAMES ARE FOR BREAKS.",
            "STATUS BAR. HEALTH, CLOCK AND PERFORMANCE LIVE HERE. EVERYTHING CAN BE CHANGED LATER IN SET. HAVE FUN, ALONE OR WITH FRIENDS."};
    // target rects of the tour {x, y, w, h}
    private static final int[][] TOUR_RECT = {{8, 6, 464, 18}, {8, 26, 464, 14}, {8, 44, 464, Layout.VIRTUAL_H - 44 - 28}, {8, Layout.VIRTUAL_H - 24, 464, 20}};
    private static final int[] TOUR_BOX_Y = {40, 60, 120, 190};

    private final OnboardFlow flow;
    private final Theme.Preset[] presets = Theme.Preset.values();
    private final int[] rx = new int[16], ry = new int[16], rw = new int[16], rh = new int[16], rid = new int[16];
    private int rects;
    private static final int B_NEXT = 100, B_BACK = 101, B_SKIP = 102, B_MODEL = 0, B_THEME = 10;   // B_MODEL+i, B_THEME+i

    public Onboarding() {
        PipConfig c = PipConfig.get();
        int start = 0; for (int i = 0; i < presets.length; i++) if (presets[i] == Theme.preset()) start = i;
        flow = new OnboardFlow(presets.length, c.modelVariant, start);
    }

    public boolean active() { return !flow.done(); }

    // ------------------------------------------------------------------ input
    public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0) return true;
        for (int i = rects - 1; i >= 0; i--) if (mx >= rx[i] && mx < rx[i] + rw[i] && my >= ry[i] && my < ry[i] + rh[i]) { act(rid[i]); return true; }
        return true;
    }

    public boolean keyPressed(int key) {
        switch (key) {
            case 256 -> act(B_SKIP);                       // Esc
            case 257, 335, 262 -> act(B_NEXT);             // Enter, keypad Enter, Right
            case 263 -> act(B_BACK);                       // Left
            default -> { }
        }
        return true;
    }

    private void act(int id) {
        if (id == B_NEXT) flow.next();
        else if (id == B_BACK) flow.back();
        else if (id == B_SKIP) flow.skip();
        else if (id >= B_THEME && id < B_THEME + 10) { flow.chooseTheme(id - B_THEME); Theme.set(presets[flow.theme()]); }
        else if (id >= B_MODEL && id < B_MODEL + 3) flow.chooseModel(id - B_MODEL);
        if (flow.done()) finish();
    }

    private void finish() {
        PipConfig c = PipConfig.get();
        c.modelVariant = flow.model();
        Theme.Preset p = presets[flow.theme()];
        Theme.set(p); c.preset = p.name(); c.customGlow = false;
        c.onboardingDone = true;
        WristDeviceModel.previewVariant = -1;
        PipConfig.markDirty();
    }

    // ------------------------------------------------------------------ drawing
    private void rect(Canvas c, int mx, int my, int x, int y, int w, int h, String label, int id, boolean selected) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        c.fill(x, y, w, h, selected ? Theme.C1 : hov ? Theme.C0 : Theme.BG);
        c.outline(x, y, w, h, selected || hov ? Theme.HI : Theme.C2);
        c.text(label, x + (w - c.textWidth(label)) / 2, y + (h - 8) / 2 + 1, selected || hov ? Theme.HI : Theme.C3);
        if (rects < rx.length) { rx[rects] = x; ry[rects] = y; rw[rects] = w; rh[rects] = h; rid[rects] = id; rects++; }
    }

    private void hit(int x, int y, int w, int h, int id) { if (rects < rx.length) { rx[rects] = x; ry[rects] = y; rw[rects] = w; rh[rects] = h; rid[rects] = id; rects++; } }

    public void render(Canvas c, int mx, int my, long now) {
        if (flow.done()) return;
        rects = 0;
        OnboardFlow.Step st = flow.step();
        boolean modelStep = st == OnboardFlow.Step.MODEL, themeStep = st == OnboardFlow.Step.THEME;
        PipConfig cfg = PipConfig.get();
        int hm = -1, ht = -1;

        if (flow.isTour()) { renderTour(c, mx, my, now); return; }
        c.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, 0xC0000000);
        c.vignette(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, 60, 0x000000, 150);
        int px = 60, py = 56, pw = 360, ph = 248;
        PixelFrame.panel(c, px, py, pw, ph, true);
        c.text("PIP-BOY SETUP  " + flow.number() + "/" + flow.total(), px + 12, py + 10, Theme.C2);

        if (st == OnboardFlow.Step.WELCOME) {
            c.textCentered("WELCOME TO YOUR PIP-BOY PIXELATED", px + pw / 2, py + 44, Theme.HI);
            String[] lines = c.wrap("THIS SHORT GUIDE LETS YOU PICK HOW YOUR DEVICE LOOKS, THEN SHOWS YOU AROUND. IT TAKES ABOUT A MINUTE. PRESS ESC TO SKIP AT ANY TIME. YOU CAN PLAY IT AGAIN FROM SET > ABOUT.", pw - 40, 8);
            for (int i = 0; i < lines.length; i++) c.text(lines[i], px + 20, py + 76 + i * 11, Theme.C3);
            rect(c, mx, my, px + 20, py + ph - 34, 100, 20, "START", B_NEXT, false);
            rect(c, mx, my, px + pw - 120, py + ph - 34, 100, 20, "SKIP", B_SKIP, false);
        } else if (modelStep) {
            c.textCentered("CHOOSE YOUR MODEL", px + pw / 2, py + 30, Theme.HI);
            int cw = 104, ch = 150, gap = 8, x0 = px + (pw - (3 * cw + 2 * gap)) / 2, cy = py + 48;
            for (int i = 0; i < 3; i++) {
                int cx = x0 + i * (cw + gap);
                boolean hov = mx >= cx && mx < cx + cw && my >= cy && my < cy + ch;
                if (hov) hm = i;
                boolean sel = flow.model() == i;
                c.fill(cx, cy, cw, ch, sel ? Theme.C0 : Theme.BG);
                c.outline(cx, cy, cw, ch, sel || hov ? Theme.HI : Theme.C1);
                ModelPreview.draw(c, cx + 16, cy + 8, i, cfg.primaryColor, cfg.secondaryColor, cfg.glowColor);
                c.textCentered(WristDeviceModel.VARIANT_NAMES[i], cx + cw / 2, cy + 74, sel || hov ? Theme.HI : Theme.C3);
                String[] d = c.wrap(MODEL_DESC[i], cw - 12, 4);
                for (int k = 0; k < d.length; k++) c.text(d[k], cx + 6, cy + 90 + k * 10, Theme.C2);
                if (sel) c.textCentered("[ CHOSEN ]", cx + cw / 2, cy + ch - 12, Theme.HI);
                hit(cx, cy, cw, ch, B_MODEL + i);
            }
            c.textCentered("HOVER TO SEE IT ON YOUR ARM. CLICK TO CHOOSE.", px + pw / 2, py + 206, Theme.C2);
        } else if (themeStep) {
            c.textCentered("CHOOSE YOUR THEME", px + pw / 2, py + 30, Theme.HI);
            for (int i = 0; i < presets.length; i++) {
                int by = py + 48 + i * 24;
                boolean hov = mx >= px + 20 && mx < px + 180 && my >= by && my < by + 20;
                if (hov) ht = i;
                rect(c, mx, my, px + 20, by, 160, 20, presets[i].label, B_THEME + i, flow.theme() == i);
            }
            // live sample of the theme being looked at (all colors on screen also follow it)
            Theme.Preset sp = presets[ht >= 0 ? ht : flow.theme()];
            int sx = px + 196, sy = py + 48;
            c.fill(sx, sy, 144, 110, sp.bg); c.outline(sx, sy, 144, 110, sp.c1);
            int[] ramp = {sp.c0, sp.c1, sp.c2, sp.c3, sp.hi};
            for (int i = 0; i < 5; i++) c.fill(sx + 8 + i * 26, sy + 8, 22, 14, ramp[i]);
            c.text("HP 20/20  STAT OK", sx + 8, sy + 34, sp.c3);
            c.text("> SEARCH, MAP, NOTES", sx + 8, sy + 48, sp.c2);
            c.text("WARNING", sx + 8, sy + 62, Theme.WARN);
            c.fill(sx + 8, sy + 78, 60, 16, sp.c0); c.outline(sx + 8, sy + 78, 60, 16, sp.hi); c.text("BUTTON", sx + 18, sy + 83, sp.hi);
            c.textCentered("THE WHOLE SCREEN FOLLOWS WHAT YOU POINT AT.", px + pw / 2, py + 206, Theme.C2);
        }
        if (st != OnboardFlow.Step.WELCOME) {
            rect(c, mx, my, px + 20, py + ph - 30, 80, 18, "BACK", B_BACK, false);
            rect(c, mx, my, px + pw / 2 - 40, py + ph - 30, 80, 18, "SKIP", B_SKIP, false);
            rect(c, mx, my, px + pw - 100, py + ph - 30, 80, 18, "NEXT", B_NEXT, false);
        }
        // live previews: arm shows the hovered model, the UI shows the hovered theme
        WristDeviceModel.previewVariant = modelStep ? flow.shownModel() : -1;
        flow.hoverModel(hm); flow.hoverTheme(ht);
        if (themeStep) Theme.set(presets[flow.shownTheme()]);
    }

    private void renderTour(Canvas c, int mx, int my, long now) {
        int i = flow.step().ordinal() - OnboardFlow.Step.TOUR_TABS.ordinal();
        int[] r = TOUR_RECT[i];
        int W = Layout.VIRTUAL_W, H = Layout.VIRTUAL_H, dim = 0xB0000000;
        c.fill(0, 0, W, r[1], dim); c.fill(0, r[1] + r[3], W, H - r[1] - r[3], dim);
        c.fill(0, r[1], r[0], r[3], dim); c.fill(r[0] + r[2], r[1], W - r[0] - r[2], r[3], dim);
        int pulse = (int) (now / 350 % 2);
        c.outline(r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, pulse == 0 ? Theme.HI : Theme.C3);
        c.outline(r[0] - 2, r[1] - 2, r[2] + 4, r[3] + 4, Theme.C1);
        int bw = 330, bh = 92, bx = (W - bw) / 2, by = TOUR_BOX_Y[i];
        PixelFrame.panel(c, bx, by, bw, bh, true);
        c.text("TOUR  " + (i + 1) + "/4", bx + 10, by + 8, Theme.C2);
        String[] lines = c.wrap(TOUR_TEXT[i], bw - 24, 5);
        for (int k = 0; k < lines.length; k++) c.text(lines[k], bx + 12, by + 22 + k * 10, Theme.C3);
        rect(c, mx, my, bx + 10, by + bh - 22, 60, 16, "BACK", B_BACK, false);
        rect(c, mx, my, bx + bw / 2 - 30, by + bh - 22, 60, 16, "SKIP", B_SKIP, false);
        rect(c, mx, my, bx + bw - 70, by + bh - 22, 60, 16, i == 3 ? "FINISH" : "NEXT", B_NEXT, false);
    }
}
