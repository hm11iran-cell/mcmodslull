package dev.pipboy.pixelated.items;

import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Plain-Java checks for the Minecraft-free ITEMS data layer (no JUnit needed). Run with tools/run_items_tests.sh.
 * Exits non-zero when any check fails.
 */
public final class ItemsDataTest {
    private static int passed, failed;

    private static void check(boolean ok, String what) {
        if (ok) passed++; else { failed++; System.out.println("FAIL: " + what); }
    }

    private static void eq(Object a, Object b, String what) {
        boolean ok = a == null ? b == null : a.equals(b);
        if (!ok) System.out.println("  expected <" + b + "> got <" + a + ">");
        check(ok, what);
    }

    private static com.google.gson.JsonObject j(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    private static void write(Path root, String rel, String json) throws IOException {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.write(p, json.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws Exception {
        parserTests();
        tagTests();
        lootTests();
        Path tmp = Files.createTempDirectory("pipboy-items");
        scannerAndEverything(tmp);
        System.out.println("items data tests: " + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ recipe parser
    static void parserTests() {
        // 1.21.2+ shaped
        Recipe stick = RecipeParser.parse("minecraft:stick", j("{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"#\",\"#\"],\"key\":{\"#\":\"#minecraft:planks\"},\"result\":{\"id\":\"minecraft:stick\",\"count\":4}}"));
        check(stick != null, "shaped parses");
        eq(stick.kind, Recipe.Kind.CRAFTING_SHAPED, "shaped kind");
        eq(stick.count, 4, "shaped count");
        eq(stick.width + "x" + stick.height, "1x2", "shaped size");
        eq(stick.slots[0].tagLabel(), "minecraft:planks", "tag label");

        // old format shaped with {item}/{tag} and 'result' object
        Recipe pick = RecipeParser.parse("minecraft:wooden_pickaxe", j("{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"XXX\",\" # \",\" # \"],\"key\":{\"X\":{\"tag\":\"minecraft:planks\"},\"#\":{\"item\":\"minecraft:stick\"}},\"result\":{\"item\":\"minecraft:wooden_pickaxe\"}}"));
        check(pick != null && pick.width == 3 && pick.height == 3, "old shaped 3x3");
        check(pick.slots[3] == null && pick.slots[4] != null && pick.slots[4].items[0].equals("minecraft:stick"), "spaces are empty cells");
        eq(pick.count, 1, "default count 1");

        // shapeless, both formats
        Recipe dye = RecipeParser.parse("minecraft:red_dye", j("{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:poppy\"],\"result\":{\"id\":\"minecraft:red_dye\",\"count\":1}}"));
        check(dye != null && dye.kind == Recipe.Kind.CRAFTING_SHAPELESS && dye.slots.length == 1, "shapeless new");
        Recipe dyeOld = RecipeParser.parse("minecraft:red_dye2", j("{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[{\"item\":\"minecraft:beetroot\"}],\"result\":{\"item\":\"minecraft:red_dye\",\"count\":1}}"));
        check(dyeOld != null && dyeOld.slots[0].items[0].equals("minecraft:beetroot"), "shapeless old");

        // ingredient list
        Recipe lst = RecipeParser.parse("x:y", j("{\"type\":\"minecraft:smelting\",\"ingredient\":[\"minecraft:iron_ore\",\"minecraft:deepslate_iron_ore\",\"#minecraft:foo\"],\"result\":\"minecraft:iron_ingot\",\"experience\":0.7,\"cookingtime\":200}"));
        check(lst != null && lst.slots[0].items.length == 2 && lst.slots[0].tags.length == 1, "ingredient list items+tags");
        eq(lst.output, "minecraft:iron_ingot", "string result");
        check(Math.abs(lst.xp - 0.7f) < 1e-6, "xp");

        // cooking defaults
        Recipe bl = RecipeParser.parse("a:b", j("{\"type\":\"minecraft:blasting\",\"ingredient\":\"minecraft:raw_iron\",\"result\":{\"id\":\"minecraft:iron_ingot\"}}"));
        eq(bl.cookTicks, 100, "blasting default 100");
        Recipe cf = RecipeParser.parse("a:c", j("{\"type\":\"minecraft:campfire_cooking\",\"ingredient\":\"minecraft:beef\",\"result\":{\"id\":\"minecraft:cooked_beef\"}}"));
        eq(cf.cookTicks, 600, "campfire default 600");

        // stonecutting, smithing, transmute
        Recipe sc = RecipeParser.parse("a:d", j("{\"type\":\"minecraft:stonecutting\",\"ingredient\":\"minecraft:stone\",\"result\":{\"id\":\"minecraft:stone_slab\",\"count\":2}}"));
        check(sc != null && sc.kind == Recipe.Kind.STONECUTTING && sc.count == 2, "stonecutting");
        Recipe sm = RecipeParser.parse("a:e", j("{\"type\":\"minecraft:smithing_transform\",\"template\":\"minecraft:netherite_upgrade_smithing_template\",\"base\":\"minecraft:diamond_sword\",\"addition\":\"minecraft:netherite_ingot\",\"result\":{\"id\":\"minecraft:netherite_sword\"}}"));
        check(sm != null && sm.slots.length == 3 && sm.slots[0] != null, "smithing");
        Recipe tr = RecipeParser.parse("a:f", j("{\"type\":\"minecraft:crafting_transmute\",\"input\":\"minecraft:white_bed\",\"material\":\"minecraft:red_dye\",\"result\":{\"id\":\"minecraft:red_bed\"}}"));
        check(tr != null && tr.kind == Recipe.Kind.TRANSMUTE, "transmute");

        // things that must NOT parse
        check(RecipeParser.parse("a:g", j("{\"type\":\"minecraft:crafting_special_firework_star\"}")) == null, "special has no data");
        check(RecipeParser.parse("a:h", j("{\"type\":\"create:mixing\",\"ingredients\":[],\"results\":[]}")) == null, "modded machine type skipped");
        check(RecipeParser.parse("a:i", j("{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"AB\"],\"key\":{\"A\":\"minecraft:stick\"},\"result\":{\"id\":\"minecraft:stick\"}}")) == null, "missing pattern key rejected");
        check(RecipeParser.parse("a:j", j("{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"AAAA\"],\"key\":{\"A\":\"minecraft:stick\"},\"result\":{\"id\":\"minecraft:stick\"}}")) == null, "4 wide rejected");
        check(RecipeParser.parse("a:k", j("{\"type\":\"minecraft:smelting\"}")) == null, "incomplete rejected");
        check(RecipeParser.parse("a:l", j("{\"type\":\"minecraft:smithing_trim\",\"template\":\"x\",\"base\":\"y\",\"addition\":\"z\"}")) == null, "trim has no result");
    }

    // ------------------------------------------------------------------ tags
    static void tagTests() {
        TagIndex t = new TagIndex();
        t.add("minecraft:planks", j("{\"values\":[\"minecraft:oak_planks\",\"minecraft:birch_planks\"]}"));
        t.add("minecraft:logs", j("{\"values\":[\"#minecraft:oak_logs\",{\"id\":\"minecraft:crimson_stem\",\"required\":false}]}"));
        t.add("minecraft:oak_logs", j("{\"values\":[\"minecraft:oak_log\",\"minecraft:oak_wood\"]}"));
        t.add("minecraft:a", j("{\"values\":[\"#minecraft:b\",\"minecraft:x\"]}"));
        t.add("minecraft:b", j("{\"values\":[\"#minecraft:a\",\"minecraft:y\"]}"));
        t.add("minecraft:planks", j("{\"values\":[\"minecraft:acacia_planks\"]}"));   // merge, like a second mod
        t.freeze();
        eq(t.items("minecraft:planks").length, 3, "tags merge across files");
        List<String> logs = java.util.Arrays.asList(t.items("minecraft:logs"));
        check(logs.contains("minecraft:oak_log") && logs.contains("minecraft:crimson_stem"), "nested tag + object value");
        eq(t.items("minecraft:a").length, 2, "tag cycle terminates");
        check(t.contains("minecraft:oak_logs", "minecraft:oak_wood"), "contains");
        eq(t.items("minecraft:missing").length, 0, "unknown tag empty");
    }

    // ------------------------------------------------------------------ loot
    static void lootTests() {
        Map<String, Boolean> d = LootParser.drops(j("{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:alternatives\",\"children\":[" +
                "{\"type\":\"minecraft:item\",\"name\":\"minecraft:stone\",\"conditions\":[{\"condition\":\"minecraft:match_tool\"}]}," +
                "{\"type\":\"minecraft:item\",\"name\":\"minecraft:cobblestone\"}]}]}]}"));
        eq(d.get("minecraft:stone"), true, "silk-touch drop is conditional");
        eq(d.get("minecraft:cobblestone"), true, "alternatives child conditional");
        Map<String, Boolean> d2 = LootParser.drops(j("{\"pools\":[{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:bone\"}]}]}"));
        eq(d2.get("minecraft:bone"), false, "plain drop unconditional");
        Map<String, Boolean> d3 = LootParser.drops(j("{\"pools\":[{\"conditions\":[{\"condition\":\"x\"}],\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:rotten_flesh\"}]}," +
                "{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:rotten_flesh\"}]}]}"));
        eq(d3.get("minecraft:rotten_flesh"), false, "unconditional appearance wins");
        check(LootParser.drops(j("{\"pools\":[{\"entries\":[{\"type\":\"minecraft:tag\",\"name\":\"minecraft:foo\"},{\"type\":\"minecraft:loot_table\",\"value\":\"x\"}]}]}")).isEmpty(), "tag and nested table entries skipped");
        check(LootParser.drops(j("{}")).isEmpty(), "empty table");
    }

    // ------------------------------------------------------------------ scanner, search, calculator
    static void scannerAndEverything(Path tmp) throws Exception {
        Path a = tmp.resolve("game"), b = tmp.resolve("modjar");
        String G = "data/minecraft/";
        write(a, G + "recipe/stick.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"#\",\"#\"],\"key\":{\"#\":\"#minecraft:planks\"},\"result\":{\"id\":\"minecraft:stick\",\"count\":4}}");
        write(a, G + "recipe/oak_planks.json", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"#minecraft:oak_logs\"],\"result\":{\"id\":\"minecraft:oak_planks\",\"count\":4}}");
        write(a, G + "recipe/birch_planks.json", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:birch_log\"],\"result\":{\"id\":\"minecraft:birch_planks\",\"count\":4}}");
        write(a, G + "recipe/wooden_pickaxe.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"XXX\",\" # \",\" # \"],\"key\":{\"X\":\"#minecraft:planks\",\"#\":\"minecraft:stick\"},\"result\":{\"id\":\"minecraft:wooden_pickaxe\"}}");
        write(a, G + "recipe/iron_ingot_from_smelting_raw_iron.json", "{\"type\":\"minecraft:smelting\",\"ingredient\":\"minecraft:raw_iron\",\"result\":{\"id\":\"minecraft:iron_ingot\"},\"experience\":0.7,\"cookingtime\":200}");
        write(a, G + "recipe/iron_ingot_from_blasting_raw_iron.json", "{\"type\":\"minecraft:blasting\",\"ingredient\":\"minecraft:raw_iron\",\"result\":{\"id\":\"minecraft:iron_ingot\"},\"experience\":0.7,\"cookingtime\":100}");
        write(a, G + "recipe/iron_ingot_from_iron_block.json", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:iron_block\"],\"result\":{\"id\":\"minecraft:iron_ingot\",\"count\":9}}");
        write(a, G + "recipe/iron_ingot_from_nuggets.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"###\",\"###\",\"###\"],\"key\":{\"#\":\"minecraft:iron_nugget\"},\"result\":{\"id\":\"minecraft:iron_ingot\"}}");
        write(a, G + "recipe/iron_nugget.json", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:iron_ingot\"],\"result\":{\"id\":\"minecraft:iron_nugget\",\"count\":9}}");
        write(a, G + "recipe/iron_block.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"###\",\"###\",\"###\"],\"key\":{\"#\":\"minecraft:iron_ingot\"},\"result\":{\"id\":\"minecraft:iron_block\"}}");
        write(a, G + "recipe/raw_iron.json", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:raw_iron_block\"],\"result\":{\"id\":\"minecraft:raw_iron\",\"count\":9}}");
        write(a, G + "recipe/raw_iron_block.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"###\",\"###\",\"###\"],\"key\":{\"#\":\"minecraft:raw_iron\"},\"result\":{\"id\":\"minecraft:raw_iron_block\"}}");
        write(a, G + "recipe/iron_pickaxe.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"XXX\",\" # \",\" # \"],\"key\":{\"X\":\"minecraft:iron_ingot\",\"#\":\"minecraft:stick\"},\"result\":{\"id\":\"minecraft:iron_pickaxe\"}}");
        write(a, G + "recipe/broken.json", "{ this is not json");
        write(a, G + "recipe/special.json", "{\"type\":\"minecraft:crafting_special_bannerduplicate\"}");
        write(a, G + "tags/item/planks.json", "{\"values\":[\"minecraft:oak_planks\",\"minecraft:birch_planks\"]}");
        write(a, G + "tags/item/oak_logs.json", "{\"values\":[\"minecraft:oak_log\",\"minecraft:oak_wood\"]}");
        write(a, G + "tags/item/pickaxes.json", "{\"values\":[\"minecraft:wooden_pickaxe\",\"minecraft:iron_pickaxe\"]}");
        write(a, G + "tags/block/mineable/pickaxe.json", "{\"values\":[\"minecraft:stone\",\"minecraft:iron_ore\",\"minecraft:diamond_ore\"]}");
        write(a, G + "tags/block/needs_iron_tool.json", "{\"values\":[\"minecraft:diamond_ore\"]}");
        write(a, G + "tags/block/needs_stone_tool.json", "{\"values\":[\"minecraft:iron_ore\"]}");
        write(a, G + "loot_table/blocks/stone.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:alternatives\",\"children\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:stone\",\"conditions\":[{\"condition\":\"c\"}]},{\"type\":\"minecraft:item\",\"name\":\"minecraft:cobblestone\"}]}]}]}");
        write(a, G + "loot_table/blocks/diamond_ore.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:diamond\"}]}]}");
        write(a, G + "loot_table/entities/skeleton.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:bone\"},{\"type\":\"minecraft:item\",\"name\":\"minecraft:arrow\"}]}]}");
        write(a, G + "loot_table/chests/simple_dungeon.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:bone\"}]}]}");
        write(a, G + "loot_table/gameplay/fishing/fish.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:cod\"}]}]}");
        write(a, G + "loot_table/gameplay/fishing.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:loot_table\",\"value\":\"x\"}]}]}");
        write(a, G + "loot_table/gameplay/piglin_bartering.json", "{\"pools\":[{\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:gravel\"}]}]}");
        // second root: a mod that adds a recipe, duplicates a vanilla id and adds a tag
        write(b, "data/minecraft/recipe/stick.json", "{\"type\":\"minecraft:crafting_shaped\",\"pattern\":[\"#\"],\"key\":{\"#\":\"minecraft:dirt\"},\"result\":{\"id\":\"minecraft:stick\"}}");
        write(b, "data/cool/recipe/gizmo.json", "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:stick\",\"minecraft:stick\"],\"result\":{\"id\":\"cool:gizmo\",\"count\":2}}");
        write(b, "data/minecraft/tags/item/planks.json", "{\"values\":[\"cool:plank\"]}");
        // oversized file must be skipped
        StringBuilder big = new StringBuilder("{\"values\":[");
        for (int i = 0; i < 70000; i++) big.append("\"minecraft:x").append(i).append("\",");
        big.append("\"minecraft:y\"]}");
        write(b, "data/cool/tags/item/huge.json", big.toString());

        ItemData d = DataScanner.scan(List.of(a, b, a));   // duplicate root must be ignored
        eq(d.rootCount, 2, "duplicate root ignored");
        check(d.badFiles >= 2, "bad + oversized files counted (" + d.badFiles + ")");
        check(d.hasRecipeData(), "recipe data present");
        eq(d.recipesFor("minecraft:stick").size(), 1, "duplicate recipe id: first root wins");
        eq(d.recipesFor("minecraft:stick").get(0).slots[0].tagLabel(), "minecraft:planks", "first root's stick recipe");
        check(java.util.Arrays.asList(d.recipesFor("minecraft:stick").get(0).slots[0].candidates()).contains("cool:plank"), "tag merged across roots");
        eq(d.recipesFor("cool:gizmo").size(), 1, "mod recipe read");
        eq(d.recipesFor("minecraft:iron_ingot").get(0).kind, Recipe.Kind.CRAFTING_SHAPED, "recipes sorted: crafting before cooking");
        check(d.usedIn("minecraft:stick").stream().anyMatch(r -> r.output.equals("minecraft:wooden_pickaxe")), "usedIn direct item");
        check(d.usedIn("minecraft:oak_log").stream().anyMatch(r -> r.output.equals("minecraft:oak_planks")), "usedIn through tag");
        check(d.usedIn("minecraft:oak_planks").stream().anyMatch(r -> r.output.equals("minecraft:stick")), "usedIn through planks tag");
        eq(d.usedIn("minecraft:nothing").size(), 0, "usedIn empty");

        List<Obtain> st = d.obtain("minecraft:cobblestone");
        eq(st.size(), 1, "cobblestone obtain");
        eq(st.get(0).type, Obtain.Type.MINING, "mining type");
        eq(st.get(0).source, "minecraft:stone", "mining source");
        eq(st.get(0).tool, "PICKAXE", "stone tool, no tier tag");
        eq(d.obtain("minecraft:diamond").get(0).tool, "PICKAXE (IRON+)", "diamond ore needs iron");
        List<Obtain> bone = d.obtain("minecraft:bone");
        eq(bone.get(0).type, Obtain.Type.MOB, "mob before chest");
        eq(bone.get(0).source, "minecraft:skeleton", "mob source");
        eq(bone.get(1).type, Obtain.Type.CHEST, "chest second");
        eq(bone.get(1).source, "simple_dungeon", "chest label drops namespace");
        eq(d.obtain("minecraft:cod").get(0).type, Obtain.Type.FISHING, "fishing");
        eq(d.obtain("minecraft:cod").get(0).source, "fish", "fishing sub table");
        eq(d.obtain("minecraft:gravel").get(0).type, Obtain.Type.OTHER, "other gameplay loot");
        eq(d.obtain("minecraft:gravel").get(0).source, "gameplay/piglin_bartering", "other label");
        eq(d.obtain("minecraft:unobtainable").size(), 0, "no invented sources");

        // ---------------- catalog + search
        ItemCatalog.Builder cb = new ItemCatalog.Builder();
        String[][] items = {
                {"minecraft:oak_planks", "Oak Planks"}, {"minecraft:stick", "Stick"}, {"minecraft:stone", "Stone"},
                {"minecraft:stone_pickaxe", "Stone Pickaxe"}, {"minecraft:diamond", "Diamond"}, {"minecraft:iron_ingot", "Iron Ingot"},
                {"minecraft:cobblestone", "Cobblestone"}, {"cool:gizmo", "Gizmo"}, {"cool:stone_widget", "Stone Widget"}, {"minecraft:bread", "Bread"},
                {"minecraft:iron_pickaxe", "Iron Pickaxe"}, {"minecraft:wooden_pickaxe", "Wooden Pickaxe"},
        };
        for (String[] it : items) {
            boolean block = it[0].endsWith("planks") || it[0].endsWith("stone") || it[0].endsWith("cobblestone");
            cb.add(it[0], it[1], Cat.classify(it[0], block, it[0].endsWith("bread"), d.itemTags), 64, 0);
        }
        cb.add("minecraft:stick", "Stick", 0, 64, 0);   // duplicate id ignored
        ItemCatalog cat = cb.build();
        eq(cat.size, items.length, "catalog dedupes ids");
        int[] out = new int[100];
        ItemCatalog.Args args = new ItemCatalog.Args();

        int n = cat.filter(ItemQuery.parse(""), args, out);
        eq(n, items.length, "empty query lists all");
        eq(cat.names[out[0]], "Bread", "A-Z first");
        args.sort = ItemCatalog.SORT_ZA;
        n = cat.filter(ItemQuery.EMPTY, args, out);
        eq(cat.names[out[0]], "Wooden Pickaxe", "Z-A first");
        args.sort = ItemCatalog.SORT_MOD;
        n = cat.filter(ItemQuery.EMPTY, args, out);
        eq(cat.namespaces[out[n - 1]], "cool", "mod sort puts minecraft first, cool last");
        eq(cat.namespaces[out[0]], "minecraft", "minecraft first");
        args.sort = ItemCatalog.SORT_AZ;

        n = cat.filter(ItemQuery.parse("stone"), args, out);
        eq(cat.names[out[0]], "Stone", "prefix match first");
        eq(cat.names[out[1]], "Stone Pickaxe", "prefix matches A-Z");
        eq(cat.names[out[2]], "Stone Widget", "prefix matches A-Z (2)");
        eq(cat.names[out[3]], "Cobblestone", "contains-only match after prefixes");
        eq(n, 4, "stone result count");
        eq(cat.filter(ItemQuery.parse("pick stone"), args, out), 1, "multiple terms AND");
        eq(cat.filter(ItemQuery.parse("minecraft:iron"), args, out), 2, "match on registry id (ingot, pickaxe)");
        eq(cat.filter(ItemQuery.parse("@cool"), args, out), 2, "@mod filter");
        eq(cat.filter(ItemQuery.parse("@cool stone"), args, out), 1, "@mod + text");
        eq(cat.filter(ItemQuery.parse("STONE"), args, out), 4, "case-insensitive");
        eq(cat.filter(ItemQuery.parse("zzz"), args, out), 0, "no matches");

        eq(cat.filter(ItemQuery.parse("#food"), args, out), 1, "category query");
        eq(cat.filter(ItemQuery.parse("#blocks"), args, out) > 0, true, "blocks category");
        ItemQuery tq = ItemQuery.parse("#minecraft:pickaxes");
        eq(tq.tag, "minecraft:pickaxes", "tag query parsed");
        args.tagSet = new HashSet<>(List.of(d.itemTags.items("minecraft:pickaxes")));
        eq(cat.filter(tq, args, out), 2, "tag query filters through tag members");
        args.tagSet = null;
        eq(cat.filter(ItemQuery.parse("#tools"), args, out), 3, "tools chip includes tag-based and _pickaxe names");

        eq(cat.filter(ItemQuery.parse("$dirt"), args, out), 0, "tooltip search with no tooltip index yields nothing");
        String[] tips = new String[cat.size];
        for (int i = 0; i < cat.size; i++) tips[i] = cat.ids[i].equals("minecraft:diamond") ? "mining level: diamond tier" : "";
        cat.setTooltips(tips);
        eq(cat.tooltipsReady(), true, "tooltip index ready");
        eq(cat.filter(ItemQuery.parse("$tier"), args, out), 1, "tooltip search");
        eq(cat.names[out[0]], "Diamond", "tooltip result");

        args.chipMask = Cat.TOOLS;
        eq(cat.filter(ItemQuery.EMPTY, args, out), 3, "chip mask");
        args.chipMask = 0;
        args.only = new HashSet<>(List.of("minecraft:stick", "minecraft:bread"));
        eq(cat.filter(ItemQuery.EMPTY, args, out), 2, "favorites / recents membership");
        args.only = null;

        args.sort = ItemCatalog.SORT_RECENT;
        args.rank = new int[cat.size];
        java.util.Arrays.fill(args.rank, ItemCatalog.NO_RANK);
        args.rank[cat.indexOf("minecraft:stick")] = 0;
        args.rank[cat.indexOf("minecraft:bread")] = 1;
        n = cat.filter(ItemQuery.EMPTY, args, out);
        eq(cat.names[out[0]], "Stick", "recent: most recent first");
        eq(cat.names[out[1]], "Bread", "recent: second");
        eq(cat.names[out[2]], "Cobblestone", "recent: rest A-Z");
        args.sort = ItemCatalog.SORT_AZ; args.rank = null;

        int[] small = new int[3];
        n = cat.filter(ItemQuery.EMPTY, args, small);
        eq(n, 3, "result cap");
        check(args.truncated, "truncated flag set");
        cat.filter(ItemQuery.parse("stone"), args, new int[10]);
        check(!args.truncated, "truncated flag cleared");

        check(ItemQuery.parse("@").isEmpty() && ItemQuery.parse("#").isEmpty() && ItemQuery.parse("$").isEmpty(), "lone prefixes are empty");
        check(!ItemQuery.parse("@x $y #tools z").isEmpty(), "combined query");

        // ---------------- categories
        TagIndex tags = d.itemTags;
        check((Cat.classify("minecraft:iron_sword", false, false, tags) & Cat.COMBAT) != 0, "sword is combat");
        check((Cat.classify("minecraft:oak_log", true, false, tags) & Cat.BLOCKS) != 0, "block item");
        check((Cat.classify("minecraft:potion", false, false, tags) & Cat.BREWING) != 0, "potion brewing");
        check((Cat.classify("minecraft:repeater", false, false, tags) & Cat.REDSTONE) != 0, "repeater redstone");
        check((Cat.classify("minecraft:iron_ingot", false, false, tags) & Cat.MATERIALS) != 0, "ingot material");
        check((Cat.classify("minecraft:iron_block", true, false, tags) & Cat.MATERIALS) == 0, "block is not a material");
        eq(Cat.classify("mod:weird_thing", false, false, tags), 0, "unknown modded item has no category (still in ALL)");

        // ---------------- recipe tree
        RecipeTree tree = new RecipeTree(d, null);
        RecipeTree.Result r = tree.compute("minecraft:stick", 8, null);
        eq(r.raw.size(), 1, "stick raw count");
        check(r.raw.containsKey("minecraft:oak_log") || r.raw.containsKey("minecraft:birch_log") || r.raw.containsKey("cool:plank"), "stick comes down to logs/planks: " + r.raw);
        // 8 sticks = 2 crafts = 4 planks = 1 craft of planks = 1 log
        eq(r.craftSteps, 2 + 1, "stick craft steps");

        r = tree.compute("minecraft:iron_ingot", 9, null);
        eq(r.raw.size(), 1, "iron ingot raw only raw_iron (no nugget or block loop): " + r.raw);
        eq(r.raw.get("minecraft:raw_iron"), 9, "9 ingots need 9 raw iron");

        r = tree.compute("minecraft:iron_pickaxe", 1, null);
        eq(r.raw.get("minecraft:raw_iron"), 3, "iron pickaxe: 3 raw iron");
        check(r.raw.size() == 2, "iron pickaxe raw materials: " + r.raw);

        Map<String, Integer> inv = new HashMap<>();
        inv.put("minecraft:iron_ingot", 2);
        inv.put("minecraft:stick", 2);
        r = tree.compute("minecraft:iron_pickaxe", 1, inv);
        eq(r.raw.get("minecraft:raw_iron"), 1, "subtract inventory: only 1 raw iron left");
        check(!r.raw.containsKey("minecraft:oak_log") && r.raw.size() == 1, "sticks covered by inventory: " + r.raw);
        eq(r.fromInventory.get("minecraft:iron_ingot"), 2, "inventory use reported");
        eq(inv.get("minecraft:iron_ingot"), 2, "caller inventory not modified");

        r = tree.compute("minecraft:diamond", 5, null);
        check(r.noRecipe && r.raw.get("minecraft:diamond") == 5, "item without recipe is raw");
        r = tree.compute("minecraft:raw_iron", 4, null);
        check(r.noRecipe && r.raw.get("minecraft:raw_iron") == 4, "decompression recipe ignored: raw_iron stays raw");

        Recipe ch = tree.cheapest("minecraft:iron_ingot");
        check(ch != null && ch.kind.cooking(), "cheapest iron ingot path is cooking, not nuggets: " + (ch == null ? null : ch.id));
        check(tree.cheapest("minecraft:diamond") == null, "cheapest of item with no recipe");
        // tag candidate filtering by registry
        RecipeTree filtered = new RecipeTree(d, id -> id.equals("minecraft:birch_planks") || id.equals("minecraft:birch_log") || id.equals("minecraft:stick") || id.equals("minecraft:wooden_pickaxe"));
        r = filtered.compute("minecraft:wooden_pickaxe", 1, null);
        check(r.raw.containsKey("minecraft:birch_log") && r.raw.size() == 1, "registry filter keeps only existing candidates: " + r.raw);

        // huge quantity must not overflow or take forever
        long t0 = System.nanoTime();
        r = new RecipeTree(d, null).compute("minecraft:iron_pickaxe", 99999, null);
        check((System.nanoTime() - t0) / 1_000_000 < 500, "big quantity computes fast");
        check(r.raw.get("minecraft:raw_iron") == 299997, "big quantity exact: " + r.raw.get("minecraft:raw_iron"));

        // ---------------- recipe text
        Recipe pick = d.recipesFor("minecraft:wooden_pickaxe").get(0);
        String txt = RecipeText.format(pick, s -> s.substring(s.indexOf(':') + 1));
        check(txt.startsWith("SHAPED CRAFTING: 1x wooden_pickaxe") && txt.contains("any minecraft:planks | any minecraft:planks | any minecraft:planks")
                && txt.contains("- | stick | -") && txt.endsWith("recipe id: minecraft:wooden_pickaxe"), "recipe text: " + txt.replace('\n', '/'));
        String ctxt = RecipeText.format(d.recipesFor("minecraft:iron_ingot").stream().filter(x -> x.kind == Recipe.Kind.SMELTING).findFirst().get(), s -> s);
        check(ctxt.contains("cook time: 10.0s") && ctxt.contains("xp: 0.70"), "cooking text: " + ctxt.replace('\n', '/'));
    }
}
