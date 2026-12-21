package dev.pipboy.pixelated.screen;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.WristAnimation;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.ScreenSurface;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.page.*;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Pip-Boy UI shell: tab bar, shortcut row, content page, bottom bar, boot and shutdown animations,
 * and the Ctrl+K search overlay. Everything is drawn at 480x360 with an exact integer scale.
 */
public final class PipBoyScreen extends Screen {
    private static final String[] TAB_NAMES = {"STAT", "ITEMS", "ENCH", "MAP", "DATA", "RADIO", "GAMES", "GUIDE", "SET"};
    private static final Icon[] TAB_ICONS = {Icon.STAT, Icon.ITEMS, Icon.ENCHANT, Icon.MAP, Icon.DATA, Icon.RADIO, Icon.ARCADE, Icon.GUIDE, Icon.SETTINGS};
    private static final int TAB_ITEMS = 1, TAB_ENCHANTS = 2, TAB_MAP = 3, TAB_DATA = 4, TAB_RADIO = 5, TAB_ARCADE = 6, TAB_GUIDE = 7, TAB_SETTINGS = 8;
    private static final int BOOT_MS = 1200, CLOSE_STEPS = 4, CLOSE_STEP_MS = 55;

    private static boolean booted;   // boot animation plays once per game session

    private final Canvas canvas = new Canvas();
    private final ScreenSurface surface = new ScreenSurface();
    private final Tooltip tooltip = new Tooltip();
    private final Transition transition = new Transition();

    private final TabBar tabs;
    private final Page[] pages = new Page[TAB_NAMES.length];
    private final List<Button> shortcuts = new ArrayList<>();
    private final ArcadePage arcade;

    // search overlay
    private boolean searchOpen;
    private final TextField searchField = new TextField(104, 76, 272, "Search everything...");
    private final SearchSource searchSource;
    private final ScrollList searchList;

    private Widget focused;
    private long openedMs = System.currentTimeMillis();
    private boolean booting;
    private final dev.pipboy.pixelated.fx.HackDirector hack = new dev.pipboy.pixelated.fx.HackDirector(System.nanoTime(), this::onHackEvent);
    private dev.pipboy.pixelated.widget.Button rebootBtn;
    private long lastFrameMs;
    private long closeStartMs = -1;
    private dev.pipboy.pixelated.onboard.Onboarding onboard;
    private float hpFrac = 1f;
    private final dev.pipboy.pixelated.perf.FrameProfiler profiler = new dev.pipboy.pixelated.perf.FrameProfiler(240);
    private final dev.pipboy.pixelated.perf.PerfGovernor governor = new dev.pipboy.pixelated.perf.PerfGovernor(10f, 5f, 3000, 10000, 8000);
    private boolean profilerOn, autoPerfApplied;
    private float profP95, profMax; private long profStatsAt;
    private Widget kbFocus;
    private String hpText = "HP --";
    private String clockText = "--:--";
    private final dev.pipboy.pixelated.widget.TabDial dial = new dev.pipboy.pixelated.widget.TabDial();
    private String ownerText = "OWNER: ---";

