package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.enchant.AnvilPlanner;
import dev.pipboy.pixelated.enchant.EnchantIndex;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.ScrollList;
import dev.pipboy.pixelated.widget.TextField;
import dev.pipboy.pixelated.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** ENCHANTS: BROWSE (live registry), HELD (analyzer), PLAN (anvil order), GUIDE (original notes). */
public final class EnchantsPage extends Page {
    private static final String[] SUBS = {"BROWSE", "HELD", "PLAN", "GUIDE"};
    private static final String[] GUIDE = {
        "ENCHANTING TABLE", "BOOKSHELF SETUP", "ANVIL COMBINING", "GRINDSTONE", "ENCHANTED BOOKS", "HELD ITEM ANALYZER"
    };
    private static final String[][] DETAILS = {
        {"Place the enchanting table with clear space around it.", "Insert lapis lazuli and spend experience to select one of the offered enchantments.", "The offered choices depend on the item, available levels and nearby bookshelves."},
        {"Bookshelves can strengthen the enchanting table when placed with the required air gap.", "Decorations or blocks that obstruct the bookshelf arrangement can prevent it from contributing.", "Check the displayed choices rather than assuming a setup is active."},
        {"An anvil can combine compatible enchanted items and enchanted books.", "The order of operations affects the accumulated prior-work cost.", "Some combinations can become too expensive in ordinary survival play."},
        {"A grindstone removes most non-curse enchantments.", "It can combine durability for supported items and return some experience.", "Curses are not removed by a grindstone."},
        {"Enchanted books can be found through several game systems, depending on the world and version.", "Use an anvil to apply a compatible book to an item.", "Modded enchantments may add their own rules and incompatibilities."},
        {"The item in your main hand is shown below.", "This panel reports the item's registry identity and basic stack properties.", "Exact enchantment data depends on the live registry and item data components."}
    };

    private static final class Want { EnchantIndex.Entry e; int level; }

    private int sub, selected, guideSel;
    private final Button[] subBtn = new Button[SUBS.length];
    private final TextField search = new TextField(0, 0, 160, "SEARCH ENCHANTMENTS");
    private final ScrollList list;
    private final Button addPlan, clearPlan, toTodo, useHeld, lvlMinus, lvlPlus;
    private final List<Widget> hover = new ArrayList<>();
    private List<EnchantIndex.Entry> view = new ArrayList<>();
    private final List<Want> plan = new ArrayList<>();
    private boolean useHeldItem = true;
    private int planSel = -1;
    private AnvilPlanner.Plan result;
    private String planNote = "";
    private String lastQuery = "\u0000";
    private int lastCount = -1;

    public EnchantsPage() {
        for (int i = 0; i < SUBS.length; i++) {
            final int idx = i;
            subBtn[i] = new Button(x + 4 + i * 62, y + 2, 60, 14, SUBS[i], () -> { sub = idx; });
            hover.add(subBtn[i]);
        }
        search.x = x + 4; search.y = y + 22;
        list = new ScrollList(x + 4, y + 40, 170, h - 48, new ScrollList.Source() {
            public int size() { return view.size(); }
            public String get(int i) { EnchantIndex.Entry e = view.get(i); return (e.curse ? "! " : e.treasure ? "* " : "") + e.name; }
            public boolean favorite(int i) { return false; }
            public void toggleFavorite(int i) {}
        });
        list.showStars = false;
        list.emptyText = "NO ENCHANTMENTS";
        list.onActivate = i -> selected = i;
        addPlan = new Button(x + 182, y + h - 22, 90, 14, "ADD TO PLAN", this::addSelected);
        addPlan.tooltip = "Add the selected enchantment to the planner at its maximum level";
        clearPlan = new Button(x + 4, y + h - 22, 70, 14, "CLEAR", () -> { plan.clear(); result = null; planSel = -1; planNote = ""; });
        toTodo = new Button(x + 80, y + h - 22, 100, 14, "SEND TO TO-DO", this::sendToTodo);
        toTodo.tooltip = "Add each anvil step to your task list";
        useHeld = new Button(x + 186, y + h - 22, 130, 14, "BASE: HELD ITEM", () -> { useHeldItem = !useHeldItem; recompute(); });
        lvlMinus = new Button(x + 322, y + h - 22, 20, 14, "-", () -> bump(-1));
        lvlPlus = new Button(x + 346, y + h - 22, 20, 14, "+", () -> bump(1));
        hover.addAll(List.of(addPlan, clearPlan, toTodo, useHeld, lvlMinus, lvlPlus, search, list));
    }

