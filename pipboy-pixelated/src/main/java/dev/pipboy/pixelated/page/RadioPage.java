package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.TextField;
import dev.pipboy.pixelated.widget.Widget;
import net.fabricmc.loader.api.FabricLoader;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

/**
 * Local music-library browser. It indexes user-owned OGG/MP3 files off-thread and opens a selected
 * track with the operating system's associated player. It deliberately does not pretend to stream audio in-game.
 */
public final class RadioPage extends Page {
    private static final ExecutorService SCANNER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pipboy-radio-scan"); t.setDaemon(true); return t;
    });
    private static final AtomicBoolean SCANNING = new AtomicBoolean();
    private static volatile List<Track> TRACKS = List.of();
    private static volatile String SCAN_ERROR = "";
    private final TextField search = new TextField(x + 12, y + 34, 260, "Search local tracks...");
    private final Button rescan = new Button(x + 282, y + 34, 70, 14, "RESCAN", RadioPage::scan);
    private final Button openFolder = new Button(x + 360, y + 34, 86, 14, "OPEN FOLDER", RadioPage::openFolder);
    private final Button openTrack = new Button(x + 12, y + 250, 116, 16, "OPEN IN PLAYER", RadioPage::openSelected);
    private final List<Track> filtered = new ArrayList<>();
    private int selected, offset;
    private boolean searchFocused;

    private static final class Track {
        final Path path;
        final String title;
        final long bytes;
        Track(Path path, long bytes) { this.path = path; this.title = path.getFileName().toString(); this.bytes = bytes; }
    }

    private static Path musicFolder() {
        return FabricLoader.getInstance().getGameDir().resolve("pipboy_pixelated").resolve("music");
    }

    public RadioPage() { scan(); }

    private static void scan() {
        if (!SCANNING.compareAndSet(false, true)) return;
        SCANNER.execute(() -> {
            List<Track> out = new ArrayList<>();
            try {
                Path root = musicFolder();
                Files.createDirectories(root);
                try (Stream<Path> paths = Files.walk(root, 3)) {
                    paths.filter(Files::isRegularFile).filter(RadioPage::supported).limit(500)
                        .forEach(path -> {
                            try { out.add(new Track(path, Files.size(path))); }
                            catch (IOException ignored) {}
                        });
                }
                out.sort(Comparator.comparing(t -> t.title.toLowerCase(Locale.ROOT)));
                TRACKS = List.copyOf(out);
                SCAN_ERROR = "";
            } catch (Exception e) {
                SCAN_ERROR = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
            } finally { SCANNING.set(false); }
        });
    }

    private static boolean supported(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".ogg") || n.endsWith(".mp3");
    }

    private static void openFolder() {
        try {
            Path p = musicFolder();
            Files.createDirectories(p);
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(p.toFile());
        } catch (Exception e) { SCAN_ERROR = "Could not open folder: " + e.getMessage(); }
    }

    private static Track selectedTrack;
    private static void openSelected() {
        Track t = selectedTrack;
        if (t == null) return;
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(t.path.toFile());
        } catch (Exception e) { SCAN_ERROR = "Could not open track: " + e.getMessage(); }
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 2, w - 8, h - 6, true);
        c.icon2x(Icon.RADIO, x + 12, y + 9, Theme.HI);
        c.text("[ LOCAL RADIO LIBRARY ]", x + 44, y + 12, Theme.HI);
        search.render(c, mx, my); rescan.render(c, mx, my); openFolder.render(c, mx, my);
        if (search.pollDebounced()) { selected = 0; offset = 0; }
        String q = search.text.toString().toLowerCase(Locale.ROOT).trim();
        filtered.clear();
        for (Track t : TRACKS) if (q.isEmpty() || t.title.toLowerCase(Locale.ROOT).contains(q)) filtered.add(t);

        PixelFrame.panel(c, x + 12, y + 56, 276, 184, true);
        c.text("TRACKS " + filtered.size() + "   INDEX LIMIT 500", x + 20, y + 62, Theme.C2);
        int visible = 9;
        offset = Math.max(0, Math.min(offset, Math.max(0, filtered.size() - visible)));
        for (int i = 0; i < visible; i++) {
            int idx = offset + i;
            if (idx >= filtered.size()) break;
            Track t = filtered.get(idx);
            int yy = y + 82 + i * 17;
            if (idx == selected) c.fill(x + 18, yy - 1, 264, 15, Theme.C0);
            String title = t.title.length() > 31 ? t.title.substring(0, 28) + "..." : t.title;
            c.text((idx == selected ? "> " : "  ") + title, x + 22, yy + 2, idx == selected ? Theme.HI : Theme.C3);
            c.text(formatSize(t.bytes), x + 238, yy + 2, Theme.C1);
        }
        PixelFrame.panel(c, x + 298, y + 56, 148, 184, true);
        c.text("[ SELECTED TRACK ]", x + 306, y + 64, Theme.HI);
        if (selected < filtered.size() && selected >= 0) {
            Track t = filtered.get(selected);
            selectedTrack = t;
            PixelFrame.panel(c, x + 334, y + 88, 72, 72, false);
            c.icon2x(Icon.COVER, x + 354, y + 108, Theme.C2);
            c.text(t.title.length() > 22 ? t.title.substring(0, 19) + "..." : t.title, x + 306, y + 172, Theme.C3);
            c.text(t.path.getParent().getFileName().toString(), x + 306, y + 187, Theme.C2);
            c.text("SIZE " + formatSize(t.bytes), x + 306, y + 202, Theme.C2);
            c.text("EXTERNAL PLAYER", x + 306, y + 218, Theme.C1);
        } else {
            selectedTrack = null;
            c.text(TRACKS.isEmpty() ? "NO TRACKS FOUND" : "NO MATCHES", x + 306, y + 110, Theme.C2);
            c.text("Drop .ogg or .mp3", x + 306, y + 126, Theme.C1);
            c.text("files in the music", x + 306, y + 139, Theme.C1);
            c.text("folder, then Rescan.", x + 306, y + 152, Theme.C1);
        }
        openTrack.enabled = selectedTrack != null;
        openTrack.render(c, mx, my);
        c.text(SCANNING.get() ? "SCANNING..." : SCAN_ERROR.isEmpty() ? musicFolder().toString() : SCAN_ERROR,
            x + 138, y + 255, SCAN_ERROR.isEmpty() ? Theme.C1 : Theme.WARN);
        c.text("USER MUSIC ONLY // NO TRACKS OR LYRICS ARE DOWNLOADED", x + 12, y + h - 18, Theme.C1);
    }

    private static String formatSize(long bytes) {
        return bytes >= 1_048_576 ? (bytes / 1_048_576) + "MB" : Math.max(1, bytes / 1024) + "KB";
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (search.mouseClicked(mx, my, b)) { searchFocused = true; search.setFocused(true); return true; }
        searchFocused = false; search.setFocused(false);
        if (rescan.mouseClicked(mx, my, b) || openFolder.mouseClicked(mx, my, b) || openTrack.mouseClicked(mx, my, b)) return true;
        if (mx >= x + 18 && mx < x + 288 && my >= y + 81 && my < y + 82 + 9 * 17) {
            int i = offset + (my - (y + 82)) / 17;
            if (i < filtered.size()) { selected = i; selectedTrack = filtered.get(i); return true; }
        }
        return false;
    }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        return rescan.mouseReleased(mx, my, b) | openFolder.mouseReleased(mx, my, b) | openTrack.mouseReleased(mx, my, b);
    }
    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        offset = Math.max(0, Math.min(Math.max(0, filtered.size() - 9), offset - (int) Math.signum(amount) * 2));
        return true;
    }
    @Override public boolean capturesKeys() { return searchFocused; }
    @Override public boolean keyPressed(int key) {
        if (searchFocused) return search.keyPressed(key);
        if (key == 265) selected = Math.max(0, selected - 1);
        else if (key == 264) selected = Math.min(filtered.size() - 1, selected + 1);
        return true;
    }
    @Override public boolean charTyped(int cp) { return searchFocused && search.charTyped(cp); }
    @Override public List<Widget> hoverables() { return List.of(search, rescan, openFolder, openTrack); }
}