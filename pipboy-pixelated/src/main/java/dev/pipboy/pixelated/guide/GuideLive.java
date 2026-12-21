package dev.pipboy.pixelated.guide;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.lang.reflect.Field;
import java.util.Map;

/** Cached, cheap reads for the live-data blocks inside guide articles. Every read is guarded; nothing here is required. */
public final class GuideLive {
    private GuideLive() {}

    public static final String[][] MILESTONES = {
        {"minecraft:story/mine_stone", "GET STONE TOOLS"}, {"minecraft:story/smelt_iron", "SMELT IRON"},
        {"minecraft:story/obtain_armor", "WEAR IRON ARMOR"}, {"minecraft:story/lava_bucket", "FILL A LAVA BUCKET"},
        {"minecraft:story/mine_diamond", "FIND DIAMONDS"}, {"minecraft:story/enter_the_nether", "ENTER THE NETHER"},
        {"minecraft:nether/find_fortress", "FIND A FORTRESS"}, {"minecraft:nether/obtain_blaze_rod", "GET A BLAZE ROD"},
        {"minecraft:story/follow_ender_eye", "FOLLOW AN EYE OF ENDER"}, {"minecraft:story/enter_the_end", "ENTER THE END"},
        {"minecraft:end/kill_dragon", "FREE THE END (DRAGON)"}, {"minecraft:nether/summon_wither", "SUMMON THE WITHER"},
        {"minecraft:nether/create_beacon", "BUILD A BEACON"}
    };

    private static String version;
    public static String version() {
        if (version == null) {
            try { version = FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("UNKNOWN"); }
            catch (Throwable t) { version = "UNKNOWN"; }
        }
        return version;
    }

    public static String line(String key) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return "NO WORLD LOADED";
        try {
            return switch (key) {
                case "xp" -> "YOUR XP LEVEL: " + p.experienceLevel;
                case "coords" -> "YOU ARE AT " + (int) p.getX() + " " + (int) p.getY() + " " + (int) p.getZ()
                        + "   NETHER EQUIV " + (int) (p.getX() / 8) + " " + (int) (p.getZ() / 8);
                default -> "";
            };
        } catch (Throwable t) { return "UNKNOWN"; }
    }

    /** 1 done, 0 not done, -1 unreadable. Reads the client advancement progress map by type, no field names assumed. */
    public static int[] advancements() {
        int[] out = new int[MILESTONES.length];
        java.util.Arrays.fill(out, -1);
        try {
            LocalPlayer p = Minecraft.getInstance().player;
            if (p == null) return out;
            Object adv = p.connection.getAdvancements();
            Map<?, ?> progress = null;
            for (Field f : adv.getClass().getDeclaredFields()) {
                if (Map.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Map<?, ?> m = (Map<?, ?>) f.get(adv);
                    if (m != null && !m.isEmpty() && m.values().iterator().next() != null && m.values().iterator().next().getClass().getSimpleName().contains("Progress")) { progress = m; break; }
                }
            }
            if (progress == null) return out;
            for (int i = 0; i < MILESTONES.length; i++) {
                out[i] = 0;
                for (Map.Entry<?, ?> e : progress.entrySet()) {
                    Object holder = e.getKey();
                    String id = String.valueOf(holder.getClass().getMethod("id").invoke(holder));
                    if (id.equals(MILESTONES[i][0])) { out[i] = (Boolean) e.getValue().getClass().getMethod("isDone").invoke(e.getValue()) ? 1 : 0; break; }
                }
            }
        } catch (Throwable t) { java.util.Arrays.fill(out, -1); }
        return out;
    }
}