    @Override public void onShow() { refilter(true); }

    @Override public void onNav(String arg) {
        sub = 0; search.clear(); refilter(true);
        if (arg == null || arg.isEmpty()) return;
        for (int i = 0; i < view.size(); i++) if (view.get(i).id.equals(arg)) { selected = i; list.selected = i; break; }
    }

    private void refilter(boolean force) {
        String q = search.text.toString().trim().toLowerCase(Locale.ROOT);
        List<EnchantIndex.Entry> all = EnchantIndex.all();
        if (!force && q.equals(lastQuery) && all.size() == lastCount) return;
        lastQuery = q; lastCount = all.size();
        view = new ArrayList<>();
        for (EnchantIndex.Entry e : all) if (q.isEmpty() || e.name.toLowerCase(Locale.ROOT).contains(q) || e.id.contains(q)) view.add(e);
        if (selected >= view.size()) selected = Math.max(0, view.size() - 1);
        list.selected = view.isEmpty() ? -1 : selected;
    }

    private EnchantIndex.Entry current() { return view.isEmpty() || selected < 0 || selected >= view.size() ? null : view.get(selected); }

    private void addSelected() {
        EnchantIndex.Entry e = current();
        if (e == null) return;
        for (Want w : plan) if (w.e == e) { planNote = "ALREADY IN PLAN"; return; }
        for (Want w : plan) if (!EnchantIndex.compatible(w.e, e)) { planNote = "CONFLICTS WITH " + w.e.name; return; }
        if (plan.size() >= AnvilPlanner.MAX_WANTS) { planNote = "PLAN IS FULL (" + AnvilPlanner.MAX_WANTS + ")"; return; }
        Want w = new Want(); w.e = e; w.level = Math.max(1, e.maxLevel); plan.add(w);
        planNote = "ADDED " + e.name; planSel = plan.size() - 1; sub = 2; recompute();
    }

    private void bump(int d) {
        if (planSel < 0 || planSel >= plan.size()) return;
        Want w = plan.get(planSel);
        w.level = Math.max(1, Math.min(Math.max(1, w.e.maxLevel), w.level + d));
        recompute();
    }

    private ItemStack held() { LocalPlayer p = Minecraft.getInstance().player; return p == null ? ItemStack.EMPTY : p.getMainHandItem(); }

    private void recompute() {
        if (plan.isEmpty()) { result = null; return; }
        ItemStack st = held();
        boolean base = useHeldItem && !st.isEmpty();
        List<AnvilPlanner.Want> ws = new ArrayList<>();
        for (Want w : plan) ws.add(new AnvilPlanner.Want(w.e.name, w.level, w.e.anvilCost));
        result = AnvilPlanner.plan(base ? st.getHoverName().getString() : "ITEM", base ? EnchantIndex.repairCost(st) : 0, ws);
    }

    private void sendToTodo() {
        if (result == null || result.steps().isEmpty()) return;
        List<PipConfig.TodoEntry> tasks = PipConfig.get().tasks;
        PipConfig.TodoEntry head = new PipConfig.TodoEntry();
        head.text = "Enchant plan: " + plan.size() + " enchantments";
        List<PipConfig.TodoEntry> fresh = new ArrayList<>();
        fresh.add(head);
        int n = 1;
        for (AnvilPlanner.Step s : result.steps()) {
            PipConfig.TodoEntry t = new PipConfig.TodoEntry();
            t.text = "Anvil " + n++ + ": " + s.left() + " + " + s.right() + " (" + s.cost() + " lvl)";
            fresh.add(t);
        }
        tasks.addAll(fresh);
        PipConfig.markDirty();
        planNote = "SENT " + fresh.size() + " ITEMS TO TO-DO";
    }

    // ------------------------------------------------------------------ render

    @Override public void render(Canvas c, int mx, int my) {
        for (int i = 0; i < SUBS.length; i++) { subBtn[i].selected = i == sub; subBtn[i].render(c, mx, my); }
        switch (sub) {
            case 0 -> renderBrowse(c, mx, my);
            case 1 -> renderHeld(c);
            case 2 -> renderPlan(c, mx, my);
            default -> renderGuide(c);
        }
    }

