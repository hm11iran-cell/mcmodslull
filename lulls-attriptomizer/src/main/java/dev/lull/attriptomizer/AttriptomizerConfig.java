package dev.lull.attriptomizer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public final class AttriptomizerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("lulls-attriptomizer.json");
    public enum PlayerMode { SHOW_ALL, HIDE_ALL, NEARBY_ONLY, HIDE_SELECTED, SELECTED_ONLY }

    public boolean enabled = true;
    public boolean inputMonitorEnabled = true;
    public boolean performanceMonitorEnabled = true;
    public PlayerMode playerMode = PlayerMode.SHOW_ALL;
    public int nearbyRadius = 48;
    public Set<String> selectedPlayers = new TreeSet<>();
    public static AttriptomizerConfig INSTANCE = load();

    public void sanitize() {
        if (playerMode == null) playerMode = PlayerMode.SHOW_ALL;
        nearbyRadius = Math.max(4, Math.min(256, nearbyRadius));
        if (selectedPlayers == null) selectedPlayers = new TreeSet<>();
        Set<String> clean = new TreeSet<>();
        for (String name : selectedPlayers) if (name != null && !name.isBlank()) clean.add(name.trim().toLowerCase(Locale.ROOT));
        selectedPlayers = clean;
    }

    public static AttriptomizerConfig load() {
        try {
            if (Files.exists(FILE)) {
                AttriptomizerConfig c = GSON.fromJson(Files.readString(FILE), AttriptomizerConfig.class);
                if (c != null) { c.sanitize(); INSTANCE = c; return c; }
            }
        } catch (Exception e) { System.err.println("[Attriptomizer] Config load failed: " + e); }
        INSTANCE = new AttriptomizerConfig();
        save();
        return INSTANCE;
    }

    public static void save() {
        try {
            INSTANCE.sanitize();
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(INSTANCE));
        } catch (Exception e) { System.err.println("[Attriptomizer] Config save failed: " + e); }
    }

    public boolean shouldRender(Player target) {
        if (!enabled || target == null) return true;
        Minecraft mc = Minecraft.getInstance();
        Player self = mc.player;
        if (self == null || target == self) return true;
        boolean selected = selectedPlayers.contains(target.getGameProfile().getName().toLowerCase(Locale.ROOT));
        return switch (playerMode) {
            case SHOW_ALL -> true;
            case HIDE_ALL -> false;
            case NEARBY_ONLY -> self.distanceToSqr(target) <= (double) nearbyRadius * nearbyRadius;
            case HIDE_SELECTED -> !selected;
            case SELECTED_ONLY -> selected;
        };
    }
}