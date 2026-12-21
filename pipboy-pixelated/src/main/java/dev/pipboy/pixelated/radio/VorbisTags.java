package dev.pipboy.pixelated.radio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;

/** Reads Vorbis comments (title/artist/album/lyrics/embedded cover) and the duration from an Ogg Vorbis file. Pure Java. */
public final class VorbisTags {
    private VorbisTags() {}
    private static final int MAX_HEADER = 12 * 1024 * 1024;

    public static TrackTags read(Path p, boolean wantCover) {
        TrackTags t = new TrackTags();
        try (RandomAccessFile f = new RandomAccessFile(p.toFile(), "r")) {
            // collect the first three packets (identification, comment, setup) as far as needed: we need packet 0 and 1
            ByteArrayOutputStream cur = new ByteArrayOutputStream();
            byte[][] pk = new byte[2][]; int count = 0;
            long total = 0;
            while (count < 2 && f.getFilePointer() + 27 <= f.length() && total < MAX_HEADER) {
                byte[] h = new byte[27]; f.readFully(h);
                if (h[0] != 'O' || h[1] != 'g' || h[2] != 'g' || h[3] != 'S') break;
                int segs = h[26] & 255; byte[] st = new byte[segs]; f.readFully(st);
                for (int s = 0; s < segs && count < 2; s++) {
                    int l = st[s] & 255; byte[] d = new byte[l]; f.readFully(d); cur.write(d); total += l;
                    if (l < 255) { pk[count++] = cur.toByteArray(); cur.reset(); }
                }
                if (count < 2) { /* remaining segments of this page were consumed above; continue */ }
            }
            int rate = 0;
            if (pk[0] != null && pk[0].length >= 16 && pk[0][0] == 1) rate = le32(pk[0], 12);
            if (pk[1] != null && pk[1].length > 7 && pk[1][0] == 3) parseComments(pk[1], 7, t, wantCover);
            if (rate > 0) {
                long g = lastGranule(f);
                if (g > 0) t.durationMs = g * 1000L / rate;
            }
        } catch (IOException | RuntimeException ignored) { }
        return t;
    }

    private static int le32(byte[] b, int o) { return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24; }
    private static int be32(byte[] b, int o) { return (b[o] & 255) << 24 | (b[o + 1] & 255) << 16 | (b[o + 2] & 255) << 8 | (b[o + 3] & 255); }

    private static long lastGranule(RandomAccessFile f) throws IOException {
        long len = f.length(), start = Math.max(0, len - 70000);
        f.seek(start); byte[] b = new byte[(int) (len - start)]; f.readFully(b);
        for (int i = b.length - 27; i >= 0; i--) {
            if (b[i] == 'O' && b[i + 1] == 'g' && b[i + 2] == 'g' && b[i + 3] == 'S') {
                long g = 0; for (int k = 7; k >= 0; k--) g = (g << 8) | (b[i + 6 + k] & 255);
                return g;
            }
        }
        return -1;
    }

    private static void parseComments(byte[] d, int p, TrackTags t, boolean wantCover) {
        try {
            int vl = le32(d, p); p += 4 + vl;
            int n = le32(d, p); p += 4;
            for (int i = 0; i < n && p + 4 <= d.length; i++) {
                int l = le32(d, p); p += 4;
                if (l < 0 || p + l > d.length) break;
                String kv = new String(d, p, l, StandardCharsets.UTF_8); p += l;
                int eq = kv.indexOf('='); if (eq <= 0) continue;
                String k = kv.substring(0, eq).toUpperCase(java.util.Locale.ROOT), v = kv.substring(eq + 1);
                switch (k) {
                    case "TITLE" -> { if (t.title.isEmpty()) t.title = v.trim(); }
                    case "ARTIST" -> { if (t.artist.isEmpty()) t.artist = v.trim(); }
                    case "ALBUM" -> { if (t.album.isEmpty()) t.album = v.trim(); }
                    case "LYRICS", "UNSYNCEDLYRICS" -> { if (t.lyrics == null) t.lyrics = v; }
                    case "METADATA_BLOCK_PICTURE" -> { if (wantCover && t.cover == null) t.cover = flacPicture(Base64.getMimeDecoder().decode(v)); }
                    default -> { }
                }
            }
        } catch (RuntimeException ignored) { }
    }

    /** FLAC PICTURE block: type, mime, description, w, h, depth, colors, data. */
    static byte[] flacPicture(byte[] b) {
        int p = 4; int ml = be32(b, p); p += 4 + ml; int dl = be32(b, p); p += 4 + dl; p += 16;
        int n = be32(b, p); p += 4;
        if (n <= 0 || p + n > b.length) return null;
        return java.util.Arrays.copyOfRange(b, p, p + n);
    }
}
