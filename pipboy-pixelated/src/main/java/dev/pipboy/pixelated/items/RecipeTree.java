package dev.pipboy.pixelated.items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Raw-material calculator and "cheapest path" hint. One instance per computation (it keeps a cost memo), so it can run on
 * a background thread over the immutable {@link ItemData}.
 *
 * Rules: compress/decompress loops (block <-> 9 items) are never followed backwards; a tag ingredient uses the first
 * candidate that you hold, otherwise the cheapest one; surplus from rounding up crafts is ignored; fuel for cooking
 * is not counted. Items without a usable recipe count as raw.
 */
public final class RecipeTree {
    public static final class Result {
        /** Raw materials needed, largest quantity first. */
        public final LinkedHashMap<String, Integer> raw = new LinkedHashMap<>();
        /** Part of the demand that was covered by the supplied inventory. */
        public final Map<String, Integer> fromInventory = new LinkedHashMap<>();
        public int craftSteps;
        /** True when the requested item itself has no usable recipe. */
        public boolean noRecipe;
    }

    private static final int MAX_DEPTH = 14;

    private final ItemData data;
    private final Predicate<String> exists;
    private final Map<String, Double> memo = new HashMap<>();
    private final Map<String, Boolean> reverseMemo = new HashMap<>();
    private int cycleHits;

    public RecipeTree(ItemData data, Predicate<String> exists) { this.data = data; this.exists = exists; }

    private boolean usable(String item) { return exists == null || exists.test(item); }

    /** True for recipes that merely undo a compression (e.g. 1 iron block -> 9 ingots) and would create loops. */
    boolean isReverse(Recipe r) {
        if (r.kind != Recipe.Kind.CRAFTING_SHAPELESS || r.slots.length != 1 || r.slots[0] == null) return false;
        Boolean m = reverseMemo.get(r.id);
        if (m != null) return m;
        boolean rev = false;
        outer:
        for (String b : r.slots[0].candidates()) {
            for (Recipe s : data.recipesFor(b)) {
                if (s != r && s.uses(r.output)) { rev = true; break outer; }
            }
        }
        reverseMemo.put(r.id, rev);
        return rev;
    }

    private double itemCost(String item, Set<String> stack, int depth) {
        Double m = memo.get(item);
        if (m != null) return m;
        if (depth > MAX_DEPTH) return 1.0;
        if (!stack.add(item)) { cycleHits++; return 1.0; }
        int hitsBefore = cycleHits;
        double best = -1;
        for (Recipe r : data.recipesFor(item)) {
            if (isReverse(r)) continue;
            double c = recipeCost(r, stack, depth + 1);
            if (c < 0) continue;
            c /= r.count;
            if (best < 0 || c < best) best = c;
        }
        stack.remove(item);
        double v = best < 0 ? 1.0 : best;
        if (cycleHits == hitsBefore) memo.put(item, v);
        return v;
    }

    /** Raw-unit cost of one craft of r, or -1 when some ingredient cannot be satisfied without a loop. */
    private double recipeCost(Recipe r, Set<String> stack, int depth) {
        double sum = 0;
        for (Ing g : r.slots) {
            if (g == null) continue;
            String p = pick(g, null, stack, depth);
            if (p == null) return -1;
            sum += itemCost(p, stack, depth);
        }
        return sum;
    }

    private String pick(Ing g, Map<String, Integer> inv, Set<String> stack, int depth) {
        String best = null;
        double bestCost = 0;
        boolean bestHeld = false;
        for (String c : g.candidates()) {
            if (!usable(c) || stack.contains(c)) continue;
            boolean held = inv != null && inv.getOrDefault(c, 0) > 0;
            double cost = itemCost(c, stack, depth);
            if (best == null || (held && !bestHeld) || (held == bestHeld && cost < bestCost - 1e-9)) {
                best = c; bestCost = cost; bestHeld = held;
            }
        }
        return best;
    }

    /** The recipe with the lowest raw cost per output item, or null when none is usable. */
    public Recipe cheapest(String item) {
        Set<String> stack = new HashSet<>();
        stack.add(item);
        Recipe best = null;
        double bestCost = 0;
        for (Recipe r : data.recipesFor(item)) {
            if (isReverse(r)) continue;
            double c = recipeCost(r, stack, 1);
            if (c < 0) continue;
            c /= r.count;
            if (best == null || c < bestCost - 1e-9) { best = r; bestCost = c; }
        }
        return best;
    }

    public Result compute(String item, int qty, Map<String, Integer> inventory) {
        Result res = new Result();
        Map<String, Integer> inv = inventory == null ? null : new HashMap<>(inventory);
        need(item, Math.max(1, Math.min(qty, 99999)), inv, new HashSet<>(), 0, res, true);
        List<Map.Entry<String, Integer>> es = new ArrayList<>(res.raw.entrySet());
        es.sort((a, b) -> b.getValue() != a.getValue().intValue() ? Integer.compare(b.getValue(), a.getValue()) : a.getKey().compareTo(b.getKey()));
        res.raw.clear();
        for (Map.Entry<String, Integer> e : es) res.raw.put(e.getKey(), e.getValue());
        return res;
    }

    private void need(String item, int qty, Map<String, Integer> inv, Set<String> stack, int depth, Result res, boolean top) {
        if (qty <= 0) return;
        if (inv != null) {
            int have = inv.getOrDefault(item, 0), take = Math.min(have, qty);
            if (take > 0) { inv.put(item, have - take); qty -= take; res.fromInventory.merge(item, take, Integer::sum); }
            if (qty <= 0) return;
        }
        stack.add(item);
        Recipe r = depth >= MAX_DEPTH ? null : bestRecipe(item, stack, depth);
        if (r == null) {
            stack.remove(item);
            res.raw.merge(item, qty, Integer::sum);
            if (top) res.noRecipe = true;
            return;
        }
        int crafts = (qty + r.count - 1) / r.count;
        res.craftSteps += crafts;
        LinkedHashMap<String, Integer> demand = new LinkedHashMap<>();
        for (Ing g : r.slots) {
            if (g == null) continue;
            String p = pick(g, inv, stack, depth + 1);
            if (p == null) continue;   // cannot happen: bestRecipe validated every slot with this stack
            demand.merge(p, crafts, Integer::sum);
        }
        for (Map.Entry<String, Integer> d : demand.entrySet()) need(d.getKey(), d.getValue(), inv, stack, depth + 1, res, false);
        stack.remove(item);
    }

    private Recipe bestRecipe(String item, Set<String> stack, int depth) {
        Recipe best = null;
        double bestCost = 0;
        for (Recipe r : data.recipesFor(item)) {
            if (isReverse(r)) continue;
            double c = recipeCost(r, stack, depth + 1);
            if (c < 0) continue;
            c /= r.count;
            if (best == null || c < bestCost - 1e-9) { best = r; bestCost = c; }
        }
        return best;
    }
}
