package dev.pipboy.pixelated.radio;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.DecoderException;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * MP3 through the bundled pure-Java JLayer decoder (jar-in-jar, see build.gradle). Streams frame by frame.
 * Seeking skips frame headers from the start (cheap: no audio decode) and warms the decoder with two frames; this is
 * approximate to within one frame. A background frame index is not built in this version.
 */
public final class Mp3Decoder implements AudioDecoder {
    private final Path path;
    private final long estimatedFrames;
    private Bitstream bs;
    private Decoder dec;
    private int rate, ch;
    private short[] pcm = new short[0];
    private int pcmPos, pcmLen;
    private long delivered;
    private int samplesPerFrame = 1152;

    public Mp3Decoder(Path path, long durationMs) throws IOException {
        this.path = path;
        open();
        Header h;
        try { h = nextHeader(); } catch (BitstreamException e) { close(); throw new IOException("unreadable MP3: " + e.getMessage(), e); }
        if (h == null) { close(); throw new IOException("no MP3 frames found"); }
        rate = h.frequency();
        samplesPerFrame = h.version() == Header.MPEG1 ? 1152 : 576;
        decodeInto(h);
        ch = Math.min(2, Math.max(1, lastChannels));
        this.estimatedFrames = durationMs > 0 ? durationMs * rate / 1000 : -1;
    }

    private int lastChannels = 2;

    private void open() throws IOException {
        closeStream();
        InputStream in = new BufferedInputStream(Files.newInputStream(path), 64 * 1024);
        bs = new Bitstream(in);
        dec = new Decoder();
    }

    private void closeStream() {
        if (bs != null) { try { bs.close(); } catch (BitstreamException ignored) { } bs = null; }
    }

    private Header nextHeader() throws BitstreamException { return bs.readFrame(); }

    private void decodeInto(Header h) throws IOException {
        try {
            SampleBuffer sb = (SampleBuffer) dec.decodeFrame(h, bs);
            bs.closeFrame();
            lastChannels = sb.getChannelCount();
            short[] b = sb.getBuffer(); int n = sb.getBufferLength();
            if (lastChannels > 2) throw new IOException("unsupported channel layout");
            if (pcm.length < n) pcm = new short[n];
            System.arraycopy(b, 0, pcm, 0, n);
            pcmPos = 0; pcmLen = n;
        } catch (DecoderException e) { throw new IOException("MP3 decode error: " + e.getMessage(), e); }
    }

    @Override public int sampleRate() { return rate; }
    @Override public int channels() { return ch; }
    @Override public long totalFrames() { return estimatedFrames; }
    @Override public long position() { return delivered; }

    @Override
    public int read(byte[] out, int off, int len) throws IOException {
        int o = off, end = off + len - (len & 1);
        while (o < end) {
            if (pcmPos >= pcmLen) {
                Header h;
                try { h = nextHeader(); } catch (BitstreamException e) { throw new IOException("MP3 stream error: " + e.getMessage(), e); }
                if (h == null) break;
                try { decodeInto(h); } catch (IOException e) { if (o > off) break; throw e; }
                if (pcmLen == 0) continue;
            }
            while (pcmPos < pcmLen && o + 2 <= end) { short s = pcm[pcmPos++]; out[o++] = (byte) s; out[o++] = (byte) (s >> 8); }
        }
        int n = o - off;
        if (n == 0) return -1;
        delivered += n / (2L * ch);
        return n;
    }

    @Override
    public void seek(long frame) throws IOException {
        frame = Math.max(0, frame);
        open();
        pcmPos = pcmLen = 0; delivered = 0;
        long skip = Math.max(0, frame / samplesPerFrame - 2), skipped = 0;
        try {
            while (skipped < skip) { Header h = nextHeader(); if (h == null) break; bs.closeFrame(); skipped++; }
            for (int warm = 0; warm < 2; warm++) { Header h = nextHeader(); if (h == null) break; decodeInto(h); }
        } catch (BitstreamException e) { throw new IOException("MP3 seek failed: " + e.getMessage(), e); }
        pcmPos = pcmLen = 0;                                   // warm-up output is discarded
        delivered = skipped * samplesPerFrame + 2L * samplesPerFrame;
    }

    @Override public void close() { closeStream(); }
}
