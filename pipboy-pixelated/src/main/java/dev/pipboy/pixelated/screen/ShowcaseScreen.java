package dev.pipboy.pixelated.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Stage 0 showcase: every widget of the shared widget system on one screen, drawn at the virtual 480x360 resolution
 * with an exact integer scale and nearest-neighbor only. Stage 1 replaces this with the real UI shell.
 */
public final class ShowcaseScreen extends Screen {
    private static final String[] TAB_KEYS = {"stat", "items", "map", "data", "radio", "guide", "settings"};
    private static final Icon[] TAB_ICONS = {Icon.STAT, Icon.ITEMS, Icon.MAP, Icon.DATA, Icon.RADIO, Icon.GUIDE, Icon.SETTINGS};

    private static int scaleMode = 0;

    private final Canvas canvas = new Canvas();
    private final Tooltip tooltip = new Tooltip();
    private final Transition transition = new Transition();
    private final List<Widget> roots = new ArrayList<>();
    private final List<Widget> hoverables = new ArrayList<>();

    private final TabBar tabs;
    private final TextField search;
    private final ScrollList list;
    private final ItemSource items = new ItemSource();
    private final Label activeTabLabel;
    private final Button scaleButton;
    private final Button[] presetButtons = new Button[Theme.Preset.values().length];
    private final Label large;
    private Widget focused;
    private Widget pressedTarget;

    public ShowcaseScreen() {
        super(Component.literal("Pip-Boy Pixelated"));

        String[] labels = new String[TAB_KEYS.length];
        for (int i = 0; i < labels.length; i++) labels[i] = I18n.get("pipboy.tab." + TAB_KEYS[i]);
        tabs = new TabBar(8, 6, 380, labels, TAB_ICONS, i -> { transition.start(); refreshTabLabel(); });
        roots.add(tabs);

        Button searchBtn = new Button(394, 6, 78, 18, "", this::focusSearch).icon(Icon.SEARCH).keycap("Ctrl+K");
        searchBtn.tooltip = I18n.get("pipboy.search.tooltip");
        roots.add(searchBtn); hoverables.add(searchBtn);

        // ---- Panel A: buttons, toggles, sliders ----
        Panel a = new Panel(8, 36, 150, 150, "BUTTONS");
        Button b1 = a.add(new Button(14, 46, 138, 14, "NORMAL BUTTON", () -> {}));
        b1.tooltip = "Bevelled button, label shifts on press";
        Button b2 = a.add(new Button(14, 63, 138, 14, "WITH ICON", () -> {}).icon(Icon.PLAY).keycap("P"));
        Button b3 = a.add(new Button(14, 80, 138, 14, "DISABLED", () -> {}));
        b3.enabled = false;
        Toggle t1 = a.add(new Toggle(14, 100, 138, "CRT SCANLINES", true, v -> {}));
        t1.tooltip = "Mechanical lever switch";
        a.add(new Toggle(14, 113, 138, "LED BEEP", false, v -> {}));
        Toggle largeToggle = a.add(new Toggle(14, 126, 138, "LARGE TEXT", false, v -> Theme.textScale = v ? 2 : 1));
        largeToggle.tooltip = "Scales text in whole steps";
        a.add(new Slider(14, 141, 138, "VOLUME", 10, 7, v -> {}));
        a.add(new Slider(14, 155, 138, "GLOW", 10, 4, v -> {}));
        roots.add(a); hoverables.addAll(a.children);

        // ---- Panel B: search + virtualized list ----
        Panel b = new Panel(166, 36, 170, 190, "ITEMS");
        search = b.add(new TextField(172, 46, 158, I18n.get("pipboy.search.placeholder")));
        list = b.add(new ScrollList(172, 64, 158, 156, items));
        list.emptyText = I18n.get("pipboy.empty");
        roots.add(b);
        items.refilter("");

        // ---- Panel C: icons, bars, cover ----
        Panel c = new Panel(344, 36, 128, 190, "ICONS");
        Icon[] all = Icon.values();
        for (int i = 0; i < all.length; i++) {
            IconWidget iw = c.add(new IconWidget(350 + (i % 8) * 14, 46 + (i / 8) * 12, all[i], false));
            iw.tooltip = all[i].name();
            hoverables.add(iw);
        }
        c.add(new IconWidget(350, 108, Icon.HEART, true)).slot = Theme.SLOT_WARN;
        c.add(new IconWidget(370, 108, Icon.XP, true));
        c.add(new IconWidget(390, 108, Icon.COMPASS, true));
        c.add(new IconWidget(410, 108, Icon.WARNING, true)).slot = Theme.SLOT_WARN;
        Bars hearts = c.add(Bars.icons(350, 130, Icon.HEART, 7, 10)); hearts.slot = Theme.SLOT_WARN;
        c.add(Bars.icons(350, 141, Icon.HUNGER, 6, 10));
        c.add(Bars.blocks(350, 153, 112, 12, 16));
        c.add(new CoverImage(350, 170, 48));
        c.add(new CoverImage(404, 170, 24)).tintSlot = Theme.SLOT_C3;
        roots.add(c);

        // ---- Panel D: theme controls ----
        Panel d = new Panel(8, 194, 150, 130, "THEME");
        Theme.Preset[] presets = Theme.Preset.values();
        for (int i = 0; i < presets.length; i++) {
            final Theme.Preset p = presets[i];
            Button pb = d.add(new Button(14, 204 + i * 12, 138, 11, p.label, () -> applyPreset(p)));
            presetButtons[i] = pb;
        }
        scaleButton = d.add(new Button(14, 268, 138, 13, "", () -> {
            scaleMode = (scaleMode + 1) % Layout.SCALE_MODES.length; updateScaleLabel();
        }));
        scaleButton.tooltip = "Integer scales only: Auto, 1x, 2x, 3x";
        updateScaleLabel();
        large = d.add(new Label(14, 286, "LARGE"));
        d.add(new Label(14, 306, "WEAR: " + Theme.preset().defaultWear.name())).dim = true;
        roots.add(d); hoverables.addAll(d.children);

        // ---- Panel E: typography ----
        Panel e = new Panel(166, 234, 306, 90, "TYPOGRAPHY");
        e.add(new Label(172, 244, "UPPERCASE TITLES AND TAB LABELS"));
        e.add(new Label(172, 256, "Mixed case body text for descriptions."));
        e.add(new Label(172, 268, "0123456789  X:-1204 Y:64 Z:350  HP 20/20")).slot = Theme.SLOT_C2;
        activeTabLabel = e.add(new Label(172, 282, ""));
        e.add(new Label(172, 296, I18n.get("pipboy.pip"))).dim = true;
        e.add(new Label(172, 308, "[ BRACKETS ] > MENU_ITEM " + Theme.CURSOR)).slot = Theme.SLOT_HI;
        roots.add(e);

        refreshTabLabel();
        applyPreset(Theme.preset());
    }

