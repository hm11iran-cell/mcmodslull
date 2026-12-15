package dev.comboassist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** .minecraft/config/comboassist.json */
public final class ComboConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("comboassist.json");

    /** Master switch. Off = the mod does nothing at all (vanilla behaviour). */
    public boolean enabled = true;

    /** Hold an early click and release it the moment your weapon is charged (one click = one attack). */
    public boolean bufferClicks = true;
    /** How long a held click stays valid, in ticks (20 ticks = 1 s). Older clicks are dropped. */
    public int bufferWindowTicks = 8;
    /** Weapon charge (%) at which a held click is released. */
    public int readyPercent = 100;

    public boolean bufferSpear = true;
    public boolean bufferAxe = true;
    public boolean bufferMace = true;

    /** Removes vanilla's 10-tick "you just missed" click lockout, so a click right after a whiff still registers. */
    public boolean clearMissLockout = true;

    public static ComboConfig INSTANCE = load();

    public void sanitize() {
        bufferWindowTicks = Math.max(1, Math.min(20, bufferWindowTicks));
        readyPercent = Math.max(50, Math.min(100, readyPercent));
    }

    public static ComboConfig load() {
        try {
            if (Files.exists(FILE)) {
                ComboConfig c = GSON.fromJson(Files.readString(FILE), ComboConfig.class);
                if (c != null) { c.sanitize(); return c; }
            }
        } catch (Exception e) {
            System.err.println("[comboassist] bad config, using defaults: " + e);
        }
        ComboConfig c = new ComboConfig();
        INSTANCE = c;
        save();
        return c;
    }

    public static void save() {
        try {
            INSTANCE.sanitize();
            Files.writeString(FILE, GSON.toJson(INSTANCE));
        } catch (Exception e) {
            System.err.println("[comboassist] could not save config: " + e);
        }
    }
}
