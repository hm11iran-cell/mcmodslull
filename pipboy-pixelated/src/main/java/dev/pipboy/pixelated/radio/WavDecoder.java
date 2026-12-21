package dev.pipboy.pixelated.radio;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;

/** PCM WAV (8/16/24/32-bit integer, mono/stereo; more channels are downmixed to the first two). Streams from disk. */
public final class WavDecoder implements AudioDecoder {
    private final RandomAccessFile f;
    private int rate, ch, bits, srcCh;
    private long dataStart, dataLen, readFrames;
    private int srcFrameBytes;

    public WavDecoder(Path path) throws IOException {
        f = new RandomAccessFile(path.toFile(), "r");
        try { parse(); } catch (IOException | RuntimeException e) { close(); throw e instanceof IOException io ? io : new IOException(e); }
    }

    private static int le32(byte[] b, int o) { return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24; }
    private static int le16(byte[] b, int o) { return (b[o] & 255) | (b[o + 1] & 255) << 8; }

    private void parse() throws IOException {
        byte[] h = new byte[12]; f.readFully(h);
        if (h[8] != 'W' || h[9] != 'A' || h[10] != 'V' || h[11] != 'E') throw new IOException("not a WAVE file");
        boolean fmt = false;
        while (f.getFilePointer() + 8 <= f.length()) {
            byte[] c = new byte[8]; f.readFully(c);
            long size = le32(c, 4) & 0xFFFFFFFFL;
            String id = new String(c, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
            if (id.equals("fmt ")) {
                byte[] d = new byte[(int) Math.min(size, 40)]; f.readFully(d); f.seek(f.getFilePointer() + size - d.length);
                int tag = le16(d, 0); srcCh = le16(d, 2); rate = le32(d, 4); bits = le16(d, 14);
                if (tag != 1 && tag != 0xFFFE) throw new IOException("unsupported WAV encoding " + tag);
                if (bits != 8 && bits != 16 && bits != 24 && bits != 32) throw new IOException("unsupported bit depth " + bits);
                if (srcCh < 1) throw new IOException("bad channel count");
                ch = Math.min(2, srcCh); srcFrameBytes = srcCh * bits / 8; fmt = true;
            } else if (id.equals("data")) {
                if (!fmt) throw new IOException("data before fmt");
                dataStart = f.getFilePointer(); dataLen = Math.min(size, f.length() - dataStart);
                f.seek(dataStart); return;
            } else f.seek(f.getFilePointer() + size + (size & 1));
        }
        throw new IOException("no data chunk");
    }

    @Override public int sampleRate() { return rate; }
    @Override public int channels() { return ch; }
    @Override public long totalFrames() { return dataLen / srcFrameBytes; }
    @Override public long position() { return readFrames; }

    @Override
    public int read(byte[] out, int off, int len) throws IOException {
        int outFrame = ch * 2;
        int frames = Math.min(len / outFrame, (int) Math.min(Integer.MAX_VALUE, totalFrames() - readFrames));
        if (frames <= 0) return -1;
        frames = Math.min(frames, 4096);
        byte[] src = new byte[frames * srcFrameBytes];
        f.readFully(src);
        int bps = bits / 8, o = off;
        for (int i = 0; i < frames; i++) {
            for (int c = 0; c < ch; c++) {
                int p = i * srcFrameBytes + c * bps;
                int s;
                switch (bits) {
                    case 8 -> s = ((src[p] & 255) - 128) << 8;
                    case 16 -> s = (short) le16(src, p);
                    case 24 -> s = (src[p + 1] & 255) | (src[p + 2] << 8);
                    default -> s = (src[p + 2] & 255) | (src[p + 3] << 8);
                }
                out[o++] = (byte) s; out[o++] = (byte) (s >> 8);
            }
        }
        readFrames += frames;
        return frames * outFrame;
    }

    @Override public void seek(long frame) throws IOException {
        frame = Math.max(0, Math.min(frame, totalFrames()));
        f.seek(dataStart + frame * srcFrameBytes); readFrames = frame;
    }

    @Override public void close() { try { f.close(); } catch (IOException ignored) { } }
}