    // ------------------------------------------------------------------ state helpers
    private void applyPreset(Theme.Preset p) {
        Theme.set(p);
        Theme.Preset[] all = Theme.Preset.values();
        for (int i = 0; i < presetButtons.length; i++) presetButtons[i].selected = all[i] == p;
    }

    private void updateScaleLabel() {
        int m = Layout.SCALE_MODES[scaleMode];
        scaleButton.label = "UI SCALE: " + (m == 0 ? "AUTO" : m + "X");
    }

    private void refreshTabLabel() {
        activeTabLabel.text = "ACTIVE TAB: " + tabs.labels[tabs.active];
    }

    private void focusSearch() { setFocus(search); }

    private void setFocus(Widget w) {
        if (focused != null) focused.setFocused(false);
        focused = w;
        if (w != null) w.setFocused(true);
    }

    private int scale() { return Layout.resolveScale(Layout.SCALE_MODES[scaleMode], width, height); }
    private int originX(int s) { return (width - Layout.VIRTUAL_W * s) / 2; }
    private int originY(int s) { return (height - Layout.VIRTUAL_H * s) / 2; }
    private int toVx(double px) { int s = scale(); return Math.floorDiv((int) Math.floor(px) - originX(s), s); }
    private int toVy(double py) { int s = scale(); return Math.floorDiv((int) Math.floor(py) - originY(s), s); }