    public PipBoyScreen() {
        super(Component.literal("Pip-Boy Pixelated"));
        PipConfig.apply();
        booting = PipConfig.get().bootAnimation && !booted;
        booted = true;
        dev.pipboy.pixelated.crt.CrtEffect.resetGovernor();
        if (booting) UiSounds.boot();
        dev.pipboy.pixelated.audio.SoundManager.startHum();
        int[] rr = dev.pipboy.pixelated.fx.HackOverlay.rebootRect();
        rebootBtn = new dev.pipboy.pixelated.widget.Button(rr[0], rr[1], rr[2], rr[3], "[ REBOOT ]", () -> hack.pressReboot());

        tabs = new TabBar(8, 6, 464, TAB_NAMES, TAB_ICONS, i -> { transition.start(); kbFocus = null; onTabChanged(); });

        arcade = new ArcadePage(canvas);
        // SearchSource indexes arcade games, so create it only after ArcadePage exists.
        searchSource = new SearchSource();
        pages[0] = new StatPage();
        pages[TAB_ITEMS] = new ItemsPage();
        pages[TAB_ENCHANTS] = new EnchantsPage();
        pages[TAB_MAP] = new MapPage();
        pages[TAB_DATA] = new DataPage();
        pages[TAB_RADIO] = new RadioPage();
        pages[TAB_ARCADE] = arcade;
        pages[TAB_GUIDE] = new GuidePage();
        pages[TAB_SETTINGS] = new SettingsPage(canvas);

        // shortcut row: icon buttons with keycap hints (Search, Quick Note, Settings, Map, Radio, Items, Close)
        addShortcut("SEARCH", Icon.SEARCH, "Ctrl+K", "Search everything (Ctrl+K)", () -> openSearch());
        addShortcut("NOTE", Icon.NOTE, "N", "Quick note (opens DATA for now)", () -> tabs.select(TAB_DATA));
        addShortcut("SETTINGS", Icon.SETTINGS, "9", "Settings", () -> tabs.select(TAB_SETTINGS));
        addShortcut("MAP", Icon.MAP, "4", "Map", () -> tabs.select(TAB_MAP));
        addShortcut("RADIO", Icon.RADIO, "6", "Radio", () -> tabs.select(TAB_RADIO));
        addShortcut("ITEMS", Icon.ITEMS, "2", "Items", () -> tabs.select(TAB_ITEMS));
        addShortcut("CLOSE", Icon.CLOSE, "Esc", "Close (Esc)", this::onClose);
        for (int i = 0; i < shortcuts.size(); i++) { Button b = shortcuts.get(i); b.x = 8 + i * 67; b.y = 26; b.w = 65; b.h = 14; }

        searchList = new ScrollList(104, 96, 272, 150, searchSource);
        searchList.showStars = false;
        searchList.onActivate = this::activateSearch;
        searchSource.refilter("");

        if (PipConfig.get().reopenLastTab) tabs.active = Math.max(0, Math.min(TAB_NAMES.length - 1, PipConfig.get().lastTab));
        onTabChanged();
        sample(System.currentTimeMillis());
        if (!PipConfig.get().onboardingDone) onboard = new dev.pipboy.pixelated.onboard.Onboarding();
    }

    private void addShortcut(String name, Icon icon, String key, String tip, Runnable r) {
        Button b = new Button(0, 0, 60, 14, "", r).icon(icon).keycap(key);
        b.tooltip = tip;
        shortcuts.add(b);
    }

    private void onTabChanged() {
        PipConfig.get().lastTab = tabs.active;
        PipConfig.markDirty();
        pages[tabs.active].onShow();
        surface.markDirty();
    }

    // ------------------------------------------------------------------ helpers
    private int scale() { return Layout.resolveScale(Layout.SCALE_MODES[PipConfig.get().scaleMode], width, height); }
    private float camX, camY;   // smoothed camera drift in real pixels
    private int originX(int s) { return (width - Layout.VIRTUAL_W * s) / 2 + Math.round(camX); }
    private int originY(int s) { return (height - Layout.VIRTUAL_H * s) / 2 + Math.round(camY); }
    /** Gentle parallax: the whole device drifts a few pixels toward the cursor. Uses raw mouse position, so hit tests never feed back. */
    private void updateCamera(int mouseX, int mouseY, int s, long dtMs) {
        PipConfig c = PipConfig.get();
        float tx = 0, ty = 0;
        if (c.camFollow && !c.reducedMotion && !booting && c.camStrength > 0) {
            float max = c.camStrength * 0.75f * s;
            tx = -Math.max(-1f, Math.min(1f, (mouseX - width / 2f) / (width / 2f))) * max;
            ty = -Math.max(-1f, Math.min(1f, (mouseY - height / 2f) / (height / 2f))) * max;
        }
        float k = 1f - (float) Math.exp(-Math.min(dtMs, 100) / 110.0);
        camX += (tx - camX) * k; camY += (ty - camY) * k;
    }
    private int toVx(double px) { int s = scale(); return Math.floorDiv((int) Math.floor(px) - originX(s), s); }
    private int toVy(double py) { int s = scale(); return Math.floorDiv((int) Math.floor(py) - originY(s), s); }

    private void setFocus(Widget w) {
        if (focused != null) focused.setFocused(false);
        focused = w;
        if (w != null) w.setFocused(true);
    }

