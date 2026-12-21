package dev.pipboy.pixelated.items;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Reads recipes, tags and loot tables from "data/" folders of the game jar and every loaded mod
 * (the caller supplies the root paths). Runs on a background thread. Datapacks of a particular world are
 * not visible to a client, so only installed game and mod data is read; callers must say so in the UI.
 */
public final class DataScanner {
    private DataScanner() {}

    static final long MAX_FILE_BYTES = 1L << 20;
    static final int MAX_FILES = 250_000;

    private static final class Loot {
        final Obtain.Type type; final String source; final Map<String, Boolean> drops;
        Loot(Obtain.Type t, String s, Map<String, Boolean> d) { type = t; source = s; drops = d; }
    }

    public static ItemData scan(List<Path> roots) {
        TagIndex itemTags = new TagIndex(), blockTags = new TagIndex();
        Map<String, JsonObject> recipeJson = new LinkedHashMap<>();
        List<Loot> loot = new ArrayList<>();
        int[] bad = {0};
        int[] files = {0};
        Set<String> seenRoots = new HashSet<>();
        int rootsUsed = 0;

        for (Path root : roots) {
            if (root == null) continue;
            String key = root.toAbsolutePath().normalize().toString();
            if (!seenRoots.add(key)) continue;
            Path data = root.resolve("data");
            if (!Files.isDirectory(data)) continue;
            rootsUsed++;
            for (Path nsDir : list(data)) {
                if (!Files.isDirectory(nsDir)) continue;
                String ns = nsDir.getFileName().toString().replace("/", "");
                for (String d : new String[]{"recipe", "recipes"})
                    walk(nsDir.resolve(d), files, bad, (id, o) -> recipeJson.putIfAbsent(ns + ":" + id, o));
                for (String d : new String[]{"tags/item", "tags/items"})
                    walk(nsDir.resolve(d), files, bad, (id, o) -> itemTags.add(ns + ":" + id, o));
                for (String d : new String[]{"tags/block", "tags/blocks"})
                    walk(nsDir.resolve(d), files, bad, (id, o) -> blockTags.add(ns + ":" + id, o));
                for (String d : new String[]{"loot_table", "loot_tables"})
                    walk(nsDir.resolve(d), files, bad, (id, o) -> classify(ns, id, o, loot));
            }
        }
        itemTags.freeze();
        blockTags.freeze();

        // recipes
        List<Recipe> recipes = new ArrayList<>();
        for (Map.Entry<String, JsonObject> e : recipeJson.entrySet()) {
            Recipe r = RecipeParser.parse(e.getKey(), e.getValue());
            if (r == null) continue;
            for (Ing g : r.slots) if (g != null) g.bind(itemTags);
            recipes.add(r);
        }
        Comparator<Recipe> order = Comparator.<Recipe>comparingInt(r -> r.kind.ordinal()).thenComparing(r -> r.id);
        Collections.sort(recipes, order);

        Map<String, List<Recipe>> byOutput = new HashMap<>(), usedIn = new HashMap<>();
        for (Recipe r : recipes) {
            byOutput.computeIfAbsent(r.output, k -> new ArrayList<>()).add(r);
            Set<String> once = new HashSet<>();
            for (Ing g : r.slots) {
                if (g == null) continue;
                for (String c : g.candidates()) if (once.add(c)) usedIn.computeIfAbsent(c, k -> new ArrayList<>()).add(r);
            }
        }

        // loot sources
        Map<String, List<Obtain>> obtain = new HashMap<>();
        for (Loot l : loot) {
            String tool = l.type == Obtain.Type.MINING ? blockTool(blockTags, l.source) : null;
            for (Map.Entry<String, Boolean> d : l.drops.entrySet())
                obtain.computeIfAbsent(d.getKey(), k -> new ArrayList<>()).add(new Obtain(l.type, l.source, d.getValue(), tool));
        }
        Comparator<Obtain> oOrder = Comparator.<Obtain>comparingInt(o -> o.type.ordinal()).thenComparing(o -> o.source);
        for (List<Obtain> l : obtain.values()) Collections.sort(l, oOrder);

        return new ItemData(itemTags, blockTags, byOutput, usedIn, obtain, recipes.size(), loot.size(),
                itemTags.size() + blockTags.size(), rootsUsed, bad[0]);
    }

    /** Best tool for a block from the vanilla mineable and needs_*_tool tags, or null when no tag lists it. */
    static String blockTool(TagIndex bt, String block) {
        String tool = null;
        for (String t : new String[]{"pickaxe", "axe", "shovel", "hoe"}) {
            if (bt.contains("minecraft:mineable/" + t, block)) { tool = t.toUpperCase(java.util.Locale.ROOT); break; }
        }
        if (tool == null) return null;
        String tier = bt.contains("minecraft:needs_diamond_tool", block) ? "DIAMOND+"
                : bt.contains("minecraft:needs_iron_tool", block) ? "IRON+"
                : bt.contains("minecraft:needs_stone_tool", block) ? "STONE+" : null;
        return tier == null ? tool : tool + " (" + tier + ")";
    }

    private static void classify(String ns, String rel, JsonObject table, List<Loot> out) {
        Map<String, Boolean> drops = LootParser.drops(table);
        if (drops.isEmpty()) return;
        if (rel.startsWith("blocks/")) out.add(new Loot(Obtain.Type.MINING, ns + ":" + rel.substring(7), drops));
        else if (rel.startsWith("entities/")) out.add(new Loot(Obtain.Type.MOB, ns + ":" + rel.substring(9), drops));
        else if (rel.startsWith("chests/")) out.add(new Loot(Obtain.Type.CHEST, label(ns, rel.substring(7)), drops));
        else if (rel.startsWith("gameplay/fishing")) {
            String sub = rel.length() > 17 ? rel.substring(17) : "fishing";   // "gameplay/fishing/" is 17 chars
            out.add(new Loot(Obtain.Type.FISHING, label(ns, sub), drops));
        }
        else out.add(new Loot(Obtain.Type.OTHER, label(ns, rel), drops));
    }

    private static String label(String ns, String path) { return ns.equals("minecraft") ? path : ns + ":" + path; }

    private interface Sink { void accept(String id, JsonObject o); }

    private static List<Path> list(Path dir) {
        List<Path> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir)) { s.forEach(out::add); } catch (IOException | RuntimeException e) { return out; }
        Collections.sort(out);
        return out;
    }

    private static void walk(Path dir, int[] files, int[] bad, Sink sink) {
        if (!Files.isDirectory(dir)) return;
        List<Path> found = new ArrayList<>();
        try (Stream<Path> s = Files.walk(dir)) {
            s.filter(p -> p.toString().endsWith(".json")).forEach(found::add);
        } catch (IOException | RuntimeException e) { bad[0]++; return; }
        Collections.sort(found);
        for (Path p : found) {
            if (++files[0] > MAX_FILES) return;
            try {
                if (!Files.isRegularFile(p) || Files.size(p) > MAX_FILE_BYTES) { bad[0]++; continue; }
                String txt = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                JsonElement e = JsonParser.parseString(txt);
                if (!e.isJsonObject()) { bad[0]++; continue; }
                String rel = dir.relativize(p).toString().replace('\\', '/');
                rel = rel.substring(0, rel.length() - 5);
                sink.accept(rel, e.getAsJsonObject());
            } catch (IOException | RuntimeException ex) {
                bad[0]++;
            }
        }
    }
}
