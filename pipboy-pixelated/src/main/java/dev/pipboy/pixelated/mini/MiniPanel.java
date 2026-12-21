package dev.pipboy.pixelated.mini;

import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.danger.LedStyle;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.page.MapPage;
import dev.pipboy.pixelated.radio.RadioPlayer;
import dev.pipboy.pixelated.radio.Track;
import dev.pipboy.pixelated.screen.Nav;
import dev.pipboy.pixelated.screen.PipBoyScreen;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;

/**
 * Compact device panel shown beside the survival and creative inventory. Attached only while such a screen is open,
 * so it costs nothing otherwise. Reuses the Canvas, Theme, map sampler and radio state of the full UI.
 */
public final class MiniPanel {
    private MiniPanel() {}

    private static final String[] TABS = {"STAT", "ITEM", "MAP", "DATA", "RAD"};
    private static final Canvas CANVAS = new Canvas();
    private static int px, py;
    private static boolean placed;
    private static Screen screen;
    private static long lastDraw;

    public static void attach(Screen s) { screen = s; placed = false; }
    public static void detach() { screen = null; placed = false; }

    private static int intField(Screen s, String name, int fallback) {
        try {
            for (Class<?> k = s.getClass(); k != null; k = k.getSuperclass()) {
                try { Field f = k.getDeclaredField(name); f.setAccessible(true); return f.getInt(s); } catch (NoSuchFieldException ignored) { /* climb */ }
            }
        } catch (Throwable ignored) { /* fallback */ }
        return fallback;
    }

    private static boolean recipeBookOpen(Screen s) {
        try {
            for (Class<?> k = s.getClass(); k != null; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) {
                if (f.getType().getSimpleName().contains("RecipeBook")) {
                    f.setAccessible(true); Object o = f.get(s);
                    if (o != null) { Object v = o.getClass().getMethod("isVisible").invoke(o); if (v instanceof Boolean b && b) return true; }
                }
            }
        } catch (Throwable ignored) { /* assume closed */ }
        return false;
    }

    private static boolean place(Screen s) {
        PipConfig c = PipConfig.get();
        if (!c.miniEnabled) return false;
        LocalPlayer p = Minecraft.getInstance().player;
        int sw = s.width, sh = s.height;
        int iw = intField(s, "imageWidth", 176), ih = intField(s, "imageHeight", 166);
        int gl = intField(s, "leftPos", (sw - iw) / 2), gt = intField(s, "topPos", (sh - ih) / 2);
        boolean effects = p != null && !p.getActiveEffects().isEmpty();
        boolean book = recipeBookOpen(s);
        int[] at = MiniLayout.place(sw, sh, gl, gt, iw, ih, c.miniSide == 1, effects || book, false);
        if (at == null) return false;
        px = at[0]; py = at[1];
        return true;
    }

    private static boolean ready() {
        if (screen == null) return false;
        if (!placed) { if (!place(screen)) return false; placed = true; }
        return true;
    }

    // ------------------------------------------------------------------ render

    public static void render(GuiGraphicsExtractor g, int mx, int my) {
        if (screen == null) return;
        placed = false;      // re-evaluate each frame: the recipe book and effects list can open at any time
        if (!ready()) return;
        PipConfig cfg = PipConfig.get();
        int tab = Math.max(0, Math.min(TABS.length - 1, cfg.miniTab));
        Canvas c = CANVAS;
        c.begin(g, px, py, 1);
        try {
            int w = MiniLayout.PANEL_W, h = MiniLayout.PANEL_H;
            c.fill(0, 0, w, h, Theme.BG);
            PixelFrame.panel(c, 0, 0, w, h, true);
            int lx = mx - px, ly = my - py;
            for (int i = 0; i < TABS.length; i++) {
                int bx = 5 + i * 28;
                boolean sel = i == tab, hv = lx >= bx && lx < bx + 27 && ly >= 4 && ly < 16;
                if (sel) c.fill(bx, 4, 27, 12, Theme.C3);
                else if (hv) c.fill(bx, 4, 27, 12, Theme.C0);
                c.textCentered(TABS[i], bx + 13, 6, sel ? Theme.BG : Theme.C3);
            }
            switch (tab) {
                case 0 -> stat(c);
                case 1 -> items(c, lx, ly);
                case 2 -> MapPage.drawMini(c, 11, 22, 128);
                case 3 -> data(c, lx, ly);
                default -> radio(c, lx, ly);
            }
            boolean hOpen = lx >= 5 && lx < 70 && ly >= h - 18 && ly < h - 5;
            c.fill(5, h - 18, 65, 13, hOpen ? Theme.C3 : Theme.C0);
            c.textCentered("OPEN", 37, h - 15, hOpen ? Theme.BG : Theme.C3);
            boolean hS = lx >= 75 && lx < 145 && ly >= h - 18 && ly < h - 5;
            c.fill(75, h - 18, 70, 13, hS ? Theme.C3 : Theme.C0);
            c.icon(Icon.SEARCH, 78, h - 17, hS ? Theme.BG : Theme.C3);
            c.text("CTRL+K", 96, h - 15, hS ? Theme.BG : Theme.C3);
        } finally { c.end(); }
    }

