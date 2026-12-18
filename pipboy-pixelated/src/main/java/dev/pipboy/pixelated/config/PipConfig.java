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
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * JSON config. Reads and writes happen on a background thread (never during rendering); saves are debounced
 * and only happen after markDirty(). A corrupted file is kept as .bak and defaults are used.
 */
public final class PipConfig {
    public String preset = "RETRO_GREEN";
    public int scaleMode = 0;
    public boolean largeText = false;
    public int uiVolume = 7;                 // 0..10
    public boolean reopenLastTab = true;
    public int lastTab = 0;
    public boolean shortcutRow = true;
    public boolean bootAnimation = true;
    public Map<String, Integer> arcadeBest = new HashMap<>();
    public Map<String, Long> arcadeSeconds = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile PipConfig instance = new PipConfig();
    private static final AtomicBoolean pending = new AtomicBoolean(false);
    private static final ScheduledExecutorService IO = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "pipboy-config-io"); t.setDaemon(true); return t;
    });

    public static PipConfig get() { return instance; }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("pipboy_pixelated.json"); }

    /** Starts a background load; the defaults stay active until it finishes. */
    public static void loadAsync() { IO.execute(PipConfig::loadNow); }

    private static void loadNow() {
        Path f = file();
        if (!Files.exists(f)) return;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            PipConfig c = GSON.fromJson(r, PipConfig.class);
            if (c != null) {
                if (c.arcadeBest == null) c.arcadeBest = new HashMap<>();
                if (c.arcadeSeconds == null) c.arcadeSeconds = new HashMap<>();
                instance = c;
            }
        } catch (Exception e) {
            System.err.println("[pipboy_pixelated] config unreadable, using defaults: " + e);
            try { Files.move(f, f.resolveSibling("pipboy_pixelated.json.bak"), StandardCopyOption.REPLACE_EXISTING); } catch (IOException ignored) {}
        }
    }

    /** Debounced background save (750 ms after the last change). */
    public static void markDirty() {
        if (pending.compareAndSet(false, true)) IO.schedule(PipConfig::saveNow, 750, TimeUnit.MILLISECONDS);
    }

    private static void saveNow() {
        pending.set(false);
        Path f = file();
        Path tmp = f.resolveSibling("pipboy_pixelated.json.tmp");
        try {
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) { GSON.toJson(instance, w); }
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            System.err.println("[pipboy_pixelated] config save failed: " + e);
        }
    }

    /** Pushes persisted values into the live Theme and sound volume. Call when the UI opens. */
    public static void apply() {
        PipConfig c = instance;
        try { Theme.set(Theme.Preset.valueOf(c.preset)); } catch (IllegalArgumentException e) { Theme.set(Theme.Preset.RETRO_GREEN); }
        Theme.textScale = c.largeText ? 2 : 1;
        UiSounds.volume = Math.max(0, Math.min(10, c.uiVolume)) / 10f;
    }
}
