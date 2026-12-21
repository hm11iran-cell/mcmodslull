package dev.pipboy.pixelated.radio;

import net.minecraft.client.sounds.AudioStream;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Feeds decoded PCM to Minecraft's own streaming sound engine (OpenAL buffer queue, refilled on the engine's stream thread),
 * so no second audio device or OpenAL context is created. Repeat-one loops inside the stream without a gap.
 */
public final class RadioStream implements AudioStream {
    private final AudioDecoder dec;
    private final AudioFormat format;
    private volatile boolean loopOne, eof, failed;
    private volatile long posFrames;
    private volatile String error = "";

    public RadioStream(AudioDecoder dec, long startFrame, boolean loopOne) throws IOException {
        this.dec = dec; this.loopOne = loopOne;
        this.format = new AudioFormat(dec.sampleRate(), 16, dec.channels(), true, false);
        if (startFrame > 0) dec.seek(startFrame);
        posFrames = dec.position();
    }

    public void setLoopOne(boolean v) { loopOne = v; }
    public boolean reachedEnd() { return eof; }
    public boolean failed() { return failed; }
    public String error() { return error; }
    public long positionFrames() { return posFrames; }
    public int sampleRate() { return dec.sampleRate(); }
    public long totalFrames() { return dec.totalFrames(); }

    @Override public AudioFormat getFormat() { return format; }

    @Override
    public ByteBuffer read(int size) throws IOException {
        byte[] buf = new byte[size];
        int filled = 0, zero = 0;
        try {
            while (filled < size && !eof) {
                int n = dec.read(buf, filled, size - filled);
                if (n < 0) {
                    if (loopOne && dec.totalFrames() != 0 && zero++ < 2) { dec.seek(0); continue; }
                    eof = true;
                } else filled += n;
            }
        } catch (IOException | RuntimeException e) {          // a bad file must not break the sound thread
            failed = true; eof = true; error = String.valueOf(e.getMessage());
        }
        posFrames = dec.position();
        ByteBuffer out = ByteBuffer.allocateDirect(filled);
        out.put(buf, 0, filled).flip();
        return out;
    }

    @Override public void close() { dec.close(); }
}
