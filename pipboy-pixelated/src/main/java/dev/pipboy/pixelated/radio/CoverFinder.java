package dev.pipboy.pixelated.radio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Cover art lookup order: same-name image, embedded art, folder cover. Returns raw image bytes or null (placeholder). */
public final class CoverFinder {
    private CoverFinder() {}
    private static final String[] EXT = {"png", "jpg", "jpeg"};
    private static final String[] FOLDER = {"cover", "folder"};
    private static final long MAX = 12L * 1024 * 1024;

    public static byte[] find(Track t) {
        Path f = t.file(), dir = f.getParent();
        try {
            for (String e : EXT) { byte[] b = tryRead(dir.resolve(t.baseName() + "." + e)); if (b != null) return b; }
            byte[] emb = embedded(t);
            if (emb != null) return emb;
            for (String n : FOLDER) for (String e : EXT) { byte[] b = tryRead(dir.resolve(n + "." + e)); if (b != null) return b; }
        } catch (RuntimeException ignored) { }
        return null;
    }

    private static byte[] embedded(Track t) {
        return switch (t.kind) {
            case MP3 -> Id3.read(t.file(), true).cover;
            case OGG -> VorbisTags.read(t.file(), true).cover;
            default -> null;
        };
    }

    private static byte[] tryRead(Path p) {
        try {
            if (!Files.isRegularFile(p) || Files.size(p) > MAX) return null;
            // case-insensitive file systems and exact-case ones both work: we try the exact name first
            return Files.readAllBytes(p);
        } catch (IOException e) { return null; }
    }

    public static String stationColorKey(String station) { return station.toLowerCase(Locale.ROOT); }
}
