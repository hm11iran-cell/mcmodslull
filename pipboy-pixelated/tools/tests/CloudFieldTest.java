import dev.pipboy.pixelated.map.CloudField;
public class CloudFieldTest {
    static int fails;
    static void check(boolean b, String m) { if (!b) { fails++; System.out.println("FAIL " + m); } }
    public static void main(String[] a) {
        int[] hist = new int[3]; int diff = 0, same = 0;
        for (int y = 0; y < 54; y++) for (int x = 0; x < 54; x++) {
            int l = CloudField.level(x, y, 1000, true);
            check(l >= 0 && l <= 2, "range");
            hist[l]++;
            check(l == CloudField.level(x, y, 1000, true), "deterministic");
            if (CloudField.level(x, y, 1000, true) != CloudField.level(x, y, 9000, true)) diff++;
            if (CloudField.level(x, y, 1000, false) == CloudField.level(x, y, 99999, false)) same++;
        }
        System.out.println("hist " + java.util.Arrays.toString(hist) + " changed " + diff);
        check(hist[0] > 300 && hist[1] > 100 && hist[2] > 100, "all levels present");
        check(diff > 100, "animates");
        check(same == 54 * 54, "static when animation is off");
        long t0 = System.nanoTime(); for (int i = 0; i < 20; i++) for (int y = 0; y < 54; y++) for (int x = 0; x < 54; x++) CloudField.level(x, y, i * 100L, true);
        System.out.println("ms per 54x54 frame: " + (System.nanoTime() - t0) / 20 / 1e6);
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
    }
}
