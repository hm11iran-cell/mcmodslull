package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.audio.Snd;
import dev.pipboy.pixelated.audio.SoundManager;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.screen.ShowcaseScreen;
import dev.pipboy.pixelated.theme.Layout;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.*;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** SETTINGS tab. Wrist computer, display and animation options are persisted in the client config. */
public final class SettingsPage extends Page {
    private static final String[] CATS = {"APPEARANCE", "DEVICE", "PEEK & INVENTORY", "EFFECTS", "AUDIO", "PERFORMANCE", "CONTROLS", "ABOUT", "COLORS & MODEL", "SOUND TEST", "RADIO", "PIXEL SKIN", "DANGER LED", "SOUND FEEL", "GLITCH & HACK", "CREDITS"};
    private static final int CREDITS = 15;   // index of "CREDITS" in CATS
    private static final String[] CAT_STAGE = {"", "", "INVENTORY MINI-PANEL NOT INCLUDED", "", "", "", "USE MINECRAFT CONTROLS TO REBIND", "", "", "", "", ""};

    public static String[] categoryNames() { return CATS.clone(); }
    @Override public void onNav(String arg) { for (int i = 0; i < CATS.length; i++) if (CATS[i].equals(arg)) { cat = i; syncSelected(); } }
    private final Button[] catButtons = new Button[CATS.length];
    private final List<List<Widget>> groups = new ArrayList<>();
    private final Button[] presetButtons = new Button[Theme.Preset.values().length];
    private final Button scaleButton;
    private final String[] aboutLines, creditLines;
    private Button restoreBtn;
    private volatile String backupStatus = "BACKUPS: config/pipboy_backups";
    private long restoreArmedUntil;

