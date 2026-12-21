package dev.pipboy.pixelated.radio;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.DynTex;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cover textures: found and decoded on a background thread (square crop, downscale to the chosen size, optional retro
 * posterize), registered on the render thread, LRU-limited to 64 textures. A missing or broken image yields null, which the
 * UI draws as the generated placeholder; a bad image logs one warning.
 */
public final class CoverCache {
    private CoverCache() {}
    public static final int[] SIZES = {32, 48, 64};
    private static final int MAX = 64;
    private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "pipboy-cover"); t.setDaemon(true); return t; });
    private record Ready(String key, BufferedImage img) {}
    private static final ConcurrentLinkedQueue<Ready> READY = new ConcurrentLinkedQueue<>();
    private static final Set<String> LOADING = Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> NONE = Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> WARNED = new HashSet<>();
    private static final LinkedHashMap<String, Identifier> LRU = new LinkedHashMap<>(80, 0.75f, true);
    private static int counter;

    public static int size() { return SIZES[Math.max(0, Math.min(2, PipConfig.get().coverSize))]; }

    private static String key(Track t) { return t.path + "|" + size() + "|" + PipConfig.get().coverRetro; }

    /** @return the texture (draw it size() x size() pixels) or null while loading / when there is no cover. */
    public static Identifier get(Track t) {
        if (t == null || !PipConfig.get().coversEnabled) return null;
        drain();
        String k = key(t);
        Identifier id = LRU.get(k);
        if (id != null) return id;
        if (NONE.contains(k) || !LOADING.add(k)) return null;
        final int size = size(); final boolean retro = PipConfig.get().coverRetro;
        POOL.execute(() -> {
            BufferedImage out = null;
            try {
                byte[] raw = CoverFinder.find(t);
                if (raw != null) out = prepare(ImageIO.read(new ByteArrayInputStream(raw)), size, retro);
            } catch (Exception | OutOfMemoryError e) {
                synchronized (WARNED) { if (WARNED.add(t.path)) System.err.println("[pipboy_pixelated] cover unreadable for " + t.file().getFileName() + ": " + e); }
            }
            if (out == null) { NONE.add(k); LOADING.remove(k); } else READY.add(new Ready(k, out));
        });
        return null;
    }

    private static void drain() {
        Ready r;
        int budget = 2;                                   // at most two uploads per frame
        while (budget-- > 0 && (r = READY.poll()) != null) {
            LOADING.remove(r.key);
            Identifier id = Identifier.fromNamespaceAndPath("pipboy_pixelated", "covers/c" + (counter++));
            try { DynTex.register(id, r.img); }
            catch (Exception e) { NONE.add(r.key); continue; }
            LRU.put(r.key, id);
            if (LRU.size() > MAX) {
                var it = LRU.entrySet().iterator(); var eldest = it.next(); it.remove();
                DynTex.release(eldest.getValue());
            }
        }
    }

    /** Center square crop, box-filter downscale to size x size, optional 4-level posterize. Pure Java. */
    static BufferedImage prepare(BufferedImage src, int size, boolean retro) {
        if (src == null) return null;
        int sw = src.getWidth(), sh = src.getHeight(), s = Math.min(sw, sh), ox = (sw - s) / 2, oy = (sh - s) / 2;
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            int x0 = ox + x * s / size, x1 = Math.max(x0 + 1, ox + (x + 1) * s / size);
            int y0 = oy + y * s / size, y1 = Math.max(y0 + 1, oy + (y + 1) * s / size);
            long r = 0, g = 0, b = 0; int n = 0;
            for (int yy = y0; yy < y1; yy++) for (int xx = x0; xx < x1; xx++) { int p = src.getRGB(xx, yy); r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; n++; }
            int R = (int) (r / n), G = (int) (g / n), B = (int) (b / n);
            if (retro) { R = (R >> 6) * 85; G = (G >> 6) * 85; B = (B >> 6) * 85; }
            out.setRGB(x, y, 0xFF000000 | R << 16 | G << 8 | B);
        }
        return out;
    }

    public static void clear() {
        for (Identifier id : LRU.values()) DynTex.release(id);
        LRU.clear(); NONE.clear(); READY.clear(); LOADING.clear();
    }
}
