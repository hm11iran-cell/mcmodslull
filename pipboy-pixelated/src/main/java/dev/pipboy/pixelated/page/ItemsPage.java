package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.ScrollList;
import dev.pipboy.pixelated.widget.TextField;
import dev.pipboy.pixelated.widget.Widget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Async item registry browser with a debounced virtualized list, favorites and registry ID details. */
public final class ItemsPage extends Page {
    private static final ExecutorService INDEXER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pipboy-item-index"); t.setDaemon(true); return t;
    });
    private static final AtomicBoolean INDEXING = new AtomicBoolean();
    private static volatile Entry[] SNAPSHOT = new Entry[0];
    private static volatile boolean READY;
    private final TextField search = new TextField(x + 10, y + 9, 280, "Search items... (@modid, #category)");
    private final ItemSource source = new ItemSource();
    private final ScrollList list = new ScrollList(x + 10, y + 29, 194, 226, source);
    private String selectedId = "";
    private String selectedName = "";
    private boolean searchFocused;
    private boolean indexedSnapshotApplied;

    private static final class Entry {
        final String id, path, namespace;
        Entry(String id) {
            this.id = id;
            int p = id.indexOf(':');
            namespace = p < 0 ? "minecraft" : id.substring(0, p);
            path = p < 0 ? id : id.substring(p + 1);
        }
        String label() { return path.toUpperCase(Locale.ROOT).replace('_', ' '); }
    }

    public ItemsPage() {
        list.showStars = true;
        list.onActivate = i -> {
            Entry e = source.getEntry(i);
            if (e != null) { selectedId = e.id; selectedName = e.label(); }
        };
    }

    @Override public void onShow() { startIndex(); }

    private static void startIndex() {
        if (READY || !INDEXING.compareAndSet(false, true)) return;
        INDEXER.execute(() -> {
            try {
                List<Entry> values = new ArrayList<>();
                BuiltInRegistries.ITEM.forEach(item -> {
                    String id = BuiltInRegistries.ITEM.getKey(item).toString();
                    values.add(new Entry(id));
                });
                SNAPSHOT = values.toArray(new Entry[0]);
                READY = true;
            } catch (Throwable t) {
                System.err.println("[pipboy_pixelated] item index failed: " + t);
            } finally { INDEXING.set(false); }
        });
    }

    private void remember(String id) {
        PipConfig cfg = PipConfig.get();
        cfg.favoriteItems.remove(id);
        if (cfg.favoriteItems.size() >= 50) cfg.favoriteItems.remove(0);
        cfg.favoriteItems.add(id);
        PipConfig.markDirty();
    }

    private final class ItemSource implements ScrollList.Source {
        private final int[] filtered = new int[16000];
        private int count;
        private String query = "";
        private String category = "ALL";

        Entry getEntry(int i) {
            Entry[] entries = SNAPSHOT;
            return i >= 0 && i < count && filtered[i] >= 0 && filtered[i] < entries.length ? entries[filtered[i]] : null;
        }
        void filter(String q) { query = q.toLowerCase(Locale.ROOT).trim(); rebuild(); }
        void rebuild() {
            count = 0;
            Entry[] all = SNAPSHOT;
            String q = query, prefix = "";
            if (q.startsWith("@") || q.startsWith("#") || q.startsWith("$")) { prefix = q.substring(0, 1); q = q.substring(1); }
            for (int i = 0; i < all.length && count < filtered.length; i++) {
                Entry e = all[i];
                boolean match;
                if (prefix.equals("@")) match = e.namespace.contains(q);
                else if (prefix.equals("$")) match = e.path.contains(q) || e.namespace.contains(q);
                else if (prefix.equals("#")) match = categoryMatches(e, q);
                else match = q.isEmpty() || e.id.contains(q) || e.label().toLowerCase(Locale.ROOT).contains(q);
                if (match) filtered[count++] = i;
            }
        }
        private boolean categoryMatches(Entry e, String c) {
            String p = e.path;
            return switch (c) {
                case "blocks", "block" -> p.contains("_block") || p.endsWith("_ore") || p.endsWith("_planks") || p.endsWith("_stairs") || p.endsWith("_slab") || p.endsWith("_door");
                case "tools", "tool" -> p.contains("pickaxe") || p.contains("axe") || p.contains("shovel") || p.contains("hoe") || p.contains("shears");
                case "combat", "weapon" -> p.contains("sword") || p.contains("bow") || p.contains("crossbow") || p.contains("trident") || p.contains("mace");
                case "food" -> p.contains("apple") || p.contains("bread") || p.contains("stew") || p.contains("beef") || p.contains("pork") || p.contains("fish") || p.contains("carrot") || p.contains("potato");
                case "redstone" -> p.contains("redstone") || p.contains("repeater") || p.contains("comparator") || p.contains("piston") || p.contains("observer") || p.contains("hopper");
                case "brewing" -> p.contains("potion") || p.contains("brewing") || p.contains("blaze") || p.contains("nether_wart");
                case "decor" -> p.contains("banner") || p.contains("painting") || p.contains("flower") || p.contains("pot") || p.contains("candle");
                case "materials" -> p.contains("ingot") || p.contains("nugget") || p.contains("gem") || p.contains("dust") || p.contains("leather") || p.contains("string");
                default -> e.id.contains(c);
            };
        }
        @Override public int size() { return count; }
        @Override public String get(int index) {
            Entry e = getEntry(index);
            if (e == null) return "UNKNOWN";
            String s = e.label();
            return s.length() > 26 ? s.substring(0, 23) + "..." : s;
        }
        @Override public boolean favorite(int index) {
            Entry e = getEntry(index);
            return e != null && PipConfig.get().favoriteItems.contains(e.id);
        }
        @Override public void toggleFavorite(int index) {
            Entry e = getEntry(index);
            if (e == null) return;
            List<String> fav = PipConfig.get().favoriteItems;
            if (fav.contains(e.id)) fav.remove(e.id);
            else if (fav.size() < 50) fav.add(e.id);
            PipConfig.markDirty();
        }
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 2, w - 8, h - 6, true);
        search.render(c, mx, my);
        if (search.pollDebounced()) { source.filter(search.text.toString()); list.offset = 0; list.selected = -1; }
        if (READY && !indexedSnapshotApplied) { indexedSnapshotApplied = true; source.filter(search.text.toString()); list.offset = 0; list.selected = -1; }
        if (!READY) c.text(INDEXING.get() ? "INDEXING ITEM REGISTRY..." : "WAITING FOR ITEM REGISTRY", x + 12, y + 44, Theme.C2);
        list.render(c, mx, my);
        c.text("ITEMS " + source.size() + (READY ? " INDEXED" : " INDEXING"), x + 12, y + 263, Theme.C2);
        PixelFrame.panel(c, x + 212, y + 29, 234, 226, true);
        c.icon2x(Icon.ITEMS, x + 226, y + 44, Theme.HI);
        c.text("[ ITEM RECORD ]", x + 260, y + 46, Theme.HI);
        if (!selectedId.isEmpty()) {
            c.text(selectedName, x + 226, y + 80, Theme.C3);
            c.text("REGISTRY ID", x + 226, y + 103, Theme.C2);
            String id = selectedId;
            int yy = y + 116;
            while (id.length() > 31) { c.text(id.substring(0, 31), x + 226, yy, Theme.C1); id = id.substring(31); yy += 10; }
            c.text(id, x + 226, yy, Theme.C1);
            int separator = selectedId.indexOf(':');
            c.text("MOD: " + (separator < 0 ? "UNKNOWN" : selectedId.substring(0, separator)), x + 226, yy + 22, Theme.C2);
            c.text("RECIPE DATA: NOT INDEXED", x + 226, yy + 44, Theme.C1);
        } else {
            c.text(READY ? "Select an item from" : "The registry snapshot", x + 226, y + 100, Theme.C2);
            c.text(READY ? "the live registry list." : "is being prepared off", x + 226, y + 113, Theme.C2);
            c.text(READY ? "Favorites use the star." : "the render thread.", x + 226, y + 126, Theme.C2);
        }
        c.text("SEARCH PREFIXES: @MOD / #CATEGORY / $TOOLTIP", x + 12, y + h - 18, Theme.C1);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (search.mouseClicked(mx, my, b)) { searchFocused = true; search.setFocused(true); return true; }
        searchFocused = false; search.setFocused(false);
        return list.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseReleased(int mx, int my, int b) { return list.mouseReleased(mx, my, b); }
    @Override public boolean mouseDragged(int mx, int my, int b) { return list.mouseDragged(mx, my, b); }
    @Override public boolean mouseScrolled(int mx, int my, double amount) { return list.mouseScrolled(mx, my, amount); }
    @Override public boolean capturesKeys() { return searchFocused; }
    @Override public boolean keyPressed(int key) { if (searchFocused) return search.keyPressed(key); return list.keyPressed(key); }
    @Override public boolean charTyped(int cp) { return searchFocused && search.charTyped(cp); }
    @Override public List<Widget> hoverables() { return List.of(search, list); }
}