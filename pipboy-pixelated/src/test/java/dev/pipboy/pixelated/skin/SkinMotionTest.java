package dev.pipboy.pixelated.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;

/** Checks the SkinMotion tables against the per-frame measurements of the example animations (src/test/resources/skin/motion_reference.json). */
public final class SkinMotionTest {
    private static int passed, failed;
    private static void check(boolean ok, String what) { if (ok) passed++; else { failed++; System.out.println("FAIL: " + what); } }

    public static void main(String[] args) throws Exception {
        JsonObject ref = JsonParser.parseString(Files.readString(Path.of(System.getProperty("skin.ref", "src/test/resources/skin/motion_reference.json")))).getAsJsonObject();
        for (SkinMotion.Kind k : SkinMotion.Kind.values()) {
            JsonArray rows = ref.getAsJsonArray(k.name());
            check(rows != null, k + " has reference data");
            if (rows == null) continue;
            check(rows.size() == k.frames(), k + " frame count " + k.frames() + " vs " + rows.size());
            long total = 0;
            int hands = 0;
            for (int i = 0; i < rows.size(); i++) {
                JsonObject r = rows.get(i).getAsJsonObject();
                check(r.get("ms").getAsInt() == k.ms[i], k + " frame " + i + " duration");
                check(r.get("lift").getAsInt() == k.lift[i], k + " frame " + i + " lift " + r.get("lift").getAsInt() + " vs " + k.lift[i]);
                check(r.get("stretch").getAsInt() == k.stretch[i], k + " frame " + i + " stretch " + r.get("stretch").getAsInt() + " vs " + k.stretch[i]);
                if (k == SkinMotion.Kind.HAND_FLAP) {
                    boolean tall = r.get("hand").getAsInt() > 50;
                    check(tall == (k.flap[i] == 1), k + " frame " + i + " hand state");
                }
                total += r.get("ms").getAsInt();
                if (k == SkinMotion.Kind.HOP) {
                    int expect = r.get("shadowW").getAsInt();                       // measured shadow width in a 24-cell sprite
                    int mine = SkinMotion.shadowTop(k.lift[i]);                     // our 16-pixel sprite
                    check(Math.abs(mine / 16.0 - expect / 24.0) < 0.07, k + " frame " + i + " shadow proportion " + mine + "/16 vs " + expect + "/24");
                }
            }
            check(total == k.loopMs() && total == 1920, k + " loop length " + total + " ms");
        }
        // timing lookup
        SkinMotion.Kind hop = SkinMotion.Kind.HOP;
        check(hop.frameAt(0, 1) == 0 && hop.frameAt(159, 1) == 0 && hop.frameAt(160, 1) == 1 && hop.frameAt(239, 1) == 1 && hop.frameAt(240, 1) == 2, "hop frame boundaries");
        check(hop.frameAt(1919, 1) == 15 && hop.frameAt(1920, 1) == 0, "hop wraps at 1920 ms");
        check(hop.frameAt(1000, 2.0) == hop.frameAt(2000, 1.0), "speed 2x doubles the rate");
        check(hop.frameAt(-5, 1) == 0, "negative time is safe");
        check(SkinMotion.Kind.BREATHE.frameAt(480, 1) == 1 && SkinMotion.Kind.BREATHE.frameAt(960, 1) == 2, "breathe steps every 480 ms");
        // the hop reaches the measured peak and returns to the ground
        int maxLift = 0; for (int v : hop.lift) maxLift = Math.max(maxLift, v);
        check(maxLift + 1 <= PixelSkinHeadroom.ROWS, "hop peak (lift " + maxLift + " + stretch 1) fits the reserved headroom");
        check(SkinMotion.shadowTop(0) == 12 && SkinMotion.shadowBottom(0) == 9 && SkinMotion.shadowTop(4) == 9 && SkinMotion.shadowTop(4) < SkinMotion.shadowTop(0), "shadow shrinks while airborne");
        check(SkinMotion.shadowBottom(99) >= 4 && SkinMotion.shadowTop(99) >= 6, "shadow never vanishes");
        System.out.println("skin motion tests: " + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** Mirrors PixelSkin.HEADROOM without loading Minecraft classes. */
    private static final class PixelSkinHeadroom { static final int ROWS = 5; }
}
