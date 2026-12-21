package dev.pipboy.pixelated.radio;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** .lrc / plain lyric parsing with size and line caps. Pure Java, never throws. */
public final class LrcParser {
    private LrcParser() {}
    public static final int MAX_BYTES = 256 * 1024, MAX_LINES = 2000;
    private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern TAG = Pattern.compile("^\\[([a-zA-Z]+):([^\\]]*)]\\s*$");
    private static final Pattern WORD = Pattern.compile("<\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?>");

    /** Decodes UTF-8 (with or without BOM) or UTF-16 (BOM) bytes; falls back to ISO-8859-1. */
    public static String decode(byte[] b) {
        if (b.length > MAX_BYTES) b = java.util.Arrays.copyOf(b, MAX_BYTES);
        if (b.length >= 2 && (b[0] & 255) == 0xFF && (b[1] & 255) == 0xFE) return new String(b, 2, b.length - 2, StandardCharsets.UTF_16LE);
        if (b.length >= 2 && (b[0] & 255) == 0xFE && (b[1] & 255) == 0xFF) return new String(b, 2, b.length - 2, StandardCharsets.UTF_16BE);
        int off = b.length >= 3 && (b[0] & 255) == 0xEF && (b[1] & 255) == 0xBB && (b[2] & 255) == 0xBF ? 3 : 0;
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(b, off, b.length - off)).toString();
        } catch (CharacterCodingException e) { return new String(b, off, b.length - off, StandardCharsets.ISO_8859_1); }
    }

    public static Lyrics parse(String text) {
        Lyrics ly = new Lyrics();
        if (text == null) return ly;
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        String[] raw = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        List<Lyrics.Line> timed = new ArrayList<>(), plain = new ArrayList<>();
        int count = 0;
        for (String line : raw) {
            if (count >= MAX_LINES) { ly.truncated = true; break; }
            String s = line.strip();
            if (s.isEmpty()) continue;
            Matcher tg = TAG.matcher(s);
            if (tg.matches() && !Character.isDigit(tg.group(1).charAt(0))) {
                String k = tg.group(1).toLowerCase(java.util.Locale.ROOT), v = tg.group(2).trim();
                switch (k) {
                    case "ti" -> ly.title = v; case "ar" -> ly.artist = v; case "al" -> ly.album = v;
                    case "offset" -> { try { ly.headerOffsetMs = Long.parseLong(v); } catch (NumberFormatException e) { ly.warnings++; } }
                    default -> { }
                }
                continue;
            }
            Matcher m = STAMP.matcher(s);
            List<Long> stamps = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) { stamps.add(toMs(m)); end = m.end(); }
            if (!stamps.isEmpty()) {
                String body = WORD.matcher(s.substring(end)).replaceAll("").strip();
                for (long t : stamps) { timed.add(new Lyrics.Line(t, body)); count++; }
            } else if (s.startsWith("[") && s.contains("]") && s.matches("^\\[\\d.*")) {
                ly.warnings++;                                        // looks like a timestamp but is malformed
            } else { plain.add(new Lyrics.Line(-1, WORD.matcher(s).replaceAll("")));  count++; }
        }
        if (!timed.isEmpty()) {
            ly.synced = true;
            for (Lyrics.Line l : timed) ly.lines.add(new Lyrics.Line(l.timeMs + ly.headerOffsetMs, l.text));
            ly.lines.sort(Comparator.comparingLong(l -> l.timeMs));
        } else ly.lines.addAll(plain);
        if (ly.warnings > 0) System.err.println("[pipboy_pixelated] lyrics: skipped " + ly.warnings + " malformed line(s)");
        return ly;
    }

    private static long toMs(Matcher m) {
        long min = Long.parseLong(m.group(1)), sec = Long.parseLong(m.group(2));
        String f = m.group(3);
        long ms = 0;
        if (f != null) { ms = Long.parseLong(f); if (f.length() == 1) ms *= 100; else if (f.length() == 2) ms *= 10; }
        return (min * 60 + sec) * 1000 + ms;
    }
}
