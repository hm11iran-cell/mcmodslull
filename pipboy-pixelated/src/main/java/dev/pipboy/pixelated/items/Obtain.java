package dev.pipboy.pixelated.items;

/** One way an item can be obtained, read from a loot table. Never invented. */
public final class Obtain {
    public enum Type {
        MINING("MINING"), MOB("MOB DROPS"), CHEST("CHEST LOOT"), FISHING("FISHING"), OTHER("OTHER LOOT");
        public final String label;
        Type(String label) { this.label = label; }
    }

    public final Type type;
    /** Block id, entity id or loot table path, e.g. "minecraft:stone" or "chests/simple_dungeon". */
    public final String source;
    /** True when the drop depends on conditions (tool enchantment, random chance, only one of several results). */
    public final boolean conditional;
    /** Best tool text for MINING entries, otherwise null. */
    public final String tool;

    Obtain(Type type, String source, boolean conditional, String tool) {
        this.type = type; this.source = source; this.conditional = conditional; this.tool = tool;
    }
}