    // ------------------------------------------------------------------ rendering
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0xFF000000);
        if (search.pollDebounced()) { items.refilter(search.text.toString()); list.offset = 0; list.selected = -1; }

        int s = scale();
        int ox = originX(s), oy = originY(s);
        int vx = toVx(mouseX), vy = toVy(mouseY);

        canvas.begin(g, ox, oy, s);
        try {
            // device screen background + outer frame
            canvas.fill(0, 0, Layout.VIRTUAL_W, Layout.VIRTUAL_H, Theme.BG);
            canvas.fill(0, 0, Layout.VIRTUAL_W, 1, Theme.C1);
            canvas.fill(0, Layout.VIRTUAL_H - 1, Layout.VIRTUAL_W, 1, Theme.C1);
            canvas.fill(0, 0, 1, Layout.VIRTUAL_H, Theme.C1);
            canvas.fill(Layout.VIRTUAL_W - 1, 0, 1, Layout.VIRTUAL_H, Theme.C1);

            large.text = "LARGE TEXT";
            large.scale(Theme.textScale);

            Widget hovered = null;
            for (int i = 0; i < roots.size(); i++) roots.get(i).render(canvas, vx, vy);
            for (int i = 0; i < hoverables.size(); i++) {
                Widget w = hoverables.get(i);
                if (w.visible && w.contains(vx, vy)) hovered = w;
            }
            tooltip.hover(hovered);

            // bottom bar
            int by = Layout.VIRTUAL_H - Layout.BOTTOM_BAR_H - 6;
            canvas.hline(8, by - 2, Layout.VIRTUAL_W - 16, Theme.C1);
            canvas.text("OWNER: " + (minecraft != null && minecraft.player != null ? minecraft.player.getName().getString() : "VAULT DWELLER"), 10, by + 2, Theme.C2);
            canvas.text("Q/E TAB   CTRL+K SEARCH   ESC CLOSE", 150, by + 2, Theme.C2);
            canvas.icon(Icon.LED, Layout.VIRTUAL_W - 20, by + 2, 0xFF3CD65A);

            // stepped tab transition over the middle area
            transition.render(canvas, 8, 36, Layout.VIRTUAL_W - 16, 288);
            tooltip.render(canvas, vx, vy, Layout.VIRTUAL_W, Layout.VIRTUAL_H);
        } finally {
            canvas.end();
        }
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = toVx(event.x()), my = toVy(event.y());
        int b = event.button();
        Widget target = null;
        for (int i = roots.size() - 1; i >= 0 && target == null; i--) {
            Widget r = roots.get(i);
            if (r.visible && r.mouseClicked(mx, my, b)) target = r;
        }
        pressedTarget = target;
        if (search.contains(mx, my)) setFocus(search);
        else if (list.contains(mx, my)) setFocus(list);
        else setFocus(null);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        int mx = toVx(event.x()), my = toVy(event.y());
        for (int i = 0; i < roots.size(); i++) roots.get(i).mouseReleased(mx, my, event.button());
        pressedTarget = null;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        int mx = toVx(event.x()), my = toVy(event.y());
        for (int i = 0; i < roots.size(); i++) if (roots.get(i).mouseDragged(mx, my, event.button())) return true;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int mx = toVx(mouseX), my = toVy(mouseY);
        for (int i = roots.size() - 1; i >= 0; i--) {
            Widget r = roots.get(i);
            if (r.visible && r.contains(mx, my) && r.mouseScrolled(mx, my, scrollY)) return true;
        }
        // mouse wheel anywhere else turns the tab dial
        tabs.select(tabs.active + (scrollY < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) { onClose(); return true; }
        if (key == InputConstants.KEY_K && event.hasControlDown()) { setFocus(search); return true; }
        if (focused != null && focused.keyPressed(key)) return true;
        boolean typing = focused instanceof TextField;
        if (!typing && key == InputConstants.KEY_Q) { tabs.select(tabs.active - 1); return true; }
        if (!typing && key == InputConstants.KEY_E) { tabs.select(tabs.active + 1); return true; }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return focused != null && focused.charTyped(event.codepoint());
    }

    @Override
    public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------ demo data
    /** Immutable-style demo source: precomputed lowercase names plus a filtered index array (no per-frame allocation). */
    private static final class ItemSource implements ScrollList.Source {
        private static final String[] MATS = {"Wooden", "Stone", "Iron", "Golden", "Diamond", "Netherite", "Copper", "Amethyst"};
        private static final String[] KINDS = {"Pickaxe", "Axe", "Shovel", "Sword", "Hoe", "Helmet", "Chestplate", "Leggings", "Boots", "Ingot", "Block", "Nugget", "Rod"};
        private final String[] names = new String[MATS.length * KINDS.length];
        private final String[] lower = new String[names.length];
        private final boolean[] fav = new boolean[names.length];
        private final int[] filtered = new int[names.length];
        private int count;

        ItemSource() {
            int n = 0;
            for (String m : MATS) for (String k : KINDS) { names[n] = m + " " + k; lower[n] = names[n].toLowerCase(Locale.ROOT); n++; }
        }

        void refilter(String query) {
            String q = query.toLowerCase(Locale.ROOT).trim();
            count = 0;
            for (int i = 0; i < names.length; i++) if (q.isEmpty() || lower[i].contains(q)) filtered[count++] = i;
        }

        @Override public int size() { return count; }
        @Override public String get(int index) { return names[filtered[index]]; }
        @Override public boolean favorite(int index) { return fav[filtered[index]]; }
        @Override public void toggleFavorite(int index) { fav[filtered[index]] = !fav[filtered[index]]; }
    }
}