    private void sample(long now) {
        LocalPlayer p = minecraft == null ? null : minecraft.player;
        if (p != null) {
            hpText = "HP " + Math.round(p.getHealth()) + "/" + Math.round(p.getMaxHealth());
            hpFrac = p.getMaxHealth() <= 0 ? 1f : Math.max(0f, Math.min(1f, p.getHealth() / p.getMaxHealth()));
            String lbl = PipConfig.get().deviceLabel == null || PipConfig.get().deviceLabel.isBlank() ? p.getName().getString() : PipConfig.get().deviceLabel;
            ownerText = PipConfig.get().showOwner ? "OWNER: " + lbl : "PIP-BOY";
        }
        LocalTime t = LocalTime.now();
        clockText = String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
    }

    private void openSearch() {
        searchOpen = true; searchField.clear(); searchSource.rebuildDynamic(); searchSource.refilter(""); searchList.selected = -1; searchList.offset = 0;
        setFocus(searchField); UiSounds.searchOpen();
    }

    private void closeSearch() { searchOpen = false; setFocus(null); }

    private void activateSearch(int index) {
        int entry = searchSource.entryAt(index);
        int tab = searchSource.tabOf(entry), game = searchSource.gameOf(entry);
        String arg = searchSource.argOf(entry);
        closeSearch();
        tabs.select(tab);
        if (game >= 0) arcade.select(game);
        if (!arg.isEmpty()) pages[tab].onNav(arg);
    }

    @Override public void onClose() {
        if (closeStartMs >= 0) { finishClose(); return; }
        if (booting) { finishClose(); return; }
        closeStartMs = System.currentTimeMillis();
        UiSounds.shutdown();
    }

    private void onHackEvent(dev.pipboy.pixelated.fx.HackDirector.Event e) {
        switch (e) {
            case GLITCH -> dev.pipboy.pixelated.audio.SoundManager.play(dev.pipboy.pixelated.audio.Snd.GLITCH_BURST);
            case STREAMS_START -> dev.pipboy.pixelated.audio.SoundManager.startCodeStream();
            case COMPROMISED -> {
                dev.pipboy.pixelated.audio.SoundManager.startCodeStream();
                dev.pipboy.pixelated.audio.SoundManager.play(dev.pipboy.pixelated.audio.Snd.SYSTEM_COMPROMISED_ALARM);
                dev.pipboy.pixelated.audio.SoundManager.setAlarmActive(true);
            }
            case REBOOT_PRESS -> { dev.pipboy.pixelated.audio.SoundManager.stopCodeStream(); dev.pipboy.pixelated.audio.SoundManager.setAlarmActive(false); dev.pipboy.pixelated.audio.SoundManager.play(dev.pipboy.pixelated.audio.Snd.REBOOT_BUTTON_PRESS); }
            case SMACK -> dev.pipboy.pixelated.audio.SoundManager.play(dev.pipboy.pixelated.audio.Snd.REBOOT_SMACK);
            case REBOOT_DONE -> dev.pipboy.pixelated.audio.SoundManager.play(dev.pipboy.pixelated.audio.Snd.REBOOT_SUCCESS);
        }
    }

