import dev.pipboy.pixelated.onboard.OnboardFlow;
import dev.pipboy.pixelated.onboard.OnboardFlow.Step;
public class OnboardFlowTest {
    static int fails; static void check(boolean b, String m) { if (!b) { fails++; System.out.println("FAIL " + m); } }
    public static void main(String[] a) {
        OnboardFlow f = new OnboardFlow(5, 7, -3);
        check(f.model() == 2 && f.theme() == 0, "clamped start");
        check(f.step() == Step.WELCOME && f.number() == 1, "starts at welcome");
        f.next(); check(f.step() == Step.MODEL, "model step");
        f.hoverModel(1); check(f.shownModel() == 1 && f.model() == 2, "hover previews, does not choose");
        f.hoverModel(9); check(f.shownModel() == 2, "bad hover ignored");
        f.hoverModel(0); f.chooseModel(0); f.next();
        check(f.step() == Step.THEME && f.model() == 0 && f.shownModel() == 0, "choose then next clears hover");
        f.hoverTheme(4); check(f.shownTheme() == 4 && f.theme() == 0, "theme hover");
        f.chooseTheme(4); f.next(); check(f.theme() == 4 && f.isTour(), "tour starts");
        f.back(); check(f.step() == Step.THEME, "back");
        int guard = 0; while (!f.done() && guard++ < 20) f.next();
        check(f.done() && !f.skipped(), "finishes by next");
        f.next(); f.back(); check(f.done(), "done is terminal");
        OnboardFlow g = new OnboardFlow(5, 1, 2); g.next(); g.chooseModel(2); g.skip();
        check(g.done() && g.skipped() && g.model() == 2, "skip keeps choices");
        check(g.total() == 7, "total " + g.total());
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
    }
}
