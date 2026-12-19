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
    private static final Icon[] TAB_ICONS = {Icon.STAT, Icon.ITEMS, Icon.LOCK, Icon.MAP, Icon.DATA, Icon.RADIO, Icon.ARCADE, Icon.GUIDE, Icon.SETTINGS};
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
    private long closeStartMs = -1;
    private String hpText = "HP --";
    private String clockText = "--:--";
    private String ownerText = "OWNER: ---";

    public PipBoyScreen() {
        super(Component.literal("Pip-Boy Pixelated"));
        PipConfig.apply();
        booting = PipConfig.get().bootAnimation && !booted;
        booted = true;
        if (booting) UiSounds.boot();

        tabs = new TabBar(8, 6, 464, TAB_NAMES, TAB_ICONS, i -> { transition.start(); onTabChanged(); });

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
    private int originX(int s) { return (width - Layout.VIRTUAL_W * s) / 2; }
    private int originY(int s) { return (height - Layout.VIRTUAL_H * s) / 2; }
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
            ownerText = PipConfig.get().showOwner ? "OWNER: " + p.getName().getString() : "PIP-BOY";
        }
        LocalTime t = LocalTime.now();
        clockText = String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
    }

    private void openSearch() {
        searchOpen = true; searchField.clear(); searchSource.refilter(""); searchList.selected = -1; searchList.offset = 0;
        setFocus(searchField); UiSounds.click();
    }

    private void closeSearch() { searchOpen = false; setFocus(null); }

    private void activateSearch(int index) {
        int entry = searchSource.entryAt(index);
        int tab = searchSource.tabOf(entry), game = searchSource.gameOf(entry);
        closeSearch();
        tabs.select(tab);
        if (game >= 0) arcade.select(game);
    }

    @Override public void onClose() {
        if (closeStartMs >= 0) { finishClose(); return; }
        if (booting) { finishClose(); return; }
        closeStartMs = System.currentTimeMillis();
        UiSounds.click();
    }

    private void finishClose() {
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
        int vx = toVx(mouseX), vy = toVy(mouseY);
        canvas.begin(g, originX(s), originY(s), s);
        try {
            canvas.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, Theme.BG);
            canvas.outline(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, Theme.C1);

            if (booting) {
                renderBoot(now);
            } else {
                renderShell(vx, vy);
                renderGlitchEffect(now);
                if (PipConfig.get().scanlinesEnabled && !PipConfig.get().reducedMotion && !PipConfig.get().performanceMode) {
                    for (int sy = 2; sy < Layout.VIRTUAL_H; sy += 4) canvas.fill(0, sy, Layout.VIRTUAL_W, 1, 0x16000000);
                }
            }
            if (closeStartMs >= 0) renderShutdown(now);
        } finally {
            canvas.end();
        }
        surface.recordFrameNanos(System.nanoTime() - t0);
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
        Page page = pages[tabs.active];
        tabs.render(canvas, vx, vy);
        if (PipConfig.get().shortcutRow) for (int i = 0; i < shortcuts.size(); i++) shortcuts.get(i).render(canvas, vx, vy);
        page.render(canvas, vx, vy);

        // bottom bar: owner left, hints, live info, LED icon
        int by = Layout.VIRTUAL_H - 20;
        canvas.hline(8, by - 4, Layout.VIRTUAL_W - 16, Theme.C1);
        canvas.text(ownerText, 10, by, Theme.C2);
        canvas.text("TAB: " + TAB_NAMES[tabs.active], 150, by, Theme.C3);
        canvas.text(hpText, 262, by, Theme.C3);
        canvas.text(clockText, 322, by, Theme.C3);
        canvas.text(String.format(Locale.ROOT, "CPU %.2fMS", surface.avgFrameMs()), 366, by, Theme.C1);
        int danger = ClientStatus.dangerLevel();
        int ledColor = !PipConfig.get().dangerLedEnabled ? Theme.C0
                : danger >= 2 ? Theme.WARN : danger == 1 ? Theme.AMBER_CAUTION : 0xFF3CD65A;
        canvas.icon(Icon.LED, Layout.VIRTUAL_W - 20, by, ledColor);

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
    }

    /**
     * Optional analog signal instability. Uses a deterministic low-frequency pattern so it does not
     * allocate random objects or introduce frame-to-frame simulation state.
     */
    private void renderGlitchEffect(long now) {
        PipConfig cfg = PipConfig.get();
        if (!cfg.glitchEffectEnabled || cfg.reducedMotion || cfg.performanceMode || booting || closeStartMs >= 0) return;
        long phase = now % 4200L;
        if (phase < 95L) {
            canvas.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, 0x18000000);
            int bandY = 54 + (int) ((now / 37L) % 238L);
            canvas.fill(0, bandY, Layout.VIRTUAL_W, 2, 0x2638FF86);
        } else if (phase >= 2100L && phase < 2140L) {
            canvas.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, 0x10000000);
            int bandY = 82 + (int) ((now / 29L) % 196L);
            canvas.fill(0, bandY, Layout.VIRTUAL_W, 1, 0x3038FF86);
            canvas.fill(18, bandY + 2, Layout.VIRTUAL_W - 36, 1, 0x1820C85B);
        }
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
        if (booting) { booting = false; return true; }
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (skipBoot() || closeStartMs >= 0) return true;
        int mx = toVx(event.x()), my = toVy(event.y()), b = event.button();
        if (searchOpen) {
            if (searchField.mouseClicked(mx, my, b)) setFocus(searchField);
            else if (searchList.mouseClicked(mx, my, b)) setFocus(searchList);
            else if (mx < 96 || mx >= 384 || my < 56 || my >= 256) closeSearch();
            return true;
        }
        if (tabs.mouseClicked(mx, my, b)) return true;
        if (PipConfig.get().shortcutRow) for (int i = 0; i < shortcuts.size(); i++) if (shortcuts.get(i).mouseClicked(mx, my, b)) return true;
        pages[tabs.active].mouseClicked(mx, my, b);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int mx = toVx(event.x()), my = toVy(event.y()), b = event.button();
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
        if (searchOpen) { searchList.mouseScrolled(mx, my, scrollY); return true; }
        Page p = pages[tabs.active];
        if (p.capturesKeys()) return true;
        if (p.contains(mx, my) && p.mouseScrolled(mx, my, scrollY)) return true;
        tabs.select(tabs.active + (scrollY < 0 ? 1 : -1));   // wheel turns the tab dial
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (skipBoot() || closeStartMs >= 0) { return true; }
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
        if (searchOpen) return searchField.charTyped(event.codepoint());
        return pages[tabs.active].charTyped(event.codepoint());
    }

    // ------------------------------------------------------------------ search data
    /** Static entries (tabs and arcade games). Filtering reuses one index array. */
    private final class SearchSource implements ScrollList.Source {
        private final List<String> labels = new ArrayList<>();
        private final List<String> lower = new ArrayList<>();
        private final List<int[]> targets = new ArrayList<>();   // {tab, game}
        private int[] filtered = new int[0];
        private int count;

        SearchSource() {
            for (int i = 0; i < TAB_NAMES.length; i++) add("GO TO: " + TAB_NAMES[i], i, -1);
            for (int g = 0; g < arcade.gameCount(); g++) add("PLAY: " + arcade.gameName(g), TAB_ARCADE, g);
            filtered = new int[labels.size()];
        }
        private void add(String label, int tab, int game) { labels.add(label); lower.add(label.toLowerCase(Locale.ROOT)); targets.add(new int[]{tab, game}); }

        void refilter(String q) {
            String s = q.toLowerCase(Locale.ROOT).trim();
            count = 0;
            for (int i = 0; i < labels.size(); i++) if (s.isEmpty() || lower.get(i).contains(s)) filtered[count++] = i;
        }
        int entryAt(int index) { return filtered[index]; }
        int tabOf(int entry) { return targets.get(entry)[0]; }
        int gameOf(int entry) { return targets.get(entry)[1]; }

        @Override public int size() { return count; }
        @Override public String get(int index) { return labels.get(filtered[index]); }
        @Override public boolean favorite(int index) { return false; }
        @Override public void toggleFavorite(int index) {}
    }
}
