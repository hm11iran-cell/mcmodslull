package dev.pipboy.pixelated.radio;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Detects the real format from the file header so a renamed file never reaches the wrong decoder. */
public final class Sniffer {
    public enum Kind { OGG, MP3, WAV, FLAC, UNKNOWN }
    private Sniffer() {}

    public static Kind byExtension(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        if (n.endsWith(".ogg") || n.endsWith(".oga")) return Kind.OGG;
        if (n.endsWith(".mp3")) return Kind.MP3;
        if (n.endsWith(".wav")) return Kind.WAV;
        if (n.endsWith(".flac")) return Kind.FLAC;
        return Kind.UNKNOWN;
    }

    public static Kind sniff(Path p) throws IOException {
        byte[] h = new byte[4];
        int n;
        try (InputStream in = Files.newInputStream(p)) { n = in.readNBytes(h, 0, 4); }
        return sniff(h, n);
    }

    public static Kind sniff(byte[] h, int n) {
        if (n >= 4 && h[0] == 'O' && h[1] == 'g' && h[2] == 'g' && h[3] == 'S') return Kind.OGG;
        if (n >= 4 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F') return Kind.WAV;
        if (n >= 4 && h[0] == 'f' && h[1] == 'L' && h[2] == 'a' && h[3] == 'C') return Kind.FLAC;
        if (n >= 3 && h[0] == 'I' && h[1] == 'D' && h[2] == '3') return Kind.MP3;
        if (n >= 2 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xE0) == 0xE0) return Kind.MP3;
        return Kind.UNKNOWN;
    }
}