    private void renderBrowse(Canvas c, int mx, int my) {
        refilter(false);
        search.render(c, mx, my);
        list.render(c, mx, my);
        int dx = x + 182, dw = w - 190;
        PixelFrame.panel(c, dx, y + 22, dw, h - 50, true);
        EnchantIndex.Entry e = current();
        if (e == null) { c.text(EnchantIndex.all().isEmpty() ? "JOIN A WORLD TO READ THE REGISTRY" : "NOTHING SELECTED", dx + 10, y + 34, Theme.C2); return; }
        EnchantIndex.details(e);
        int yy = y + 28;
        c.text("[ " + e.name.toUpperCase(Locale.ROOT) + " ]", dx + 8, yy, Theme.HI); yy += 13;
        c.text("ID " + e.id, dx + 8, yy, Theme.C1); yy += 12;
        c.text("MAX LEVEL " + e.maxLevel + "   ANVIL COST x" + e.anvilCost + "   WEIGHT " + e.weight, dx + 8, yy, Theme.C3); yy += 12;
        String kind = e.curse ? "CURSE" : e.treasure ? "TREASURE" : "NORMAL";
        c.text("TYPE " + kind + (e.mod.equals("minecraft") ? "" : "   MOD " + e.mod.toUpperCase(Locale.ROOT)), dx + 8, yy, e.curse ? Theme.WARN : Theme.C3); yy += 12;
        c.text("OBTAINED: " + EnchantIndex.obtained(e), dx + 8, yy, Theme.C3); yy += 12;
        if (e.minPower.length > 0) {
            StringBuilder sb = new StringBuilder("POWER/LVL ");
            for (int l = 0; l < e.minPower.length && l < 5; l++) sb.append(l + 1).append(':').append(e.minPower[l]).append('-').append(e.maxPower[l]).append("  ");
            c.text(sb.toString(), dx + 8, yy, Theme.C2); yy += 12;
        }
        String tip = tipFor(e.id);
        for (String line : c.wrap("BEST FOR: " + tip, dw - 16, 2)) { c.text(line, dx + 8, yy, Theme.C2); yy += 10; }
        yy += 2;
        c.text("APPLIES TO", dx + 8, yy, Theme.HI); yy += 10;
        String sup = e.supported.isEmpty() ? "UNKNOWN" : String.join(", ", e.supported);
        for (String line : c.wrap(sup, dw - 16, 3)) { c.text(line, dx + 8, yy, Theme.C3); yy += 10; }
        yy += 2;
        c.text("INCOMPATIBLE", dx + 8, yy, Theme.HI); yy += 10;
        String inc = e.incompatible.isEmpty() ? "NONE" : String.join(", ", e.incompatible);
        for (String line : c.wrap(inc, dw - 16, 3)) { c.text(line, dx + 8, yy, Theme.C3); yy += 10; }
        addPlan.render(c, mx, my);
        if (!planNote.isEmpty()) c.text(planNote, dx + 100, y + h - 19, Theme.C2);
    }

    private void renderHeld(Canvas c) {
        PixelFrame.panel(c, x + 4, y + 22, w - 8, h - 28, true);
        ItemStack st = held();
        int yy = y + 30;
        if (st.isEmpty()) { c.text("HOLD AN ITEM IN YOUR MAIN HAND", x + 14, yy, Theme.C2); return; }
        c.item2x(st, x + 14, yy, "?");
        c.text(st.getHoverName().getString(), x + 52, yy + 2, Theme.HI);
        int pen = EnchantIndex.repairCost(st);
        c.text("ANVIL PENALTY " + pen + "  (NEXT COMBINE +" + (pen * 2 + 1) + ")", x + 52, yy + 14, Theme.C3);
        yy += 38;
        List<EnchantIndex.HeldEnchant> have = EnchantIndex.read(st);
        c.text(have.isEmpty() ? "NO ENCHANTMENTS" : "ENCHANTMENTS", x + 14, yy, Theme.HI); yy += 12;
        for (EnchantIndex.HeldEnchant h : have) { c.text(h.name() + " " + h.level() + (h.entry() != null ? " / " + h.entry().maxLevel : ""), x + 22, yy, Theme.C3); yy += 10; if (yy > y + h - 20) break; }
        yy += 6;
        c.text("COULD STILL TAKE", x + 14, yy, Theme.HI); yy += 12;
        StringBuilder can = new StringBuilder();
        StringBuilder blocked = new StringBuilder();
        for (EnchantIndex.Entry e : EnchantIndex.all()) {
            boolean owned = false, clash = false;
            for (EnchantIndex.HeldEnchant h : have) { if (h.entry() == e) owned = true; else if (h.entry() != null && !EnchantIndex.compatible(h.entry(), e)) clash = true; }
            if (owned || !EnchantIndex.canTake(st, e)) continue;
            (clash ? blocked : can).append(can.length() + blocked.length() > 0 && (clash ? blocked : can).length() > 0 ? ", " : "").append(e.name);
        }
        for (String line : c.wrap(can.length() == 0 ? "NOTHING" : can.toString(), w - 40, 4)) { c.text(line, x + 22, yy, Theme.C3); yy += 10; }
        if (blocked.length() > 0) {
            yy += 4; c.text("BLOCKED BY WHAT IT HAS", x + 14, yy, Theme.WARN); yy += 12;
            for (String line : c.wrap(blocked.toString(), w - 40, 3)) { c.text(line, x + 22, yy, Theme.C2); yy += 10; }
        }
    }

