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
    public int uiVolume = 7;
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
    public String trackedWaypoint = "";
    public boolean autoDeathWaypoint = true;
    public boolean peekEnabled = true;
    public boolean peekLeft = false;
    public boolean dangerLedEnabled = true;
    public boolean showOwner = true;
    public boolean scanlinesEnabled = false;
    public boolean reducedMotion = false;
    public boolean performanceMode = false;
    public boolean showDeviceOnArm = true;
    public boolean showDeviceFirstPerson = true;
    public boolean showDeviceThirdPerson = true;
    public boolean deviceArmLeft = false;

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
                if (c.tasks == null) c.tasks = new ArrayList<>();
                if (c.waypoints == null) c.waypoints = new ArrayList<>();
                if (c.activityLog == null) c.activityLog = new ArrayList<>();
                if (c.favoriteItems == null) c.favoriteItems = new ArrayList<>();
                if (c.trackedWaypoint == null) c.trackedWaypoint = "";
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
        Theme.textScale = c.largeText ? 2 : 1;
        UiSounds.volume = Math.max(0, Math.min(10, c.uiVolume)) / 10f;
    }
}