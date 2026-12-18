package dev.pipboy.pixelated.gfx;

import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded LRU of plain vanilla-font Components. The old forced bitmap font rendered unreadable placeholders on some clients. */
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
            c = Component.literal(s);
            CACHE.put(s, c);
        }
        return c;
    }

    public static void clear() { CACHE.clear(); }
}
