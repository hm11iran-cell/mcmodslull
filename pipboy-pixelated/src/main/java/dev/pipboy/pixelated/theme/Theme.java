package dev.pipboy.pixelated.theme;

import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * The single shared Theme: palette ramp, spacing, font and frame constants.
 * Every widget reads colors and metrics from here so the whole mod can be reskinned
 * by switching the preset (or by a resource pack replacing the font/icon textures).
 */
public final class Theme {
    private Theme() {}

    public static final String MOD_ID = "pipboy_pixelated";

    public enum Wear { CLEAN, WORN, RUSTY }

    /** Four brightness steps of one hue, plus background, highlight and warning red. */
    public enum Preset {
        RETRO_GREEN("RETRO GREEN", 0xFF04100A, 0xFF0F3A1C, 0xFF1F7A35, 0xFF3FBF5C, 0xFF9DFFB0, 0xFFE6FFE9, Wear.WORN,  35, 20, 25),
        AMBER      ("AMBER TERMINAL", 0xFF140C02, 0xFF4A2E06, 0xFF9A6410, 0xFFE0951C, 0xFFFFD27A, 0xFFFFF1CF, Wear.RUSTY, 40, 25, 30),
        BLUE_VAULT ("BLUE VAULT", 0xFF030A18, 0xFF0E2A5A, 0xFF2A63B8, 0xFF4FA0F0, 0xFFA8D8FF, 0xFFE8F6FF, Wear.CLEAN, 30, 15, 20),
        CLEAN_MIN  ("CLEAN MINIMAL", 0xFF101010, 0xFF3A3A3A, 0xFF7A7A7A, 0xFFBDBDBD, 0xFFF0F0F0, 0xFFFFFFFF, Wear.CLEAN, 10, 0, 5),
        HIGH_CONTRAST("HIGH CONTRAST", 0xFF000000, 0xFF2A2A2A, 0xFFB0B0B0, 0xFFFFFFFF, 0xFFFFE000, 0xFFFFFFFF, Wear.CLEAN, 0, 0, 0);

        public final String label;
        public final int bg, c0, c1, c2, c3, hi;
        public final Wear defaultWear;
        /** Effect defaults in percent (scanlines, bloom, flicker). Used by the CRT stage later. */
        public final int scanlines, bloom, flicker;

        Preset(String label, int bg, int c0, int c1, int c2, int c3, int hi, Wear wear, int scan, int bloom, int flick) {
            this.label = label; this.bg = bg; this.c0 = c0; this.c1 = c1; this.c2 = c2; this.c3 = c3; this.hi = hi;
            this.defaultWear = wear; this.scanlines = scan; this.bloom = bloom; this.flicker = flick;
        }
    }

    /** Warning red is shared by every preset. */
    public static final int WARN = 0xFFFF4A3A;
    public static final int WARN_DIM = 0xFF6B1D16;
    public static final int AMBER_CAUTION = 0xFFFFC23A;

    // ---- live palette (copied from the active preset; read these from widgets) ----
    public static int BG, C0, C1, C2, C3, HI;
    private static Preset current;

    static { set(Preset.RETRO_GREEN); }

    public static void set(Preset p) {
        current = p;
        BG = p.bg; C0 = p.c0; C1 = p.c1; C2 = p.c2; C3 = p.c3; HI = p.hi;
    }

    /** Custom ramp {bg, c0, c1, c2, c3, hi} (0xFFRRGGBB), used by the glow color picker. */
    public static void setRamp(int[] r) { BG = r[0]; C0 = r[1]; C1 = r[2]; C2 = r[3]; C3 = r[4]; HI = r[5]; }

    public static Preset preset() { return current; }

    /** Color slots so widgets can store "which ramp step" and still follow live preset changes. */
    public static final int SLOT_C3 = 0, SLOT_C2 = 1, SLOT_C1 = 2, SLOT_HI = 3, SLOT_WARN = 4, SLOT_C0 = 5;

    public static int slot(int slot) {
        switch (slot) {
            case SLOT_C2: return C2;
            case SLOT_C1: return C1;
            case SLOT_HI: return HI;
            case SLOT_WARN: return WARN;
            case SLOT_C0: return C0;
            default: return C3;
        }
    }

    // ---- spacing and metrics (virtual 480x360 pixels) ----
    public static final int PAD = 4;
    public static final int GAP = 2;
    public static final int ROW_H = 12;
    public static final int FONT_H = 8;
    public static final int BORDER = 1;
    public static final int BRACKET_LEN = 4;
    public static final int SCROLLBAR_W = 6;
    public static final int TOOLTIP_DELAY_MS = 400;
    public static final int TRANSITION_STEPS = 6;
    public static final int TRANSITION_STEP_MS = 40;

    // ---- font: one pixel font, original, defined in assets/pipboy_pixelated/font/terminal.json ----
    public static final Identifier FONT_ID = Identifier.fromNamespaceAndPath(MOD_ID, "terminal");
    public static final Style FONT_STYLE = Style.EMPTY.withFont(new FontDescription.Resource(FONT_ID));
    /** Whole-step text scale: 1 = normal, 2 = large text. */
    public static int textScale = 1;
    /** Glyph used for the blinking block cursor (full block, code point U+2588 mapped in the font). */
    public static final String CURSOR = "\u2588";
}
