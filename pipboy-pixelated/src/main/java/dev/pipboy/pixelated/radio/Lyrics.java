package dev.pipboy.pixelated.radio;

import java.util.ArrayList;
import java.util.List;

/** Parsed lyrics: timed lines (synced) or plain text. Lines are sorted by time when synced. */
public final class Lyrics {
    public static final class Line {
        public final long timeMs; public final String text;
        Line(long t, String s) { timeMs = t; text = s; }
    }
    public final List<Line> lines = new ArrayList<>();
    public boolean synced;
    public String title = "", artist = "", album = "";
    public long headerOffsetMs;
    public int warnings;       // malformed lines skipped (one summarized warning)
    public boolean truncated;

    private int ptr;

    /** Index of the current line at {@code posMs}; moves a forward pointer, binary search only after a backwards jump. */
    public int currentIndex(long posMs) {
        if (!synced || lines.isEmpty()) return -1;
        if (ptr >= lines.size() || lines.get(ptr).timeMs > posMs) {          // seek backwards
            int lo = 0, hi = lines.size() - 1, r = -1;
            while (lo <= hi) { int m = (lo + hi) >>> 1; if (lines.get(m).timeMs <= posMs) { r = m; lo = m + 1; } else hi = m - 1; }
            ptr = Math.max(0, r); return r;
        }
        while (ptr + 1 < lines.size() && lines.get(ptr + 1).timeMs <= posMs) ptr++;
        return lines.get(ptr).timeMs <= posMs ? ptr : -1;
    }

    public String plainText() {
        StringBuilder sb = new StringBuilder();
        for (Line l : lines) sb.append(l.text).append('\n');
        return sb.toString();
    }
}
