package dev.pipboy.pixelated.radio;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;

/** ID3v2 (2.2/2.3/2.4) and ID3v1 tag reading plus MP3 duration estimation. Pure Java; never throws on malformed data. */
public final class Id3 {
    private Id3() {}
    private static final int MAX_TAG = 12 * 1024 * 1024;

    public static TrackTags read(Path p, boolean wantCover) {
        TrackTags t = new TrackTags();
        try (RandomAccessFile f = new RandomAccessFile(p.toFile(), "r")) {
            long audioStart = 0;
            byte[] h = new byte[10];
            if (f.length() >= 10) {
                f.readFully(h);
                if (h[0] == 'I' && h[1] == 'D' && h[2] == '3') {
                    int size = syncsafe(h, 6);
                    audioStart = 10 + size;
                    if (size > 0 && size <= MAX_TAG) {
                        byte[] body = new byte[size]; f.readFully(body);
                        parseV2(h[3] & 255, h[5] & 255, body, t, wantCover);
                    }
                }
            }
            if (t.title.isEmpty() && f.length() >= 128) {
                f.seek(f.length() - 128); byte[] v1 = new byte[128]; f.readFully(v1);
                if (v1[0] == 'T' && v1[1] == 'A' && v1[2] == 'G') {
                    t.title = latin(v1, 3, 30); t.artist = latin(v1, 33, 30); t.album = latin(v1, 63, 30);
                }
            }
            t.durationMs = duration(f, audioStart);
        } catch (IOException | RuntimeException ignored) { }
        return t;
    }

    private static String latin(byte[] b, int o, int n) {
        int e = o; while (e < o + n && b[e] != 0) e++;
        return new String(b, o, e - o, StandardCharsets.ISO_8859_1).trim();
    }

    static int syncsafe(byte[] b, int o) { return (b[o] & 0x7F) << 21 | (b[o + 1] & 0x7F) << 14 | (b[o + 2] & 0x7F) << 7 | (b[o + 3] & 0x7F); }

    private static void parseV2(int ver, int flags, byte[] body, TrackTags t, boolean wantCover) {
        if ((flags & 0x80) != 0) body = unsync(body);
        int pos = 0;
        if (ver >= 3 && (flags & 0x40) != 0 && body.length >= 4) {   // extended header
            int ext = ver == 4 ? syncsafe(body, 0) : ((body[0] & 255) << 24 | (body[1] & 255) << 16 | (body[2] & 255) << 8 | (body[3] & 255)) + 4;
            pos = Math.max(0, Math.min(body.length, ext));
        }
        int idLen = ver == 2 ? 3 : 4, hdr = ver == 2 ? 6 : 10;
        while (pos + hdr <= body.length) {
            if (body[pos] == 0) break;
            String id = new String(body, pos, idLen, StandardCharsets.ISO_8859_1);
            int size = ver == 2 ? (body[pos + 3] & 255) << 16 | (body[pos + 4] & 255) << 8 | (body[pos + 5] & 255)
                    : ver == 4 ? syncsafe(body, pos + 4)
                    : (body[pos + 4] & 255) << 24 | (body[pos + 5] & 255) << 16 | (body[pos + 6] & 255) << 8 | (body[pos + 7] & 255);
            int start = pos + hdr;
            if (size < 0 || start + size > body.length) break;
            byte[] d = Arrays.copyOfRange(body, start, start + size);
            switch (id) {
                case "TIT2", "TT2" -> t.title = text(d);
                case "TPE1", "TP1" -> t.artist = text(d);
                case "TALB", "TAL" -> t.album = text(d);
                case "USLT", "ULT" -> { if (t.lyrics == null) t.lyrics = uslt(d); }
                case "APIC", "PIC" -> { if (wantCover && t.cover == null) t.cover = apic(d, ver == 2); }
                default -> { }
            }
            pos = start + size;
        }
    }

    private static byte[] unsync(byte[] b) {
        byte[] o = new byte[b.length]; int n = 0;
        for (int i = 0; i < b.length; i++) { o[n++] = b[i]; if ((b[i] & 255) == 0xFF && i + 1 < b.length && b[i + 1] == 0) i++; }
        return Arrays.copyOf(o, n);
    }

