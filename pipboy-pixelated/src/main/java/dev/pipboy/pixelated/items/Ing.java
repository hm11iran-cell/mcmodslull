package dev.pipboy.pixelated.items;

import java.util.LinkedHashSet;

/**
 * One recipe ingredient: a set of direct item ids and/or item tags. Candidates are resolved once when the
 * data snapshot is built (see {@link ItemData}); afterwards the object is read-only.
 */
public final class Ing {
    private static final String[] NONE = new String[0];

    /** Direct item ids, always with a namespace. */
    public final String[] items;
    /** Tag ids without the leading '#', always with a namespace. */
    public final String[] tags;
    private volatile String[] cand = NONE;

    Ing(String[] items, String[] tags) { this.items = items; this.tags = tags; }

    /** Every item that satisfies this ingredient, direct ids first, then tag members. Never null. */
    public String[] candidates() { return cand; }

    public boolean isTag() { return tags.length > 0; }

    /** The tag shown on hover, or null when the ingredient is a plain item list. */
    public String tagLabel() { return tags.length > 0 ? tags[0] : null; }

    void bind(TagIndex idx) {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (String i : items) s.add(i);
        for (String t : tags) for (String i : idx.items(t)) s.add(i);
        cand = s.toArray(NONE);
    }
}
