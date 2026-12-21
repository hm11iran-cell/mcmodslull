package dev.pipboy.pixelated.items;

/** A parsed, display-ready recipe. Immutable after {@link ItemData} binds its ingredients. */
public final class Recipe {
    public enum Kind {
        CRAFTING_SHAPED("SHAPED CRAFTING"), CRAFTING_SHAPELESS("SHAPELESS CRAFTING"), TRANSMUTE("TRANSMUTE CRAFTING"),
        SMITHING("SMITHING"), SMELTING("SMELTING"), BLASTING("BLASTING"), SMOKING("SMOKING"), CAMPFIRE("CAMPFIRE COOKING"),
        STONECUTTING("STONECUTTING");

        public final String label;
        Kind(String label) { this.label = label; }
        public boolean crafting() { return this == CRAFTING_SHAPED || this == CRAFTING_SHAPELESS || this == TRANSMUTE; }
        public boolean cooking() { return this == SMELTING || this == BLASTING || this == SMOKING || this == CAMPFIRE; }
    }

    public final String id;
    public final Kind kind;
    public final String output;
    public final int count;
    /** Grid size for crafting recipes; 1 x slots.length for everything else. */
    public final int width, height;
    /** Grid cells (null = empty). Non-crafting kinds store their inputs in order: cooking/stonecutting [input], smithing [template, base, addition], transmute [input, material]. */
    public final Ing[] slots;
    public final float xp;
    public final int cookTicks;

    Recipe(String id, Kind kind, String output, int count, int width, int height, Ing[] slots, float xp, int cookTicks) {
        this.id = id; this.kind = kind; this.output = output; this.count = Math.max(1, count);
        this.width = width; this.height = height; this.slots = slots; this.xp = xp; this.cookTicks = cookTicks;
    }

    /** True when any slot can be satisfied by the given item. */
    public boolean uses(String item) {
        for (Ing g : slots) {
            if (g == null) continue;
            for (String c : g.candidates()) if (c.equals(item)) return true;
        }
        return false;
    }

    public int filledSlots() {
        int n = 0;
        for (Ing g : slots) if (g != null) n++;
        return n;
    }
}
