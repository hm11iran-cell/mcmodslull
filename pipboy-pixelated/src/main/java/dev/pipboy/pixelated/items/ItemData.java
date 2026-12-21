package dev.pipboy.pixelated.items;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Immutable snapshot of everything read from game and mod data files: recipes, tags and loot sources. */
public final class ItemData {
    public static final ItemData EMPTY = new ItemData(new TagIndex(), new TagIndex(), Map.of(), Map.of(), Map.of(), 0, 0, 0, 0, 0);

    public final TagIndex itemTags, blockTags;
    public final int recipeCount, lootTableCount, tagCount, rootCount, badFiles;
    private final Map<String, List<Recipe>> byOutput, usedIn;
    private final Map<String, List<Obtain>> obtain;

    ItemData(TagIndex itemTags, TagIndex blockTags, Map<String, List<Recipe>> byOutput, Map<String, List<Recipe>> usedIn,
             Map<String, List<Obtain>> obtain, int recipeCount, int lootTableCount, int tagCount, int rootCount, int badFiles) {
        this.itemTags = itemTags; this.blockTags = blockTags;
        this.byOutput = byOutput; this.usedIn = usedIn; this.obtain = obtain;
        this.recipeCount = recipeCount; this.lootTableCount = lootTableCount; this.tagCount = tagCount;
        this.rootCount = rootCount; this.badFiles = badFiles;
    }

    public List<Recipe> recipesFor(String item) { return byOutput.getOrDefault(item, Collections.emptyList()); }
    public List<Recipe> usedIn(String item) { return usedIn.getOrDefault(item, Collections.emptyList()); }
    public List<Obtain> obtain(String item) { return obtain.getOrDefault(item, Collections.emptyList()); }
    public boolean hasRecipeData() { return recipeCount > 0; }

    /** Read-only copy helper for tests. */
    public Map<String, List<Recipe>> outputsView() { return Collections.unmodifiableMap(new HashMap<>(byOutput)); }
}
