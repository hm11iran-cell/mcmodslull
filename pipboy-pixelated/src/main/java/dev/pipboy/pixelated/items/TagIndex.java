package dev.pipboy.pixelated.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Item or block tags read from data files, with nested "#tag" references resolved and cycles guarded. */
public final class TagIndex {
    private static final int MAX_MEMBERS = 8192;
    private static final String[] NONE = new String[0];

    private final Map<String, List<String>> defs = new HashMap<>();
    private final Map<String, String[]> resolved = new HashMap<>();
    private final Map<String, Set<String>> lookup = new HashMap<>();

    public int size() { return defs.size(); }

    /** Adds (merges) one tag file. Values may be "ns:id", "#ns:tag" or {"id":..., "required":...}. */
    public void add(String tagId, JsonObject o) {
        JsonElement v = o.get("values");
        if (v == null || !v.isJsonArray()) return;
        List<String> list = defs.computeIfAbsent(tagId, k -> new ArrayList<>());
        if (o.has("replace") && o.get("replace").isJsonPrimitive() && o.get("replace").getAsBoolean()) list.clear();
        JsonArray arr = v.getAsJsonArray();
        for (JsonElement e : arr) {
            String s = null;
            if (e.isJsonPrimitive()) s = e.getAsString();
            else if (e.isJsonObject() && e.getAsJsonObject().has("id") && e.getAsJsonObject().get("id").isJsonPrimitive()) s = e.getAsJsonObject().get("id").getAsString();
            if (s == null) continue;
            boolean ref = s.startsWith("#");
            String n = RecipeParser.normalize(ref ? s.substring(1) : s);
            if (n != null) list.add(ref ? "#" + n : n);
        }
    }

    /** Freezes the index; call once after all files are added. */
    public void freeze() { resolved.clear(); lookup.clear(); }

    public String[] items(String tagId) {
        String[] r = resolved.get(tagId);
        if (r != null) return r;
        LinkedHashSet<String> out = new LinkedHashSet<>();
        expand(tagId, out, new HashSet<>(), 0);
        r = out.isEmpty() ? NONE : out.toArray(NONE);
        resolved.put(tagId, r);
        return r;
    }

    public boolean contains(String tagId, String member) {
        Set<String> s = lookup.get(tagId);
        if (s == null) {
            s = new HashSet<>();
            for (String x : items(tagId)) s.add(x);
            lookup.put(tagId, s);
        }
        return s.contains(member);
    }

    public boolean has(String tagId) { return defs.containsKey(tagId); }

    private void expand(String tagId, Set<String> out, Set<String> visiting, int depth) {
        if (depth > 16 || out.size() >= MAX_MEMBERS || !visiting.add(tagId)) return;
        List<String> list = defs.get(tagId);
        if (list != null) {
            for (String v : list) {
                if (out.size() >= MAX_MEMBERS) break;
                if (v.startsWith("#")) expand(v.substring(1), out, visiting, depth + 1);
                else out.add(v);
            }
        }
        visiting.remove(tagId);
    }
}
