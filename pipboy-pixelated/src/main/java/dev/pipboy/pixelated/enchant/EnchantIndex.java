package dev.pipboy.pixelated.enchant;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Live view of the enchantment registry (so modded enchantments appear too). Everything that touches the game is in
 * try/catch and falls back to "UNKNOWN"; nothing here is a hardcoded enchantment list.
 */
public final class EnchantIndex {
    public static final class Entry {
        public Holder<Enchantment> holder;
        public String id = "?", name = "UNKNOWN", mod = "?";
        public int maxLevel = 1, anvilCost = 1, weight = 0;
        public boolean curse, treasure, tradeable, table, loot;
        /** Filled lazily by {@link #details}. */
        public List<String> supported, incompatible;
        public List<String> supportedIds, incompatibleIds;
        public int[] minPower = new int[0], maxPower = new int[0];
    }

    private static List<Entry> cache = List.of();
    private static int cacheKey = -1;

    private EnchantIndex() {}

    private static TagKey<Enchantment> tag(String path) { return TagKey.create(Registries.ENCHANTMENT, Identifier.parse("minecraft:" + path)); }

    /** Rebuilds when the world's registry changes (identity hash of the registry). */
    public static List<Entry> all() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return cache;
        try {
            Registry<Enchantment> reg = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            int key = System.identityHashCode(reg);
            if (key == cacheKey) return cache;
            TagKey<Enchantment> curse = tag("curse"), treasure = tag("treasure"), trade = tag("tradeable"), table = tag("in_enchanting_table"), loot = tag("on_random_loot");
            List<Entry> out = new ArrayList<>();
            reg.listElements().forEach(h -> {
                Entry e = new Entry();
                e.holder = h;
                try { e.id = h.unwrapKey().map(k -> k.identifier().toString()).orElse("?"); } catch (Throwable t) { /* keep ? */ }
                int colon = e.id.indexOf(':');
                e.mod = colon > 0 ? e.id.substring(0, colon) : "?";
                try { e.name = h.value().description().getString(); } catch (Throwable t) { e.name = e.id.substring(colon + 1).replace('_', ' ').toUpperCase(Locale.ROOT); }
                try { e.maxLevel = h.value().getMaxLevel(); } catch (Throwable t) { /* 1 */ }
                try { e.anvilCost = h.value().getAnvilCost(); } catch (Throwable t) { /* 1 */ }
                try { e.weight = h.value().getWeight(); } catch (Throwable t) { /* 0 */ }
                try { e.curse = h.is(curse); e.treasure = h.is(treasure); e.tradeable = h.is(trade); e.table = h.is(table); e.loot = h.is(loot); } catch (Throwable t) { /* flags stay false */ }
                out.add(e);
            });
            out.sort(Comparator.comparing((Entry e) -> e.name.toLowerCase(Locale.ROOT)));
            cache = List.copyOf(out);
            cacheKey = key;
        } catch (Throwable t) {
            cache = List.of();
        }
        return cache;
    }

    public static Entry byId(String id) { for (Entry e : all()) if (e.id.equals(id)) return e; return null; }

    /** Fills supported items, incompatible enchantments and the per-level power ranges once per entry. */
    public static void details(Entry e) {
        if (e.supported != null) return;
        List<String> sup = new ArrayList<>(), supIds = new ArrayList<>();
        try {
            for (Item it : BuiltInRegistries.ITEM) {
                if (sup.size() >= 60) break;
                ItemStack st = new ItemStack(it);
                if (e.holder.value().isSupportedItem(st)) { sup.add(st.getHoverName().getString()); supIds.add(BuiltInRegistries.ITEM.getKey(it).toString()); }
            }
        } catch (Throwable t) { sup.clear(); supIds.clear(); }
        e.supported = sup; e.supportedIds = supIds;
        List<String> inc = new ArrayList<>(), incIds = new ArrayList<>();
        try { for (Entry o : all()) if (o != e && !Enchantment.areCompatible(e.holder, o.holder)) { inc.add(o.name); incIds.add(o.id); } } catch (Throwable t) { inc.clear(); incIds.clear(); }
        e.incompatible = inc; e.incompatibleIds = incIds;
        int n = Math.max(1, Math.min(10, e.maxLevel));
        e.minPower = new int[n]; e.maxPower = new int[n];
        try { for (int l = 1; l <= n; l++) { e.minPower[l - 1] = e.holder.value().getMinCost(l); e.maxPower[l - 1] = e.holder.value().getMaxCost(l); } } catch (Throwable t) { e.minPower = new int[0]; e.maxPower = new int[0]; }
    }

    public static boolean compatible(Entry a, Entry b) {
        try { return Enchantment.areCompatible(a.holder, b.holder); } catch (Throwable t) { return true; }
    }

    public record HeldEnchant(Entry entry, String name, int level) {}

    /** Enchantments on a stack (normal or stored in a book). Empty when none or unreadable. */
    public static List<HeldEnchant> read(ItemStack st) {
        List<HeldEnchant> out = new ArrayList<>();
        try {
            ItemEnchantments ie = st.isEnchantedBook() ? st.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY) : st.getEnchantments();
            for (var en : ie.entrySet()) {
                Holder<Enchantment> h = en.getKey();
                Entry found = null;
                for (Entry e : all()) if (e.holder.equals(h)) { found = e; break; }
                out.add(new HeldEnchant(found, found != null ? found.name : h.getRegisteredName(), en.getIntValue()));
            }
        } catch (Throwable t) { out.clear(); }
        return out;
    }

    public static int repairCost(ItemStack st) {
        try { return st.getOrDefault(DataComponents.REPAIR_COST, 0); } catch (Throwable t) { return 0; }
    }

    public static boolean canTake(ItemStack st, Entry e) {
        try { return e.holder.value().isSupportedItem(st); } catch (Throwable t) { return false; }
    }

    /** Source tags in plain words. Unknown when none of the known tags applies (for example modded sources). */
    public static String obtained(Entry e) {
        List<String> s = new ArrayList<>();
        if (e.table) s.add("ENCHANTING TABLE");
        if (e.tradeable) s.add("VILLAGER TRADES");
        if (e.loot) s.add("LOOT CHESTS");
        if (e.treasure) s.add("TREASURE ONLY");
        return s.isEmpty() ? "UNKNOWN" : String.join(", ", s);
    }
}
