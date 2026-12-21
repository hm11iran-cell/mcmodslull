package dev.pipboy.pixelated.radio;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * Scans the user's music folder (root files = station LOCAL, each sub-folder = one station) and caches tag data in a
 * small JSON index; only files whose size or modified time changed are re-parsed. Call from a background thread.
 * Files that fail the header check are collected with a reason instead of throwing.
 */
public final class MusicLibrary {
    public static final class Station {
        public final String name; public final List<Track> tracks = new ArrayList<>();
        Station(String name) { this.name = name; }
    }
    public record Problem(String file, String reason) {}
    public static final class Result {
        public final List<Station> stations = new ArrayList<>();
        public final List<Problem> problems = new ArrayList<>();
        public int total() { int n = 0; for (Station s : stations) n += s.tracks.size(); return n; }
    }

    private static final Gson GSON = new GsonBuilder().create();
    private final Path root, indexFile;
    public MusicLibrary(Path root, Path indexFile) { this.root = root; this.indexFile = indexFile; }

    private Map<String, Track> loadIndex() {
        Map<String, Track> m = new HashMap<>();
        if (!Files.isRegularFile(indexFile)) return m;
        try (Reader r = Files.newBufferedReader(indexFile)) {
            List<Track> l = GSON.fromJson(r, new TypeToken<List<Track>>() { }.getType());
            if (l != null) for (Track t : l) if (t != null && t.path != null) m.put(t.path, t);
        } catch (IOException | RuntimeException ignored) { }   // a bad cache is simply rebuilt
        return m;
    }

    private void saveIndex(Collection<Track> all) {
        try {
            Files.createDirectories(indexFile.getParent());
            Path tmp = indexFile.resolveSibling(indexFile.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp)) { GSON.toJson(new ArrayList<>(all), w); }
            Files.move(tmp, indexFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) { }
    }

    public Result scan(int maxPerStation, boolean mp3Enabled) throws IOException {
        Files.createDirectories(root);
        Map<String, Track> cache = loadIndex();
        List<Track> keep = new ArrayList<>();
        Result res = new Result();
        List<Path> dirs = new ArrayList<>();
        dirs.add(root);
        try (Stream<Path> s = Files.list(root)) { s.filter(Files::isDirectory).filter(d -> !d.getFileName().toString().equalsIgnoreCase("lyrics")).sorted().forEach(dirs::add); }
        for (Path d : dirs) {
            Station st = new Station(d.equals(root) ? "LOCAL" : d.getFileName().toString());
            List<Path> files;
            try (Stream<Path> s = Files.list(d)) { files = s.filter(Files::isRegularFile).sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT))).toList(); }
            for (Path f : files) {
                Sniffer.Kind byExt = Sniffer.byExtension(f);
                if (byExt == Sniffer.Kind.UNKNOWN) continue;
                if (st.tracks.size() >= maxPerStation) break;
                String name = f.getFileName().toString();
                try {
                    Sniffer.Kind real = Sniffer.sniff(f);
                    if (real == Sniffer.Kind.UNKNOWN) { res.problems.add(new Problem(name, "not a recognised audio file (bad header)")); continue; }
                    if (real == Sniffer.Kind.MP3 && !mp3Enabled) { res.problems.add(new Problem(name, "MP3 support is turned off")); continue; }
                    if (real == Sniffer.Kind.FLAC) { res.problems.add(new Problem(name, "FLAC is not supported in this build")); continue; }
                    long size = Files.size(f), mt = Files.getLastModifiedTime(f).toMillis();
                    String key = f.toAbsolutePath().toString();
                    Track c = cache.get(key);
                    Track t;
                    if (c != null && c.size == size && c.mtime == mt && c.kind == real && c.station.equals(st.name)) t = c;
                    else {
                        TrackTags tg = real == Sniffer.Kind.MP3 ? Id3.read(f, false) : real == Sniffer.Kind.OGG ? VorbisTags.read(f, false) : new TrackTags();
                        long dur = tg.durationMs;
                        if (real == Sniffer.Kind.WAV) {
                            try (WavDecoder w = new WavDecoder(f)) { dur = w.totalFrames() * 1000L / Math.max(1, w.sampleRate()); }
                        }
                        String base = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
                        t = new Track(key, st.name, size, mt, tg.title.isEmpty() ? base : tg.title, tg.artist, tg.album, dur, real);
                    }
                    st.tracks.add(t); keep.add(t);
                } catch (IOException | RuntimeException e) {
                    res.problems.add(new Problem(name, String.valueOf(e.getMessage())));
                }
            }
            if (!st.tracks.isEmpty()) res.stations.add(st);
        }
        saveIndex(keep);
        return res;
    }
}
