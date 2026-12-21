package dev.pipboy.pixelated.color;

/** Minecraft-free color math: HSV, hex parsing, glow ramp, texture recoloring and weathering. All colors are 0xRRGGBB unless named argb. */
public final class PipColors {
    private PipColors() {}

    // Defaults (match the "green" preset family).
    public static final int DEF_PRIMARY = 0x7A8070, DEF_SECONDARY = 0x2E3832, DEF_GLOW = 0x3FBF5C;
    /** Presets from the spec: green, amber, blue, white (glow colors). */
    public static final String[] PRESET_NAMES = {"GREEN", "AMBER", "BLUE", "WHITE"};
    public static final int[] PRESET_GLOW = {0x3FBF5C, 0xE0951C, 0x4FA0F0, 0xDCDCDC};

    // ---- HSV ----
    /** h in [0,360), s and v in [0,1]. */
    public static int hsvToRgb(float h, float s, float v) {
        h = ((h % 360f) + 360f) % 360f;
        float c = v * s, hp = h / 60f, x = c * (1f - Math.abs(hp % 2f - 1f)), m = v - c;
        float r = 0, g = 0, b = 0;
        if (hp < 1) { r = c; g = x; } else if (hp < 2) { r = x; g = c; } else if (hp < 3) { g = c; b = x; }
        else if (hp < 4) { g = x; b = c; } else if (hp < 5) { r = x; b = c; } else { r = c; b = x; }
        return (Math.round((r + m) * 255) << 16) | (Math.round((g + m) * 255) << 8) | Math.round((b + m) * 255);
    }

    public static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min, h;
        if (d == 0) h = 0;
        else if (max == r) h = 60f * (((g - b) / d) % 6f);
        else if (max == g) h = 60f * ((b - r) / d + 2f);
        else h = 60f * ((r - g) / d + 4f);
        if (h < 0) h += 360f;
        return new float[]{h, max == 0 ? 0 : d / max, max};
    }

    // ---- hex ----
    /** Parses "#RRGGBB" or "RRGGBB"; returns -1 when invalid (so the field can show its red state without applying). */
    public static int parseHex(String s) {
        if (s == null) return -1;
        String t = s.startsWith("#") ? s.substring(1) : s;
        if (t.length() != 6) return -1;
        int v = 0;
        for (int i = 0; i < 6; i++) {
            int d = Character.digit(t.charAt(i), 16);
            if (d < 0) return -1;
            v = (v << 4) | d;
        }
        return v;
    }

    public static String toHex(int rgb) { return String.format("#%06X", rgb & 0xFFFFFF); }

    public static int lerp(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** UI ramp from one glow color: {bg, c0, c1, c2, c3, hi} as 0xFFRRGGBB. */
    public static int[] glowRamp(int glow) {
        int black = 0x000000, white = 0xFFFFFF;
        return new int[]{
                0xFF000000 | lerp(black, glow, 0.06f), 0xFF000000 | lerp(black, glow, 0.24f), 0xFF000000 | lerp(black, glow, 0.50f),
                0xFF000000 | lerp(black, glow, 0.80f), 0xFF000000 | glow, 0xFF000000 | lerp(glow, white, 0.55f)};
    }

    // ---- texture recolor ----
    public static final int WEAR_CLEAN = 0, WEAR_WORN = 1, WEAR_RUSTY = 2;

    private static float lum(int r, int g, int b) { return (0.299f * r + 0.587f * g + 0.114f * b) / 255f; }

    /** Recolors one grey-ish base pixel with {@code tint}: brightness of the base is kept, scaled so mid-grey becomes the tint exactly. */
    public static int tintPixel(int baseRgb, int tint) {
        int r = (baseRgb >> 16) & 255, g = (baseRgb >> 8) & 255, b = baseRgb & 255;
        float k = lum(r, g, b) / 0.50f;                 // mid-grey -> factor 1
        int tr = (tint >> 16) & 255, tg = (tint >> 8) & 255, tb = tint & 255;
        int or, og, ob;
        if (k <= 1f) { or = Math.round(tr * k); og = Math.round(tg * k); ob = Math.round(tb * k); }
        else { float w = Math.min(1f, (k - 1f)); or = Math.round(tr + (255 - tr) * w); og = Math.round(tg + (255 - tg) * w); ob = Math.round(tb + (255 - tb) * w); }
        return (clamp(or) << 16) | (clamp(og) << 8) | clamp(ob);
    }

    /** Deterministic weathering: Worn darkens and scratches a few pixels, Rusty blends toward rust in noisy patches. */
    public static int weather(int rgb, int wear, int px, int py) {
        if (wear == WEAR_CLEAN) return rgb;
        int n = ((px * 73856093) ^ (py * 19349663)) & 0xFF;
        if (wear == WEAR_WORN) {
            int out = lerp(rgb, 0x000000, 0.12f);
            if (n < 22) out = lerp(out, 0xFFFFFF, 0.25f);   // scratches
            return out;
        }
        int out = lerp(rgb, 0x000000, 0.08f);
        if (n < 96) out = lerp(out, 0x8C4A22, 0.35f + (n % 5) * 0.08f);
        return out;
    }

    public static int clamp(int v) { return v < 0 ? 0 : Math.min(255, v); }
}
