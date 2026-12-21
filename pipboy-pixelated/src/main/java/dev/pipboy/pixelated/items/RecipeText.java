package dev.pipboy.pixelated.items;

import java.util.function.Function;

/** Plain-text form of a recipe for "Copy recipe as text". */
public final class RecipeText {
    private RecipeText() {}

    private static String slot(Ing g, Function<String, String> name) {
        if (g == null) return "-";
        if (g.isTag()) return "any " + g.tagLabel();
        String[] it = g.items;
        if (it.length == 1) return name.apply(it[0]);
        StringBuilder sb = new StringBuilder("one of ");
        for (int i = 0; i < it.length && i < 4; i++) { if (i > 0) sb.append(", "); sb.append(name.apply(it[i])); }
        if (it.length > 4) sb.append(", ...");
        return sb.toString();
    }

    public static String format(Recipe r, Function<String, String> name) {
        StringBuilder sb = new StringBuilder();
        sb.append(r.kind.label).append(": ").append(r.count).append("x ").append(name.apply(r.output)).append('\n');
        if (r.kind == Recipe.Kind.CRAFTING_SHAPED) {
            for (int y = 0; y < r.height; y++) {
                for (int x = 0; x < r.width; x++) { if (x > 0) sb.append(" | "); sb.append(slot(r.slots[y * r.width + x], name)); }
                sb.append('\n');
            }
        } else if (r.kind == Recipe.Kind.SMITHING) {
            String[] lab = {"template", "base", "addition"};
            for (int i = 0; i < 3; i++) sb.append(lab[i]).append(": ").append(slot(r.slots[i], name)).append('\n');
        } else {
            sb.append("ingredients: ");
            boolean first = true;
            for (Ing g : r.slots) { if (g == null) continue; if (!first) sb.append(" + "); sb.append(slot(g, name)); first = false; }
            sb.append('\n');
        }
        if (r.kind.cooking()) {
            sb.append(String.format(java.util.Locale.ROOT, "cook time: %.1fs, xp: %.2f%n", r.cookTicks / 20.0, r.xp));
        }
        sb.append("recipe id: ").append(r.id);
        return sb.toString();
    }
}
