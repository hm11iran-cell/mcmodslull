package dev.pipboy.pixelated.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** Extracts the item ids a loot table can drop. Tag, nested-table and dynamic entries are skipped, not guessed. */
public final class LootParser {
    private LootParser() {}

    /** Returns item id -> conditional (true only when every appearance of the item is conditional). */
    public static Map<String, Boolean> drops(JsonObject table) {
        Map<String, Boolean> out = new LinkedHashMap<>();
        JsonElement pools = table.get("pools");
        if (pools == null || !pools.isJsonArray()) return out;
        for (JsonElement p : pools.getAsJsonArray()) {
            if (!p.isJsonObject()) continue;
            JsonObject pool = p.getAsJsonObject();
            boolean poolCond = hasConditions(pool);
            JsonElement entries = pool.get("entries");
            if (entries != null && entries.isJsonArray()) walk(entries.getAsJsonArray(), poolCond, out, 0);
        }
        return out;
    }

    private static boolean hasConditions(JsonObject o) {
        JsonElement c = o.get("conditions");
        return c != null && c.isJsonArray() && c.getAsJsonArray().size() > 0;
    }

    private static void walk(JsonArray entries, boolean inherited, Map<String, Boolean> out, int depth) {
        if (depth > 8) return;
        for (JsonElement e : entries) {
            if (!e.isJsonObject()) continue;
            JsonObject en = e.getAsJsonObject();
            boolean cond = inherited || hasConditions(en);
            String type = en.has("type") && en.get("type").isJsonPrimitive() ? en.get("type").getAsString() : "";
            int c = type.indexOf(':');
            if (c >= 0) type = type.substring(c + 1);
            switch (type) {
                case "item": {
                    String name = en.has("name") && en.get("name").isJsonPrimitive() ? RecipeParser.normalize(en.get("name").getAsString()) : null;
                    if (name != null) out.merge(name, cond, (a, b) -> a && b);
                    break;
                }
                case "alternatives":   // only the first passing child is used, so every child is conditional
                case "group":
                case "sequence": {
                    JsonElement ch = en.get("children");
                    if (ch != null && ch.isJsonArray()) walk(ch.getAsJsonArray(), cond || type.equals("alternatives"), out, depth + 1);
                    break;
                }
                default: break;
            }
        }
    }
}
