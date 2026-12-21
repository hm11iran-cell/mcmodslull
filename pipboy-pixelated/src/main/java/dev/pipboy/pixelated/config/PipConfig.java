package dev.pipboy.pixelated.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.theme.Theme;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Persistent, backward-compatible client config. File access is isolated from render/tick paths. */
public final class PipConfig {
    public String preset = "RETRO_GREEN";
    public int scaleMode = 0;
    public boolean largeText = false;
    public int uiVolume = 6;
    public int radioVolume = 7, alertVolume = 5, gameVolume = 6, ambienceVolume = 3;
    public boolean muteAllSounds = false, muteInCombat = false, visualSoundCues = true, lowStimulation = false, humEnabled = false;
    /** 0 follow the visual preset, 1 retro, 2 amber, 3 blue, 4 minimal. */
    public int soundTheme = 0;
    /** Hover tick, its volume (0-10), click-release tick, and button animations. */
    public boolean hoverSounds = true, releaseSounds = true, buttonAnim = true;
    public int hoverVolume = 5, soundPreset = 0;
    public boolean reopenLastTab = true;
    public int lastTab = 0;
    public boolean shortcutRow = true;
    public boolean bootAnimation = true;
    /** Use the mod's original pixel font. Turn off to fall back to the vanilla font. */
    public boolean pixelFont = true;
    public Map<String, Integer> arcadeBest = new HashMap<>();
    public Map<String, Long> arcadeSeconds = new HashMap<>();
    public List<NoteEntry> notes = new ArrayList<>();
    public List<TodoEntry> tasks = new ArrayList<>();
    public List<WaypointEntry> waypoints = new ArrayList<>();
    public List<String> activityLog = new ArrayList<>();
    public List<String> favoriteItems = new ArrayList<>();
    /** Most recently opened item ids, newest last (max 30). */
    public List<String> recentItems = new ArrayList<>();
    /** Quick-bar items (max 10). */
    public List<String> pinnedItems = new ArrayList<>();
    /** ITEMS sort mode: 0 A-Z, 1 Z-A, 2 MOD, 3 RECENT. */
    public int itemSort = 0;
    public String trackedWaypoint = "";
    public boolean autoDeathWaypoint = true;
    public boolean peekEnabled = true;
    public boolean peekLeft = false;
    /** 0 bottom-right, 1 bottom-left, 2 top-right, 3 top-left. */
    public int peekCorner = 0;
    public boolean peekSticky = false, peekHideHud = true;
    /** Glitch and hack effects: master switch, idle glitch gap (seconds), overload minutes (0 = never), smack extras. */
    public boolean onboardingDone = false, vignette = true;
    public boolean camFollow = true; public int camStrength = 4;
    public boolean glitchEnabled = true, smackFlash = true, smackShake = true;
    public int glitchMinS = 20, glitchMaxS = 60, overloadMinutes = 5;
    /** Inventory mini panel: enabled, side (0 right, 1 left) and last compact tab. */
    public boolean miniEnabled = true;
    public int miniSide = 0, miniTab = 0;
    /** Peek content toggles. Defaults follow the spec: health/food, coordinates, time, tracked waypoint, now playing. */
    public boolean pkOwner = false, pkHealth = true, pkXp = false, pkCoords = true, pkBiome = false, pkTime = true, pkWeather = false,
            pkLed = false, pkDurability = false, pkWaypoint = true, pkTodo = false, pkNowPlaying = true, pkLyric = false;
    public boolean dangerLedEnabled = true;
    /** Guide chapter ids the player has read to the end. */
    public List<String> guideRead = new ArrayList<>();
    public String guideLast = "";
    /** Danger LED options. Beep on red is off by default, as specified. */
    public boolean ledBeepOnRed = false, ledBeepOnYellow = false, ledColorblind = false;
    public int ledRadius = 16, ledHealthPct = 30, ledHungerLevel = 6, ledDurabilityPct = 15, ledMobsRed = 3;
    public boolean showOwner = true;
    /** Legacy flag from earlier builds; superseded by crtQuality. */
    public boolean scanlinesEnabled = false;
    /** 0 Off, 1 Low, 2 High (High falls back to Low automatically on slow frames). */
    public int crtQuality = 1;
    /** Effect intensities 0..10. */
    public int crtScanlines = 4, crtFlicker = 3, crtCurvature = 4, crtNoise = 3, crtGlow = 4;
    public boolean reducedMotion = false;
    public boolean performanceMode = false, autoPerformance = false;
    public boolean showDeviceOnArm = true;
    public boolean showDeviceFirstPerson = true;
    public boolean showDeviceThirdPerson = true;
    public boolean deviceArmLeft = false;
    /** Other players' wrist devices are not drawn beyond this many blocks (own device is always drawn). */
    public int deviceLodBlocks = 24;
    public boolean showTabDial = true;
    // ---- pixel skin ----
    /** 0..2 -> 2, 3, 4 virtual pixels per skin pixel. */
    public int skinScale = 2, skinAnim = 0, skinFps = 8, skinPalette = 0;
    public boolean skinArmor = true, skinHeld = true, skinGlow = false, skinScanlines = false, skinShadow = true;
    // ---- map ----
    public boolean mapGrid = true, mapChunks = false, mapWaypoints = true;
    // ---- radio ----
    public boolean radioMp3Enabled = true;
    public int radioMaxTracks = 500;
    public boolean radioShuffle = false;
    /** 0 off, 1 all, 2 one. */
    public int radioRepeat = 0;
    public boolean coversEnabled = true, coverRetro = false;
    /** 0 small (32), 1 medium (48), 2 large (64). */
    public int coverSize = 2;
    public List<String> radioFavorites = new ArrayList<>();
    public String radioStation = "";
    /** Per-track lyric sync offset in ms (path -> ms), range -5000..5000. */
    public java.util.Map<String, Integer> lyricOffsets = new java.util.HashMap<>();
    /** Device colors, 0xRRGGBB. Primary tints the case, secondary the straps/accents. */
    public int primaryColor = 0x7A8070, secondaryColor = 0x2E3832;
    /** When true the UI ramp is derived from glowColor instead of the theme preset. */
    public boolean customGlow = false;
    public int glowColor = 0x3FBF5C;
    /** 0 clean, 1 worn, 2 rusty. */
    public int weathering = 1;
    /** 0 Classic, 1 Slim, 2 Compact, 3 Retro. */
    public int modelVariant = 0;
    /** Recently used picker colors (#RRGGBB), newest first, max 8. */
    public List<String> recentColors = new ArrayList<>();
    /** Custom label shown instead of the player name on the device (empty = player name). */
    public String deviceLabel = "";