    private static Charset cs(int enc) {
        return switch (enc) { case 1 -> StandardCharsets.UTF_16; case 2 -> StandardCharsets.UTF_16BE; case 3 -> StandardCharsets.UTF_8; default -> StandardCharsets.ISO_8859_1; };
    }

    /** First string of a text frame. */
    static String text(byte[] d) {
        if (d.length < 2) return "";
        String s = new String(d, 1, d.length - 1, cs(d[0] & 255));
        int z = s.indexOf('\0'); if (z >= 0) s = s.substring(0, z);
        return s.trim();
    }

    private static int termLen(int enc) { return enc == 1 || enc == 2 ? 2 : 1; }

    private static int findTerm(byte[] d, int from, int enc) {
        int tl = termLen(enc);
        for (int i = from; i + tl <= d.length; i += tl) { if (d[i] == 0 && (tl == 1 || d[i + 1] == 0)) return i; }
        return -1;
    }

    private static String uslt(byte[] d) {
        if (d.length < 5) return null;
        int enc = d[0] & 255, p = 4;               // enc + 3-byte language
        int e = findTerm(d, p, enc); if (e < 0) return null;
        return new String(d, e + termLen(enc), d.length - e - termLen(enc), cs(enc)).trim();
    }

    private static byte[] apic(byte[] d, boolean v22) {
        if (d.length < 8) return null;
        int enc = d[0] & 255, p = 1;
        if (v22) p += 3;
        else { while (p < d.length && d[p] != 0) p++; p++; }          // mime, null terminated
        p++;                                                          // picture type
        int e = findTerm(d, p, enc); if (e < 0) return null;          // description
        p = e + termLen(enc);
        return p < d.length ? Arrays.copyOfRange(d, p, d.length) : null;
    }

    // ---- MP3 duration: Xing/Info frame count when present, otherwise CBR estimate from the first frame ----
    private static final int[][] BR = {   // [mpeg1 L3, mpeg2 L3]
            {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0},
            {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0}};
    private static final int[][] SR = {{44100, 48000, 32000}, {22050, 24000, 16000}, {11025, 12000, 8000}};

    static long duration(RandomAccessFile f, long audioStart) throws IOException {
        long len = f.length();
        f.seek(Math.min(audioStart, len));
        byte[] b = new byte[8192];
        int n = f.read(b); if (n < 4) return -1;
        for (int i = 0; i + 4 <= n; i++) {
            if ((b[i] & 255) != 0xFF || (b[i + 1] & 0xE0) != 0xE0) continue;
            int vb = (b[i + 1] >> 3) & 3, layer = (b[i + 1] >> 1) & 3, bri = (b[i + 2] >> 4) & 15, sri = (b[i + 2] >> 2) & 3;
            if (vb == 1 || layer != 1 || bri == 0 || bri == 15 || sri == 3) continue;     // layer III only (layer bits 01)
            boolean v1 = vb == 3;
            int rate = SR[v1 ? 0 : vb == 2 ? 1 : 2][sri], kbps = BR[v1 ? 0 : 1][bri], spf = v1 ? 1152 : 576;
            int mono = ((b[i + 3] >> 6) & 3) == 3 ? 1 : 0;
            int xo = i + 4 + (v1 ? (mono == 1 ? 17 : 32) : (mono == 1 ? 9 : 17));
            if (xo + 12 <= n && ((b[xo] == 'X' && b[xo + 1] == 'i' && b[xo + 2] == 'n' && b[xo + 3] == 'g') || (b[xo] == 'I' && b[xo + 1] == 'n' && b[xo + 2] == 'f' && b[xo + 3] == 'o'))) {
                int fl = b[xo + 7] & 255;
                if ((fl & 1) != 0) {
                    long frames = (long) (b[xo + 8] & 255) << 24 | (b[xo + 9] & 255) << 16 | (b[xo + 10] & 255) << 8 | (b[xo + 11] & 255);
                    return frames * spf * 1000L / rate;
                }
            }
            long audioBytes = len - audioStart - ((len >= 128 + audioStart) ? 128 * 0 : 0);
            return audioBytes * 8L / kbps;     // bytes*8 / (kbps*1000) s = ms
        }
        return -1;
    }
}
