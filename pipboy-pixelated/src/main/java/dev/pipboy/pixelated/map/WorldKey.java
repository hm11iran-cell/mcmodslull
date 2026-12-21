package dev.pipboy.pixelated.map;

import net.minecraft.client.Minecraft;

/** Identifies the current world for per-server waypoints and map memory. Singleplayer: "sp:<level name>", multiplayer: "mp:<address>". */
public final class WorldKey {
    private WorldKey() {}

    public static String current() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getSingleplayerServer() != null) {
                String n = mc.getSingleplayerServer().getWorldData().getLevelName();
                return "sp:" + (n == null || n.isBlank() ? "world" : n);
            }
            var sd = mc.getCurrentServer();
            if (sd != null && sd.ip != null) return "mp:" + sd.ip.toLowerCase(java.util.Locale.ROOT);
        } catch (Throwable ignored) { /* API names unverified: fall through */ }
        return "unknown";
    }

    /** File-safe name for a key. */
    public static String fileName(String key) { return key.replaceAll("[^A-Za-z0-9._-]", "_"); }

    public static String pretty(String key) {
        if (key.startsWith("sp:")) return "SOLO " + key.substring(3);
        if (key.startsWith("mp:")) return key.substring(3);
        return key;
    }
}
