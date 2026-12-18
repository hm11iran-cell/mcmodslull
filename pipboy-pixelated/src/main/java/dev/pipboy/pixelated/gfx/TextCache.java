package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded LRU cache of styled Components so draw calls do not allocate for repeated strings. */
public final class TextCache {
    private TextCache() {}

    private static final int MAX = 1024;
    private static final Map<String, Component> CACHE = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Component> eldest) { return size() > MAX; }
    };

    public static Component get(String s) {
        Component c = CACHE.get(s);
        if (c == null) {
            c = Component.literal(s).withStyle(Theme.FONT_STYLE);
            CACHE.put(s, c);
        }
        return c;
    }

    public static void clear() { CACHE.clear(); }
}