    public static final class NoteEntry {
        public String title = "Untitled";
        public String body = "";
        /** Span-based rich text JSON (see text/RichText). Empty means the plain body is used. */
        public String bodyJson = "";
        public long updatedAt = System.currentTimeMillis();
        public boolean pinned;
    }

    public static final class TodoEntry {
        public String text = "";
        public String priority = "NORMAL";
        public boolean done;
        public long createdAt = System.currentTimeMillis();
    }

    public static final class WaypointEntry {
        public String name = "Waypoint";
        public String dimension = "minecraft:overworld";
        public int x, y, z;
        public int color = 0xFF3FBF5C;
        /** World key (see WorldKey); empty = legacy entry, claimed by the first world that opens the MAP tab. */
        public String server = "";
        public boolean visible = true;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile PipConfig instance = new PipConfig();
    private static final AtomicBoolean pending = new AtomicBoolean(false);
    private static final ScheduledExecutorService IO = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "pipboy-config-io");
        t.setDaemon(true);
        return t;
    });

    public static PipConfig get() { return instance; }
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("pipboy_pixelated.json"); }

    public static void loadAsync() { IO.execute(PipConfig::loadNow); }

    private static void loadNow() {
        Path f = file();
        if (!Files.exists(f)) return;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            PipConfig c = GSON.fromJson(r, PipConfig.class);
            if (c != null) {
                if (c.arcadeBest == null) c.arcadeBest = new HashMap<>();
                if (c.arcadeSeconds == null) c.arcadeSeconds = new HashMap<>();
                if (c.notes == null) c.notes = new ArrayList<>();
                if (c.peekLeft && c.peekCorner == 0) c.peekCorner = 1;
                if (c.tasks == null) c.tasks = new ArrayList<>();
                if (c.waypoints == null) c.waypoints = new ArrayList<>();
                if (c.activityLog == null) c.activityLog = new ArrayList<>();
                if (c.favoriteItems == null) c.favoriteItems = new ArrayList<>();
                if (c.recentItems == null) c.recentItems = new ArrayList<>();
                if (c.pinnedItems == null) c.pinnedItems = new ArrayList<>();
                if (c.itemSort < 0 || c.itemSort > 3) c.itemSort = 0;
                if (c.trackedWaypoint == null) c.trackedWaypoint = "";
                if (c.modelVariant < 0 || c.modelVariant > 2) c.modelVariant = 0;
                instance = c;
                apply();
            }
        } catch (Exception e) {
            System.err.println("[pipboy_pixelated] config unreadable, using defaults: " + e);
            try {
                Files.move(f, f.resolveSibling("pipboy_pixelated.json.bak"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {}
        }
    }

    public static void markDirty() {
        if (pending.compareAndSet(false, true)) IO.schedule(PipConfig::saveNow, 750, TimeUnit.MILLISECONDS);
    }

    /** Writes the config right now (used before a backup). */
    public static void saveBlocking() { saveNow(); }
    /** Re-reads the config file right now (used after a restore). */
    public static void reloadBlocking() { loadNow(); }

    private static void saveNow() {
        pending.set(false);
        Path f = file();
        Path tmp = f.resolveSibling("pipboy_pixelated.json.tmp");
        try {
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, w);
            }
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("[pipboy_pixelated] config save failed: " + e);
        }
    }

    public static void apply() {
        PipConfig c = instance;
        try {
            Theme.set(Theme.Preset.valueOf(c.preset));
        } catch (RuntimeException e) {
            Theme.set(Theme.Preset.RETRO_GREEN);
        }
        if (c.customGlow) Theme.setRamp(dev.pipboy.pixelated.color.PipColors.glowRamp(c.glowColor & 0xFFFFFF));
        dev.pipboy.pixelated.render.WristTexture.invalidate();
        Theme.textScale = c.largeText ? 2 : 1;
    }
}