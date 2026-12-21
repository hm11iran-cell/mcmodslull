package dev.pipboy.pixelated.skin;

/**
 * Keyframe timing of the pixel-skin animations that were measured from the example sprites (tools/analyze_skin_examples.py,
 * checked frame by frame in SkinMotionTest). Pure data and arithmetic, no Minecraft classes.
 *
 * lift    = pixels the whole figure (feet included) is raised above the ground
 * stretch = extra pixels the head/torso is taller (+) or squashed (-) compared with standing
 * flap    = 0/1 state of the waving hand
 */
public final class SkinMotion {
    private SkinMotion() {}

    public enum Kind {
        /** Slow breathing: head and torso dip one pixel, feet stay (4 x 480 ms). */
        BREATHE(new int[]{480, 480, 480, 480}, new int[]{0, 0, 0, 0}, new int[]{0, -1, 0, -1}, new int[]{0, 0, 0, 0}),
        /** Light hover / happy bounce: the whole figure lifts one pixel (8 x 240 ms). */
        BOUNCE(new int[]{240, 240, 240, 240, 240, 240, 240, 240}, new int[]{0, 1, 0, 1, 0, 1, 0, 1}, new int[8], new int[8]),
        /** Waving hand toggles every 240 ms. */
        HAND_FLAP(new int[]{240, 240, 240, 240, 240, 240, 240, 240}, new int[8], new int[8], new int[]{0, 1, 0, 1, 0, 1, 0, 1}),
        /** Two eased hops: crouch, rise, hang at the top, fall, land, stand (16 frames, 80 ms in the air, 160 ms on the ground). */
        HOP(new int[]{160, 80, 80, 160, 80, 80, 160, 160, 160, 80, 80, 160, 80, 80, 160, 160},
            new int[]{0, 2, 3, 4, 3, 2, 0, 0, 0, 2, 3, 4, 3, 2, 0, 0},
            new int[]{-1, 0, 1, 1, 1, 0, -1, 0, -1, 0, 1, 1, 1, 0, -1, 0}, new int[16]);

        public final int[] ms, lift, stretch, flap;
        private final int total;

        Kind(int[] ms, int[] lift, int[] stretch, int[] flap) {
            this.ms = ms; this.lift = lift; this.stretch = stretch; this.flap = flap;
            int t = 0; for (int d : ms) t += d;
            total = t;
        }

        public int frames() { return ms.length; }
        public int loopMs() { return total; }

        /** Index of the keyframe showing at time t (milliseconds, any origin); speed 1.0 = recorded speed. */
        public int frameAt(long t, double speed) {
            long p = (long) (Math.max(0, t) * Math.max(0.05, speed)) % total;
            for (int i = 0; i < ms.length; i++) { if (p < ms[i]) return i; p -= ms[i]; }
            return ms.length - 1;
        }
    }

    /**
     * Ground-shadow row widths for a given lift, on a 16-pixel-wide sprite: two rows on the ground (12 and 9 wide, the 75 % / 58 %
     * of the sprite width measured in the example) that narrow while the figure is in the air.
     */
    public static int shadowTop(int lift) { return Math.max(6, 12 - (int) Math.round(lift * 0.7)); }
    public static int shadowBottom(int lift) { return Math.max(4, (int) Math.round(shadowTop(lift) * 0.78)); }
}