    private void doExport() {
        backupStatus = "EXPORTING...";
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                PipConfig.saveBlocking(); dev.pipboy.pixelated.map.MapStore.flush();
                try { Thread.sleep(300); } catch (InterruptedException ignored) { }
                java.nio.file.Path z = dev.pipboy.pixelated.backup.BackupIO.export(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());
                backupStatus = "SAVED " + z.getFileName();
            } catch (Exception e) { backupStatus = "EXPORT FAILED: " + e.getMessage(); }
        });
    }

    private void doRestore() {
        long now = System.currentTimeMillis();
        if (now > restoreArmedUntil) { restoreArmedUntil = now + 3000; backupStatus = "CLICK AGAIN TO REPLACE YOUR DATA"; return; }
        restoreArmedUntil = 0;
        java.nio.file.Path cfgDir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir();
        java.util.List<java.nio.file.Path> all = dev.pipboy.pixelated.backup.BackupIO.list(cfgDir);
        if (all.isEmpty()) { backupStatus = "NO BACKUPS FOUND"; return; }
        backupStatus = "RESTORING...";
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                int n = dev.pipboy.pixelated.backup.BackupIO.restore(cfgDir, all.get(0));
                PipConfig.reloadBlocking(); dev.pipboy.pixelated.map.MapStore.forget();
                backupStatus = "RESTORED " + n + " FILES FROM " + all.get(0).getFileName() + " (REOPEN SETTINGS)";
            } catch (Exception e) { backupStatus = "RESTORE FAILED: " + e.getMessage(); }
        });
    }
    private int cat = 0;
    private ColorPicker picker;
    private int target;   // 0 primary, 1 secondary, 2 glow
    private static final String[] FEEL = {"CUSTOM", "RELAXING", "CRISP + SATISFYING", "CLASSIC CLICKY", "TELETYPE", "DIGITAL", "QUIET"};
    // preset values: theme (1 retro .. 6 crisp), hover on, hover volume, release tick, ui volume
    private static final int[][] FEEL_V = {{0, 0, 0, 0, 0}, {5, 1, 3, 0, 5}, {6, 1, 4, 1, 7}, {1, 0, 0, 1, 6}, {2, 1, 3, 1, 6}, {3, 1, 4, 0, 6}, {4, 0, 0, 0, 3}};
    private Toggle feelHover, feelRelease, feelAnim;
    private Slider feelHoverVol, feelUiVol;
    private Button feelBtn;
    private Button variantBtn, wearBtn, crtBtn, soundThemeBtn, pageBtn;
    private static final int PER_PAGE = 32;
    private final List<Button> soundBtns = new ArrayList<>();
    private int testPage;
    private final Snd[] demo = {Snd.BUTTON_PRESS, Snd.TAB_SWITCH, Snd.STATION_CHANGE, Snd.LED_YELLOW, Snd.GAME_PICKUP, Snd.GLITCH_BURST, Snd.CONFIRM};
    private int demoIdx = -1;
    private long demoNext;
    private final Button[] targetBtns = new Button[3];

    public SettingsPage(Canvas measure) {
        PipConfig cfg = PipConfig.get();
        for (int i = 0; i < CATS.length; i++) {
            final int idx = i;
            catButtons[i] = new Button(x + 6, y + 8 + i * 14, 118, 13, CATS[i], () -> { cat = idx; syncSelected(); });
            groups.add(new ArrayList<>());
        }
        int cx = x + 136, cw = w - 136 - 10;

        // ---- APPEARANCE ----
        List<Widget> ap = groups.get(0);
        Theme.Preset[] presets = Theme.Preset.values();
        for (int i = 0; i < presets.length; i++) {
            final Theme.Preset p = presets[i];
            presetButtons[i] = new Button(cx + 4 + (i % 2) * 102, y + 30 + (i / 2) * 18, 98, 16, p.label.length() > 12 ? p.label.substring(0, 12) : p.label, () -> setPreset(p));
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

        // ---- DEVICE ----
        List<Widget> device = groups.get(1);
        device.add(new Toggle(cx + 4, y + 32, 240, "DANGER LED SCANNING", cfg.dangerLedEnabled, v -> {
            cfg.dangerLedEnabled = v; PipConfig.markDirty();
        }));
        device.add(new Toggle(cx + 4, y + 52, 240, "SHOW OWNER NAME", cfg.showOwner, v -> {
            cfg.showOwner = v; PipConfig.markDirty();
        }));
        device.add(new Toggle(cx + 4, y + 72, 240, "SHOW DEVICE ON ARM", cfg.showDeviceOnArm, v -> {
            cfg.showDeviceOnArm = v; PipConfig.markDirty();
        }));
        device.add(new Toggle(cx + 4, y + 92, 240, "FIRST-PERSON WRIST CHECK", cfg.showDeviceFirstPerson, v -> {
            cfg.showDeviceFirstPerson = v; PipConfig.markDirty();
        }));
        device.add(new Toggle(cx + 4, y + 112, 240, "THIRD-PERSON ARM POSE", cfg.showDeviceThirdPerson, v -> {
            cfg.showDeviceThirdPerson = v; PipConfig.markDirty();
        }));
        device.add(new Toggle(cx + 4, y + 132, 240, "WEAR ON LEFT ARM", cfg.deviceArmLeft, v -> {
            cfg.deviceArmLeft = v; PipConfig.markDirty();
        }));
        device.add(new Slider(cx + 4, y + 152, 240, "MODEL DRAW DISTANCE", 8, cfg.deviceLodBlocks / 8, v -> {
            cfg.deviceLodBlocks = Math.max(8, v * 8); PipConfig.markDirty();
        }));
        device.add(new Toggle(cx + 4, y + 172, 240, "SHOW TAB DIAL BESIDE SCREEN", cfg.showTabDial, v -> {
            cfg.showTabDial = v; PipConfig.markDirty();
        }));

        // ---- PEEK ----
        List<Widget> peek = groups.get(2);
        peek.add(new Toggle(cx + 4, y + 28, 240, "HOLD-TO-PEEK (LEFT ALT)", cfg.peekEnabled, v -> { cfg.peekEnabled = v; PipConfig.markDirty(); }));
        peek.add(new Toggle(cx + 4, y + 46, 116, "STICKY TOGGLE", cfg.peekSticky, v -> { cfg.peekSticky = v; PipConfig.markDirty(); }));
        peek.add(new Toggle(cx + 128, y + 46, 116, "HIDE GAME HUD", cfg.peekHideHud, v -> { cfg.peekHideHud = v; PipConfig.markDirty(); }));
        String[] corners = {"BOTTOM RIGHT", "BOTTOM LEFT", "TOP RIGHT", "TOP LEFT"};
        final Button[] cornerBtn = new Button[1];
        cornerBtn[0] = new Button(cx + 4, y + 64, 240, 14, "CORNER: " + corners[cfg.peekCorner & 3], () -> {
            cfg.peekCorner = (cfg.peekCorner + 1) & 3; cfg.peekLeft = cfg.peekCorner == 1 || cfg.peekCorner == 3;
            cornerBtn[0].label = "CORNER: " + corners[cfg.peekCorner]; PipConfig.markDirty();
        });
        peek.add(cornerBtn[0]);
        peek.add(new Label(cx + 4, y + 84, "SHOW IN THE PEEK:"));
        String[] pn = {"OWNER NAME", "HEALTH + FOOD", "XP LEVEL", "COORDINATES", "BIOME", "TIME + DAY", "WEATHER", "DANGER LED", "TOOL WEAR", "WAYPOINT", "NEXT TO-DO", "NOW PLAYING", "LYRIC LINE"};
        boolean[] pv = {cfg.pkOwner, cfg.pkHealth, cfg.pkXp, cfg.pkCoords, cfg.pkBiome, cfg.pkTime, cfg.pkWeather, cfg.pkLed, cfg.pkDurability, cfg.pkWaypoint, cfg.pkTodo, cfg.pkNowPlaying, cfg.pkLyric};
        for (int i = 0; i < pn.length; i++) {
            final int k = i;
            peek.add(new Toggle(cx + 4 + (i % 2) * 124, y + 98 + (i / 2) * 16, 116, pn[i], pv[i], v -> {
                switch (k) {
                    case 0 -> cfg.pkOwner = v; case 1 -> cfg.pkHealth = v; case 2 -> cfg.pkXp = v; case 3 -> cfg.pkCoords = v; case 4 -> cfg.pkBiome = v;
                    case 5 -> cfg.pkTime = v; case 6 -> cfg.pkWeather = v; case 7 -> cfg.pkLed = v; case 8 -> cfg.pkDurability = v; case 9 -> cfg.pkWaypoint = v;
                    case 10 -> cfg.pkTodo = v; case 11 -> cfg.pkNowPlaying = v; default -> cfg.pkLyric = v;
                }
                PipConfig.markDirty();
            }));
        }
        peek.add(new Toggle(cx + 4, y + 190, 116, "INVENTORY PANEL", cfg.miniEnabled, v -> { cfg.miniEnabled = v; PipConfig.markDirty(); }));
        peek.add(new Toggle(cx + 128, y + 190, 116, "PANEL ON LEFT", cfg.miniSide == 1, v -> { cfg.miniSide = v ? 1 : 0; PipConfig.markDirty(); }));

        // ---- EFFECTS ----
        List<Widget> effects = groups.get(3);
        crtBtn = new Button(cx + 4, y + 30, 200, 16, "", () -> {
            cfg.crtQuality = (cfg.crtQuality + 1) % 3; dev.pipboy.pixelated.crt.CrtEffect.resetGovernor(); updateCrtLabel(); PipConfig.markDirty();
        });
        crtBtn.tooltip = "Off / Low / High. High drops to Low by itself if frames stay slow for 2 seconds.";
        effects.add(crtBtn); updateCrtLabel();
        effects.add(new Slider(cx + 4, y + 52, 260, "SCANLINES", 10, cfg.crtScanlines, v -> { cfg.crtScanlines = v; PipConfig.markDirty(); }));
        effects.add(new Slider(cx + 4, y + 72, 260, "FLICKER", 10, cfg.crtFlicker, v -> { cfg.crtFlicker = v; PipConfig.markDirty(); }));
        effects.add(new Slider(cx + 4, y + 92, 260, "CURVATURE", 10, cfg.crtCurvature, v -> { cfg.crtCurvature = v; PipConfig.markDirty(); }));
        effects.add(new Slider(cx + 4, y + 112, 260, "STATIC (HIGH)", 10, cfg.crtNoise, v -> { cfg.crtNoise = v; PipConfig.markDirty(); }));
        effects.add(new Slider(cx + 4, y + 132, 260, "GLOW (HIGH)", 10, cfg.crtGlow, v -> { cfg.crtGlow = v; PipConfig.markDirty(); }));
        effects.add(new Toggle(cx + 4, y + 154, 240, "REDUCED MOTION / EFFECTS", cfg.reducedMotion, v -> {
            cfg.reducedMotion = v; PipConfig.markDirty();
        }));

        effects.add(new Toggle(cx + 4, y + 172, 240, "CAMERA FOLLOWS CURSOR", cfg.camFollow, v -> { cfg.camFollow = v; PipConfig.markDirty(); }));
        effects.add(new Slider(cx + 4, y + 192, 260, "FOLLOW STRENGTH", 8, cfg.camStrength, v -> { cfg.camStrength = v; PipConfig.markDirty(); }));

        // ---- PERFORMANCE ----
        List<Widget> perf = groups.get(5);
        perf.add(new Toggle(cx + 4, y + 32, 240, "PERFORMANCE MODE", cfg.performanceMode, v -> {
            cfg.performanceMode = v; PipConfig.markDirty();
        }));
        perf.add(new Toggle(cx + 4, y + 52, 240, "AUTO PERFORMANCE (SWITCHES ITSELF)", cfg.autoPerformance, v -> { cfg.autoPerformance = v; PipConfig.markDirty(); }));
        perf.add(new Label(cx + 4, y + 80, "Performance mode: fewer effects, coarser clouds, no CRT."));
        perf.add(new Label(cx + 4, y + 94, "Auto: on after 3 s above 10 ms, off after 10 s below 5 ms."));
        perf.add(new Label(cx + 4, y + 114, "PROFILER: CTRL+SHIFT+P WHILE THE DEVICE IS OPEN."));
        perf.add(new Label(cx + 4, y + 128, "KEYBOARD: TAB / SHIFT+TAB MOVES, ENTER OR SPACE PRESSES."));

        // ---- AUDIO ----
        List<Widget> au = groups.get(4);
        String[] vn = {"UI SOUNDS", "RADIO / MUSIC", "ALERTS (LED, HACK)", "GAMES", "AMBIENCE (CRT HUM)"};
        for (int i = 0; i < 5; i++) {
            final int k = i;
            int cur = new int[]{cfg.uiVolume, cfg.radioVolume, cfg.alertVolume, cfg.gameVolume, cfg.ambienceVolume}[i];
            au.add(new Slider(cx + 4, y + 28 + i * 18, 260, vn[i], 10, cur, v -> {
                switch (k) { case 0 -> cfg.uiVolume = v; case 1 -> cfg.radioVolume = v; case 2 -> cfg.alertVolume = v; case 3 -> cfg.gameVolume = v; default -> cfg.ambienceVolume = v; }
                PipConfig.markDirty();
                if (k == 4) { if (v > 0) SoundManager.startHum(); else SoundManager.stopHum(); } else UiSounds.sliderTick(v / 10f);
            }));
        }
        au.add(new Toggle(cx + 4, y + 122, 240, "MUTE ALL DEVICE SOUNDS", cfg.muteAllSounds, v -> { cfg.muteAllSounds = v; PipConfig.markDirty(); if (v) SoundManager.stopAll(); }));
        au.add(new Toggle(cx + 4, y + 140, 240, "MUTE IN COMBAT (RED LED)", cfg.muteInCombat, v -> { cfg.muteInCombat = v; PipConfig.markDirty(); }));
        au.add(new Toggle(cx + 4, y + 158, 240, "VISUAL SOUND CUES", cfg.visualSoundCues, v -> { cfg.visualSoundCues = v; PipConfig.markDirty(); }));
        au.add(new Toggle(cx + 4, y + 176, 240, "LOW-STIMULATION SOUNDS", cfg.lowStimulation, v -> { cfg.lowStimulation = v; PipConfig.markDirty(); if (v) SoundManager.stopHum(); }));
        au.add(new Toggle(cx + 4, y + 194, 240, "CRT HUM WHILE OPEN", cfg.humEnabled, v -> {
            cfg.humEnabled = v; PipConfig.markDirty(); if (v) SoundManager.startHum(); else SoundManager.stopHum();
        }));
        soundThemeBtn = new Button(cx + 4, y + 214, 260, 16, "", () -> {
            cfg.soundTheme = (cfg.soundTheme + 1) % SoundManager.THEME_LABELS.length; updateSoundThemeLabel(); PipConfig.markDirty(); UiSounds.click();
        });
        au.add(soundThemeBtn); updateSoundThemeLabel();

        // ---- SOUND TEST ----
        List<Widget> st = groups.get(9);
        Snd[] all = Snd.values();
        for (int i = 0; i < all.length; i++) {
            final Snd sn = all[i];
            int slot = i % PER_PAGE, col = slot % 4, row = slot / 4;
            Button b = new Button(cx + 4 + col * 78, y + 48 + row * 18, 76, 16, sn.key.toUpperCase().replace('_', ' ').substring(0, Math.min(12, sn.key.length())), () -> testPlay(sn));
            b.tooltip = sn.key + " [" + sn.cat + "]" + (sn.loop ? " loop: click to toggle" : "");
            soundBtns.add(b); st.add(b);
        }
        st.add(new Button(cx + 4, y + 28, 100, 16, "PLAY ALL CATEGORIES", this::startDemo));
        pageBtn = new Button(cx + 110, y + 28, 70, 16, "", () -> { testPage = (testPage + 1) % ((all.length + PER_PAGE - 1) / PER_PAGE); syncTestPage(); });
        st.add(pageBtn); syncTestPage();

        // ---- RADIO ----
        List<Widget> ra = groups.get(10);
        ra.add(new Toggle(cx + 4, y + 30, 240, "ENABLE MP3 SUPPORT", cfg.radioMp3Enabled, v -> { cfg.radioMp3Enabled = v; PipConfig.markDirty(); }));
        ra.add(new Slider(cx + 4, y + 52, 260, "MAX TRACKS PER STATION (x50)", 10, Math.max(1, cfg.radioMaxTracks / 50), v -> { cfg.radioMaxTracks = Math.max(1, v) * 50; PipConfig.markDirty(); }));
        ra.add(new Toggle(cx + 4, y + 74, 240, "SHOW COVER ART", cfg.coversEnabled, v -> { cfg.coversEnabled = v; PipConfig.markDirty(); }));
        ra.add(new Toggle(cx + 4, y + 94, 240, "RETRO COVER FILTER", cfg.coverRetro, v -> { cfg.coverRetro = v; PipConfig.markDirty(); }));
        ra.add(new Button(cx + 4, y + 116, 200, 16, "COVER SIZE: SMALL / MEDIUM / LARGE", () -> { cfg.coverSize = (cfg.coverSize + 1) % 3; PipConfig.markDirty(); UiSounds.click(); }));

        // ---- PIXEL SKIN ----
        List<Widget> sk = groups.get(11);
        sk.add(new Slider(cx + 4, y + 30, 260, "SPRITE SIZE (2X/3X/4X)", 2, cfg.skinScale, v -> { cfg.skinScale = v; PipConfig.markDirty(); }));
        sk.add(new Slider(cx + 4, y + 52, 260, "ANIMATION SPEED (FPS /2)", 12, cfg.skinFps / 2, v -> { cfg.skinFps = Math.max(2, v * 2); PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 74, 240, "THEME PALETTE (OFF = SKIN COLORS)", cfg.skinPalette == 1, v -> { cfg.skinPalette = v ? 1 : 0; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 94, 240, "SHOW ARMOR OVERLAY", cfg.skinArmor, v -> { cfg.skinArmor = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 114, 240, "SHOW HELD ITEM", cfg.skinHeld, v -> { cfg.skinHeld = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 134, 240, "GLOW OUTLINE", cfg.skinGlow, v -> { cfg.skinGlow = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 154, 240, "SCANLINES ON SPRITE", cfg.skinScanlines, v -> { cfg.skinScanlines = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 174, 240, "MAP: GRID", cfg.mapGrid, v -> { cfg.mapGrid = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 194, 240, "MAP: CHUNK BORDERS", cfg.mapChunks, v -> { cfg.mapChunks = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 214, 240, "MAP: WAYPOINTS", cfg.mapWaypoints, v -> { cfg.mapWaypoints = v; PipConfig.markDirty(); }));
        sk.add(new Toggle(cx + 4, y + 234, 240, "SHADOW UNDER SPRITE", cfg.skinShadow, v -> { cfg.skinShadow = v; PipConfig.markDirty(); }));

        // ---- SOUND FEEL ----
        List<Widget> sf = groups.get(13);
        feelBtn = new Button(cx + 4, y + 28, 260, 16, "", () -> {
            cfg.soundPreset = (cfg.soundPreset % (FEEL.length - 1)) + 1; applyFeel(cfg.soundPreset); UiSounds.click();
        });
        sf.add(feelBtn);
        sf.add(new Label(cx + 4, y + 50, "CLICK TO CYCLE PRESETS. YOU CAN TWEAK ANY OPTION AFTER."));
        feelHover = new Toggle(cx + 4, y + 70, 240, "HOVER TICK", cfg.hoverSounds, v -> { cfg.hoverSounds = v; cfg.soundPreset = 0; PipConfig.markDirty(); updateFeelLabel(); });
        feelRelease = new Toggle(cx + 4, y + 88, 240, "CLICK-RELEASE TICK", cfg.releaseSounds, v -> { cfg.releaseSounds = v; cfg.soundPreset = 0; PipConfig.markDirty(); updateFeelLabel(); });
        feelAnim = new Toggle(cx + 4, y + 106, 240, "BUTTON ANIMATIONS", cfg.buttonAnim, v -> { cfg.buttonAnim = v; PipConfig.markDirty(); });
        feelHoverVol = new Slider(cx + 4, y + 128, 260, "HOVER VOLUME", 10, cfg.hoverVolume, v -> { cfg.hoverVolume = v; cfg.soundPreset = 0; PipConfig.markDirty(); updateFeelLabel(); UiSounds.hover(); });
        feelUiVol = new Slider(cx + 4, y + 148, 260, "UI VOLUME", 10, cfg.uiVolume, v -> { cfg.uiVolume = v; cfg.soundPreset = 0; PipConfig.markDirty(); updateFeelLabel(); UiSounds.sliderTick(v / 10f); });
        sf.add(feelHover); sf.add(feelRelease); sf.add(feelAnim); sf.add(feelHoverVol); sf.add(feelUiVol);
        sf.add(new Label(cx + 4, y + 172, "TRY IT:"));
        sf.add(new Button(cx + 4, y + 184, 80, 16, "HOVER", () -> SoundManager.play(Snd.BUTTON_HOVER)));
        sf.add(new Button(cx + 90, y + 184, 80, 16, "CLICK", () -> { SoundManager.play(Snd.BUTTON_PRESS); if (cfg.releaseSounds) SoundManager.play(Snd.BUTTON_RELEASE); }));
        sf.add(new Button(cx + 176, y + 184, 88, 16, "SWITCH", () -> SoundManager.play(Snd.TOGGLE_ON)));
        updateFeelLabel();

        // ---- GLITCH & HACK ----
        List<Widget> gh = groups.get(14);
        gh.add(new Toggle(cx + 4, y + 28, 240, "GLITCH + HACK EFFECTS", cfg.glitchEnabled, v -> { cfg.glitchEnabled = v; PipConfig.markDirty(); }));
        gh.add(new Slider(cx + 4, y + 50, 260, "GLITCH EVERY (MIN S)", 12, (cfg.glitchMinS - 5) / 5, v -> { cfg.glitchMinS = 5 + v * 5; cfg.glitchMaxS = Math.max(cfg.glitchMaxS, cfg.glitchMinS); PipConfig.markDirty(); }));
        gh.add(new Slider(cx + 4, y + 70, 260, "GLITCH EVERY (MAX S)", 12, (cfg.glitchMaxS - 5) / 5, v -> { cfg.glitchMaxS = Math.max(5 + v * 5, cfg.glitchMinS); PipConfig.markDirty(); }));
        gh.add(new Slider(cx + 4, y + 90, 260, "OVERLOAD AFTER MIN (0=NEVER)", 15, cfg.overloadMinutes, v -> { cfg.overloadMinutes = v; PipConfig.markDirty(); }));
        gh.add(new Toggle(cx + 4, y + 114, 240, "REBOOT FLASH", cfg.smackFlash, v -> { cfg.smackFlash = v; PipConfig.markDirty(); }));
        gh.add(new Toggle(cx + 4, y + 132, 240, "REBOOT SCREEN SHAKE", cfg.smackShake, v -> { cfg.smackShake = v; PipConfig.markDirty(); }));
        gh.add(new Toggle(cx + 4, y + 148, 240, "STATE VIGNETTE (LOW HP, DANGER, HACK)", cfg.vignette, v -> { cfg.vignette = v; PipConfig.markDirty(); }));
        gh.add(new Label(cx + 4, y + 170, "REDUCED MOTION OR EFFECTS OFF: NO GLITCH, NO FLASH, A PLAIN"));
        gh.add(new Label(cx + 4, y + 182, "REBOOT REQUIRED BANNER INSTEAD. ESC ALWAYS CLOSES THE DEVICE."));

        // ---- DANGER LED ----
        List<Widget> dl = groups.get(12);
        dl.add(new Toggle(cx + 4, y + 28, 240, "LED SCANNING", cfg.dangerLedEnabled, v -> { cfg.dangerLedEnabled = v; PipConfig.markDirty(); }));
        dl.add(new Toggle(cx + 4, y + 46, 240, "BEEP ON RED", cfg.ledBeepOnRed, v -> { cfg.ledBeepOnRed = v; PipConfig.markDirty(); }));
        dl.add(new Toggle(cx + 4, y + 64, 240, "CUE ON YELLOW / RESTORE", cfg.ledBeepOnYellow, v -> { cfg.ledBeepOnYellow = v; PipConfig.markDirty(); }));
        dl.add(new Toggle(cx + 4, y + 82, 240, "COLOURBLIND SHAPES + BLINK", cfg.ledColorblind, v -> { cfg.ledColorblind = v; PipConfig.markDirty(); }));
        dl.add(new Slider(cx + 4, y + 104, 260, "RADIUS", 6, (cfg.ledRadius - 8) / 4, v -> { cfg.ledRadius = 8 + v * 4; PipConfig.markDirty(); }));
        dl.add(new Slider(cx + 4, y + 122, 260, "RED HP %", 8, cfg.ledHealthPct / 5, v -> { cfg.ledHealthPct = Math.max(5, v * 5); PipConfig.markDirty(); }));
        dl.add(new Slider(cx + 4, y + 140, 260, "HUNGER", 10, cfg.ledHungerLevel, v -> { cfg.ledHungerLevel = v; PipConfig.markDirty(); }));
        dl.add(new Slider(cx + 4, y + 158, 260, "TOOL WEAR %", 10, cfg.ledDurabilityPct / 5, v -> { cfg.ledDurabilityPct = Math.max(5, v * 5); PipConfig.markDirty(); }));
        dl.add(new Slider(cx + 4, y + 176, 260, "RED MOBS", 8, cfg.ledMobsRed, v -> { cfg.ledMobsRed = Math.max(1, v); PipConfig.markDirty(); }));

        // ---- ABOUT ----
        String about = "PIP = Person Information Processor. " + "Inspired by the Pip-Boy from the Fallout series. Not affiliated with or endorsed by Bethesda Softworks, ZeniMax Media or Microsoft. "
                + "Fallout and Pip-Boy are trademarks of their respective owners. This mod contains no Fallout assets. "
                + "All art, fonts, icons and sounds are original or CC0. This mod does not include or download music or lyrics.";
        aboutLines = measure.wrap(about, cw - 8, 14);
        String credits = "Built with Claude, an AI assistant made by Anthropic. "
                + "Thank you to FabricMC for Fabric Loader, Fabric API and Loom, to the JLayer project for MP3 decoding, and to the stb_vorbis authors for Ogg Vorbis (shipped with Minecraft). "
                + "All art, the pixel font, icons and sound effects were created for this mod and are CC0. "
                + "Not affiliated with Mojang, Microsoft or Bethesda. Minecraft is a trademark of Mojang AB.";
        creditLines = measure.wrap(credits, cw - 8, 14);
        List<Widget> ab = groups.get(7);
        ab.add(new Button(cx + 4, y + 148, 200, 14, "EXPORT BACKUP (ZIP)", this::doExport));
        ab.add(new Button(cx + 4, y + 182, 200, 14, "REPLAY INTRO GUIDE", () -> { cfg.onboardingDone = false; PipConfig.markDirty(); backupStatus = "THE GUIDE PLAYS NEXT TIME YOU OPEN THE DEVICE"; }));
        restoreBtn = new Button(cx + 4, y + 165, 200, 14, "RESTORE NEWEST BACKUP", this::doRestore);
        ab.add(restoreBtn);

        updateScaleLabel();

        // ---- COLORS & MODEL ----
        List<Widget> col = groups.get(8);
        String[] tn = {"PRIMARY (BODY)", "SECONDARY (STRAP)", "SCREEN GLOW"};
        for (int i = 0; i < 3; i++) {
            final int ti = i;
            targetBtns[i] = new Button(cx + 4 + i * 100, y + 28, 96, 16, tn[i], () -> selectTarget(ti));
            col.add(targetBtns[i]);
        }
        picker = new ColorPicker(cx + 4, y + 48, cfg.primaryColor, dev.pipboy.pixelated.color.PipColors.DEF_PRIMARY, this::applyColor);
        col.add(picker);
        variantBtn = new Button(cx + 4, y + 182, 120, 16, "", () -> {
            cfg.modelVariant = (cfg.modelVariant + 1) % dev.pipboy.pixelated.render.WristDeviceModel.VARIANT_NAMES.length;
            updateModelLabels(); PipConfig.markDirty();
        });
        wearBtn = new Button(cx + 128, y + 182, 120, 16, "", () -> {
            cfg.weathering = (cfg.weathering + 1) % 3; updateModelLabels(); PipConfig.markDirty();
            dev.pipboy.pixelated.render.WristTexture.invalidate();
        });
        col.add(variantBtn); col.add(wearBtn);
        col.add(new Toggle(cx + 4, y + 204, 240, "USE GLOW COLOR FOR UI", cfg.customGlow, v -> {
            cfg.customGlow = v;
            if (v) Theme.setRamp(dev.pipboy.pixelated.color.PipColors.glowRamp(cfg.glowColor & 0xFFFFFF)); else Theme.set(Theme.preset());
            PipConfig.markDirty();
        }));
        selectTarget(0);
        updateModelLabels();
        syncSelected();
        syncPresets();
    }


    private void updateFeelLabel() { feelBtn.label = "SOUND PRESET: " + FEEL[Math.max(0, Math.min(FEEL.length - 1, PipConfig.get().soundPreset))]; }

    private void applyFeel(int p) {
        PipConfig cfg = PipConfig.get();
        int[] v = FEEL_V[p];
        cfg.soundTheme = v[0]; cfg.hoverSounds = v[1] == 1; cfg.hoverVolume = v[2]; cfg.releaseSounds = v[3] == 1; cfg.uiVolume = v[4];
        feelHover.on = cfg.hoverSounds; feelRelease.on = cfg.releaseSounds; feelHoverVol.value = cfg.hoverVolume; feelUiVol.value = cfg.uiVolume;
        updateFeelLabel(); updateSoundThemeLabel(); PipConfig.markDirty();
    }

    private void updateSoundThemeLabel() { soundThemeBtn.label = "SOUND THEME: " + SoundManager.THEME_LABELS[PipConfig.get().soundTheme]; }

    private void syncTestPage() {
        for (int i = 0; i < soundBtns.size(); i++) soundBtns.get(i).visible = i / PER_PAGE == testPage;
        pageBtn.label = "PAGE " + (testPage + 1) + "/" + ((soundBtns.size() + PER_PAGE - 1) / PER_PAGE);
    }

    private void testPlay(Snd s) {
        if (s == Snd.CRT_HUM_LOOP) { if (!humTest) SoundManager.startHum(); else SoundManager.stopHum(); humTest = !humTest; return; }
        if (s == Snd.CODE_STREAM_LOOP) { if (!streamTest) SoundManager.startCodeStream(); else SoundManager.stopCodeStream(); streamTest = !streamTest; return; }
        SoundManager.play(s);
    }
    private boolean humTest, streamTest;

    private void startDemo() { demoIdx = 0; demoNext = 0; }

    private void updateCrtLabel() {
        crtBtn.label = "CRT EFFECTS: " + new String[]{"OFF", "LOW", "HIGH"}[PipConfig.get().crtQuality];
    }

    private void selectTarget(int t) {
        target = t;
        PipConfig c = PipConfig.get();
        int[] cur = {c.primaryColor, c.secondaryColor, c.glowColor};
        int[] def = {dev.pipboy.pixelated.color.PipColors.DEF_PRIMARY, dev.pipboy.pixelated.color.PipColors.DEF_SECONDARY, dev.pipboy.pixelated.color.PipColors.DEF_GLOW};
        picker.setColor(cur[t], def[t]);
        for (int i = 0; i < 3; i++) targetBtns[i].selected = i == t;
    }

    private void applyColor(int rgb) {
        PipConfig c = PipConfig.get();
        if (target == 0) c.primaryColor = rgb; else if (target == 1) c.secondaryColor = rgb;
        else { c.glowColor = rgb; if (c.customGlow) Theme.setRamp(dev.pipboy.pixelated.color.PipColors.glowRamp(rgb)); }
        PipConfig.markDirty();
    }

    private void updateModelLabels() {
        PipConfig c = PipConfig.get();
        variantBtn.label = dev.pipboy.pixelated.render.WristDeviceModel.VARIANT_NAMES[c.modelVariant];
        wearBtn.label = "WEAR: " + new String[]{"CLEAN", "WORN", "RUSTY"}[c.weathering];
    }

    /** Flat pixel preview of the selected variant in the current colors (front view). */
    private void renderPreview(Canvas c, int px, int py) {
        PipConfig cfg = PipConfig.get();
        int pr = 0xFF000000 | cfg.primaryColor, se = 0xFF000000 | cfg.secondaryColor, gl = 0xFF000000 | cfg.glowColor;
        int v = cfg.modelVariant;
        int cw = new int[]{44, 34, 48}[v], ch = new int[]{30, 26, 32}[v];
        int cxp = px + 26 - cw / 2 + 24, cyp = py + 24 - ch / 2;
        c.fill(px + 8, cyp - 12, 36 + 24 - 8 + 8, 10, se); c.fill(px + 8, cyp + ch + 2, 52, 10, se);       // straps
        c.fill(cxp - 4 + 2, cyp, cw, ch, pr); c.outline(cxp - 2, cyp, cw, ch, Theme.C0);
        c.fill(cxp + 3, cyp + 4, cw - 12, ch - 12, 0xFF050A06); c.fill(cxp + 5, cyp + 6, cw - 16, ch - 16, gl);
        for (int i = 0; i < (v == 1 ? 3 : v == 2 ? 4 : 5); i++) c.fill(cxp + 2 + i * 6, cyp + ch - 6, 4, 3, se);
        if (v == 0) c.fill(cxp + cw - 2, cyp - 14, 2, 14, 0xFFB09246);
        if (v == 2) { c.outline(cxp + 1, cyp + 2, cw - 8, ch - 8, gl); c.fill(cxp + 1, cyp + ch - 3, cw - 6, 1, gl); c.fill(cxp - 2, cyp + 3, 1, ch - 6, gl); c.fill(cxp + cw - 4, cyp + 3, 1, ch - 6, gl); }
        c.text("PREVIEW", px + 4, py + 62, Theme.C1);
    }

    @Override public boolean capturesKeys() { return cat == 8 && picker != null && picker.capturesKeys(); }
    @Override public boolean keyPressed(int key) { return cat == 8 && picker.keyPressed(key); }
    @Override public boolean charTyped(int cp) { return cat == 8 && picker.charTyped(cp); }

    private void setPreset(Theme.Preset p) {
        Theme.set(p); PipConfig.get().preset = p.name(); PipConfig.get().customGlow = false; PipConfig.markDirty(); syncPresets();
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
        if (demoIdx >= 0 && System.currentTimeMillis() >= demoNext) {
            if (demoIdx < demo.length) { SoundManager.play(demo[demoIdx++]); demoNext = System.currentTimeMillis() + 450; } else demoIdx = -1;
        }
        PixelFrame.panel(c, x + 2, y + 4, 128, 8 + CATS.length * 14 + 2, true);
        for (Button b : catButtons) b.render(c, mx, my);
        int cx = x + 136;
        PixelFrame.panel(c, cx, y + 4, w - 136 - 6, 250, true);
        c.text("[ " + CATS[cat] + " ]", cx + 8, y + 10, Theme.HI);
        if (cat == 0) c.text("THEME PRESET", cx + 8, y + 22, Theme.C2);
        if (cat == 7) {
            for (int i = 0; i < aboutLines.length; i++) c.text(aboutLines[i], cx + 8, y + 30 + i * 10, Theme.C3);
            c.text("VERSION 0.4.0-beta2  MC 26.1.2", cx + 8, y + 30 + aboutLines.length * 10 + 8, Theme.C2);
            c.text("RADIO CURRENTLY OPENS TRACKS IN AN EXTERNAL PLAYER.", cx + 8, y + 30 + aboutLines.length * 10 + 20, Theme.C1);
            c.text(backupStatus.length() > 52 ? backupStatus.substring(0, 52) : backupStatus, cx + 8, y + 200, Theme.C2);
        } else if (cat == CREDITS) {
            c.text("MADE BY", cx + 8, y + 30, Theme.C2);
            c.textScaled("lull and falajaude", cx + 8, y + 42, Theme.HI, 2);
            c.icon16(Icon.HEART, cx + 8 + c.textWidth("lull and falajaude") * 2 + 8, y + 40, Theme.C3);
            c.hline(cx + 8, y + 62, 160, Theme.C1);
            for (int i = 0; i < creditLines.length; i++) c.text(creditLines[i], cx + 8, y + 70 + i * 10, Theme.C3);
            c.text("SEE CREDITS.md IN THE MOD FOR THE FULL LICENSE LIST", cx + 8, y + 78 + creditLines.length * 10, Theme.C1);
        } else if (groups.get(cat).isEmpty()) {
            c.text(cat < CAT_STAGE.length && !CAT_STAGE[cat].isEmpty() ? CAT_STAGE[cat] : "NO OPTIONS IN THIS CATEGORY YET", cx + 8, y + 40, Theme.C2);
        }
        List<Widget> g = groups.get(cat);
        for (int i = 0; i < g.size(); i++) g.get(i).render(c, mx, my);
        if (cat == 8) renderPreview(c, cx + 252, y + 176);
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
