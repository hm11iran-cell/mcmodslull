package dev.pipboy.pixelated.radio;

import java.nio.file.Path;

/** One music file. Immutable after scanning except for nothing: everything the UI needs is cached here. */
public final class Track {
    public final String path;        // absolute path string
    public final String station;
    public final long size, mtime;
    public final String title, artist, album;
    public final long durationMs;    // -1 unknown
    public final Sniffer.Kind kind;

    public Track(String path, String station, long size, long mtime, String title, String artist, String album, long durationMs, Sniffer.Kind kind) {
        this.path = path; this.station = station; this.size = size; this.mtime = mtime;
        this.title = title; this.artist = artist; this.album = album; this.durationMs = durationMs; this.kind = kind;
    }

    public Path file() { return Path.of(path); }

    public String baseName() {
        String n = file().getFileName().toString();
        int d = n.lastIndexOf('.');
        return d > 0 ? n.substring(0, d) : n;
    }

    public String display() { return artist.isEmpty() ? title : artist + " - " + title; }
}