    private void renderPlan(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 22, 200, h - 50, true);
        c.text("[ WANTED ]", x + 12, y + 28, Theme.HI);
        int yy = y + 42;
        if (plan.isEmpty()) { for (String s : c.wrap("OPEN BROWSE, PICK AN ENCHANTMENT AND PRESS ADD TO PLAN", 184, 3)) { c.text(s, x + 12, yy, Theme.C2); yy += 10; } }
        for (int i = 0; i < plan.size(); i++) {
            Want w = plan.get(i);
            if (i == planSel) c.fill(x + 8, yy - 2, 192, 12, Theme.C0);
            c.text((i == planSel ? "> " : "  ") + w.e.name + " " + w.level + "/" + w.e.maxLevel, x + 12, yy, i == planSel ? Theme.HI : Theme.C3);
            yy += 12;
        }
        PixelFrame.panel(c, x + 212, y + 22, w - 220, h - 50, true);
        c.text("[ ANVIL ORDER ]", x + 220, y + 28, Theme.HI);
        yy = y + 42;
        if (result != null) {
            int n = 1;
            for (AnvilPlanner.Step s : result.steps()) {
                String line = n++ + ". " + s.left() + " + " + s.right();
                String[] wr = c.wrap(line, w - 240, 2);
                for (String t : wr) { c.text(t, x + 220, yy, Theme.C3); yy += 10; }
                c.text("   COST " + s.cost() + " LVL  (~" + AnvilPlanner.xpForLevel(s.cost()) + " XP)", x + 220, yy, s.cost() >= 40 ? Theme.WARN : Theme.C2);
                yy += 12;
                if (yy > y + h - 54) { c.text("...", x + 220, yy, Theme.C2); break; }
            }
            c.text("MAX STEP " + result.maxStep() + "   TOTAL " + result.totalLevels() + " LVL   ~" + result.totalXp() + " XP", x + 220, y + h - 40, result.tooExpensive() ? Theme.WARN : Theme.HI);
            if (result.tooExpensive()) c.text("TOO EXPENSIVE: A STEP REACHES 40", x + 220, y + h - 30, Theme.WARN);
        }
        clearPlan.render(c, mx, my); toTodo.render(c, mx, my); useHeld.render(c, mx, my); lvlMinus.render(c, mx, my); lvlPlus.render(c, mx, my);
        useHeld.label = useHeldItem ? "BASE: HELD ITEM" : "BASE: FRESH ITEM";
        toTodo.enabled = result != null && !result.steps().isEmpty();
        if (!planNote.isEmpty()) c.text(planNote, x + 4, y + h - 5, Theme.C2);
    }

    private void renderGuide(Canvas c) {
        PixelFrame.panel(c, x + 4, y + 22, 150, h - 28, true);
        for (int i = 0; i < GUIDE.length; i++) {
            int yy = y + 32 + i * 22;
            if (i == guideSel) c.fill(x + 9, yy - 2, 140, 18, Theme.C0);
            c.text((i == guideSel ? "> " : "  ") + GUIDE[i], x + 12, yy + 2, i == guideSel ? Theme.HI : Theme.C3);
        }
        PixelFrame.panel(c, x + 162, y + 22, w - 170, h - 28, true);
        c.text("[ " + GUIDE[guideSel] + " ]", x + 174, y + 30, Theme.HI);
        int yy = y + 50;
        for (String line : DETAILS[guideSel]) { for (String s : c.wrap(line, w - 194, 3)) { c.text(s, x + 174, yy, Theme.C3); yy += 10; } yy += 8; }
    }

    /** Short original usage tips for vanilla ids; anything else says so instead of guessing. */
    private static String tipFor(String id) {
        return switch (id) {
            case "minecraft:mending" -> "Long-lived gear: repairs it from the XP you collect.";
            case "minecraft:unbreaking" -> "Anything you use constantly.";
            case "minecraft:efficiency" -> "Pickaxes, shovels and axes for faster digging.";
            case "minecraft:fortune" -> "Mining ores that drop several items.";
            case "minecraft:silk_touch" -> "Collecting blocks as they are, such as glass or ores.";
            case "minecraft:sharpness" -> "Swords and axes when fighting most mobs.";
            case "minecraft:protection" -> "All-round armor.";
            case "minecraft:looting" -> "Swords, for extra mob drops.";
            case "minecraft:power" -> "Bows.";
            case "minecraft:infinity" -> "Bows, when arrows are scarce (conflicts with Mending).";
            case "minecraft:feather_falling" -> "Boots, against fall damage.";
            case "minecraft:respiration" -> "Helmets, for longer underwater trips.";
            case "minecraft:thorns" -> "Armor, but it wears the armor faster.";
            case "minecraft:fire_aspect" -> "Swords, to set targets alight.";
            case "minecraft:knockback" -> "Swords, to push enemies away.";
            case "minecraft:luck_of_the_sea" -> "Fishing rods, for better catches.";
            case "minecraft:lure" -> "Fishing rods, for faster bites.";
            case "minecraft:riptide" -> "Tridents, for water or rain travel.";
            case "minecraft:soul_speed" -> "Boots, for walking on soul sand and soil.";
            case "minecraft:swift_sneak" -> "Leggings, for moving faster while sneaking.";
            default -> "UNKNOWN (no built-in note for this enchantment).";
        };
    }

    // ------------------------------------------------------------------ input

    @Override public boolean mouseClicked(int mx, int my, int b) {
        for (Button sb : subBtn) if (sb.mouseClicked(mx, my, b)) return true;
        if (b != 0) return false;
        if (sub == 0) {
            if (search.mouseClicked(mx, my, b)) return true;
            if (list.mouseClicked(mx, my, b)) { if (list.selected >= 0) selected = list.selected; return true; }
            return addPlan.mouseClicked(mx, my, b);
        }
        if (sub == 2) {
            if (clearPlan.mouseClicked(mx, my, b) || toTodo.mouseClicked(mx, my, b) || useHeld.mouseClicked(mx, my, b) || lvlMinus.mouseClicked(mx, my, b) || lvlPlus.mouseClicked(mx, my, b)) return true;
            if (mx >= x + 8 && mx < x + 204 && my >= y + 40) { int i = (my - (y + 40)) / 12; if (i >= 0 && i < plan.size()) { planSel = i; return true; } }
        }
        if (sub == 3 && mx >= x + 8 && mx < x + 154 && my >= y + 29) { guideSel = Math.max(0, Math.min(GUIDE.length - 1, (my - (y + 29)) / 22)); return true; }
        return false;
    }
    @Override public boolean mouseReleased(int mx, int my, int b) { return sub == 0 && list.mouseReleased(mx, my, b); }
    @Override public boolean mouseDragged(int mx, int my, int b) { return sub == 0 && list.mouseDragged(mx, my, b); }
    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (sub == 0) return list.mouseScrolled(mx, my, amount);
        if (sub == 3) { guideSel = Math.max(0, Math.min(GUIDE.length - 1, guideSel + (amount < 0 ? 1 : -1))); return true; }
        return false;
    }
    @Override public boolean charTyped(int cp) { return sub == 0 && search.charTyped(cp); }
    @Override public boolean keyPressed(int key) {
        if (sub == 0 && search.isFocused() && search.keyPressed(key)) return true;
        if (sub == 0 && list.keyPressed(key)) { if (list.selected >= 0) selected = list.selected; return true; }
        if (sub == 3) { if (key == 265 || key == 263) guideSel = Math.max(0, guideSel - 1); else if (key == 264 || key == 262) guideSel = Math.min(GUIDE.length - 1, guideSel + 1); return true; }
        return false;
    }
    @Override public boolean capturesKeys() { return sub == 0 && search.isFocused(); }
    @Override public List<Widget> hoverables() { return hover; }
}
