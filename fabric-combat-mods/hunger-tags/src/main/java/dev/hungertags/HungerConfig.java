package dev.hungertags;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** .minecraft/config/hungertags.json  (a dedicated server reads its own copy for the "server*" options). */
public final class HungerConfig {
    public enum Style { BARS, NUMBERS, BOTH;
        public Style next() { return values()[(ordinal() + 1) % values().length]; } }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hungertags.json");

    // ---------------- client ----------------
    public boolean enabled = true;
    public boolean showOwn = false;
    public boolean showHunger = true;
    public boolean showSaturation = true;
    public boolean showLungeCount = true;
    public Style style = Style.BOTH;
    public int maxDistance = 24;
    public boolean requireLineOfSight = true;
    public boolean hideWhenSneaking = false;
    public int scalePercent = 100;
    public int yOffset = 6;

    // ---------------- server (the server decides what is shared) ----------------
    public boolean serverShareHunger = true;
    /** Share Lunge info only for a player who is actually holding a Lunge spear (visible to everyone anyway). */
    public boolean serverShareLunge = true;
    /** Server only sends a player's data to someone who could actually see them. No wall-hacking. */
    public boolean serverRequireLineOfSight = true;
    /** Sync every N ticks (2 = 10x per second). Unchanged data is not re-sent. */
    public int serverSyncIntervalTicks = 2;
    public int serverSyncRange = 32;
    /** Hunger points one Lunge costs per enchant level. Vanilla 1.21.11+: 1 (L1=1, L2=2, L3=3). */
    public int lungeCostPerLevel = 1;
    /** Lunge refuses to fire below this much food. Vanilla: 6. */
    public int lungeMinFood = 6;
    /** Exhaustion per hunger point (vanilla drains 1 saturation/food point per 4.0 exhaustion). */
    public double exhaustionPerPoint = 4.0;

    public static HungerConfig INSTANCE = load();

    public void sanitize() {
        maxDistance = Math.max(4, Math.min(64, maxDistance));
        scalePercent = Math.max(50, Math.min(200, scalePercent));
        yOffset = Math.max(-20, Math.min(40, yOffset));
        serverSyncIntervalTicks = Math.max(1, Math.min(100, serverSyncIntervalTicks));
        serverSyncRange = Math.max(8, Math.min(128, serverSyncRange));
        lungeCostPerLevel = Math.max(1, Math.min(6, lungeCostPerLevel));
        lungeMinFood = Math.max(0, Math.min(20, lungeMinFood));
        exhaustionPerPoint = Math.max(0.5, Math.min(16.0, exhaustionPerPoint));
        if (style == null) style = Style.BOTH;
    }

    public static HungerConfig load() {
        try {
            if (Files.exists(FILE)) {
                HungerConfig c = GSON.fromJson(Files.readString(FILE), HungerConfig.class);
                if (c != null) { c.sanitize(); return c; }
            }
        } catch (Exception e) {
            System.err.println("[hungertags] bad config, using defaults: " + e);
        }
        HungerConfig c = new HungerConfig();
        INSTANCE = c;
        save();
        return c;
    }

    public static void save() {
        try {
            INSTANCE.sanitize();
            Files.writeString(FILE, GSON.toJson(INSTANCE));
        } catch (Exception e) {
            System.err.println("[hungertags] could not save config: " + e);
        }
    }
}
