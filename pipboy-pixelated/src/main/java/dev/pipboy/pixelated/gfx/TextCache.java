package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded LRU of styled Components so draw calls do not allocate for repeated strings.
 * Uses the original pixel font (assets/pipboy_pixelated/font/terminal.json, bitmap at textures/font/terminal.png)
 * unless the "pixelFont" config option is off, which falls back to the vanilla font.
 */
public final class TextCache {
    private TextCache() {}

    private static final int MAX = 1024;
    private static final Map<String, Component> CACHE = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Component> eldest) { return size() > MAX; }
    };
    private static boolean cachedPixel = true;

    private static Style base() { return PipConfig.get().pixelFont ? Theme.FONT_STYLE : Style.EMPTY; }

    public static Component get(String s) {
        boolean px = PipConfig.get().pixelFont;
        if (px != cachedPixel) { CACHE.clear(); cachedPixel = px; }
        Component c = CACHE.get(s);
        if (c == null) {
            c = Component.literal(s).withStyle(base());
            CACHE.put(s, c);
        }
        return c;
    }

    /** Builds a formatted run (not cached here; callers cache per layout). flags use RichText.BOLD/ITALIC/UNDERLINE/STRIKE. */
    public static Component rich(String s, byte flags) {
        Style st = base();
        if ((flags & 1) != 0) st = st.withBold(Boolean.TRUE);
        if ((flags & 2) != 0) st = st.withItalic(Boolean.TRUE);
        if ((flags & 4) != 0) st = st.withUnderlined(Boolean.TRUE);
        if ((flags & 8) != 0) st = st.withStrikethrough(Boolean.TRUE);
        return Component.literal(s).withStyle(st);
    }

    public static void clear() { CACHE.clear(); }
}