    private static void stat(Canvas c) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        int y = 24;
        c.text("HP", 8, y, Theme.C2); segBar(c, 24, y, 100, p.getHealth() / Math.max(1f, p.getMaxHealth()), Theme.C3);
        y += 14; c.text("FOOD", 8, y, Theme.C2); segBar(c, 36, y, 88, p.getFoodData().getFoodLevel() / 20f, Theme.C3);
        y += 14; c.text("XP LEVEL " + p.experienceLevel, 8, y, Theme.C3);
        y += 14; c.text("XYZ " + (int) p.getX() + " " + (int) p.getY() + " " + (int) p.getZ(), 8, y, Theme.C3);
        long t = p.level().getDayTime(); int m = (int) (((t + 6000) % 24000) * 1440 / 24000);
        y += 14; c.text(String.format(Locale.ROOT, "%02d:%02d  DAY %d", m / 60, m % 60, t / 24000 + 1), 8, y, Theme.C3);
        int d = ClientStatus.dangerLevel();
        y += 18; LedStyle.draw(c::fill, 8, y, 8, d, Theme.C3);
        c.text(PipConfig.get().dangerLedEnabled ? LedStyle.label(d) + "  " + LedStyle.reason() : "LED OFF", 22, y, LedStyle.color(d, Theme.C3));
    }

    private static void segBar(Canvas c, int x, int y, int w, float frac, int col) {
        int seg = Math.max(1, w / 6);
        int on = Math.round(Math.max(0f, Math.min(1f, frac)) * seg);
        for (int i = 0; i < seg; i++) c.fill(x + i * 6, y, 5, 7, i < on ? col : Theme.C0);
    }

    private static List<String> recent() { return PipConfig.get().recentItems; }

    private static void items(Canvas c, int lx, int ly) {
        c.text("RECENT ITEMS  (CLICK = OPEN)", 8, 22, Theme.C2);
        List<String> r = recent();
        if (r.isEmpty()) { c.text("NONE YET. OPEN THE ITEMS TAB.", 8, 38, Theme.C1); return; }
        for (int i = 0; i < Math.min(9, r.size()); i++) {
            int y = 36 + i * 12;
            boolean hv = lx >= 6 && lx < 144 && ly >= y - 1 && ly < y + 11;
            if (hv) c.fill(6, y - 1, 138, 12, Theme.C0);
            String id = r.get(i), nm = id.substring(id.indexOf(':') + 1).replace('_', ' ').toUpperCase(Locale.ROOT);
            c.text((nm.length() > 22 ? nm.substring(0, 22) : nm), 9, y + 1, hv ? Theme.HI : Theme.C3);
        }
    }

    private static void data(Canvas c, int lx, int ly) {
        c.text("TO-DO  (CLICK = DONE)", 8, 22, Theme.C2);
        int shown = 0;
        for (PipConfig.TodoEntry t : PipConfig.get().tasks) {
            if (shown >= 9) break;
            int y = 36 + shown * 12;
            boolean hv = lx >= 6 && lx < 144 && ly >= y - 1 && ly < y + 11;
            if (hv) c.fill(6, y - 1, 138, 12, Theme.C0);
            c.icon(t.done ? Icon.CHECK_ON : Icon.CHECK_OFF, 8, y - 1, t.done ? Theme.C2 : Theme.C3);
            String s = t.text.length() > 19 ? t.text.substring(0, 19) : t.text;
            c.text(s, 26, y + 1, t.done ? Theme.C1 : hv ? Theme.HI : Theme.C3);
            shown++;
        }
        if (shown == 0) c.text("NO TASKS", 8, 38, Theme.C1);
    }

    private static void radio(Canvas c, int lx, int ly) {
        Track t = RadioPlayer.current();
        String title = t == null ? "NOTHING PLAYING" : t.display();
        c.text(title.length() > 24 ? title.substring(0, 24) : title, 8, 26, Theme.HI);
        long dur = RadioPlayer.durationMs();
        c.fill(8, 42, 134, 3, Theme.C0);
        if (t != null && dur > 0) c.fill(8, 42, (int) (134L * Math.min(dur, RadioPlayer.positionMs()) / dur), 3, Theme.HI);
        String[] lb = {"|<", RadioPlayer.isPlaying() ? "||" : ">", ">|"};
        for (int i = 0; i < 3; i++) {
            int bx = 8 + i * 46; boolean hv = lx >= bx && lx < bx + 42 && ly >= 54 && ly < 70;
            c.fill(bx, 54, 42, 16, hv ? Theme.C3 : Theme.C0);
            c.textCentered(lb[i], bx + 21, 58, hv ? Theme.BG : Theme.C3);
        }
        c.text("VOLUME", 8, 84, Theme.C2);
        segBar(c, 8, 96, 134, PipConfig.get().radioVolume / 10f, Theme.C3);
        c.text("[ - ]  [ + ]  (CLICK BAR ENDS)", 8, 110, Theme.C1);
        if (RadioPlayer.lastError() != null && !RadioPlayer.lastError().isEmpty()) c.text("PLAYER ERROR", 8, 126, Theme.WARN);
    }

    // ------------------------------------------------------------------ input (GUI-scaled coordinates)

    private static boolean inside(double mx, double my) { return mx >= px && mx < px + MiniLayout.PANEL_W && my >= py && my < py + MiniLayout.PANEL_H; }

    /** @return true when the click was consumed. */
    public static boolean click(double mx, double my, int button) {
        if (screen == null || button != 0 || !ready() || !inside(mx, my)) return false;
        int lx = (int) (mx - px), ly = (int) (my - py), h = MiniLayout.PANEL_H;
        PipConfig cfg = PipConfig.get();
        if (ly >= 4 && ly < 16) { for (int i = 0; i < TABS.length; i++) if (lx >= 5 + i * 28 && lx < 32 + i * 28) { cfg.miniTab = i; PipConfig.markDirty(); } return true; }
        if (ly >= h - 18 && ly < h - 5) {
            if (lx >= 5 && lx < 70) openFull(null, "");
            else if (lx >= 75 && lx < 145) openFull("search", "");      // opens the full UI with the existing Ctrl+K overlay (all-tab search is Stage 15)
            return true;
        }
        switch (Math.max(0, Math.min(4, cfg.miniTab))) {
            case 1 -> { int i = (ly - 35) / 12; List<String> r = recent(); if (ly >= 35 && i >= 0 && i < Math.min(9, r.size())) openFull("items", r.get(i)); }
            case 3 -> { int i = (ly - 35) / 12; var ts = cfg.tasks; if (ly >= 35 && i >= 0 && i < Math.min(9, ts.size())) { ts.get(i).done = !ts.get(i).done; PipConfig.markDirty(); } }
            case 4 -> {
                if (ly >= 54 && ly < 70) { int i = (lx - 8) / 46; if (i == 0) RadioPlayer.previous(); else if (i == 1) RadioPlayer.togglePause(); else if (i == 2) RadioPlayer.next(); }
                else if (ly >= 92 && ly < 106) { cfg.radioVolume = Math.max(0, Math.min(10, cfg.radioVolume + (lx < 75 ? -1 : 1))); RadioPlayer.applySettings(); PipConfig.markDirty(); }
            }
            default -> { }
        }
        return true;
    }

    public static boolean scroll(double mx, double my, double dy) {
        if (screen == null || !ready() || !inside(mx, my) || dy == 0) return false;
        PipConfig cfg = PipConfig.get();
        cfg.miniTab = (cfg.miniTab + (dy < 0 ? 1 : TABS.length - 1)) % TABS.length;
        PipConfig.markDirty();
        return true;
    }

    private static void openFull(String tab, String arg) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreenAndShow(new PipBoyScreen());
        if (tab != null) Nav.request(tab, arg);
    }
}
