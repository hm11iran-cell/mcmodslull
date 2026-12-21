package dev.pipboy.pixelated.map;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Owns the MapMemory of the world you are in: loads it when the world changes, autosaves it, lists and deletes saved maps. */
public final class MapStore {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "pipboy-map-io"); t.setDaemon(true); return t; });
    private static String key = "";
    private static MapMemory mem = new MapMemory();
    private static long lastSave = System.currentTimeMillis();

    private MapStore() {}

    private static Path dir() { return FabricLoader.getInstance().getConfigDir().resolve("pipboy_maps"); }
    private static Path file(String k) { return dir().resolve(WorldKey.fileName(k) + ".bin"); }
    private static Path keyFile(String k) { return dir().resolve(WorldKey.fileName(k) + ".key"); }

    /** Memory for the current world; swaps (and saves the old one) when the world changes. Call from the client thread. */
    public static synchronized MapMemory memory() {
        String k = WorldKey.current();
        if (!k.equals(key)) {
            flush();
            key = k;
            mem = MapMemory.load(file(k));
            lastSave = System.currentTimeMillis();
        }
        if (mem.isDirty() && System.currentTimeMillis() - lastSave > 20000) flush();
        return mem;
    }

    /** Save the current memory on the IO thread (snapshot is the live object; save() is synchronized on it). */
    public static synchronized void flush() {
        if (key.isEmpty() || !mem.isDirty()) return;
        final MapMemory m = mem; final String k = key;
        lastSave = System.currentTimeMillis();
        IO.execute(() -> {
            try { m.save(file(k)); Files.writeString(keyFile(k), k, StandardCharsets.UTF_8); } catch (Exception e) { System.err.println("[pipboy_pixelated] map save failed: " + e); }
        });
    }

    /** Forget the in-memory map so the next call reloads it from disk (after a restore). */
    public static synchronized void forget() { key = ""; mem = new MapMemory(); }

    public static synchronized String currentKey() { return key; }

    /** Saved map keys (from .key sidecar files) with their size in bytes. */
    public static synchronized Map<String, Long> saved() {
        Map<String, Long> out = new TreeMap<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir(), "*.key")) {
            for (Path p : ds) {
                String k = Files.readString(p, StandardCharsets.UTF_8).trim();
                Path f = file(k);
                out.put(k, Files.exists(f) ? Files.size(f) : 0L);
            }
        } catch (Exception ignored) { }
        if (!key.isEmpty() && !out.containsKey(key)) out.put(key, 0L);
        return out;
    }

    public static synchronized void delete(String k) {
        if (k.equals(key)) { mem.clear(); mem = new MapMemory(); }
        try { Files.deleteIfExists(file(k)); Files.deleteIfExists(keyFile(k)); } catch (Exception ignored) { }
    }
}
