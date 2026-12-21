package dev.pipboy.pixelated.mc;

import dev.pipboy.pixelated.items.Cat;
import dev.pipboy.pixelated.items.DataScanner;
import dev.pipboy.pixelated.items.ItemCatalog;
import dev.pipboy.pixelated.items.ItemData;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Asynchronous ITEMS index. Started when the player joins a world (and on demand), built on one background thread,
 * published as an immutable {@link Snapshot} and released on disconnect. The render thread only ever reads the snapshot.
 */
public final class ItemIndex {
    private ItemIndex() {}

    public static final int IDLE = 0, INDEXING = 1, READY = 2, FAILED = 3;

    /** Everything the ITEMS tab needs, built once per world join. */
    public static final class Snapshot {
        public final ItemCatalog catalog;
        public final ItemData data;
        public final ItemStack[] stacks;
        public final Map<String, String> modNames;
        public final long buildMillis;
        public volatile String tooltipState = "BUILDING";   // BUILDING, READY, UNAVAILABLE

        Snapshot(ItemCatalog catalog, ItemData data, ItemStack[] stacks, Map<String, String> modNames, long ms) {
            this.catalog = catalog; this.data = data; this.stacks = stacks; this.modNames = modNames; this.buildMillis = ms;
        }

        public String modName(String namespace) {
            String n = modNames.get(namespace);
            return n != null ? n : namespace;
        }
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pipboy-item-index");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicInteger GENERATION = new AtomicInteger();
    private static volatile Snapshot snapshot;
    private static volatile int state = IDLE;
    private static volatile String error = "";

    public static int state() { return state; }
    public static Snapshot snapshot() { return snapshot; }
    public static String error() { return error; }

    /** Starts indexing unless it is already running or finished. Cheap to call repeatedly. */
    public static synchronized void start() {
        if (state == INDEXING || state == READY) return;
        state = INDEXING;
        error = "";
        final int gen = GENERATION.incrementAndGet();
        EXEC.execute(() -> build(gen));
    }

    /** Drops the snapshot (leaving the world) so its memory is freed and the next join reindexes. */
    public static synchronized void release() {
        GENERATION.incrementAndGet();
        snapshot = null;
        state = IDLE;
    }

    private static void build(int gen) {
        long t0 = System.nanoTime();
        try {
            // 1. registry (static after startup, safe off-thread)
            List<Item> items = new ArrayList<>();
            BuiltInRegistries.ITEM.forEach(items::add);

            // 2. data files of the game jar and every mod; the game itself first so vanilla wins duplicates
            List<Path> roots = new ArrayList<>();
            Map<String, String> modNames = new HashMap<>();
            List<ModContainer> mods = new ArrayList<>(FabricLoader.getInstance().getAllMods());
            mods.sort((a, b) -> {
                boolean am = a.getMetadata().getId().equals("minecraft"), bm = b.getMetadata().getId().equals("minecraft");
                return am != bm ? (am ? -1 : 1) : a.getMetadata().getId().compareTo(b.getMetadata().getId());
            });
            for (ModContainer mc : mods) {
                modNames.put(mc.getMetadata().getId(), mc.getMetadata().getName());
                try { roots.addAll(mc.getRootPaths()); } catch (RuntimeException ignored) {}
            }
            modNames.put("minecraft", "Minecraft");
            ItemData data = DataScanner.scan(roots);

            // 3. catalog
            ItemCatalog.Builder cb = new ItemCatalog.Builder();
            List<ItemStack> stacks = new ArrayList<>();
            for (Item item : items) {
                if (gen != GENERATION.get()) return;
                String id = BuiltInRegistries.ITEM.getKey(item).toString();
                if (id.equals("minecraft:air")) continue;
                ItemStack st = new ItemStack(item);
                String name;
                try { name = st.getHoverName().getString(); } catch (RuntimeException e) { name = id; }
                boolean food = McBridge.foodNutrition(st) >= 0;
                int cats = Cat.classify(id, item instanceof BlockItem, food, data.itemTags);
                cb.add(id, name, cats, st.getMaxStackSize(), st.isDamageableItem() ? st.getMaxDamage() : 0);
                stacks.add(st);
            }
            ItemCatalog catalog = cb.build();
            // stacks must line up with catalog indices (the catalog keeps first occurrence of an id)
            ItemStack[] arr = new ItemStack[catalog.size];
            for (ItemStack st : stacks) {
                int i = catalog.indexOf(BuiltInRegistries.ITEM.getKey(st.getItem()).toString());
                if (i >= 0 && arr[i] == null) arr[i] = st;
            }
            Snapshot s = new Snapshot(catalog, data, arr, modNames, (System.nanoTime() - t0) / 1_000_000L);
            synchronized (ItemIndex.class) {
                if (gen != GENERATION.get()) return;
                snapshot = s;
                state = READY;
            }
            buildTooltips(gen, s);
        } catch (Throwable t) {
            error = String.valueOf(t);
            System.err.println("[pipboy_pixelated] item index failed: " + t);
            synchronized (ItemIndex.class) { if (gen == GENERATION.get()) state = FAILED; }
        }
    }

    /** Second phase, so the list is usable immediately: lowercase tooltip text for $tooltip searches. Best effort. */
    private static void buildTooltips(int gen, Snapshot s) {
        ItemCatalog cat = s.catalog;
        String[] lower = new String[cat.size];
        int misses = 0, done = 0;
        for (int i = 0; i < cat.size; i++) {
            if (gen != GENERATION.get()) return;
            List<String> lines = s.stacks[i] == null ? null : McBridge.tooltip(s.stacks[i]);
            if (lines == null) {
                if (done == 0 && ++misses >= 5) { s.tooltipState = "UNAVAILABLE"; return; }
                lower[i] = "";
                continue;
            }
            done++;
            StringBuilder sb = new StringBuilder();
            for (int k = 1; k < lines.size(); k++) sb.append(lines.get(k)).append(' ');   // line 0 is the name, already searchable
            lower[i] = sb.toString().toLowerCase(Locale.ROOT);
        }
        if (gen != GENERATION.get()) return;
        cat.setTooltips(lower);
        s.tooltipState = "READY";
    }

    /** Item counts in the player's inventory by registry id (main thread, called at most once a second). */
    public static Map<String, Integer> inventoryCounts() {
        Map<String, Integer> out = new HashMap<>();
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return out;
            Inventory inv = mc.player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (st.isEmpty()) continue;
                out.merge(BuiltInRegistries.ITEM.getKey(st.getItem()).toString(), st.getCount(), Integer::sum);
            }
        } catch (RuntimeException ignored) {}
        return out;
    }
}
