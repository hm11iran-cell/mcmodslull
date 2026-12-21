package dev.pipboy.pixelated.radio;

/** Metadata read from a file's tags. Strings are never null; {@code cover} and {@code lyrics} may be. */
public final class TrackTags {
    public String title = "", artist = "", album = "";
    public byte[] cover;
    public String lyrics;
    public long durationMs = -1;
}
