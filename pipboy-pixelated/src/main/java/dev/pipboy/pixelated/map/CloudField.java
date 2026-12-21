package dev.pipboy.pixelated.map;

/** Procedural, slowly drifting and morphing cloud levels for unexplored map areas. Pure Java. One grid cell = one chunky "cloud pixel". */
public final class CloudField {
    private CloudField() {}

    private static int hash(int x, int y, int k) {
        int h = x * 374761393 + y * 668265263 + k * 1274126177;
        h = (h ^ (h >>> 13)) * 1103515245;
        return (h ^ (h >>> 16)) & 0xFFFF;
    }

    private static float lattice(int x, int y, int k) { return hash(x, y, k) / 65535f; }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    /** Value noise at (fx, fy) for time slice k. */
    private static float noise(float fx, float fy, int k) {
        int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy);
        float tx = smooth(fx - x0), ty = smooth(fy - y0);
        float a = lattice(x0, y0, k), b = lattice(x0 + 1, y0, k), c = lattice(x0, y0 + 1, k), d = lattice(x0 + 1, y0 + 1, k);
        return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * ty;
    }

    /** @return 0 = clear (background), 1 = thin cloud, 2 = thick cloud. */
    public static int level(int gx, int gy, long ms, boolean animate) {
        float t = animate ? ms / 7000f : 0f;
        int k = (int) Math.floor(t);
        float f = smooth(t - k);
        float drift = animate ? ms / 2600f : 0f;                    // whole field slides sideways
        float x = (gx + drift) / 7f, y = gy / 7f;
        float big = noise(x, y, k) * (1 - f) + noise(x, y, k + 1) * f;
        float x2 = (gx + drift * 1.7f) / 3f, y2 = gy / 3f;
        float small = noise(x2 + 31.7f, y2 + 11.3f, k + 5) * (1 - f) + noise(x2 + 31.7f, y2 + 11.3f, k + 6) * f;
        float v = big * 0.68f + small * 0.32f;
        return v < 0.47f ? 0 : v < 0.58f ? 1 : 2;
    }
}
