package dev.pipboy.pixelated.text;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Locale;

/**
 * Rich text document: plain characters plus per-character formatting (bold, italic, underline, strike, text color,
 * highlight color). Serialized as span-based JSON ({start,end,bold,italic,underline,strike,color,highlight}) with a
 * version field, never as raw formatting codes. No Minecraft classes are used here, so it is unit-testable.
 * A color of 0 means "theme default" (text) or "none" (highlight); otherwise it is 0xRRGGBB.
 */
public final class RichText {
    public static final int VERSION = 1;
    public static final int DEFAULT_MAX_CHARS = 5000;
    public static final byte BOLD = 1, ITALIC = 2, UNDERLINE = 4, STRIKE = 8;

    /** Immutable copy of the document used by undo/redo. */
    public static final class Snapshot {
        final String text; final byte[] flags; final int[] color; final int[] highlight;
        public final int caret, anchor;
        Snapshot(String text, byte[] f, int[] c, int[] h, int caret, int anchor) {
            this.text = text; this.flags = f; this.color = c; this.highlight = h; this.caret = caret; this.anchor = anchor;
        }
    }

    private final StringBuilder text = new StringBuilder();
    private byte[] flags = new byte[64];
    private int[] color = new int[64];
    private int[] highlight = new int[64];
    private int rev;
    public int maxChars = DEFAULT_MAX_CHARS;

    public int length() { return text.length(); }
    public char charAt(int i) { return text.charAt(i); }
    public int revision() { return rev; }
    @Override public String toString() { return text.toString(); }
    public byte flagsAt(int i) { return flags[i]; }
    public int colorAt(int i) { return color[i]; }
    public int highlightAt(int i) { return highlight[i]; }

    private void ensure(int cap) {
        if (cap <= flags.length) return;
        int n = Math.max(cap, flags.length * 2);
        flags = java.util.Arrays.copyOf(flags, n);
        color = java.util.Arrays.copyOf(color, n);
        highlight = java.util.Arrays.copyOf(highlight, n);
    }

