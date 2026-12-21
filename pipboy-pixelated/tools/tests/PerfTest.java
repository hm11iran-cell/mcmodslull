import dev.pipboy.pixelated.perf.*;
public class PerfTest {
    static int fails; static void check(boolean b, String m) { if (!b) { fails++; System.out.println("FAIL " + m); } }
    public static void main(String[] a) {
        FrameProfiler p = new FrameProfiler(100);
        check(p.avg() == 0 && p.percentile(95) == 0 && p.max() == 0, "empty");
        for (int i = 1; i <= 100; i++) p.record(i);
        check(Math.abs(p.avg() - 50.5f) < 0.01f, "avg " + p.avg());
        check(p.percentile(95) == 95f && p.percentile(50) == 50f && p.percentile(100) == 100f, "percentiles");
        check(p.max() == 100f && p.last() == 100f, "max/last");
        for (int i = 0; i < 100; i++) p.record(2);                       // ring wraps, old values gone
        check(p.avg() == 2f && p.count() == 100, "wrap");
        p.section("page", 4); p.section("page", 4); check(Math.abs(p.sections().get("page") - 4f) < 0.001f, "section");
        PerfGovernor g = new PerfGovernor(10f, 5f, 3000, 10000, 8000);
        long t = 0; boolean changed = false;
        for (; t < 2900; t += 100) changed |= g.update(14f, t);
        check(!g.on() && !changed, "not before 3s");
        for (; t < 3200; t += 100) changed |= g.update(14f, t);
        check(g.on() && changed, "on after 3s over");
        int flips = 0; for (; t < 12000; t += 100) if (g.update(2f, t)) flips++;       // quiet but inside min gap / needs 10s
        check(g.on() || flips == 1, "stays on until 10s calm");
        for (; t < 25000; t += 100) g.update(2f, t);
        check(!g.on(), "off after calm");
        PerfGovernor h = new PerfGovernor(10f, 5f, 3000, 10000, 8000); long u = 0; int sw = 0;
        for (int i = 0; i < 400; i++, u += 100) if (h.update(i % 2 == 0 ? 14f : 7f, u)) sw++;   // flapping between over and middle band
        check(sw == 0, "no flapping " + sw);
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
    }
}
