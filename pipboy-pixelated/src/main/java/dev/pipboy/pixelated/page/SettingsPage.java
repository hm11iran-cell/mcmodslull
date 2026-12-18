package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.screen.ShowcaseScreen;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.*;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** SETTINGS tab. APPEARANCE, AUDIO and ABOUT are live in Stage 1; the other categories are listed and arrive with their stages. */
public final class SettingsPage extends Page {
    private static final String[] CATS = {"APPEARANCE", "DEVICE", "PEEK & INVENTORY", "EFFECTS", "AUDIO", "PERFORMANCE", "CONTROLS", "ABOUT"};
    private static final String[] CAT_STAGE = {"", "STAGE 4-5", "STAGES 12-13", "STAGE 6", "", "STAGE 16", "STAGE 15", ""};

    private final Button[] catButtons = new Button[CATS.length];
    private final List<List<Widget>> groups = new ArrayList<>();
    private final Button[] presetButtons = new Button[Theme.Preset.values().length];
    private final Button scaleButton;
    private final String[] aboutLines;
    private int cat = 0;

    public SettingsPage(Canvas measure) {
        PipConfig cfg = PipConfig.get();
        for (int i = 0; i < CATS.length; i++) {
            final int idx = i;
            catButtons[i] = new Button(x + 6, y + 10 + i * 20, 118, 16, CATS[i], () -> { cat = idx; syncSelected(); });
            groups.add(new ArrayList<>());
        }
        int cx = x + 136, cw = w - 136 - 10;

        // ---- APPEARANCE ----
        List<Widget> ap = groups.get(0);
        Theme.Preset[] presets = Theme.Preset.values();
        for (int i = 0; i < presets.length; i++) {
            final Theme.Preset p = presets[i];
            presetButtons[i] = new Button(cx + 4, y + 30 + i * 18, 200, 16, p.label, () -> setPreset(p));
            ap.add(presetButtons[i]);
        }
        scaleButton = new Button(cx + 4, y + 108, 200, 16, "", () -> {
            cfg.scaleMode = (cfg.scaleMode + 1) % Layout.SCALE_MODES.length; updateScaleLabel(); PipConfig.markDirty();
        });
        scaleButton.tooltip = "Integer scales only: Auto, 1x, 2x, 3x";
        ap.add(scaleButton);
        ap.add(new Toggle(cx + 4, y + 130, 200, "LARGE TEXT", cfg.largeText, v -> { cfg.largeText = v; Theme.textScale = v ? 2 : 1; PipConfig.markDirty(); }));
        ap.add(new Toggle(cx + 4, y + 146, 200, "BOOT ANIMATION", cfg.bootAnimation, v -> { cfg.bootAnimation = v; PipConfig.markDirty(); }));
        ap.add(new Toggle(cx + 4, y + 162, 200, "SHORTCUT ROW", cfg.shortcutRow, v -> { cfg.shortcutRow = v; PipConfig.markDirty(); }));
        ap.add(new Toggle(cx + 4, y + 178, 200, "REOPEN LAST TAB", cfg.reopenLastTab, v -> { cfg.reopenLastTab = v; PipConfig.markDirty(); }));
        ap.add(new Button(cx + 4, y + 202, 200, 16, "WIDGET SHOWCASE", () -> Minecraft.getInstance().setScreenAndShow(new ShowcaseScreen())));

        // ---- AUDIO ----
        List<Widget> au = groups.get(4);
        au.add(new Slider(cx + 4, y + 30, 260, "UI SOUND", 10, cfg.uiVolume, v -> {
            cfg.uiVolume = v; UiSounds.volume = v / 10f; PipConfig.markDirty(); UiSounds.click();
        }));

        // ---- ABOUT ----
        String about = "PIP = Person Information Processor. " + "Inspired by the Pip-Boy from the Fallout series. Not affiliated with or endorsed by Bethesda Softworks, ZeniMax Media or Microsoft. "
                + "Fallout and Pip-Boy are trademarks of their respective owners. This mod contains no Fallout assets. "
                + "All art, fonts, icons and sounds are original or CC0. This mod does not include or download music or lyrics.";
        aboutLines = measure.wrap(about, cw - 8, 14);

        updateScaleLabel();
        syncSelected();
        syncPresets();
    }

    private void setPreset(Theme.Preset p) {
        Theme.set(p); PipConfig.get().preset = p.name(); PipConfig.markDirty(); syncPresets();
    }

    private void syncPresets() {
        Theme.Preset[] all = Theme.Preset.values();
        for (int i = 0; i < presetButtons.length; i++) presetButtons[i].selected = all[i] == Theme.preset();
    }

    private void syncSelected() { for (int i = 0; i < catButtons.length; i++) catButtons[i].selected = i == cat; }

    private void updateScaleLabel() {
        int m = Layout.SCALE_MODES[PipConfig.get().scaleMode];
        scaleButton.label = "UI SCALE: " + (m == 0 ? "AUTO" : m + "X");
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 2, y + 4, 128, 176, true);
        for (Button b : catButtons) b.render(c, mx, my);
        int cx = x + 136;
        PixelFrame.panel(c, cx, y + 4, w - 136 - 6, 250, true);
        c.text("[ " + CATS[cat] + " ]", cx + 8, y + 10, Theme.HI);
        if (cat == 0) c.text("THEME PRESET", cx + 8, y + 22, Theme.C2);
        if (cat == 7) {
            for (int i = 0; i < aboutLines.length; i++) c.text(aboutLines[i], cx + 8, y + 30 + i * 10, Theme.C3);
            c.text("VERSION 0.2.0-stage1  MC 26.1.2", cx + 8, y + 30 + aboutLines.length * 10 + 8, Theme.C2);
        } else if (groups.get(cat).isEmpty()) {
            c.text("THIS CATEGORY ARRIVES IN " + CAT_STAGE[cat], cx + 8, y + 40, Theme.C2);
        }
        List<Widget> g = groups.get(cat);
        for (int i = 0; i < g.size(); i++) g.get(i).render(c, mx, my);
    }

    private boolean forward(java.util.function.Predicate<Widget> f) {
        for (Button b : catButtons) if (f.test(b)) return true;
        List<Widget> g = groups.get(cat);
        for (int i = g.size() - 1; i >= 0; i--) if (f.test(g.get(i))) return true;
        return false;
    }

    @Override public boolean mouseClicked(int mx, int my, int b) { return forward(w -> w.mouseClicked(mx, my, b)); }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean any = false;
        for (Button bt : catButtons) any |= bt.mouseReleased(mx, my, b);
        for (Widget wd : groups.get(cat)) any |= wd.mouseReleased(mx, my, b);
        return any;
    }
    @Override public boolean mouseDragged(int mx, int my, int b) { return forward(w -> w.mouseDragged(mx, my, b)); }

    @Override public List<Widget> hoverables() { return groups.get(cat); }
}