    private void finishClose() {
        dev.pipboy.pixelated.audio.SoundManager.stopCodeStream();
        dev.pipboy.pixelated.audio.SoundManager.setAlarmActive(false);
        dev.pipboy.pixelated.audio.SoundManager.stopHum();
        UiSounds.cutBoot();
        arcade.onClose();
        PipConfig.markDirty();
        if (PipConfig.get().showDeviceOnArm) WristAnimation.beginLower();
        else WristAnimation.reset();
        super.onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ render
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        long t0 = System.nanoTime();
        long now = System.currentTimeMillis();
        g.fill(0, 0, width, height, 0xFF000000);
        if (surface.due(now, 4)) sample(now);
        if (searchOpen && searchField.pollDebounced()) { searchSource.refilter(searchField.text.toString()); searchList.offset = 0; searchList.selected = -1; }

        int s = scale();
        updateCamera(mouseX, mouseY, s, lastFrameMs == 0 ? 0 : now - lastFrameMs);
        int vx = toVx(mouseX), vy = toVy(mouseY);
        PipConfig hc = PipConfig.get();
        hack.configure(hc.glitchMinS, hc.glitchMaxS, hc.overloadMinutes, hc.glitchEnabled && !booting, hc.reducedMotion);
        if (!booting) hack.tick(lastFrameMs == 0 ? 0 : now - lastFrameMs);
        lastFrameMs = now;
        int shake = hc.smackShake ? hack.shakePixels() : 0;
        int shx = shake == 0 ? 0 : (int) ((now / 30 % 2 == 0 ? 1 : -1) * shake * s), shy = shake == 0 ? 0 : (int) ((now / 45 % 2 == 0 ? 1 : -1) * shake * s / 2);
        canvas.begin(g, originX(s) + shx, originY(s) + shy, s);
        try {
            canvas.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, Theme.BG);
            canvas.outline(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, Theme.C1);
            if (hc.modelVariant == 2) {   // OVERSEER: hairline inner frame with cut corners
                canvas.outline(3, 3, Layout.VIRTUAL_W - 6, Layout.VIRTUAL_H - 6, Theme.C0);
                for (int k = 0; k < 6; k++) { canvas.px(3 + k, 3, Theme.C3); canvas.px(3, 3 + k, Theme.C3); canvas.px(Layout.VIRTUAL_W - 4 - k, Layout.VIRTUAL_H - 4, Theme.C3); canvas.px(Layout.VIRTUAL_W - 4, Layout.VIRTUAL_H - 4 - k, Theme.C3); }
            }

            if (booting) {
                renderBoot(now);
            } else {
                renderShell(vx, vy);
            }
            if (!booting) {
                dev.pipboy.pixelated.fx.HackOverlay.render(canvas, hack, now);
                if (hack.compromised()) { rebootBtn.enabled = hack.phase() == dev.pipboy.pixelated.fx.HackDirector.Phase.COMPROMISED; rebootBtn.render(canvas, vx, vy); }
            }
            if (!booting) renderVignette(now);
            if (profilerOn && !booting) renderProfiler(now);
            if (!booting && onboard != null) { onboard.render(canvas, vx, vy, now); if (!onboard.active()) onboard = null; }
            dev.pipboy.pixelated.crt.CrtEffect.render(canvas, now, surface.avgFrameMs());
            if (closeStartMs >= 0) renderShutdown(now);
        } finally {
            canvas.end();
        }
        long frameNs = System.nanoTime() - t0;
        surface.recordFrameNanos(frameNs);
        profiler.record(frameNs / 1_000_000f);
        if (hc.autoPerformance && !booting && governor.update((float) surface.avgFrameMs(), now)) {
            hc.performanceMode = governor.on(); autoPerfApplied = governor.on(); PipConfig.markDirty();
        } else if (!hc.autoPerformance) governor.reset();
    }

    private static long now() { return System.currentTimeMillis(); }

    private void renderProfiler(long now) {
        if (now - profStatsAt > 500) { profP95 = profiler.percentile(95); profMax = profiler.max(); profStatsAt = now; }
        int x = Layout.VIRTUAL_W - 150, y = 46, w = 142, rows = 4 + profiler.sections().size();
        canvas.fill(x, y, w, 12 * rows + 18, 0xD0000000); canvas.outline(x, y, w, 12 * rows + 18, Theme.C2);
        canvas.text("PROFILER  CTRL+SHIFT+P", x + 4, y + 4, Theme.HI);
        canvas.text(String.format(Locale.ROOT, "AVG %.2f  P95 %.2f MS", profiler.avg(), profP95), x + 4, y + 16, Theme.C3);
        canvas.text(String.format(Locale.ROOT, "MAX %.2f  ~%d FPS", profMax, Math.round(profiler.fpsEquivalent())), x + 4, y + 28, Theme.C3);
        canvas.text("PERF MODE " + (PipConfig.get().performanceMode ? (autoPerfApplied ? "AUTO ON" : "ON") : "OFF"), x + 4, y + 40, PipConfig.get().performanceMode ? Theme.AMBER_CAUTION : Theme.C2);
        int i = 0;
        for (var e : profiler.sections().entrySet()) { canvas.text(String.format(Locale.ROOT, "%s %.2f", e.getKey(), e.getValue()), x + 4, y + 52 + 12 * i++, Theme.C2); }
    }

    // ---- keyboard focus: Tab / Shift+Tab walk the page's controls in reading order, Enter or Space presses
    private List<Widget> focusList(Page page) {
        List<Widget> out = new ArrayList<>();
        for (Widget w : page.hoverables()) if (w.visible && w.enabled && w.w > 0 && w.h > 0) out.add(w);
        out.sort((a, b) -> a.y / 10 != b.y / 10 ? Integer.compare(a.y / 10, b.y / 10) : Integer.compare(a.x, b.x));
        return out;
    }
    private void cycleFocus(int dir) {
        List<Widget> l = focusList(pages[tabs.active]);
        if (l.isEmpty()) { kbFocus = null; return; }
        int i = l.indexOf(kbFocus);
        kbFocus = l.get(i < 0 ? (dir > 0 ? 0 : l.size() - 1) : (i + dir + l.size()) % l.size());
    }
    private boolean pressFocus(Page page) {
        if (kbFocus == null || !focusList(page).contains(kbFocus)) { kbFocus = null; return false; }
        int cx = kbFocus.x + kbFocus.w / 2, cy = kbFocus.y + kbFocus.h / 2;
        kbFocus.mouseClicked(cx, cy, 0); kbFocus.mouseReleased(cx, cy, 0);
        return true;
    }
    private void drawFocusRing(Page page, long now) {
        if (kbFocus == null) return;
        if (!focusList(page).contains(kbFocus)) { kbFocus = null; return; }
        int c = now / 400 % 2 == 0 ? Theme.HI : Theme.C3;
        canvas.outline(kbFocus.x - 2, kbFocus.y - 2, kbFocus.w + 4, kbFocus.h + 4, c);
        canvas.outline(kbFocus.x - 3, kbFocus.y - 3, kbFocus.w + 6, kbFocus.h + 6, Theme.C1);
    }

    /** Edge darkening that tells you the device state: red pulse at low health, soft red on danger, strong red when compromised. */
    private void renderVignette(long now) {
        PipConfig c = PipConfig.get();
        if (!c.vignette) return;
        boolean calm = c.reducedMotion;
        float pulse = calm ? 0.8f : 0.65f + 0.35f * (float) Math.sin(now / 260.0);
        int alpha = 0, rgb = 0xFF4A3A;
        if (hack.compromised()) alpha = Math.round(190 * (calm ? 0.8f : pulse));
        else if (hpFrac < 0.3f) alpha = Math.round(150 * (1f - hpFrac / 0.3f) * pulse);
        else if (dev.pipboy.pixelated.ClientStatus.dangerLevel() >= 2) alpha = Math.round(70 * pulse);
        else if (dev.pipboy.pixelated.ClientStatus.dangerLevel() == 1) { alpha = 40; rgb = 0xFFC23A; }
        if (alpha > 0) canvas.vignette(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, 42, rgb, alpha);
    }

    /** The dial lives outside the 480x360 screen, so it only shows when the window has room for it at this scale. */
    private boolean dialVisible() {
        return PipConfig.get().showTabDial && originX(scale()) >= dev.pipboy.pixelated.widget.TabDial.margin() * scale();
    }

    private void renderBoot(long now) {
        long el = now - openedMs;
        if (el >= BOOT_MS) { booting = false; return; }
        int cx = Layout.VIRTUAL_W / 2;
        canvas.textCentered("PIP-BOY PIXELATED", cx, 110, Theme.HI);
        canvas.textCentered("PIP = Person Information Processor", cx, 126, Theme.C2);
        canvas.textCentered(ownerText, cx, 146, Theme.C3);
        canvas.textCentered("SYSTEM CHECK", cx, 176, Theme.C3);
        int segs = 24, filled = (int) (segs * Math.min(1f, el / (float) BOOT_MS));
        int bx = cx - segs * 6 / 2;
        for (int i = 0; i < segs; i++) canvas.fill(bx + i * 6, 192, 5, 8, i < filled ? Theme.C3 : Theme.C0);
        canvas.textCentered("PRESS ANY KEY TO SKIP", cx, 330, Theme.C1);
    }

    private void renderShell(int vx, int vy) {
        Nav.Req nav = Nav.take();
        if (nav != null && nav.tab.equals("search")) { openSearch(); nav = null; }
        if (nav != null) {
            int t = switch (nav.tab) { case "items" -> TAB_ITEMS; case "ench" -> TAB_ENCHANTS; case "guide" -> TAB_GUIDE; case "map" -> TAB_MAP; default -> -1; };
            if (t >= 0) { tabs.select(t); pages[t].onNav(nav.arg); }
        }
        Page page = pages[tabs.active];
        tabs.render(canvas, vx, vy);
        if (dialVisible()) { dial.sync(tabs.active, TAB_NAMES.length); dial.render(canvas, vx, vy, tabs.active, TAB_NAMES.length); }
        if (PipConfig.get().shortcutRow) for (int i = 0; i < shortcuts.size(); i++) shortcuts.get(i).render(canvas, vx, vy);
        long pt0 = System.nanoTime();
        page.render(canvas, vx, vy);
        profiler.section("page " + TAB_NAMES[tabs.active], (System.nanoTime() - pt0) / 1_000_000f);
        drawFocusRing(page, now());

        // bottom bar: owner left, hints, live info, LED icon
        int by = Layout.VIRTUAL_H - 20;
        canvas.hline(8, by - 4, Layout.VIRTUAL_W - 16, Theme.C1);
        canvas.text(ownerText, 10, by, Theme.C2);
        canvas.text("TAB: " + TAB_NAMES[tabs.active], 150, by, Theme.C3);
        canvas.text(hpText, 262, by, Theme.C3);
        canvas.text(clockText, 322, by, Theme.C3);
        canvas.text(String.format(Locale.ROOT, "CPU %.2fMS", surface.avgFrameMs()), 366, by, Theme.C1);
        int danger = ClientStatus.dangerLevel();
        if (!PipConfig.get().dangerLedEnabled) canvas.icon(Icon.LED, Layout.VIRTUAL_W - 20, by, Theme.C0);
        else if (dev.pipboy.pixelated.danger.LedStyle.shape(danger) == 0) { if (dev.pipboy.pixelated.danger.LedStyle.lit(danger)) canvas.icon(Icon.LED, Layout.VIRTUAL_W - 20, by, dev.pipboy.pixelated.danger.LedStyle.color(danger, 0xFF3CD65A)); }
        else dev.pipboy.pixelated.danger.LedStyle.draw((x0, y0, x1, y1, col) -> canvas.fill(x0, y0, x1 - x0, y1 - y0, col), Layout.VIRTUAL_W - 20, by, 8, danger, 0xFF3CD65A);

        if (!PipConfig.get().reducedMotion && !PipConfig.get().performanceMode) transition.render(canvas, Page.PX, Page.PY, Page.PW, Page.PH);

        // tooltips
        Widget hovered = null;
        if (!searchOpen) {
            if (PipConfig.get().shortcutRow) for (int i = 0; i < shortcuts.size(); i++) if (shortcuts.get(i).contains(vx, vy)) hovered = shortcuts.get(i);
            List<Widget> hv = page.hoverables();
            for (int i = 0; i < hv.size(); i++) if (hv.get(i).contains(vx, vy)) hovered = hv.get(i);
        }
        tooltip.hover(hovered);

        if (searchOpen) renderSearch(vx, vy);
        tooltip.render(canvas, vx, vy, Layout.VIRTUAL_W, Layout.VIRTUAL_H);
        dev.pipboy.pixelated.gfx.Toasts.render(canvas);
    }

    private void renderSearch(int vx, int vy) {
        canvas.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, 0xB0000000);
        PixelFrame.panel(canvas, 96, 56, 288, 200, true);
        canvas.text("[ SEARCH EVERYTHING ]", 104, 62, Theme.HI);
        searchField.render(canvas, vx, vy);
        searchList.render(canvas, vx, vy);
        canvas.text(searchSource.size() + " RESULTS   ENTER OPEN   ESC CLOSE", 104, 246, Theme.C2);
    }

    private void renderShutdown(long now) {
        int step = (int) ((now - closeStartMs) / CLOSE_STEP_MS);
        if (step >= CLOSE_STEPS) { finishClose(); return; }
        int covered = Layout.VIRTUAL_H * (step + 1) / CLOSE_STEPS;   // stepped vertical wipe from the top
        canvas.fill(0, 0, Layout.VIRTUAL_W, covered, Theme.BG);
        canvas.hline(0, covered - 1, Layout.VIRTUAL_W, Theme.C3);
    }

    // ------------------------------------------------------------------ input
    private boolean skipBoot() {
        if (booting) { booting = false; UiSounds.cutBoot(); return true; }
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (skipBoot() || closeStartMs >= 0) return true;
        int mx = toVx(event.x()), my = toVy(event.y()), b = event.button();
        if (hack.inputLocked()) { if (hack.compromised()) rebootBtn.mouseClicked(mx, my, b); return true; }
        if (onboard != null && !booting) { onboard.mouseClicked(mx, my, b); if (!onboard.active()) onboard = null; return true; }
        if (searchOpen) {
            if (searchField.mouseClicked(mx, my, b)) setFocus(searchField);
            else if (searchList.mouseClicked(mx, my, b)) setFocus(searchList);
            else if (mx < 96 || mx >= 384 || my < 56 || my >= 256) closeSearch();
            return true;
        }
        if (dialVisible() && b == 0) {
            int d = dial.click(mx, my);
            if (d != 0) { tabs.select(tabs.active + d); return true; }
        }
        if (tabs.mouseClicked(mx, my, b)) return true;
        if (PipConfig.get().shortcutRow) for (int i = 0; i < shortcuts.size(); i++) if (shortcuts.get(i).mouseClicked(mx, my, b)) return true;
        pages[tabs.active].mouseClicked(mx, my, b);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int mx = toVx(event.x()), my = toVy(event.y()), b = event.button();
        if (hack.inputLocked()) { if (hack.compromised()) rebootBtn.mouseReleased(mx, my, b); return true; }
        if (searchOpen) { searchList.mouseReleased(mx, my, b); return true; }
        for (int i = 0; i < shortcuts.size(); i++) shortcuts.get(i).mouseReleased(mx, my, b);
        pages[tabs.active].mouseReleased(mx, my, b);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        int mx = toVx(event.x()), my = toVy(event.y()), b = event.button();
        if (searchOpen) { searchList.mouseDragged(mx, my, b); return true; }
        pages[tabs.active].mouseDragged(mx, my, b);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int mx = toVx(mouseX), my = toVy(mouseY);
        if (hack.inputLocked() || onboard != null) return true;
        if (searchOpen) { searchList.mouseScrolled(mx, my, scrollY); return true; }
        Page p = pages[tabs.active];
        if (p.contains(mx, my) && p.mouseScrolled(mx, my, scrollY)) return true;
        if (p.capturesKeys()) return true;
        tabs.select(tabs.active + (scrollY < 0 ? 1 : -1));   // wheel turns the tab dial
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        dev.pipboy.pixelated.widget.Modifiers.ctrl = event.hasControlDown();
        dev.pipboy.pixelated.widget.Modifiers.shift = event.hasShiftDown();
        if (skipBoot() || closeStartMs >= 0) { return true; }
        if (hack.inputLocked()) { if (key == InputConstants.KEY_ESCAPE) onClose(); return true; }
        if (onboard != null && !booting) { onboard.keyPressed(key); if (!onboard.active()) onboard = null; return true; }
        if (searchOpen) {
            if (key == InputConstants.KEY_ESCAPE) { closeSearch(); return true; }
            if (searchList.keyPressed(key)) return true;
            if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) { setFocus(searchList); return searchList.keyPressed(key); }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (searchList.selected < 0 && searchSource.size() > 0) searchList.selected = 0;
                if (searchList.selected >= 0) activateSearch(searchList.selected);
                return true;
            }
            searchField.keyPressed(key);
            return true;
        }
        Page page = pages[tabs.active];
        if (key == InputConstants.KEY_ESCAPE) {
            if (page.consumesEscape()) page.keyPressed(key); else onClose();
            return true;
        }
        if (page.capturesKeys()) { page.keyPressed(key); return true; }
        if (key == InputConstants.KEY_K && event.hasControlDown()) { openSearch(); return true; }
        if (key == InputConstants.KEY_P && event.hasControlDown() && event.hasShiftDown()) { profilerOn = !profilerOn; return true; }
        if (key == InputConstants.KEY_TAB) { cycleFocus(event.hasShiftDown() ? -1 : 1); return true; }
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_SPACE) && kbFocus != null && pressFocus(page)) return true;
        if (key == InputConstants.KEY_Q) { tabs.select(tabs.active - 1); return true; }
        if (key == InputConstants.KEY_E) { tabs.select(tabs.active + 1); return true; }
        if (key == InputConstants.KEY_N) { tabs.select(TAB_DATA); return true; }
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) { tabs.select(key - InputConstants.KEY_1); return true; }
        page.keyPressed(key);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        pages[tabs.active].keyReleased(event.key());
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (hack.inputLocked()) return true;
        if (searchOpen) return searchField.charTyped(event.codepoint());
        return pages[tabs.active].charTyped(event.codepoint());
    }

    // ------------------------------------------------------------------ search data
    /** Static entries (tabs and arcade games). Filtering reuses one index array. */
    private final class SearchSource implements ScrollList.Source {
        private final List<String> labels = new ArrayList<>();
        private final List<String> lower = new ArrayList<>();
        private final List<int[]> targets = new ArrayList<>();   // {tab, game}
        private final List<String> navArg = new ArrayList<>();   // argument for Page.onNav ("" = none)
        private int staticCount;
        private int[] filtered = new int[0];
        private int count;

        SearchSource() {
            for (int i = 0; i < TAB_NAMES.length; i++) add("GO TO: " + TAB_NAMES[i], i, -1, "");
            for (int g = 0; g < arcade.gameCount(); g++) add("PLAY: " + arcade.gameName(g), TAB_ARCADE, g, "");
            staticCount = labels.size();
            filtered = new int[labels.size()];
        }
        private void add(String label, int tab, int game, String arg) { labels.add(label); lower.add(label.toLowerCase(Locale.ROOT)); targets.add(new int[]{tab, game}); navArg.add(arg); }

        /** Waypoints of this world, notes, to-dos, guide chapters and settings sections. Rebuilt every time search opens. */
        void rebuildDynamic() {
            while (labels.size() > staticCount) { int k = labels.size() - 1; labels.remove(k); lower.remove(k); targets.remove(k); navArg.remove(k); }
            PipConfig c = PipConfig.get();
            String world = dev.pipboy.pixelated.map.WorldKey.current();
            for (PipConfig.WaypointEntry w : c.waypoints) if (w.server == null || w.server.isEmpty() || w.server.equals(world)) add("WAYPOINT: " + w.name + "  " + w.x + " " + w.z, TAB_MAP, -1, w.name);
            for (PipConfig.NoteEntry n : c.notes) add("NOTE: " + n.title, TAB_DATA, -1, "");
            for (PipConfig.TodoEntry t : c.tasks) add((t.done ? "DONE: " : "TO-DO: ") + t.text, TAB_DATA, -1, "");
            try { for (dev.pipboy.pixelated.guide.GuideData.Chapter ch : dev.pipboy.pixelated.guide.GuideData.load("en_us").chapters) add("GUIDE: " + ch.title, TAB_GUIDE, -1, ch.id); } catch (RuntimeException ignored) { }
            for (String cat : dev.pipboy.pixelated.page.SettingsPage.categoryNames()) add("SETTINGS: " + cat, TAB_SETTINGS, -1, cat);
            filtered = new int[labels.size()];
        }

        void refilter(String q) {
            String s = q.toLowerCase(Locale.ROOT).trim();
            count = 0;
            for (int i = 0; i < labels.size(); i++) if (s.isEmpty() || lower.get(i).contains(s)) filtered[count++] = i;
        }
        int entryAt(int index) { return filtered[index]; }
        int tabOf(int entry) { return targets.get(entry)[0]; }
        int gameOf(int entry) { return targets.get(entry)[1]; }
        String argOf(int entry) { return navArg.get(entry); }

        @Override public int size() { return count; }
        @Override public String get(int index) { return labels.get(filtered[index]); }
        @Override public boolean favorite(int index) { return false; }
        @Override public void toggleFavorite(int index) {}
    }
}
