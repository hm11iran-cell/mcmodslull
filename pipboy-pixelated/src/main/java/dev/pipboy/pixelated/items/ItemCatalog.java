package dev.pipboy.pixelated.items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Immutable item list with precomputed lowercase name and id arrays, sorted index orders and an allocation-free
 * filter. Built on a background thread and published as a snapshot; only the optional tooltip index is filled in later.
 */
public final class ItemCatalog {
    public static final int SORT_AZ = 0, SORT_ZA = 1, SORT_MOD = 2, SORT_RECENT = 3;
    public static final int NO_RANK = Integer.MAX_VALUE;

    public final int size;
    public final String[] ids, names, lowerNames, lowerIds, namespaces;
    public final int[] cats, stackSizes, maxDamage;
    private final int[] orderAz, orderMod;
    private final Map<String, Integer> index;
    private volatile String[] tooltipsLower;

    /** Reusable filter arguments so filtering never allocates. */
    public static final class Args {
        public int chipMask;
        public Set<String> only;      // favorites / recent membership, or null
        public Set<String> tagSet;    // members of a #tag query, or null
        public int sort = SORT_AZ;
        public int[] rank;            // per catalog index recency rank for SORT_RECENT, or null
        public boolean truncated;
    }

    public static final class Builder {
        private final List<String[]> rows = new ArrayList<>();
        private final List<int[]> nums = new ArrayList<>();
        private final java.util.HashSet<String> seen = new java.util.HashSet<>();

        public void add(String id, String name, int cats, int stack, int maxDamage) {
            if (id == null || name == null || !seen.add(id)) return;
            rows.add(new String[]{id, name});
            nums.add(new int[]{cats, stack, maxDamage});
        }

        public ItemCatalog build() { return new ItemCatalog(rows, nums); }
    }

    private ItemCatalog(List<String[]> rows, List<int[]> nums) {
        size = rows.size();
        ids = new String[size]; names = new String[size]; lowerNames = new String[size]; lowerIds = new String[size]; namespaces = new String[size];
        cats = new int[size]; stackSizes = new int[size]; maxDamage = new int[size];
        index = new HashMap<>(size * 2);
        for (int i = 0; i < size; i++) {
            String id = rows.get(i)[0];
            ids[i] = id; names[i] = rows.get(i)[1];
            lowerNames[i] = names[i].toLowerCase(Locale.ROOT);
            lowerIds[i] = id.toLowerCase(Locale.ROOT);
            int p = id.indexOf(':');
            namespaces[i] = (p < 0 ? "minecraft" : id.substring(0, p)).toLowerCase(Locale.ROOT);
            cats[i] = nums.get(i)[0]; stackSizes[i] = nums.get(i)[1]; maxDamage[i] = nums.get(i)[2];
            index.put(id, i);
        }
        Integer[] az = new Integer[size];
        for (int i = 0; i < size; i++) az[i] = i;
        Arrays.sort(az, Comparator.<Integer, String>comparing(i -> lowerNames[i]).thenComparing(i -> ids[i]));
        orderAz = new int[size];
        for (int i = 0; i < size; i++) orderAz[i] = az[i];
        Integer[] mod = az.clone();
        Arrays.sort(mod, Comparator.<Integer, Integer>comparing(i -> namespaces[i].equals("minecraft") ? 0 : 1)
                .thenComparing(i -> namespaces[i]).thenComparing(i -> lowerNames[i]).thenComparing(i -> ids[i]));
        orderMod = new int[size];
        for (int i = 0; i < size; i++) orderMod[i] = mod[i];
    }

    public int indexOf(String id) { Integer i = index.get(id); return i == null ? -1 : i; }

    public boolean tooltipsReady() { return tooltipsLower != null; }

    /** Publishes the lowercase tooltip text per item (same order as ids). */
    public void setTooltips(String[] lower) { if (lower != null && lower.length == size) tooltipsLower = lower; }

    private boolean match(int i, ItemQuery q, Args a) {
        if (a.chipMask != 0 && (cats[i] & a.chipMask) == 0) return false;
        if (q.catMask != 0 && (cats[i] & q.catMask) == 0) return false;
        if (a.only != null && !a.only.contains(ids[i])) return false;
        if (q.tag != null && (a.tagSet == null || !a.tagSet.contains(ids[i]))) return false;
        if (q.mod != null && !namespaces[i].contains(q.mod)) return false;
        for (String t : q.terms) if (!lowerNames[i].contains(t) && !lowerIds[i].contains(t)) return false;
        if (q.tooltipTerms.length > 0) {
            String[] tips = tooltipsLower;
            if (tips == null || tips[i] == null) return false;
            for (String t : q.tooltipTerms) if (!tips[i].contains(t)) return false;
        }
        return true;
    }

    /** First position in the A-Z order whose lowercase name is >= prefix. */
    private int lowerBound(String prefix) {
        int lo = 0, hi = size;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (lowerNames[orderAz[mid]].compareTo(prefix) < 0) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    /** Fills out[] with catalog indices and returns the count (capped at out.length; a.truncated is set when capped). */
    public int filter(ItemQuery q, Args a, int[] out) {
        int n = 0, cap = out.length;
        a.truncated = false;
        String t0 = q.terms.length > 0 ? q.terms[0] : null;
        if (a.sort == SORT_AZ && t0 != null) {
            // prefix matches first (binary search to the range), then everything else that matches
            for (int k = lowerBound(t0); k < size; k++) {
                int i = orderAz[k];
                if (!lowerNames[i].startsWith(t0)) break;
                if (match(i, q, a)) { if (n == cap) { a.truncated = true; return n; } out[n++] = i; }
            }
            for (int k = 0; k < size; k++) {
                int i = orderAz[k];
                if (lowerNames[i].startsWith(t0)) continue;
                if (match(i, q, a)) { if (n == cap) { a.truncated = true; return n; } out[n++] = i; }
            }
            return n;
        }
        if (a.sort == SORT_RECENT && a.rank != null) {
            for (int k = 0; k < size; k++) {
                int i = orderAz[k];
                if (a.rank[i] != NO_RANK && match(i, q, a)) { if (n == cap) { a.truncated = true; return n; } out[n++] = i; }
            }
            for (int x = 1; x < n; x++) {   // insertion sort by rank; only recently viewed items are in here
                int v = out[x], r = a.rank[v], y = x - 1;
                while (y >= 0 && a.rank[out[y]] > r) { out[y + 1] = out[y]; y--; }
                out[y + 1] = v;
            }
            for (int k = 0; k < size; k++) {
                int i = orderAz[k];
                if (a.rank[i] == NO_RANK && match(i, q, a)) { if (n == cap) { a.truncated = true; return n; } out[n++] = i; }
            }
            return n;
        }
        int[] ord = a.sort == SORT_MOD ? orderMod : orderAz;
        boolean rev = a.sort == SORT_ZA;
        for (int k = 0; k < size; k++) {
            int i = rev ? ord[size - 1 - k] : ord[k];
            if (match(i, q, a)) { if (n == cap) { a.truncated = true; return n; } out[n++] = i; }
        }
        return n;
    }
}
