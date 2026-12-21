package dev.pipboy.pixelated.enchant;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure anvil-order planner (no Minecraft classes). Each wanted enchantment comes as one book; the item is the base.
 * Java-edition rules used: step cost = penalty(left) + penalty(right) + sum(level * multiplier) for the right side's
 * enchantments, where a book's multiplier is the enchantment's anvil cost halved (min 1); the merged penalty is
 * max(left, right) * 2 + 1; a step of 40 or more is "Too Expensive". XP points per level use the vanilla curve.
 * Minimises (max step, total levels) over all merge trees with a small Pareto set per subset. n is capped at 8.
 */
public final class AnvilPlanner {
    private AnvilPlanner() {}

    public record Want(String name, int level, int anvilCost) {}

    public record Step(String left, String right, int cost, int resultPenalty) {}

    public record Plan(List<Step> steps, int maxStep, int totalLevels, int totalXp, boolean tooExpensive) {}

    private record Node(int pen, int total, int max, String label, Node l, Node r, int stepCost) {}

    public static final int MAX_WANTS = 8;

    /** Vanilla total XP points to reach a level from zero. */
    public static int xpForLevel(int lv) {
        if (lv <= 0) return 0;
        if (lv <= 16) return lv * lv + 6 * lv;
        if (lv <= 31) return (int) (2.5 * lv * lv - 40.5 * lv + 360);
        return (int) (4.5 * lv * lv - 162.5 * lv + 2220);
    }

    public static int bookMult(int anvilCost) { return Math.max(1, anvilCost / 2); }

    /** @param itemPenalty prior-work penalty already on the item (0 for a fresh item) */
    public static Plan plan(String itemName, int itemPenalty, List<Want> wants) {
        int n = Math.min(wants.size(), MAX_WANTS);
        if (n == 0) return new Plan(List.of(), 0, 0, 0, false);
        int full = (1 << n) - 1;
        @SuppressWarnings("unchecked") List<Node>[] best = new List[1 << (n + 1)];
        // masks 1..full are books only; "item + books" states are stored in a second table
        @SuppressWarnings("unchecked") List<Node>[] withItem = new List[1 << n];
        for (int i = 0; i < n; i++) {
            Want w = wants.get(i);
            best[1 << i] = new ArrayList<>(List.of(new Node(0, 0, 0, w.name() + " " + w.level(), null, null, 0)));
        }
        withItem[0] = new ArrayList<>(List.of(new Node(Math.max(0, itemPenalty), 0, 0, itemName, null, null, 0)));
        int[] bookCost = new int[1 << n];
        for (int m = 1; m <= full; m++) {
            int low = Integer.numberOfTrailingZeros(m);
            Want w = wants.get(low);
            bookCost[m] = bookCost[m & (m - 1)] + w.level() * bookMult(w.anvilCost());
        }
        for (int m = 1; m <= full; m++) {
            List<Node> cur = new ArrayList<>();
            for (int sub = (m - 1) & m; sub > 0; sub = (sub - 1) & m) {
                int other = m ^ sub;
                if (best[sub] == null || best[other] == null) continue;
                for (Node a : best[sub]) for (Node b : best[other]) addPareto(cur, merge(a, b, bookCost[other]));
            }
            if (m != 0 && (m & (m - 1)) != 0) best[m] = cur;
            List<Node> wi = new ArrayList<>();
            for (int sub = m; sub > 0; sub = (sub - 1) & m) {       // sub = the books merged into the item last
                int rest = m ^ sub;
                if (withItem[rest] == null || best[sub] == null) continue;
                for (Node a : withItem[rest]) for (Node b : best[sub]) addPareto(wi, merge(a, b, bookCost[sub]));
            }
            withItem[m] = wi;
        }
        Node win = null;
        for (Node c : withItem[full]) if (win == null || c.max < win.max || (c.max == win.max && c.total < win.total)) win = c;
        List<Step> steps = new ArrayList<>();
        collect(win, steps);
        int xp = 0;
        for (Step s : steps) xp += xpForLevel(s.cost());
        return new Plan(steps, win.max, win.total, xp, win.max >= 40);
    }

    private static Node merge(Node a, Node b, int enchantCost) {
        int cost = a.pen + b.pen + enchantCost;
        return new Node(Math.max(a.pen, b.pen) * 2 + 1, a.total + b.total + cost, Math.max(Math.max(a.max, b.max), cost),
                a.label + " + " + b.label, a, b, cost);
    }

    private static void addPareto(List<Node> set, Node n) {
        for (Node o : set) if (o.pen <= n.pen && o.total <= n.total && o.max <= n.max) return;
        set.removeIf(o -> n.pen <= o.pen && n.total <= o.total && n.max <= o.max);
        if (set.size() < 12) set.add(n);
    }

    private static void collect(Node n, List<Step> out) {
        if (n == null || n.l == null) return;
        collect(n.l, out);
        collect(n.r, out);
        out.add(new Step(n.l.label, n.r.label, n.stepCost, n.pen));
    }
}
