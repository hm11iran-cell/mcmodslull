package dev.pipboy.pixelated.peek;

import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.danger.LedStyle;
import dev.pipboy.pixelated.gfx.TextCache;
import dev.pipboy.pixelated.radio.Lyrics;
import dev.pipboy.pixelated.radio.LyricsLoader;
import dev.pipboy.pixelated.radio.RadioPlayer;
import dev.pipboy.pixelated.radio.Track;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Hold-to-peek HUD. Content is rebuilt at most four times a second into an immutable snapshot; drawing is a handful
 * of fills and cached text. While visible it can also hide the vanilla HUD ("F1 state") through {@link #hidingVanilla()},
 * which the entrypoint wires into wrapped vanilla HUD elements, so this overlay itself stays visible. Zero work when hidden.
 */
public final class PeekHud {
    private PeekHud() {}

    private record Line(String text, int color) {}
    private record Snapshot(List<Line> lines, String nowTitle, float nowFrac, String lyric, boolean led, int danger, String owner) {}

    private static final PeekState STATE = new PeekState();
    private static volatile boolean hideVanilla;
    private static Snapshot snap;
    private static long snapAt, lastMs;

    public static PeekState state() { return STATE; }
    /** True while the peek is on screen and the player wants the vanilla HUD hidden. */
    public static boolean hidingVanilla() { return hideVanilla; }
    public static void reset() { STATE.reset(); hideVanilla = false; snap = null; }

    public static void render(GuiGraphicsExtractor g, boolean keyDown) {
        Minecraft mc = Minecraft.getInstance();
        PipConfig c = PipConfig.get();
        long now = System.currentTimeMillis();
        long dt = lastMs == 0 ? 0 : now - lastMs;
        lastMs = now;
        if (mc.player == null || mc.level == null || mc.screen != null || !c.peekEnabled) {
            if (STATE.visible()) STATE.reset();
            hideVanilla = false;
            return;
        }
        STATE.update(keyDown, c.peekSticky, dt);
        hideVanilla = c.peekHideHud && STATE.visible();
        if (!STATE.visible()) return;

        if (snap == null || now - snapAt >= 250) { snap = build(mc.player, c); snapAt = now; }
        Snapshot s = snap;
        int guiW = mc.getWindow().getGuiScaledWidth(), guiH = mc.getWindow().getGuiScaledHeight();
        int pw = 176;
        int rows = s.lines.size();
        int ph = 24 + rows * 11 + (c.pkNowPlaying && s.nowTitle != null ? 22 : 0) + (s.lyric != null ? 12 : 0) + 6;
        float e = STATE.eased();
        boolean left = c.peekCorner == 1 || c.peekCorner == 3, top = c.peekCorner >= 2;
        int slide = (int) ((pw + 10) * (1f - e));
        int x = left ? 8 - slide : guiW - 8 - pw + slide;
        int y = top ? 8 : guiH - ph - 18;

        g.fill(x, y, x + pw, y + ph, 0xE808140D);
        g.fill(x, y, x + pw, y + 2, Theme.C2);
        g.fill(x, y + ph - 2, x + pw, y + ph, Theme.C1);
        g.fill(x, y, x + 2, y + ph, Theme.C1);
        g.fill(x + pw - 2, y, x + pw, y + ph, Theme.C1);
        g.text(mc.font, TextCache.get("PIP-BOY" + (s.owner.isEmpty() ? "" : " // " + s.owner)), x + 8, y + 7, Theme.HI, false);
        if (c.pkLed) LedStyle.draw(g::fill, x + pw - 16, y + 7, 7, s.danger, Theme.C3);
        int yy = y + 20;
        for (Line l : s.lines) { g.text(mc.font, TextCache.get(l.text), x + 8, yy, l.color, false); yy += 11; }
        if (c.pkNowPlaying && s.nowTitle != null) {
            yy += 2;
            g.text(mc.font, TextCache.get("> " + s.nowTitle), x + 8, yy, Theme.C3, false);
            g.fill(x + 8, yy + 11, x + pw - 8, yy + 13, Theme.C0);
            g.fill(x + 8, yy + 11, x + 8 + (int) ((pw - 16) * s.nowFrac), yy + 13, Theme.HI);
            yy += 18;
        }
        if (s.lyric != null) g.text(mc.font, TextCache.get(s.lyric), x + 8, yy, Theme.C2, false);
    }

    private static Snapshot build(LocalPlayer p, PipConfig c) {
        List<Line> out = new ArrayList<>();
        if (c.pkHealth) out.add(new Line("HP " + Math.round(p.getHealth()) + "/" + Math.round(p.getMaxHealth()) + "   FOOD " + p.getFoodData().getFoodLevel(), Theme.C3));
        if (c.pkXp) out.add(new Line("XP LEVEL " + p.experienceLevel, Theme.C3));
        if (c.pkCoords) out.add(new Line("XYZ " + (int) p.getX() + " " + (int) p.getY() + " " + (int) p.getZ() + "  " + p.getDirection().getName().toUpperCase(Locale.ROOT), Theme.C3));
        if (c.pkBiome) {
            String biome = "UNKNOWN";
            try { biome = p.level().getBiome(p.blockPosition()).getRegisteredName().replace("minecraft:", "").replace('_', ' ').toUpperCase(Locale.ROOT); } catch (Throwable ignored) { /* keep UNKNOWN */ }
            out.add(new Line("BIOME " + biome, Theme.C3));
        }
        if (c.pkTime) {
            long t = p.level().getDayTime();
            int mins = (int) (((t + 6000) % 24000) * 1440 / 24000);
            out.add(new Line(String.format(Locale.ROOT, "%02d:%02d  DAY %d", mins / 60, mins % 60, t / 24000 + 1), Theme.C3));
        }
        if (c.pkWeather) out.add(new Line("WEATHER " + (p.level().isThundering() ? "THUNDER" : p.level().isRaining() ? "RAIN" : "CLEAR"), Theme.C3));
        if (c.pkDurability) {
            ItemStack h = p.getMainHandItem();
            if (!h.isEmpty() && h.isDamageableItem()) {
                int left = h.getMaxDamage() - h.getDamageValue();
                int pct = left * 100 / Math.max(1, h.getMaxDamage());
                out.add(new Line("TOOL " + left + " LEFT" + (pct < c.ledDurabilityPct ? "  LOW!" : ""), pct < c.ledDurabilityPct ? Theme.WARN : Theme.C3));
            }
        }
        if (c.pkWaypoint) {
            for (PipConfig.WaypointEntry w : c.waypoints) {
                if (!w.name.equals(c.trackedWaypoint) || !(w.server == null || w.server.isEmpty() || w.server.equals(dev.pipboy.pixelated.map.WorldKey.current()))) continue;
                double dx = w.x + 0.5 - p.getX(), dz = w.z + 0.5 - p.getZ();
                double yaw = Math.toDegrees(Math.atan2(-dx, dz)), rel = ((yaw - p.getYRot()) % 360 + 540) % 360 - 180;
                String[] arrows = {"^", "/", ">", "\\", "v", "/", "<", "\\"};
                String arrow = arrows[(int) Math.floor(((rel + 360 + 22.5) % 360) / 45) % 8];
                boolean sameDim = w.dimension.equals(p.level().dimension().identifier().toString());
                out.add(new Line("> " + w.name + (sameDim ? "  " + arrow + " " + (int) Math.hypot(dx, dz) + "M" : "  OTHER DIMENSION"), Theme.HI));
                break;
            }
        }
        if (c.pkTodo) {
            for (PipConfig.TodoEntry t : c.tasks) if (!t.done) { out.add(new Line("TODO " + cut(t.text, 24), "HIGH".equals(t.priority) ? Theme.WARN : Theme.C2)); break; }
        }
        Track tr = RadioPlayer.current();
        String title = null; float frac = 0f; String lyric = null;
        if (tr != null && RadioPlayer.isPlaying()) {
            title = cut(tr.display(), 26);
            long dur = RadioPlayer.durationMs();
            frac = dur > 0 ? Math.max(0f, Math.min(1f, RadioPlayer.positionMs() / (float) dur)) : 0f;
            if (c.pkLyric) {
                Lyrics ly = LyricsLoader.cached(tr);
                if (ly != null && !ly.lines.isEmpty()) { int i = ly.currentIndex(RadioPlayer.positionMs()); if (i >= 0) lyric = cut(ly.lines.get(i).text, 28); }
            }
        }
        String owner = c.showOwner ? (c.deviceLabel == null || c.deviceLabel.isBlank() ? p.getName().getString() : c.deviceLabel) : "";
        return new Snapshot(List.copyOf(out), title, frac, lyric, c.pkLed, ClientStatus.dangerLevel(), cut(owner, 14));
    }

    private static String cut(String s, int n) { return s == null ? "" : s.length() > n ? s.substring(0, n - 3) + "..." : s; }
}
