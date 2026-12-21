package dev.pipboy.pixelated.radio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Finds lyrics the user supplied: (1) sidecar song.lrc / song.txt, (2) embedded tag, (3) "lyrics" sub-folder with the same
 * names. Nothing is downloaded. Results are cached (LRU 20). Call {@link #load} from a background thread.
 */
public final class LyricsLoader {
    private LyricsLoader() {}
    private static final Map<String, Lyrics> CACHE = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Lyrics> e) { return size() > 20; }
    };
    private static final Lyrics NONE = new Lyrics();

    public static synchronized Lyrics cached(Track t) { return CACHE.get(t.path); }

    /** @return lyrics, or an empty Lyrics (no lines) when there are none. */
    public static Lyrics load(Track t) {
        synchronized (LyricsLoader.class) { Lyrics c = CACHE.get(t.path); if (c != null) return c; }
        Lyrics res = find(t);
        synchronized (LyricsLoader.class) { CACHE.put(t.path, res); }
        return res;
    }

    private static Lyrics find(Track t) {
        Path dir = t.file().getParent();
        String base = t.baseName();
        for (Path d : new Path[]{dir, dir.resolve("lyrics")}) {
            for (String ext : new String[]{"lrc", "txt"}) {
                Lyrics l = readFile(d.resolve(base + "." + ext));
                if (l != null) return l;
            }
            if (d == dir) {
                Lyrics emb = embedded(t);
                if (emb != null) return emb;
            }
        }
        return NONE;
    }

    private static Lyrics embedded(Track t) {
        String s = switch (t.kind) {
            case MP3 -> Id3.read(t.file(), false).lyrics;
            case OGG -> VorbisTags.read(t.file(), false).lyrics;
            default -> null;
        };
        if (s == null || s.isBlank()) return null;
        Lyrics l = LrcParser.parse(s);
        return l.lines.isEmpty() ? null : l;
    }

    private static Lyrics readFile(Path p) {
        try {
            if (!Files.isRegularFile(p)) return null;
            byte[] b = Files.readAllBytes(p.toFile().length() > LrcParser.MAX_BYTES ? p : p);
            Lyrics l = LrcParser.parse(LrcParser.decode(b));
            return l.lines.isEmpty() ? null : l;
        } catch (IOException | RuntimeException e) { return null; }
    }
}
