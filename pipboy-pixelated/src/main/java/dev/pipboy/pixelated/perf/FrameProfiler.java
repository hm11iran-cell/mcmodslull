package dev.pipboy.pixelated.perf;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ring buffer of frame times plus smoothed per-section costs. Pure Java, allocation-free in record(). */
public final class FrameProfiler {
    private final float[] ring;
    private final float[] scratch;
    private int pos, count;
    private final Map<String, Float> sections = new LinkedHashMap<>();

    public FrameProfiler(int frames) { ring = new float[frames]; scratch = new float[frames]; }

    public void record(float ms) { ring[pos] = ms; pos = (pos + 1) % ring.length; if (count < ring.length) count++; }
    public int count() { return count; }

    public float avg() { if (count == 0) return 0; float s = 0; for (int i = 0; i < count; i++) s += ring[i]; return s / count; }
    public float max() { float m = 0; for (int i = 0; i < count; i++) m = Math.max(m, ring[i]); return m; }
    public float last() { return count == 0 ? 0 : ring[(pos - 1 + ring.length) % ring.length]; }

    /** Percentile 0..100 (nearest rank). Sorts a copy, so call it a few times per second, not per frame. */
    public float percentile(float p) {
        if (count == 0) return 0;
        System.arraycopy(ring, 0, scratch, 0, count);
        Arrays.sort(scratch, 0, count);
        int idx = Math.min(count - 1, Math.max(0, (int) Math.ceil(p / 100f * count) - 1));
        return scratch[idx];
    }

    /** Device frame cost to FPS-equivalent (what the device alone could reach). */
    public float fpsEquivalent() { float a = avg(); return a <= 0 ? 0 : 1000f / a; }

    /** Smoothed cost of a named section (page, crt, overlay...). */
    public void section(String name, float ms) { Float old = sections.get(name); sections.put(name, old == null ? ms : old * 0.9f + ms * 0.1f); }
    public Map<String, Float> sections() { return sections; }
    public void clear() { pos = 0; count = 0; sections.clear(); }
}
