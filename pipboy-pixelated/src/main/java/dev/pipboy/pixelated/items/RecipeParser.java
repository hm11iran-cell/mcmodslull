package dev.pipboy.pixelated.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses vanilla-style recipe JSON. Understands both the 1.21.2+ format (ingredients as plain strings, results
 * as {id,count}) and the older {item}/{tag} format, so one reader serves the whole 1.21 to 26.x range.
 * Types it cannot express (special crafting without data, modded machines) return null and are skipped,
 * never guessed.
 */
public final class RecipeParser {
    private RecipeParser() {}

    private static final String[] NO_STR = new String[0];

    public static String normalize(String id) {
        if (id == null) return null;
        id = id.trim();
        if (id.isEmpty()) return null;
        return id.indexOf(':') < 0 ? "minecraft:" + id : id;
    }

    private static String str(JsonObject o, String k) {
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }

    private static int intOr(JsonObject o, String k, int d) {
        JsonElement e = o.get(k);
        try { return e != null && e.isJsonPrimitive() ? e.getAsInt() : d; } catch (RuntimeException ex) { return d; }
    }

    private static float floatOr(JsonObject o, String k, float d) {
        JsonElement e = o.get(k);
        try { return e != null && e.isJsonPrimitive() ? e.getAsFloat() : d; } catch (RuntimeException ex) { return d; }
    }

    /** Reads one ingredient value: "ns:item", "#ns:tag", {"item"}, {"tag"}, or an array of those. */
    public static Ing ingredient(JsonElement e) {
        if (e == null || e.isJsonNull()) return null;
        List<String> items = new ArrayList<>(), tags = new ArrayList<>();
        collect(e, items, tags, 0);
        if (items.isEmpty() && tags.isEmpty()) return null;
        return new Ing(items.toArray(NO_STR), tags.toArray(NO_STR));
    }

    private static void collect(JsonElement e, List<String> items, List<String> tags, int depth) {
        if (depth > 4 || e == null) return;
        if (e.isJsonPrimitive()) {
            String s = e.getAsString();
            if (s.startsWith("#")) { String t = normalize(s.substring(1)); if (t != null) tags.add(t); }
            else { String i = normalize(s); if (i != null) items.add(i); }
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) collect(x, items, tags, depth + 1);
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            String it = str(o, "item"), tg = str(o, "tag");
            if (it != null) { String i = normalize(it); if (i != null) items.add(i); }
            if (tg != null) { String t = normalize(tg); if (t != null) tags.add(t); }
        }
    }

    /** Result may be "ns:item" or {"id"|"item": ..., "count": n}. Returns {id, count} or null. */
    private static Object[] result(JsonElement e) {
        if (e == null) return null;
        if (e.isJsonPrimitive()) { String id = normalize(e.getAsString()); return id == null ? null : new Object[]{id, 1}; }
        if (!e.isJsonObject()) return null;
        JsonObject o = e.getAsJsonObject();
        String id = str(o, "id");
        if (id == null) id = str(o, "item");
        id = normalize(id);
        return id == null ? null : new Object[]{id, Math.max(1, intOr(o, "count", 1))};
    }

    private static String localType(String type) {
        if (type == null) return "";
        int p = type.indexOf(':');
        return p < 0 ? type : type.substring(p + 1);
    }

    public static Recipe parse(String recipeId, JsonObject o) {
        try {
            return parse0(recipeId, o);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static Recipe parse0(String recipeId, JsonObject o) {
        String type = localType(str(o, "type"));
        Object[] res = result(o.get("result"));

        switch (type) {
            case "crafting_shaped": return shaped(recipeId, o, res);
            case "crafting_shapeless": return shapeless(recipeId, o, res);
            case "crafting_transmute": {
                if (res == null) return null;
                Ing in = ingredient(o.get("input")), mat = ingredient(o.get("material"));
                if (in == null || mat == null) return null;
                return new Recipe(recipeId, Recipe.Kind.TRANSMUTE, (String) res[0], (Integer) res[1], 2, 1, new Ing[]{in, mat}, 0f, 0);
            }
            case "smelting": return cooking(recipeId, o, res, Recipe.Kind.SMELTING, 200);
            case "blasting": return cooking(recipeId, o, res, Recipe.Kind.BLASTING, 100);
            case "smoking": return cooking(recipeId, o, res, Recipe.Kind.SMOKING, 100);
            case "campfire_cooking": return cooking(recipeId, o, res, Recipe.Kind.CAMPFIRE, 600);
            case "stonecutting": {
                if (res == null) return null;
                Ing in = ingredient(o.get("ingredient"));
                if (in == null) return null;
                return new Recipe(recipeId, Recipe.Kind.STONECUTTING, (String) res[0], (Integer) res[1], 1, 1, new Ing[]{in}, 0f, 0);
            }
            case "smithing_transform": {
                if (res == null) return null;
                Ing t = ingredient(o.get("template")), b = ingredient(o.get("base")), a = ingredient(o.get("addition"));
                if (b == null) return null;
                return new Recipe(recipeId, Recipe.Kind.SMITHING, (String) res[0], (Integer) res[1], 3, 1, new Ing[]{t, b, a}, 0f, 0);
            }
            default: return null;   // special recipes without data, trims, and modded types
        }
    }

    private static Recipe shaped(String id, JsonObject o, Object[] res) {
        if (res == null || !o.has("pattern") || !o.has("key")) return null;
        JsonArray pat = o.getAsJsonArray("pattern");
        JsonObject key = o.getAsJsonObject("key");
        int h = pat.size(), w = 0;
        for (JsonElement r : pat) w = Math.max(w, r.getAsString().length());
        if (w < 1 || h < 1 || w > 3 || h > 3) return null;
        Map<Character, Ing> keys = new HashMap<>();
        for (Map.Entry<String, JsonElement> en : key.entrySet()) {
            if (en.getKey().length() != 1) continue;
            Ing g = ingredient(en.getValue());
            if (g != null) keys.put(en.getKey().charAt(0), g);
        }
        Ing[] slots = new Ing[w * h];
        for (int y = 0; y < h; y++) {
            String row = pat.get(y).getAsString();
            for (int x = 0; x < row.length(); x++) {
                char c = row.charAt(x);
                if (c != ' ') {
                    Ing g = keys.get(c);
                    if (g == null) return null;   // pattern refers to a missing key: malformed
                    slots[y * w + x] = g;
                }
            }
        }
        return new Recipe(id, Recipe.Kind.CRAFTING_SHAPED, (String) res[0], (Integer) res[1], w, h, slots, 0f, 0);
    }

    private static Recipe shapeless(String id, JsonObject o, Object[] res) {
        if (res == null || !o.has("ingredients")) return null;
        JsonArray arr = o.getAsJsonArray("ingredients");
        if (arr.size() < 1 || arr.size() > 9) return null;
        Ing[] slots = new Ing[arr.size()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = ingredient(arr.get(i));
            if (slots[i] == null) return null;
        }
        return new Recipe(id, Recipe.Kind.CRAFTING_SHAPELESS, (String) res[0], (Integer) res[1], slots.length, 1, slots, 0f, 0);
    }

    private static Recipe cooking(String id, JsonObject o, Object[] res, Recipe.Kind kind, int defTicks) {
        if (res == null) return null;
        Ing in = ingredient(o.get("ingredient"));
        if (in == null) return null;
        return new Recipe(id, kind, (String) res[0], (Integer) res[1], 1, 1, new Ing[]{in},
                floatOr(o, "experience", 0f), intOr(o, "cookingtime", defTicks));
    }
}
