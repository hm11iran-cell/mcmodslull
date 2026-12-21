package dev.pipboy.pixelated.map;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Remembered map colors for one server: 4x4 samples per chunk, per dimension, so areas you left stay on the map.
 * Pure Java (no Minecraft types). Capped (oldest chunks are dropped first) and saved as one gzip file per server.
 */
public final class MapMemory {
    public static final int CAP = 24000;
    private final Map<String, LinkedHashMap<Long, int[]>> dims = new HashMap<>();
    private boolean dirty;

    private static long key(int cx, int cz) { return ((long) cx << 32) | (cz & 0xFFFFFFFFL); }

    private LinkedHashMap<Long, int[]> dim(String d) {
        return dims.computeIfAbsent(d, k -> new LinkedHashMap<>(256, 0.75f, true));
    }

    /** Remember one block-column color (0xRRGGBB, nonzero) at world (wx, wz). Sampled on a 4-block grid inside each chunk. */
    public void put(String dimension, int wx, int wz, int rgb) {
        if ((wx & 3) != 0 || (wz & 3) != 0) return;
        LinkedHashMap<Long, int[]> m = dim(dimension);
        long k = key(wx >> 4, wz >> 4);
        int[] cell = m.get(k);
        if (cell == null) {
            if (m.size() >= CAP) { Iterator<Long> it = m.keySet().iterator(); it.next(); it.remove(); }
            cell = new int[16]; m.put(k, cell);
        }
        int i = ((wz >> 2) & 3) * 4 + ((wx >> 2) & 3);
        if (cell[i] != (rgb | 0x1000000)) { cell[i] = rgb | 0x1000000; dirty = true; }
    }

    /** Remembered color (0xRRGGBB) near world (wx, wz), or -1 when unknown. */
    public int get(String dimension, int wx, int wz) {
        LinkedHashMap<Long, int[]> m = dims.get(dimension);
        if (m == null) return -1;
        int[] cell = m.get(key(wx >> 4, wz >> 4));
        if (cell == null) return -1;
        int v = cell[((wz >> 2) & 3) * 4 + ((wx >> 2) & 3)];
        return v == 0 ? -1 : v & 0xFFFFFF;
    }

    public int chunkCount() { int n = 0; for (var m : dims.values()) n += m.size(); return n; }
    public boolean isDirty() { return dirty; }
    public void clear() { dims.clear(); dirty = true; }

    /** Byte size estimate (for the SERVERS list). */
    public long approxBytes() { return chunkCount() * 72L; }

    public synchronized void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
            out.writeInt(1);
            out.writeInt(dims.size());
            for (var e : dims.entrySet()) {
                out.writeUTF(e.getKey());
                out.writeInt(e.getValue().size());
                for (var c : e.getValue().entrySet()) {
                    out.writeLong(c.getKey());
                    for (int v : c.getValue()) out.writeInt(v);
                }
            }
        }
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        dirty = false;
    }

    public static MapMemory load(Path file) {
        MapMemory mm = new MapMemory();
        if (!Files.exists(file)) return mm;
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            if (in.readInt() != 1) return mm;
            int nd = in.readInt();
            for (int d = 0; d < nd && d < 16; d++) {
                String name = in.readUTF();
                int n = Math.min(in.readInt(), CAP);
                LinkedHashMap<Long, int[]> m = mm.dim(name);
                for (int i = 0; i < n; i++) {
                    long k = in.readLong(); int[] cell = new int[16];
                    for (int j = 0; j < 16; j++) cell[j] = in.readInt();
                    m.put(k, cell);
                }
            }
        } catch (Exception e) { return new MapMemory(); }     // corrupt file: start fresh
        return mm;
    }
}
