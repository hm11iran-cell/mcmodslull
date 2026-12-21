package dev.pipboy.pixelated.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parsed search text. Plain words must all match (name or registry id). Prefixes: @mod, #category-or-tag, $tooltip.
 * Several tokens combine with AND, e.g. "@minecraft #tools pick".
 */
public final class ItemQuery {
    public static final ItemQuery EMPTY = new ItemQuery(new String[0], null, 0, null, new String[0]);

    public final String[] terms;
    /** Lowercase namespace fragment from @mod, or null. */
    public final String mod;
    /** Category mask from #blocks, #tools ..., or 0. */
    public final int catMask;
    /** Normalised item tag id from #ns:tag or #tag (when not a category), or null. */
    public final String tag;
    public final String[] tooltipTerms;

    private ItemQuery(String[] terms, String mod, int catMask, String tag, String[] tip) {
        this.terms = terms; this.mod = mod; this.catMask = catMask; this.tag = tag; this.tooltipTerms = tip;
    }

    public boolean isEmpty() { return terms.length == 0 && mod == null && catMask == 0 && tag == null && tooltipTerms.length == 0; }

    public static ItemQuery parse(String raw) {
        if (raw == null) return EMPTY;
        String s = raw.toLowerCase(Locale.ROOT).trim();
        if (s.isEmpty()) return EMPTY;
        List<String> terms = new ArrayList<>(), tip = new ArrayList<>();
        String mod = null, tag = null;
        int cat = 0;
        for (String tok : s.split("\\s+")) {
            if (tok.isEmpty()) continue;
            char c = tok.charAt(0);
            String rest = tok.substring(1);
            if (c == '@') { if (!rest.isEmpty()) mod = rest; }
            else if (c == '$') { if (!rest.isEmpty()) tip.add(rest); }
            else if (c == '#') {
                if (rest.isEmpty()) continue;
                int m = Cat.fromName(rest);
                if (m != 0) cat |= m; else tag = RecipeParser.normalize(rest);
            } else terms.add(tok);
        }
        return new ItemQuery(terms.toArray(new String[0]), mod, cat, tag, tip.toArray(new String[0]));
    }
}