    private static String sanitize(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\r') continue;
            if (ch == '\t') { b.append(' '); continue; }
            if (ch < 32 && ch != '\n') continue;
            if (ch == 127) continue;
            b.append(ch);
        }
        return b.toString();
    }

    public void clear() { text.setLength(0); rev++; }

    /** Inserts at pos with the given style. Returns the number of characters actually inserted (limited by maxChars). */
    public int insert(int pos, String s, byte f, int col, int hl) {
        String clean = sanitize(s);
        int room = Math.max(0, maxChars - text.length());
        if (clean.length() > room) clean = clean.substring(0, room);
        int n = clean.length();
        if (n == 0) return 0;
        pos = Math.max(0, Math.min(pos, text.length()));
        int old = text.length();
        ensure(old + n);
        System.arraycopy(flags, pos, flags, pos + n, old - pos);
        System.arraycopy(color, pos, color, pos + n, old - pos);
        System.arraycopy(highlight, pos, highlight, pos + n, old - pos);
        text.insert(pos, clean);
        for (int i = 0; i < n; i++) { flags[pos + i] = f; color[pos + i] = col; highlight[pos + i] = hl; }
        rev++;
        return n;
    }

    public void delete(int start, int end) {
        start = Math.max(0, start); end = Math.min(text.length(), end);
        if (end <= start) return;
        int old = text.length();
        System.arraycopy(flags, end, flags, start, old - end);
        System.arraycopy(color, end, color, start, old - end);
        System.arraycopy(highlight, end, highlight, start, old - end);
        text.delete(start, end);
        rev++;
    }

    private int clampS(int s) { return Math.max(0, Math.min(s, text.length())); }

    public boolean allHave(int start, int end, byte flag) {
        start = clampS(start); end = clampS(end);
        if (end <= start) return false;
        for (int i = start; i < end; i++) if ((flags[i] & flag) == 0) return false;
        return true;
    }

    public void setFlag(int start, int end, byte flag, boolean on) {
        start = clampS(start); end = clampS(end);
        for (int i = start; i < end; i++) flags[i] = (byte) (on ? (flags[i] | flag) : (flags[i] & ~flag));
        if (end > start) rev++;
    }

    public void setColor(int start, int end, int rgb) {
        start = clampS(start); end = clampS(end);
        for (int i = start; i < end; i++) color[i] = rgb & 0xFFFFFF;
        if (end > start) rev++;
    }

    public void setHighlight(int start, int end, int rgb) {
        start = clampS(start); end = clampS(end);
        for (int i = start; i < end; i++) highlight[i] = rgb & 0xFFFFFF;
        if (end > start) rev++;
    }

    public void clearFormat(int start, int end) {
        start = clampS(start); end = clampS(end);
        for (int i = start; i < end; i++) { flags[i] = 0; color[i] = 0; highlight[i] = 0; }
        if (end > start) rev++;
    }

    // ------------------------------------------------------------------ undo / redo support
    public Snapshot snapshot(int caret, int anchor) {
        int n = text.length();
        return new Snapshot(text.toString(), java.util.Arrays.copyOf(flags, n), java.util.Arrays.copyOf(color, n),
                java.util.Arrays.copyOf(highlight, n), caret, anchor);
    }

    public void restore(Snapshot s) {
        text.setLength(0); text.append(s.text);
        ensure(s.text.length());
        System.arraycopy(s.flags, 0, flags, 0, s.flags.length);
        System.arraycopy(s.color, 0, color, 0, s.color.length);
        System.arraycopy(s.highlight, 0, highlight, 0, s.highlight.length);
        rev++;
    }

    // ------------------------------------------------------------------ JSON
    private static String hex(int rgb) { return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF); }

    /** Parses "#RRGGBB" (or RRGGBB). Returns -1 when invalid. */
    public static int parseHex(String s) {
        if (s == null) return -1;
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (t.length() != 6) return -1;
        for (int i = 0; i < 6; i++) if (Character.digit(t.charAt(i), 16) < 0) return -1;
        return Integer.parseInt(t, 16);
    }

    public String toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("version", VERSION);
        o.addProperty("text", text.toString());
        JsonArray spans = new JsonArray();
        int n = text.length(), i = 0;
        while (i < n) {
            int j = i + 1;
            while (j < n && flags[j] == flags[i] && color[j] == color[i] && highlight[j] == highlight[i]) j++;
            if (flags[i] != 0 || color[i] != 0 || highlight[i] != 0) {
                JsonObject sp = new JsonObject();
                sp.addProperty("start", i);
                sp.addProperty("end", j);
                sp.addProperty("bold", (flags[i] & BOLD) != 0);
                sp.addProperty("italic", (flags[i] & ITALIC) != 0);
                sp.addProperty("underline", (flags[i] & UNDERLINE) != 0);
                sp.addProperty("strike", (flags[i] & STRIKE) != 0);
                if (color[i] != 0) sp.addProperty("color", hex(color[i]));
                if (highlight[i] != 0) sp.addProperty("highlight", hex(highlight[i]));
                spans.add(sp);
            }
            i = j;
        }
        o.add("spans", spans);
        return o.toString();
    }

    public static RichText fromPlain(String plain) {
        RichText r = new RichText();
        if (plain != null) r.insert(0, plain, (byte) 0, 0, 0);
        r.rev = 0;
        return r;
    }

    /**
     * Loads a document from JSON. Never throws: invalid or unknown input falls back to {@code fallbackPlain}.
     * Span ranges are clamped and unknown fields ignored (forward compatible).
     */
    public static RichText fromJson(String json, String fallbackPlain) {
        if (json == null || json.isEmpty() || json.charAt(0) != '{') return fromPlain(fallbackPlain);
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String t = o.has("text") ? o.get("text").getAsString() : "";
            RichText r = fromPlain(t);
            if (o.has("spans") && o.get("spans").isJsonArray()) {
                for (JsonElement el : o.getAsJsonArray("spans")) {
                    if (!el.isJsonObject()) continue;
                    JsonObject sp = el.getAsJsonObject();
                    if (!sp.has("start") || !sp.has("end")) continue;
                    int s = Math.max(0, Math.min(r.length(), sp.get("start").getAsInt()));
                    int e = Math.max(0, Math.min(r.length(), sp.get("end").getAsInt()));
                    if (e <= s) continue;
                    r.setFlag(s, e, BOLD, flag(sp, "bold"));
                    r.setFlag(s, e, ITALIC, flag(sp, "italic"));
                    r.setFlag(s, e, UNDERLINE, flag(sp, "underline"));
                    r.setFlag(s, e, STRIKE, flag(sp, "strike"));
                    if (sp.has("color")) { int c = parseHex(sp.get("color").getAsString()); if (c >= 0) r.setColor(s, e, c); }
                    if (sp.has("highlight")) { int c = parseHex(sp.get("highlight").getAsString()); if (c >= 0) r.setHighlight(s, e, c); }
                }
            }
            r.rev = 0;
            return r;
        } catch (Exception ex) {
            return fromPlain(fallbackPlain);
        }
    }

    private static boolean flag(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonPrimitive() && o.get(key).getAsBoolean();
    }
}
