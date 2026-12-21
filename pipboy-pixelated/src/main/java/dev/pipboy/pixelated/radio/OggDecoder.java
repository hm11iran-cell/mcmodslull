package dev.pipboy.pixelated.radio;

import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Ogg Vorbis through LWJGL's bundled stb_vorbis (already shipped with Minecraft). The file is memory-mapped, not read
 * into the heap, so there is no whole-file load and no file-name encoding problem. Seeking is sample accurate.
 */
public final class OggDecoder implements AudioDecoder {
    private final ByteBuffer map;
    private long handle;
    private final int rate, srcCh, ch;
    private final long total;
    private ShortBuffer scratch;
    private long delivered;

    public OggDecoder(Path path) throws IOException {
        try (FileChannel fc = FileChannel.open(path, StandardOpenOption.READ)) {
            if (fc.size() > Integer.MAX_VALUE) throw new IOException("file too large");
            map = fc.map(FileChannel.MapMode.READ_ONLY, 0, fc.size());
        }
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer err = st.mallocInt(1);
            handle = STBVorbis.stb_vorbis_open_memory(map, err, null);
            if (handle == 0L) throw new IOException("not a decodable Vorbis stream (stb error " + err.get(0) + ")");
            STBVorbisInfo info = STBVorbisInfo.malloc(st);
            STBVorbis.stb_vorbis_get_info(handle, info);
            rate = info.sample_rate(); srcCh = info.channels();
        }
        ch = Math.min(2, srcCh);
        total = STBVorbis.stb_vorbis_stream_length_in_samples(handle);
        scratch = MemoryUtil.memAllocShort(4096 * ch);
    }

    @Override public int sampleRate() { return rate; }
    @Override public int channels() { return ch; }
    @Override public long totalFrames() { return total; }
    @Override public long position() { return delivered; }

    @Override
    public int read(byte[] out, int off, int len) throws IOException {
        if (handle == 0L) return -1;
        int maxFrames = Math.min(len / (2 * ch), 4096);
        if (maxFrames <= 0) return 0;
        scratch.clear(); scratch.limit(maxFrames * ch);
        int n = STBVorbis.stb_vorbis_get_samples_short_interleaved(handle, ch, scratch);
        if (n <= 0) return -1;
        int o = off;
        for (int i = 0; i < n * ch; i++) { short s = scratch.get(i); out[o++] = (byte) s; out[o++] = (byte) (s >> 8); }
        delivered += n;
        return n * ch * 2;
    }

    @Override
    public void seek(long frame) throws IOException {
        if (handle == 0L) return;
        frame = Math.max(0, Math.min(frame, Math.max(0, total - 1)));
        if (!STBVorbis.stb_vorbis_seek(handle, (int) frame)) throw new IOException("Vorbis seek failed");
        delivered = frame;
    }

    @Override
    public void close() {
        if (handle != 0L) { STBVorbis.stb_vorbis_close(handle); handle = 0L; }
        if (scratch != null) { MemoryUtil.memFree(scratch); scratch = null; }
    }
}
