package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.radio.*;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.CoverImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;

import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Radio tab: stations, track list, now playing with cover, seek bar, queue, favorites, unreadable-files popup. */
public final class RadioPage extends Page {
    private static final ExecutorService SCANNER = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "pipboy-radio-scan"); t.setDaemon(true); return t; });
    private static final AtomicBoolean SCANNING = new AtomicBoolean();
    private static volatile MusicLibrary.Result LIB = new MusicLibrary.Result();
    private static volatile String scanError = "";

    private int station, stationOff, trackOff;
    private boolean showProblems, showLyrics, follow = true;
    private volatile Lyrics lyrics;
    private String lyricsFor = "";
    private boolean lyricsLoading;
    private float scrollLine;
    private int plainOff;

    public RadioPage() { if (LIB.stations.isEmpty()) scan(); }

    private static Path root() { return FabricLoader.getInstance().getGameDir().resolve("pipboy_pixelated").resolve("music"); }

    private static void scan() {
        if (!SCANNING.compareAndSet(false, true)) return;
        SCANNER.execute(() -> {
            try {
                PipConfig c = PipConfig.get();
                Path cfg = FabricLoader.getInstance().getConfigDir().resolve("pipboy_pixelated");
                LIB = new MusicLibrary(root(), cfg.resolve("music_index.json")).scan(Math.max(10, c.radioMaxTracks), c.radioMp3Enabled);
                scanError = "";
            } catch (Exception e) { scanError = String.valueOf(e.getMessage()); }
            finally { SCANNING.set(false); }
        });
    }

    /** Station 0 is FAVORITES, the rest follow the library. */
    private List<Track> tracksOf(int s) {
        List<Track> out = new ArrayList<>();
        if (s == 0) {
            for (var st : LIB.stations) for (Track t : st.tracks) if (PipConfig.get().radioFavorites.contains(t.path)) out.add(t);
        } else if (s - 1 < LIB.stations.size()) out.addAll(LIB.stations.get(s - 1).tracks);
        return out;
    }

    private static String mmss(long ms) { long s = Math.max(0, ms) / 1000; return (s / 60) + ":" + String.format("%02d", s % 60); }
    private static String cut(String s, int n) { return s.length() > n ? s.substring(0, n - 2) + ".." : s; }

    @Override
    public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 2, w - 8, h - 6, true);
        c.icon2x(Icon.RADIO, x + 10, y + 6, Theme.HI);
        c.text("[ RADIO ]", x + 32, y + 10, Theme.HI);
        btn(c, x + 250, y + 8, 56, "RESCAN", mx, my); btn(c, x + 310, y + 8, 72, "OPEN FOLDER", mx, my);
        if (!LIB.problems.isEmpty() || !RadioPlayer.runtimeProblems().isEmpty()) btn(c, x + 386, y + 8, 70, (LIB.problems.size() + RadioPlayer.runtimeProblems().size()) + " BAD FILES", mx, my);

        // stations
        PixelFrame.panel(c, x + 8, y + 26, 100, 232, false);
        int sc = LIB.stations.size() + 1;
        for (int i = 0; i < Math.min(14, sc - stationOff); i++) {
            int idx = stationOff + i, yy = y + 32 + i * 16;
            String n = idx == 0 ? "* FAVORITES" : LIB.stations.get(idx - 1).name;
            if (idx == station) c.fill(x + 10, yy - 1, 96, 14, Theme.C0);
            c.fill(x + 12, yy + 2, 4, 8, stationColor(n));
            c.text(cut(n.toUpperCase(), 13), x + 20, yy + 2, idx == station ? Theme.HI : Theme.C3);
        }
        Track now0 = RadioPlayer.current();
        String key = now0 == null ? "" : now0.path;
        if (!key.equals(lyricsFor)) {
            lyricsFor = key; lyrics = null; plainOff = 0; scrollLine = 0; follow = true;
            if (now0 != null) { lyricsLoading = true; final Track tt = now0; SCANNER.execute(() -> { Lyrics l = LyricsLoader.load(tt); if (tt.path.equals(lyricsFor)) lyrics = l; lyricsLoading = false; }); }
        }
        boolean hasLy = lyrics != null && !lyrics.lines.isEmpty();
        if (hasLy) btn(c, x + 190, y + 8, 56, showLyrics ? "TRACKS" : "LYRICS", mx, my);
        else if (now0 != null) c.text(lyricsLoading ? "Loading lyrics..." : "No lyrics", x + 180, y + 12, Theme.C1);
        if (!hasLy) showLyrics = false;
        // tracks
        List<Track> tr = tracksOf(station);
        PixelFrame.panel(c, x + 112, y + 26, 196, 232, false);
        if (showLyrics) renderLyrics(c, mx, my);
        else if (tr.isEmpty()) {
            c.text(SCANNING.get() ? "SCANNING..." : LIB.stations.isEmpty() ? "NO MUSIC FOUND" : "EMPTY", x + 120, y + 36, Theme.C2);
            c.text("Put .ogg/.mp3/.wav files in", x + 120, y + 52, Theme.C1); c.text("the music folder (sub-folders", x + 120, y + 64, Theme.C1);
            c.text("become stations), then Rescan.", x + 120, y + 76, Theme.C1);
        }
        Track cur = RadioPlayer.current();
        trackOff = Math.max(0, Math.min(trackOff, Math.max(0, tr.size() - 14)));
        for (int i = 0; i < (showLyrics ? 0 : Math.min(14, tr.size() - trackOff)); i++) {
            Track t = tr.get(trackOff + i); int yy = y + 32 + i * 16;
            boolean now = cur != null && cur.path.equals(t.path);
            if (now) c.fill(x + 114, yy - 1, 192, 14, Theme.C0);
            boolean fav = PipConfig.get().radioFavorites.contains(t.path);
            c.icon(Icon.STAR, x + 116, yy + 1, fav ? Theme.HI : Theme.C0);
            c.text(cut(t.title, 21), x + 128, yy + 2, now ? Theme.HI : Theme.C3);
            c.text(t.durationMs > 0 ? mmss(t.durationMs) : "--:--", x + 262, yy + 2, Theme.C1);
            c.text("+", x + 298, yy + 2, Theme.C2);
        }
        // now playing
        PixelFrame.panel(c, x + 312, y + 26, 144, 232, false);
        c.text("NOW PLAYING", x + 320, y + 32, Theme.C2);
        Identifier cov = CoverCache.get(cur);
        int cs = CoverCache.size(), cx = x + 312 + (144 - cs) / 2;
        if (cov != null) { c.texture(cov, cx, y + 44, cs, cs); c.outline(cx - 1, y + 43, cs + 2, cs + 2, Theme.C2); }
        else { CoverImage ph = new CoverImage(cx, y + 44, cs); ph.render(c, mx, my); }
        int ty = y + 44 + cs + 8;
        if (cur == null) c.text("NOTHING PLAYING", x + 320, ty, Theme.C1);
        else {
            c.text(cut(cur.title, 22), x + 320, ty, Theme.HI);
            c.text(cut(cur.artist.isEmpty() ? "UNKNOWN ARTIST" : cur.artist, 22), x + 320, ty + 12, Theme.C3);
            c.text(cut(cur.album, 22), x + 320, ty + 24, Theme.C2);
            long pos = RadioPlayer.positionMs(), dur = RadioPlayer.durationMs();
            c.text(mmss(pos) + " / " + (dur > 0 ? mmss(dur) : "--:--"), x + 320, ty + 38, Theme.C2);
            c.outline(x + 320, ty + 50, 128, 7, Theme.C2);
            if (dur > 0) c.fill(x + 322, ty + 52, (int) (124L * Math.min(pos, dur) / dur), 3, Theme.C3);
        }
        int by = y + 218;
        btn(c, x + 318, by, 26, "<<", mx, my); btn(c, x + 346, by, 40, RadioPlayer.isPlaying() ? "PAUSE" : "PLAY", mx, my); btn(c, x + 388, by, 26, ">>", mx, my);
        btn(c, x + 416, by, 36, "STOP", mx, my);
        PipConfig p = PipConfig.get();
        btn(c, x + 318, by + 18, 60, "SHUF " + (p.radioShuffle ? "ON" : "OFF"), mx, my);
        btn(c, x + 382, by + 18, 70, "REP " + new String[]{"OFF", "ALL", "ONE"}[p.radioRepeat], mx, my);
        if (RadioPlayer.lastError().length() > 0) c.text(cut(RadioPlayer.lastError(), 40), x + 12, y + h - 18, Theme.WARN);
        else c.text(SCANNING.get() ? "SCANNING..." : scanError.isEmpty() ? "USER MUSIC ONLY // NOTHING IS DOWNLOADED" : scanError, x + 12, y + h - 18, scanError.isEmpty() ? Theme.C1 : Theme.WARN);

        if (showProblems) {
            PixelFrame.panel(c, x + 60, y + 40, 344, 200, true);
            c.text("FILES THAT COULD NOT BE READ  (click to close)", x + 70, y + 48, Theme.WARN);
            List<MusicLibrary.Problem> all = new ArrayList<>(LIB.problems); all.addAll(RadioPlayer.runtimeProblems());
            for (int i = 0; i < Math.min(11, all.size()); i++) {
                c.text(cut(all.get(i).file(), 22), x + 70, y + 66 + i * 14, Theme.C3);
                c.text(cut(all.get(i).reason(), 30), x + 190, y + 66 + i * 14, Theme.C2);
            }
        }
    }

    private int offsetMs(Track t) { return PipConfig.get().lyricOffsets.getOrDefault(t.path, 0); }

    private void renderLyrics(Canvas c, int mx, int my) {
        Lyrics ly = lyrics; Track t = RadioPlayer.current();
        int px = x + 116, py = y + 30, rows = 13, lh = 15;
        if (ly == null || t == null) return;
        if (ly.synced) {
            long pos = RadioPlayer.positionMs() - offsetMs(t);
            int cur = ly.currentIndex(pos);
            if (follow) { float target = Math.max(0, cur); scrollLine += (target - scrollLine) * 0.2f; if (Math.abs(target - scrollLine) < 0.02f) scrollLine = target; }
            int first = (int) Math.floor(scrollLine) - rows / 2;
            for (int i = 0; i <= rows; i++) {
                int idx = first + i; if (idx < 0 || idx >= ly.lines.size()) continue;
                int yy = py + Math.round((i - (scrollLine - (float) Math.floor(scrollLine))) * lh);
                if (yy < py - 2 || yy > py + rows * lh - lh + 2) continue;
                boolean on = idx == cur;
                c.text(cut(ly.lines.get(idx).text, on ? 30 : 32), px + (on ? 2 : 6), yy, on ? Theme.HI : Theme.C1);
            }
            btn(c, x + 116, y + 240, 22, "-", mx, my); btn(c, x + 140, y + 240, 22, "+", mx, my);
            c.text(String.format("%+.1fs", offsetMs(t) / 1000f), x + 166, y + 243, Theme.C2);
            btn(c, x + 206, y + 240, 52, follow ? "FOLLOW" : "RESUME", mx, my);
        } else {
            int maxOff = Math.max(0, ly.lines.size() - rows);
            plainOff = Math.max(0, Math.min(plainOff, maxOff));
            for (int i = 0; i < rows && plainOff + i < ly.lines.size(); i++) c.text(cut(ly.lines.get(plainOff + i).text, 32), px + 4, py + i * lh, Theme.C3);
        }
        btn(c, x + 262, y + 240, 42, "COPY", mx, my);
    }

    private static int stationColor(String n) { int[] pal = {Theme.C3, Theme.HI, Theme.C2, Theme.WARN}; return pal[Math.floorMod(n.hashCode(), pal.length)]; }

    private void btn(Canvas c, int bx, int by, int bw, String t, int mx, int my) {
        boolean hot = mx >= bx && mx < bx + bw && my >= by && my < by + 14;
        c.fill(bx, by, bw, 14, hot ? Theme.C1 : Theme.C0); c.outline(bx, by, bw, 14, hot ? Theme.C3 : Theme.C1);
        c.text(t, bx + Math.max(2, (bw - t.length() * 6) / 2 + 1), by + 3, Theme.C3);
    }

    private void setOffset(Track t, int ms) {
        ms = Math.max(-5000, Math.min(5000, ms));
        PipConfig.get().lyricOffsets.put(t.path, ms); PipConfig.markDirty(); UiSounds.selectTick();
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    @Override
    public boolean mouseClicked(int mx, int my, int b) {
        if (showProblems) { showProblems = false; return true; }
        PipConfig p = PipConfig.get();
        if (in(mx, my, x + 250, y + 8, 56, 14)) { UiSounds.click(); scan(); return true; }
        if (in(mx, my, x + 310, y + 8, 72, 14)) { UiSounds.click(); try { Files.createDirectories(root()); if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(root().toFile()); } catch (Exception e) { scanError = "Could not open folder"; } return true; }
        if (in(mx, my, x + 386, y + 8, 70, 14)) { showProblems = true; UiSounds.popupOpen(); return true; }
        int by = y + 218;
        if (in(mx, my, x + 318, by, 26, 14)) { UiSounds.click(); RadioPlayer.previous(); return true; }
        if (in(mx, my, x + 346, by, 40, 14)) { UiSounds.click(); RadioPlayer.togglePause(); return true; }
        if (in(mx, my, x + 388, by, 26, 14)) { UiSounds.click(); RadioPlayer.next(); return true; }
        if (in(mx, my, x + 416, by, 36, 14)) { UiSounds.click(); RadioPlayer.stop(); return true; }
        if (in(mx, my, x + 318, by + 18, 60, 14)) { p.radioShuffle = !p.radioShuffle; PipConfig.markDirty(); RadioPlayer.applySettings(); UiSounds.click(); return true; }
        if (in(mx, my, x + 382, by + 18, 70, 14)) { p.radioRepeat = (p.radioRepeat + 1) % 3; PipConfig.markDirty(); RadioPlayer.applySettings(); UiSounds.click(); return true; }
        if (showLyrics) {
            Lyrics ly = lyrics; Track t = RadioPlayer.current();
            if (ly != null && t != null) {
                if (in(mx, my, x + 262, y + 240, 42, 14)) { try { net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ly.plainText()); UiSounds.copied(); } catch (RuntimeException e) { UiSounds.error(); } return true; }
                if (ly.synced) {
                    int o = offsetMs(t);
                    if (in(mx, my, x + 116, y + 240, 22, 14)) { setOffset(t, o - 100); return true; }
                    if (in(mx, my, x + 140, y + 240, 22, 14)) { setOffset(t, o + 100); return true; }
                    if (in(mx, my, x + 206, y + 240, 52, 14)) { follow = true; UiSounds.click(); return true; }
                    if (in(mx, my, x + 114, y + 29, 192, 205)) {
                        int first = (int) Math.floor(scrollLine) - 6, idx = first + (my - (y + 30)) / 15;
                        if (idx >= 0 && idx < ly.lines.size()) { RadioPlayer.seekMs(ly.lines.get(idx).timeMs + o); follow = true; UiSounds.selectTick(); }
                        return true;
                    }
                }
            }
        }
        if (in(mx, my, x + 190, y + 8, 56, 14) && lyrics != null && !lyrics.lines.isEmpty()) { showLyrics = !showLyrics; UiSounds.click(); return true; }
        // seek bar
        int cs = CoverCache.size(), ty = y + 44 + cs + 8;
        if (RadioPlayer.current() != null && in(mx, my, x + 320, ty + 48, 128, 11)) {
            RadioPlayer.seekMs(RadioPlayer.durationMs() * (mx - (x + 322)) / 124); UiSounds.selectTick(); return true;
        }
        // stations
        if (in(mx, my, x + 10, y + 31, 96, 224)) {
            int i = stationOff + (my - (y + 31)) / 16;
            if (i <= LIB.stations.size()) { station = i; trackOff = 0; UiSounds.selectTick(); }
            return true;
        }
        // tracks: star toggles favorite, "+" queues, row plays
        List<Track> tr = tracksOf(station);
        if (in(mx, my, x + 114, y + 31, 192, 224)) {
            int i = trackOff + (my - (y + 31)) / 16;
            if (i < tr.size()) {
                Track t = tr.get(i);
                if (mx < x + 126) { if (!p.radioFavorites.remove(t.path)) p.radioFavorites.add(t.path); PipConfig.markDirty(); UiSounds.selectTick(); }
                else if (mx >= x + 294) { RadioPlayer.QUEUE.enqueueNext(t); UiSounds.confirm(); }
                else { UiSounds.click(); RadioPlayer.playContext(tr, i); }
            }
            return true;
        }
        return false;
    }

    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        int d = -(int) Math.signum(amount) * 2;
        if (mx < x + 110) stationOff = Math.max(0, Math.min(Math.max(0, LIB.stations.size() + 1 - 14), stationOff + d));
        else if (showLyrics && lyrics != null) {
            if (lyrics.synced) { follow = false; scrollLine = Math.max(0, Math.min(lyrics.lines.size() - 1, scrollLine + d)); } else plainOff += d;
        } else trackOff += d;
        return true;
    }
}
