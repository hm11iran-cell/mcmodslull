package dev.pipboy.pixelated.radio;

import java.io.Closeable;
import java.io.IOException;

/** One implementation per container format. Output is always 16-bit signed little-endian interleaved PCM. */
public interface AudioDecoder extends Closeable {
    int sampleRate();
    /** 1 or 2. */
    int channels();
    /** Total length in sample frames, or -1 if unknown. */
    long totalFrames();
    /** Decodes up to {@code len} bytes into {@code out}; returns bytes written, or -1 at end of stream. */
    int read(byte[] out, int off, int len) throws IOException;
    /** Seeks to a sample frame (approximate for some formats). */
    void seek(long frame) throws IOException;
    /** Frames delivered so far (position). */
    long position();
    @Override void close();
}
