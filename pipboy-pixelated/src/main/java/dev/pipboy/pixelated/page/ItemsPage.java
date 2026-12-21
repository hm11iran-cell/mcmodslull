package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.gfx.Toasts;
import dev.pipboy.pixelated.items.Cat;
import dev.pipboy.pixelated.items.Ing;
import dev.pipboy.pixelated.items.ItemCatalog;
import dev.pipboy.pixelated.items.ItemQuery;
import dev.pipboy.pixelated.items.Obtain;
import dev.pipboy.pixelated.items.Recipe;
import dev.pipboy.pixelated.items.RecipeText;
import dev.pipboy.pixelated.items.RecipeTree;
import dev.pipboy.pixelated.mc.ItemIndex;
import dev.pipboy.pixelated.mc.McBridge;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.IconList;
import dev.pipboy.pixelated.widget.Modifiers;
import dev.pipboy.pixelated.widget.TextField;
import dev.pipboy.pixelated.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ITEMS tab: asynchronous registry index with icons, search (@mod, #category or tag, $tooltip), filter chips, sort, favorites,
 * recents, history, a pinned quick bar, recipes read from game and mod data files, loot-table "obtain" sources, "used in",
 * an info page and a raw-material calculator. Nothing here invents data: anything the client cannot read says so.
 */
public final class ItemsPage extends Page {
    private static final int CAP = 6000, HIST_MAX = 50, RECENT_MAX = 30, PIN_MAX = 10, FAV_MAX = 200, LINE_CAP = 400;
    private static final String[] CHIPS = {"ALL", "BLOCKS", "TOOLS", "COMBAT", "FOOD", "REDSTONE", "BREWING", "DECOR", "MATERIALS", "FAVORITES", "RECENT"};
    private static final String[] SORTS = {"A-Z", "Z-A", "MOD", "RECENT"};
    private static final int T_RECIPES = 0, T_OBTAIN = 1, T_USED = 2, T_INFO = 3;
    private static final int SLOT = 20;

    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "pipboy-item-calc"); t.setDaemon(true); return t;
    });

    // remembered between openings of the device in one game session
    private static String sQuery = "", sItem = "";
    private static int sChip, sTab;

    // ---- widgets
    private final TextField search;
    private final IconList list;
    private final Button back, fwd, sortBtn, favBtn, pinBtn, idBtn, cmpBtn, prevR, nextR, copyR, calcBtn;
    private final Button[] tabBtn = new Button[4];
    private final Button qMinus, qPlus, q1, q8, q16, q64, subBtn, todoBtn, copyList;
    private final List<Button> buttons = new ArrayList<>();
    private final List<Widget> hover = new ArrayList<>();

    // ---- index state
    private ItemIndex.Snapshot snap;
    private ItemCatalog cat;
    private final int[] results = new int[CAP];
    private int count;
    private final ItemCatalog.Args args = new ItemCatalog.Args();
    private Set<String> favSet = new HashSet<>(), recentSet = new HashSet<>();
    private int[] rank;
    private int chip = sChip;
    private boolean searchFocused;
    private String status = "";

    // ---- selection and navigation
    private int selIdx = -1;
    private String selId = "";
    private int tab = sTab;
    private final ArrayList<String> hist = new ArrayList<>();
    private int histPos = -1;
    private int cmpIdx = -1;
    private int[] pinIdx = new int[0];

    // ---- detail caches (rebuilt when the selection changes, never per frame)
    private Recipe[] recipes = new Recipe[0];
    private int rIdx;
    private int[][] slotCand = new int[0][];
    private int outIdx = -1;
    private String recipeTitle = "", recipeKind = "", recipeId = "", recipeExtra = "";
    private volatile String cheapestFor = "";
    private volatile String cheapestId = "";
    private String headerFacts = "", modLine = "";
    private final Lines obtain = new Lines(12), used = new Lines(16), info = new Lines(12), calcLines = new Lines(16);

    // ---- calculator
    private boolean calc;
    private int calcQty = 1;
    private boolean calcTyping, subtract;
    private volatile RecipeTree.Result calcRes;
    private volatile int calcResReq;
    private int calcReq, calcShown;
    private boolean calcPending;
    private Map<String, Integer> lastInv;
    private long lastInvMs;
    private String calcHeader = "";

    // ---- per-frame hit boxes (filled while drawing, read by clicks)
    private final int[] hitX = new int[32], hitY = new int[32], hitIdx = new int[32];
    private int hitN;
    private int chipX[], chipW[];
    private int hoverIdx = -1;
    private String hoverTag;

    // ------------------------------------------------------------------ simple line list
    private static final class Lines {
        final int rowH;
        String[] text = new String[0];
        byte[] kind = new byte[0];        // 0 normal, 1 header, 2 dim
        int[] target = new int[0];        // catalog index to open on click, or -1
        int[] icon = new int[0];          // catalog index to draw an icon for, or -1
        String[] recipeId = new String[0];
        int offset;

        Lines(int rowH) { this.rowH = rowH; }

        void set(List<String> t, List<Integer> k, List<Integer> tg, List<Integer> ic, List<String> rid) {
            int n = Math.min(t.size(), LINE_CAP);
            text = new String[n]; kind = new byte[n]; target = new int[n]; icon = new int[n]; recipeId = new String[n];
            for (int i = 0; i < n; i++) {
                text[i] = t.get(i); kind[i] = (byte) (int) k.get(i); target[i] = tg.get(i); icon[i] = ic.get(i); recipeId[i] = rid.get(i);
            }
            offset = 0;
        }

        int rows(int h) { return Math.max(1, h / rowH); }

        void render(Canvas c, ItemCatalog cat, ItemIndex.Snapshot snap, int rx, int ry, int rw, int rh, int mx, int my) {
            int rows = rows(rh), n = text.length;
            offset = Math.max(0, Math.min(offset, Math.max(0, n - rows)));
            for (int r = 0; r < rows; r++) {
                int i = offset + r;
                if (i >= n) break;
                int yy = ry + r * rowH;
                boolean clickable = target[i] >= 0 || recipeId[i] != null;
                boolean hov = clickable && mx >= rx && mx < rx + rw - 6 && my >= yy && my < yy + rowH;
                if (hov) c.fill(rx, yy, rw - 6, rowH, Theme.C0);
                int tx = rx + 2;
                if (icon[i] >= 0 && snap != null) { c.item(snap.stacks[icon[i]], rx + 1, yy, cat.names[icon[i]]); tx = rx + 20; }
                int ty = yy + (rowH - 8) / 2;
                int col = kind[i] == 1 ? Theme.HI : kind[i] == 2 ? Theme.C2 : (hov ? Theme.HI : Theme.C3);
                c.text(IconList.fit(c, text[i], rw - (tx - rx) - 8), tx, ty, col);
            }
            if (n > rows) {   // thin scroll marker
                int th = rh, thumb = Math.max(6, th * rows / n);
                int ty = ry + (th - thumb) * offset / Math.max(1, n - rows);
                c.fill(rx + rw - 3, ry, 3, th, Theme.C0);
                c.fill(rx + rw - 3, ty, 3, thumb, Theme.C2);
            }
        }

        int hit(int rx, int ry, int rw, int rh, int mx, int my) {
            if (mx < rx || mx >= rx + rw - 6 || my < ry || my >= ry + rh) return -1;
            int i = offset + (my - ry) / rowH;
            return i >= 0 && i < text.length ? i : -1;
        }

        void scroll(int dir, int rh) {
            offset = Math.max(0, Math.min(offset + dir * 3, Math.max(0, text.length - rows(rh))));
        }
    }

    // ------------------------------------------------------------------ construction
    public ItemsPage() {
        int dx = x + 166;
        search = new TextField(x + 42, y + 4, 216, "Search items...");
        search.maxLen = 40;
        search.text.append(sQuery);
        back = new Button(x + 4, y + 4, 16, 14, "", this::goBack).icon(Icon.ARROW_L);
        back.tooltip = "Back (Backspace)";
        fwd = new Button(x + 22, y + 4, 16, 14, "", this::goForward).icon(Icon.ARROW_R);
        fwd.tooltip = "Forward (Shift+Backspace)";
        sortBtn = new Button(x + w - 4 - 78, y + 4, 78, 14, "", this::cycleSort);
        sortBtn.tooltip = "Sort order";

        favBtn = new Button(dx + 178, y + 44, 26, 14, "", this::toggleFavSelected).icon(Icon.STAR);
        favBtn.tooltip = "Favorite (F)";
        pinBtn = new Button(dx + 206, y + 44, 26, 14, "", this::togglePin).icon(Icon.BOOKMARK);
        pinBtn.tooltip = "Pin to quick bar";
        idBtn = new Button(dx + 234, y + 44, 26, 14, "ID", this::copyId);
        idBtn.tooltip = "Copy registry ID";
        cmpBtn = new Button(dx + 262, y + 44, 28, 14, "CMP", this::toggleCompare);
        cmpBtn.tooltip = "Compare with the next item you open";

        String[] tl = {"RECIPES", "OBTAIN", "USED IN", "INFO"};
        int[] tw = {58, 50, 56, 40};
        int tx = dx + 8;
        for (int i = 0; i < 4; i++) {
            final int t = i;
            tabBtn[i] = new Button(tx, y + 88, tw[i], 14, tl[i], () -> { calc = false; tab = t; sTab = t; });
            tx += tw[i] + 2;
        }
        calcBtn = new Button(dx + 294 - 8 - 46, y + 88, 46, 14, "CALC", this::toggleCalc);
        calcBtn.tooltip = "Raw materials needed (C)";

        prevR = new Button(dx + 80, y + 105, 14, 14, "", () -> stepRecipe(-1)).icon(Icon.ARROW_L);
        nextR = new Button(dx + 96, y + 105, 14, 14, "", () -> stepRecipe(1)).icon(Icon.ARROW_R);
        copyR = new Button(dx + 8, y + 216, 104, 14, "COPY RECIPE", this::copyRecipe);

        qMinus = new Button(dx + 36, y + 106, 16, 14, "-", () -> setQty(calcQty - (calcQty > 64 ? 16 : calcQty > 16 ? 8 : 1)));
        qPlus = new Button(dx + 88, y + 106, 16, 14, "+", () -> setQty(calcQty + (calcQty >= 64 ? 16 : calcQty >= 16 ? 8 : 1)));
        q1 = new Button(dx + 112, y + 106, 20, 14, "1", () -> setQty(1));
        q8 = new Button(dx + 134, y + 106, 20, 14, "8", () -> setQty(8));
        q16 = new Button(dx + 156, y + 106, 24, 14, "16", () -> setQty(16));
        q64 = new Button(dx + 182, y + 106, 24, 14, "64", () -> setQty(64));
        subBtn = new Button(dx + 8, y + 124, 132, 14, "INVENTORY: OFF", this::toggleSubtract);
        subBtn.tooltip = "Subtract what you already carry";
        todoBtn = new Button(dx + 144, y + 124, 66, 14, "TO-DO", this::sendToTodo);
        todoBtn.tooltip = "Add the raw materials to your task list";
        copyList = new Button(dx + 214, y + 124, 66, 14, "COPY", this::copyMaterials);

        buttons.addAll(List.of(back, fwd, sortBtn, favBtn, pinBtn, idBtn, cmpBtn, tabBtn[0], tabBtn[1], tabBtn[2], tabBtn[3], calcBtn,
                prevR, nextR, copyR, qMinus, qPlus, q1, q8, q16, q64, subBtn, todoBtn, copyList));
        hover.addAll(buttons);
        hover.add(search);

        list = new IconList(x + 4, y + 38, 158, 200, new Source());
        list.onActivate = i -> { if (i >= 0 && i < count && cat != null) open(cat.ids[results[i]], true, true); };
        list.onMove = i -> { if (i >= 0 && i < count && cat != null) open(cat.ids[results[i]], false, false); };
        hover.add(list);
        refreshButtonLabels();
    }

    @Override public void onShow() { ItemIndex.start(); }

    // ------------------------------------------------------------------ list source
    private final class Source implements IconList.Source {
        @Override public int size() { return count; }
        @Override public String label(int i) { return cat.names[results[i]]; }
        @Override public String sub(int i) { return snap == null ? "" : snap.modName(cat.namespaces[results[i]]); }
        @Override public void icon(Canvas c, int i, int px, int py) { int k = results[i]; c.item(snap.stacks[k], px, py, cat.names[k]); }
        @Override public boolean favorite(int i) { return favSet.contains(cat.ids[results[i]]); }
        @Override public void toggleFavorite(int i) { toggleFav(cat.ids[results[i]]); }
    }

    // ------------------------------------------------------------------ snapshot and filtering
    private void onSnapshot(ItemIndex.Snapshot s) {
        snap = s;
        cat = s == null ? null : s.catalog;
        count = 0;
        selIdx = -1;
        if (cat == null) return;
        rebuildSets();
        refilter();
        rebuildPins();
        if (!sItem.isEmpty() && cat.indexOf(sItem) >= 0) open(sItem, true, false);
    }

    private void rebuildSets() {
        PipConfig cfg = PipConfig.get();
        favSet = new HashSet<>(cfg.favoriteItems);
        recentSet = new HashSet<>(cfg.recentItems);
        rank = new int[cat.size];
        Arrays.fill(rank, ItemCatalog.NO_RANK);
        List<String> rec = cfg.recentItems;
        for (int p = 0; p < rec.size(); p++) {
            int i = cat.indexOf(rec.get(p));
            if (i >= 0) rank[i] = rec.size() - 1 - p;
        }
    }

    private void rebuildPins() {
        List<String> p = PipConfig.get().pinnedItems;
        int[] tmp = new int[p.size()];
        int n = 0;
        for (String id : p) { int i = cat.indexOf(id); if (i >= 0) tmp[n++] = i; }
        pinIdx = Arrays.copyOf(tmp, n);
    }

    private void refilter() {
        if (cat == null) { count = 0; return; }
        PipConfig cfg = PipConfig.get();
        ItemQuery q = ItemQuery.parse(search.text.toString());
        args.sort = chip == 10 ? ItemCatalog.SORT_RECENT : cfg.itemSort;
        args.chipMask = chip >= 1 && chip <= 8 ? 1 << (chip - 1) : 0;
        args.only = chip == 9 ? favSet : chip == 10 ? recentSet : null;
        args.rank = rank;
        args.tagSet = q.tag != null ? new HashSet<>(Arrays.asList(snap.data.itemTags.items(q.tag))) : null;
        count = cat.filter(q, args, results);
        status = count + (args.truncated ? "+" : "") + " OF " + cat.size + " ITEMS";
        if (q.tooltipTerms.length > 0 && !cat.tooltipsReady())
            status = "TOOLTIP INDEX " + ("UNAVAILABLE".equals(snap.tooltipState) ? "UNAVAILABLE ON THIS VERSION" : "STILL BUILDING");
        list.offset = 0;
        syncListSelection();
    }

    private void syncListSelection() {
        list.selected = -1;
        for (int i = 0; i < count; i++) if (results[i] == selIdx) { list.selected = i; break; }
        list.ensureVisible();
    }

    // ------------------------------------------------------------------ navigation
    @Override public void onNav(String arg) { if (arg != null && !arg.isEmpty()) open(arg, true, true); }

    private void open(String id, boolean push, boolean bump) {
        if (cat == null) return;
        int idx = cat.indexOf(id);
        if (idx < 0) return;
        if (cmpIdx >= 0 && cmpIdx == idx) cmpIdx = -1;
        selIdx = idx; selId = id; sItem = id;
        if (push) {
            while (hist.size() > histPos + 1) hist.remove(hist.size() - 1);
            if (hist.isEmpty() || !hist.get(hist.size() - 1).equals(id)) hist.add(id);
            while (hist.size() > HIST_MAX) hist.remove(0);
            histPos = hist.size() - 1;
        }
        if (bump) {
            PipConfig cfg = PipConfig.get();
            cfg.recentItems.remove(id);
            cfg.recentItems.add(id);
            while (cfg.recentItems.size() > RECENT_MAX) cfg.recentItems.remove(0);
            PipConfig.markDirty();
            rebuildSets();
        }
        calc = false; calcRes = null; calcShown = 0; calcLines.set(List.of(), List.of(), List.of(), List.of(), List.of());
        recipes = snap.data.recipesFor(id).toArray(new Recipe[0]);
        rIdx = 0;
        buildRecipeView();
        buildObtain();
        buildUsed();
        buildInfo();
        buildHeader();
        requestCheapest();
        syncListSelection();
        refreshButtonLabels();
    }

    private void goBack() { if (histPos > 0) { histPos--; open(hist.get(histPos), false, true); refreshButtonLabels(); } }
    private void goForward() { if (histPos < hist.size() - 1) { histPos++; open(hist.get(histPos), false, true); refreshButtonLabels(); } }

    private void cycleSort() {
        PipConfig cfg = PipConfig.get();
        cfg.itemSort = (cfg.itemSort + 1) % 4;
        PipConfig.markDirty();
        refreshButtonLabels();
        refilter();
    }

    private void refreshButtonLabels() {
        sortBtn.label = "SORT: " + SORTS[PipConfig.get().itemSort];
        back.enabled = histPos > 0;
        fwd.enabled = histPos >= 0 && histPos < hist.size() - 1;
        favBtn.selected = favSet.contains(selId);
        pinBtn.selected = PipConfig.get().pinnedItems.contains(selId);
        cmpBtn.selected = cmpIdx >= 0;
        subBtn.label = subtract ? "INVENTORY: ON" : "INVENTORY: OFF";
        subBtn.selected = subtract;
    }

    // ------------------------------------------------------------------ favorites, pins, copy
    private void toggleFav(String id) {
        List<String> fav = PipConfig.get().favoriteItems;
        if (fav.contains(id)) fav.remove(id);
        else if (fav.size() < FAV_MAX) fav.add(id);
        else { Toasts.push("FAVORITES FULL (" + FAV_MAX + ")"); return; }
        PipConfig.markDirty();
        rebuildSets();
        refreshButtonLabels();
        if (chip == 9) refilter();
    }

    private void toggleFavSelected() { if (!selId.isEmpty()) toggleFav(selId); }

    private void togglePin() {
        if (selId.isEmpty()) return;
        List<String> p = PipConfig.get().pinnedItems;
        if (p.contains(selId)) p.remove(selId);
        else if (p.size() >= PIN_MAX) { Toasts.push("QUICK BAR FULL (" + PIN_MAX + ")"); return; }
        else p.add(selId);
        PipConfig.markDirty();
        rebuildPins();
        refreshButtonLabels();
    }

    private void copyId() {
        if (selId.isEmpty()) return;
        Minecraft.getInstance().keyboardHandler.setClipboard(selId);
        Toasts.push("COPIED " + selId);
    }

    private void copyRecipe() {
        if (recipes.length == 0) return;
        Minecraft.getInstance().keyboardHandler.setClipboard(RecipeText.format(recipes[rIdx], this::nameOf));
        Toasts.push("RECIPE COPIED");
    }

    private void toggleCompare() {
        if (selIdx < 0) return;
        if (cmpIdx >= 0) { cmpIdx = -1; Toasts.push("COMPARE OFF"); }
        else { cmpIdx = selIdx; Toasts.push("OPEN ANOTHER ITEM, THEN SEE INFO"); }
        refreshButtonLabels();
        buildInfo();
    }

    // ------------------------------------------------------------------ names
    static String pretty(String idOrPath) {
        int p = idOrPath.indexOf(':');
        String s = (p < 0 ? idOrPath : idOrPath.substring(p + 1)).replace('_', ' ').replace('/', ' ');
        StringBuilder sb = new StringBuilder(s.length());
        boolean up = true;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            sb.append(up ? Character.toUpperCase(ch) : ch);
            up = ch == ' ';
        }
        return sb.toString();
    }

    private String nameOf(String id) {
        int i = cat == null ? -1 : cat.indexOf(id);
        return i >= 0 ? cat.names[i] : pretty(id);
    }

    private String entityName(String id) {
        int p = id.indexOf(':');
        String key = "entity." + (p < 0 ? "minecraft" : id.substring(0, p)) + "." + (p < 0 ? id : id.substring(p + 1)).replace('/', '.');
        try {
            String t = Component.translatable(key).getString();
            if (!t.equals(key)) return t;
        } catch (RuntimeException ignored) {}
        return pretty(id);
    }

    // ------------------------------------------------------------------ detail builders
    private void buildHeader() {
        String ns = cat.namespaces[selIdx];
        modLine = "MOD: " + snap.modName(ns);
        int dmg = cat.maxDamage[selIdx];
        headerFacts = "STACK " + cat.stackSizes[selIdx] + (dmg > 0 ? "   DURABILITY " + dmg : "");
    }

    private void buildRecipeView() {
        if (recipes.length == 0) { slotCand = new int[0][]; outIdx = -1; recipeTitle = "NO RECIPE"; recipeKind = ""; recipeId = ""; recipeExtra = ""; return; }
        Recipe r = recipes[rIdx];
        slotCand = new int[r.slots.length][];
        for (int i = 0; i < r.slots.length; i++) {
            Ing g = r.slots[i];
            if (g == null) continue;
            int[] tmp = new int[Math.min(24, g.candidates().length)];
            int n = 0;
            for (String c : g.candidates()) { int k = cat.indexOf(c); if (k >= 0 && n < tmp.length) tmp[n++] = k; }
            slotCand[i] = Arrays.copyOf(tmp, n);
        }
        outIdx = cat.indexOf(r.output);
        recipeTitle = "RECIPE " + (rIdx + 1) + "/" + recipes.length;
        recipeKind = r.kind.label;
        recipeId = r.id;
        recipeExtra = r.kind.cooking() ? String.format(Locale.ROOT, "TIME %.1fS   XP %.2f", r.cookTicks / 20.0, r.xp) : "";
    }

    private void stepRecipe(int d) {
        if (recipes.length < 2) return;
        rIdx = (rIdx + d + recipes.length) % recipes.length;
        buildRecipeView();
    }

    private void requestCheapest() {
        if (recipes.length < 2) return;
        final String id = selId;
        final ItemIndex.Snapshot s = snap;
        WORK.execute(() -> {
            try {
                Recipe r = new RecipeTree(s.data, k -> s.catalog.indexOf(k) >= 0).cheapest(id);
                cheapestId = r == null ? "" : r.id;
                cheapestFor = id;
            } catch (RuntimeException ignored) { cheapestFor = id; cheapestId = ""; }
        });
    }

    private static final class LB {
        final List<String> t = new ArrayList<>(); final List<Integer> k = new ArrayList<>(), tg = new ArrayList<>(), ic = new ArrayList<>();
        final List<String> rid = new ArrayList<>();
        void add(String text, int kind, int target, int icon, String recipe) { t.add(text); k.add(kind); tg.add(target); ic.add(icon); rid.add(recipe); }
        void set(Lines l) { l.set(t, k, tg, ic, rid); }
    }

    private void buildObtain() {
        LB b = new LB();
        List<Obtain> all = snap.data.obtain(selId);
        Obtain.Type last = null;
        boolean anyCond = false;
        for (Obtain o : all) {
            if (o.type != last) { last = o.type; b.add(o.type.label, 1, -1, -1, null); }
            String name = switch (o.type) {
                case MINING -> nameOf(o.source);
                case MOB -> entityName(o.source);
                default -> pretty(o.source);
            };
            String line = "  " + name + (o.tool != null ? "  [" + o.tool + "]" : "") + (o.conditional ? " *" : "");
            anyCond |= o.conditional;
            b.add(line, 0, o.type == Obtain.Type.MINING ? cat.indexOf(o.source) : -1, -1, null);
        }
        b.add("CRAFTING", 1, -1, -1, null);
        int rc = snap.data.recipesFor(selId).size();
        b.add(rc == 0 ? "  NO RECIPE FOUND" : "  " + rc + " RECIPE" + (rc > 1 ? "S" : "") + " (SEE RECIPES)", 0, -1, -1, null);
        b.add("TRADES", 1, -1, -1, null);
        b.add("  UNKNOWN: VILLAGER TRADES ARE NOT IN READABLE DATA", 2, -1, -1, null);
        if (all.isEmpty() && rc == 0) b.add("NO SOURCE FOUND IN GAME DATA (CREATIVE, COMMANDS OR MODDED)", 2, -1, -1, null);
        if (anyCond) b.add("* DEPENDS ON CONDITIONS (TOOL, CHANCE, ENCHANTMENT)", 2, -1, -1, null);
        b.set(obtain);
    }

    private void buildUsed() {
        LB b = new LB();
        List<Recipe> u = snap.data.usedIn(selId);
        if (u.isEmpty()) b.add("NOT USED IN ANY KNOWN RECIPE", 2, -1, -1, null);
        for (Recipe r : u) {
            int oi = cat.indexOf(r.output);
            b.add(nameOf(r.output) + (r.count > 1 ? " x" + r.count : "") + "  (" + r.kind.label + ")", 0, oi, oi, r.id);
        }
        b.set(used);
    }

    private String[] facts(int idx) {
        net.minecraft.world.item.ItemStack st = snap.stacks[idx];
        String dur = cat.maxDamage[idx] > 0 ? String.valueOf(cat.maxDamage[idx]) : "NONE";
        int food = st == null ? -1 : McBridge.foodNutrition(st);
        float sat = st == null ? -1f : McBridge.foodSaturation(st);
        int ench = st == null ? -1 : McBridge.enchantability(st);
        return new String[]{
                String.valueOf(cat.stackSizes[idx]), dur,
                food >= 0 ? String.valueOf(food) : "NONE FOUND",
                sat >= 0 ? String.format(Locale.ROOT, "%.1f", sat) : "NONE FOUND",
                ench >= 0 ? String.valueOf(ench) : "NONE FOUND"};
    }

    private static final String[] FACT_NAMES = {"STACK SIZE", "DURABILITY", "FOOD HUNGER", "SATURATION", "ENCHANTABILITY"};

    private void buildInfo() {
        LB b = new LB();
        dev.pipboy.pixelated.items.ItemNotes.Note note = dev.pipboy.pixelated.items.ItemNotes.get(selId);
        if (note != null) {
            b.add("WHAT IT IS FOR", 1, -1, -1, null);
            b.add("  " + note.purpose(), 0, -1, -1, null);
            b.add("  \"" + note.joke() + "\"", 2, -1, -1, null);
        }
        b.add("REGISTRY ID", 1, -1, -1, null);
        b.add("  " + selId, 0, -1, -1, null);
        b.add(modLine.toUpperCase(Locale.ROOT) + "  (" + cat.namespaces[selIdx] + ")", 0, -1, -1, null);
        String[] f = facts(selIdx);
        if (cmpIdx >= 0 && cmpIdx != selIdx) {
            String[] g = facts(cmpIdx);
            b.add("COMPARE: " + cat.names[cmpIdx] + "  VS  " + cat.names[selIdx], 1, -1, -1, null);
            for (int i = 0; i < f.length; i++) b.add("  " + FACT_NAMES[i] + ": " + g[i] + "  |  " + f[i], 0, -1, -1, null);
        } else {
            for (int i = 0; i < f.length; i++) b.add(FACT_NAMES[i] + ": " + f[i], 0, -1, -1, null);
        }
        b.add("FUEL BURN TIME: UNKNOWN (NOT READABLE)", 2, -1, -1, null);
        StringBuilder cats = new StringBuilder();
        for (int i = 0; i < Cat.NAMES.length; i++) if ((cat.cats[selIdx] & (1 << i)) != 0) { if (cats.length() > 0) cats.append(", "); cats.append(Cat.NAMES[i].toUpperCase(Locale.ROOT)); }
        b.add("CATEGORIES (APPROXIMATE): " + (cats.length() == 0 ? "NONE" : cats), 0, -1, -1, null);
        b.add("TOOLTIP", 1, -1, -1, null);
        List<String> tip = snap.stacks[selIdx] == null ? null : McBridge.tooltip(snap.stacks[selIdx]);
        if (tip == null) b.add("  UNAVAILABLE ON THIS VERSION", 2, -1, -1, null);
        else if (tip.size() <= 1) b.add("  (NO EXTRA LINES)", 2, -1, -1, null);
        else for (int i = 1; i < tip.size() && i < 40; i++) b.add("  " + tip.get(i), 0, -1, -1, null);
        b.set(info);
    }

    // ------------------------------------------------------------------ calculator
    private void toggleCalc() {
        if (selIdx < 0) return;
        calc = !calc;
        if (calc) { calcTyping = false; requestCalc(); }
    }

    private void toggleSubtract() { subtract = !subtract; lastInv = null; refreshButtonLabels(); requestCalc(); }

    private void setQty(int q) { calcQty = Math.max(1, Math.min(99999, q)); calcTyping = false; requestCalc(); }

    private void requestCalc() {
        if (selIdx < 0 || snap == null) return;
        final String id = selId;
        final int q = calcQty;
        final Map<String, Integer> inv = subtract ? ItemIndex.inventoryCounts() : null;
        lastInv = inv;
        lastInvMs = System.currentTimeMillis();
        final ItemIndex.Snapshot s = snap;
        final int req = ++calcReq;
        calcPending = true;
        WORK.execute(() -> {
            try {
                RecipeTree.Result r = new RecipeTree(s.data, k -> s.catalog.indexOf(k) >= 0).compute(id, q, inv);
                if (req == calcReq) { calcRes = r; calcResReq = req; }
            } catch (RuntimeException e) {
                if (req == calcReq) { calcRes = new RecipeTree.Result(); calcResReq = req; }
            }
        });
    }

    private void applyCalcResult() {
        RecipeTree.Result r = calcRes;
        if (r == null || calcResReq != calcReq || calcShown == calcResReq) return;
        calcShown = calcResReq;
        calcPending = false;
        LB b = new LB();
        if (r.noRecipe) calcHeader = "NO RECIPE IN GAME DATA: THIS IS A RAW MATERIAL";
        else calcHeader = "CRAFT STEPS " + r.craftSteps + "  (SURPLUS IGNORED, NO FUEL)";
        for (Map.Entry<String, Integer> e : r.raw.entrySet()) {
            int k = cat.indexOf(e.getKey());
            b.add(e.getValue() + "x " + nameOf(e.getKey()), 0, k, k, null);
        }
        if (!r.fromInventory.isEmpty()) {
            b.add("FROM YOUR INVENTORY", 1, -1, -1, null);
            for (Map.Entry<String, Integer> e : r.fromInventory.entrySet()) {
                int k = cat.indexOf(e.getKey());
                b.add(e.getValue() + "x " + nameOf(e.getKey()), 2, k, k, null);
            }
        }
        b.set(calcLines);
    }

    private void sendToTodo() {
        RecipeTree.Result r = calcRes;
        if (r == null || r.raw.isEmpty()) return;
        List<PipConfig.TodoEntry> tasks = PipConfig.get().tasks;
        int added = 0;
        List<PipConfig.TodoEntry> fresh = new ArrayList<>();
        PipConfig.TodoEntry head = new PipConfig.TodoEntry();
        head.text = "Craft " + calcQty + "x " + nameOf(selId);
        fresh.add(head);
        for (Map.Entry<String, Integer> e : r.raw.entrySet()) {
            if (fresh.size() >= 41) break;
            PipConfig.TodoEntry t = new PipConfig.TodoEntry();
            t.text = "Gather " + e.getValue() + "x " + nameOf(e.getKey());
            fresh.add(t);
        }
        for (int i = fresh.size() - 1; i >= 0; i--) {
            if (tasks.size() >= 500) break;
            tasks.add(0, fresh.get(i));
            added++;
        }
        PipConfig.markDirty();
        Toasts.push(added == fresh.size() ? "ADDED " + added + " TASKS TO DATA > TO-DO" : "TO-DO LIST FULL, ADDED " + added);
    }

    private void copyMaterials() {
        RecipeTree.Result r = calcRes;
        if (r == null) return;
        StringBuilder sb = new StringBuilder("Materials for " + calcQty + "x " + nameOf(selId) + (subtract ? " (minus inventory)" : "") + ":\n");
        for (Map.Entry<String, Integer> e : r.raw.entrySet()) sb.append(e.getValue()).append("x ").append(nameOf(e.getKey())).append('\n');
        Minecraft.getInstance().keyboardHandler.setClipboard(sb.toString());
        Toasts.push("MATERIAL LIST COPIED");
    }

    // ------------------------------------------------------------------ render
    @Override
    public void render(Canvas c, int mx, int my) {
        ItemIndex.Snapshot s = ItemIndex.snapshot();
        if (s != snap) onSnapshot(s);
        long now = System.currentTimeMillis();

        if (snap == null) { renderWaiting(c, now); return; }
        if (search.pollDebounced()) { sQuery = search.text.toString(); refilter(); }
        applyCalcResult();
        if (calc && subtract && now - lastInvMs >= 1000) {
            lastInvMs = now;
            Map<String, Integer> inv = ItemIndex.inventoryCounts();
            if (!inv.equals(lastInv)) { lastInv = inv; requestCalc(); }
        }

        hitN = 0; hoverIdx = -1; hoverTag = null;
        updateVisibility();

        // top row
        search.render(c, mx, my);
        c.text(status, x + 262, y + 8, Theme.C2);
        // chips
        renderChips(c, mx, my);
        // list + detail
        list.render(c, mx, my);
        renderDetail(c, mx, my, now);
        renderPins(c, mx, my);
        for (int i = 0; i < buttons.size(); i++) buttons.get(i).render(c, mx, my);

        // footer
        String foot = snap.data.hasRecipeData()
                ? "RECIPES " + snap.data.recipeCount + "  LOOT TABLES " + snap.data.lootTableCount + "  DATA SOURCES " + snap.data.rootCount + "   @MOD #CATEGORY $TOOLTIP"
                : "NO RECIPE DATA FOUND IN GAME OR MOD FILES - RECIPES UNAVAILABLE";
        c.text(IconList.fit(c, foot, w - 8), x + 4, y + h - 12, snap.data.hasRecipeData() ? Theme.C1 : Theme.AMBER_CAUTION);

        renderHoverTip(c, mx, my);
    }

    private void renderWaiting(Canvas c, long now) {
        PixelFrame.panel(c, x + 60, y + 70, w - 120, 110, true);
        c.icon2x(Icon.ITEMS, x + 76, y + 86, Theme.C3);
        int st = ItemIndex.state();
        if (st == ItemIndex.FAILED) {
            c.text("ITEM INDEX FAILED", x + 102, y + 90, Theme.WARN);
            c.text(IconList.fit(c, ItemIndex.error(), w - 170), x + 76, y + 118, Theme.C2);
            c.text("SEE THE GAME LOG FOR DETAILS", x + 76, y + 134, Theme.C1);
        } else if (st == ItemIndex.INDEXING) {
            int dots = (int) ((now / 300) % 4);
            c.text("INDEXING ITEM REGISTRY" + ".".repeat(dots), x + 102, y + 90, Theme.HI);
            c.text("READING ITEMS, RECIPES, TAGS AND LOOT OFF THE RENDER THREAD", x + 76, y + 118, Theme.C2);
        } else {
            c.text("ITEM INDEX NOT STARTED", x + 102, y + 90, Theme.HI);
            c.text("IT STARTS WHEN YOU JOIN A WORLD", x + 76, y + 118, Theme.C2);
        }
    }

    private void updateVisibility() {
        boolean has = selIdx >= 0;
        favBtn.visible = pinBtn.visible = idBtn.visible = cmpBtn.visible = has;
        for (Button b : tabBtn) { b.visible = has; }
        for (int i = 0; i < 4; i++) tabBtn[i].selected = !calc && tab == i;
        calcBtn.visible = has;
        calcBtn.selected = calc;
        boolean rv = has && !calc && tab == T_RECIPES && recipes.length > 0;
        prevR.visible = nextR.visible = rv && recipes.length > 1;
        copyR.visible = rv;
        boolean cv = has && calc;
        qMinus.visible = qPlus.visible = q1.visible = q8.visible = q16.visible = q64.visible = subBtn.visible = todoBtn.visible = copyList.visible = cv;
        todoBtn.enabled = copyList.enabled = calcRes != null && !calcRes.raw.isEmpty();
    }

    private void renderChips(Canvas c, int mx, int my) {
        if (chipX == null) {
            chipX = new int[CHIPS.length]; chipW = new int[CHIPS.length];
            int cx = x + 4;
            for (int i = 0; i < CHIPS.length; i++) { chipW[i] = c.textWidth(CHIPS[i]) + 8; chipX[i] = cx; cx += chipW[i] + 2; }
        }
        int cy = y + 22;
        for (int i = 0; i < CHIPS.length; i++) {
            boolean act = i == chip, hov = mx >= chipX[i] && mx < chipX[i] + chipW[i] && my >= cy && my < cy + 12;
            c.fill(chipX[i], cy, chipW[i], 12, act ? Theme.C1 : hov ? Theme.C0 : Theme.BG);
            c.outline(chipX[i], cy, chipW[i], 12, act ? Theme.C3 : Theme.C1);
            c.text(CHIPS[i], chipX[i] + 4, cy + 2, act ? Theme.HI : Theme.C2);
        }
    }

    private void renderPins(Canvas c, int mx, int my) {
        int py = y + 242;
        c.text("PINS", x + 4, py + 6, Theme.C2);
        for (int i = 0; i < PIN_MAX; i++) {
            int sx = x + 38 + i * 24;
            boolean filled = i < pinIdx.length;
            boolean hov = mx >= sx && mx < sx + SLOT && my >= py && my < py + SLOT;
            c.fill(sx, py, SLOT, SLOT, Theme.C0);
            c.outline(sx, py, SLOT, SLOT, hov && filled ? Theme.HI : Theme.C1);
            if (filled) {
                int k = pinIdx[i];
                c.item(snap.stacks[k], sx + 2, py + 2, cat.names[k]);
                if (hov) { hoverIdx = k; hoverTag = "RIGHT-CLICK TO UNPIN"; }
                addHit(sx, py, k);
            }
        }
    }

    private void addHit(int sx, int sy, int idx) {
        if (hitN < hitX.length) { hitX[hitN] = sx; hitY[hitN] = sy; hitIdx[hitN] = idx; hitN++; }
    }

    /** Draws one 20x20 item slot; cycles through candidates once a second for tag ingredients. */
    private void slot(Canvas c, int sx, int sy, int[] cand, int count, String tagLabel, int mx, int my, long now) {
        c.fill(sx, sy, SLOT, SLOT, Theme.C0);
        boolean hov = mx >= sx && mx < sx + SLOT && my >= sy && my < sy + SLOT;
        c.outline(sx, sy, SLOT, SLOT, hov ? Theme.HI : Theme.C1);
        if (cand == null || cand.length == 0) return;
        int k = cand[(int) ((now / 1000L) % cand.length)];
        c.item(snap.stacks[k], sx + 2, sy + 2, cat.names[k]);
        if (count > 1) c.text(String.valueOf(count), sx + SLOT - 2 - c.textWidth(String.valueOf(count)), sy + SLOT - 9, Theme.HI);
        if (hov) { hoverIdx = k; hoverTag = tagLabel; }
        addHit(sx, sy, k);
    }

    private void renderDetail(Canvas c, int mx, int my, long now) {
        int dx = x + 166, dw = 294;
        PixelFrame.panel(c, dx, y + 38, dw, 200, true);
        if (selIdx < 0) {
            c.icon2x(Icon.ITEMS, dx + 14, y + 52, Theme.C2);
            c.text("[ ITEM RECORD ]", dx + 54, y + 56, Theme.HI);
            c.text("SELECT AN ITEM FROM THE LIST", dx + 14, y + 90, Theme.C2);
            c.text("OR SEARCH BY NAME, @MOD, #TAG, $TOOLTIP", dx + 14, y + 102, Theme.C2);
            c.text("F = FAVORITE   BACKSPACE = BACK", dx + 14, y + 124, Theme.C1);
            c.text("/ = SEARCH   C = CALCULATOR", dx + 14, y + 136, Theme.C1);
            return;
        }
        c.item2x(snap.stacks[selIdx], dx + 8, y + 44, cat.names[selIdx]);
        c.text(IconList.fit(c, cat.names[selIdx], 126), dx + 48, y + 44, Theme.HI);
        c.text(IconList.fit(c, selId, 238), dx + 48, y + 57, Theme.C2);
        c.text(IconList.fit(c, modLine, 238), dx + 48, y + 68, Theme.C3);
        c.text(IconList.fit(c, headerFacts, 238), dx + 48, y + 79, Theme.C3);
        c.hline(dx + 6, y + 104, dw - 12, Theme.C1);

        int cy = y + 106, rx = dx + 6, rw = dw - 12, rh = 128;
        if (calc) {
            renderCalc(c, dx, mx, my);
        } else if (tab == T_RECIPES) {
            renderRecipes(c, dx, mx, my, now);
        } else {
            Lines l = tab == T_OBTAIN ? obtain : tab == T_USED ? used : info;
            l.render(c, cat, snap, rx, cy, rw, rh, mx, my);
        }
    }

    private void renderRecipes(Canvas c, int dx, int mx, int my, long now) {
        int base = y + 106;
        if (recipes.length == 0) {
            c.text("NO RECIPE FOUND IN GAME OR MOD DATA", dx + 10, base + 8, Theme.C2);
            c.text("NOT READ: WORLD DATAPACKS, MODDED MACHINES,", dx + 10, base + 26, Theme.C1);
            c.text("BREWING AND VILLAGER TRADES", dx + 10, base + 38, Theme.C1);
            c.text("SEE OBTAIN FOR LOOT SOURCES", dx + 10, base + 56, Theme.C2);
            return;
        }
        Recipe r = recipes[rIdx];
        c.text(recipeTitle, dx + 8, base + 3, Theme.HI);
        c.text(recipeKind, dx + 116, base + 3, Theme.C3);
        if (recipes.length > 1 && cheapestFor.equals(selId) && r.id.equals(cheapestId)) c.text("[CHEAPEST]", dx + 220, base + 3, Theme.AMBER_CAUTION);

        int gx = dx + 14, gy = base + 24;
        if (r.kind == Recipe.Kind.CRAFTING_SHAPED || r.kind == Recipe.Kind.CRAFTING_SHAPELESS) {
            int cols = r.kind == Recipe.Kind.CRAFTING_SHAPED ? r.width : Math.min(3, r.slots.length);
            int rowsN = r.kind == Recipe.Kind.CRAFTING_SHAPED ? r.height : (r.slots.length + 2) / 3;
            int ox = gx + (3 - cols) * SLOT / 2, oy = gy + (3 - rowsN) * SLOT / 2;
            for (int i = 0; i < r.slots.length; i++) {
                int cx = r.kind == Recipe.Kind.CRAFTING_SHAPED ? i % r.width : i % 3, cyy = r.kind == Recipe.Kind.CRAFTING_SHAPED ? i / r.width : i / 3;
                Ing g = r.slots[i];
                slot(c, ox + cx * SLOT, oy + cyy * SLOT, slotCand[i], 1, g == null ? null : g.tagLabel(), mx, my, now);
            }
            c.icon(Icon.ARROW_R, dx + 84, gy + 26, Theme.C3);
            slot(c, dx + 100, gy + 20, outIdx >= 0 ? new int[]{outIdx} : null, r.count, null, mx, my, now);
        } else if (r.kind == Recipe.Kind.SMITHING) {
            String[] lab = {"TMPL", "BASE", "ADD"};
            for (int i = 0; i < 3; i++) {
                int sx = dx + 14 + i * 52;
                slot(c, sx, gy + 14, slotCand[i], 1, r.slots[i] == null ? null : r.slots[i].tagLabel(), mx, my, now);
                c.text(lab[i], sx, gy + 36, Theme.C2);
            }
            c.icon(Icon.ARROW_R, dx + 168, gy + 20, Theme.C3);
            slot(c, dx + 184, gy + 14, outIdx >= 0 ? new int[]{outIdx} : null, r.count, null, mx, my, now);
        } else if (r.kind == Recipe.Kind.TRANSMUTE) {
            for (int i = 0; i < 2; i++) slot(c, dx + 14 + i * 24, gy + 14, slotCand[i], 1, r.slots[i] == null ? null : r.slots[i].tagLabel(), mx, my, now);
            c.icon(Icon.ARROW_R, dx + 76, gy + 20, Theme.C3);
            slot(c, dx + 92, gy + 14, outIdx >= 0 ? new int[]{outIdx} : null, r.count, null, mx, my, now);
        } else {   // cooking and stonecutting: one input
            slot(c, dx + 24, gy + 14, slotCand[0], 1, r.slots[0] == null ? null : r.slots[0].tagLabel(), mx, my, now);
            if (r.kind.cooking()) c.text("+ FUEL", dx + 20, gy + 38, Theme.C2);
            c.icon(Icon.ARROW_R, dx + 66, gy + 20, Theme.C3);
            slot(c, dx + 82, gy + 14, outIdx >= 0 ? new int[]{outIdx} : null, r.count, null, mx, my, now);
        }
        int ix = dx + 158;
        c.text(IconList.fit(c, "ID: " + recipeId, 130), ix, gy + 4, Theme.C1);
        c.text("OUTPUT: " + r.count + "x " + IconList.fit(c, nameOf(r.output), 90), ix, gy + 18, Theme.C3);
        if (!recipeExtra.isEmpty()) c.text(recipeExtra, ix, gy + 32, Theme.C3);
        if (r.kind == Recipe.Kind.CRAFTING_SHAPELESS) c.text("ANY ARRANGEMENT", ix, gy + 46, Theme.C2);
    }

    private void renderCalc(Canvas c, int dx, int mx, int my) {
        int base = y + 106;
        c.text("QTY", dx + 8, base + 3, Theme.C2);
        String q = String.valueOf(calcQty);
        c.textCentered(q, dx + 70, base + 3, calcTyping ? Theme.HI : Theme.C3);
        c.text(IconList.fit(c, calcPending ? "CALCULATING..." : calcHeader, 276), dx + 8, base + 50, Theme.C2);
        calcLines.render(c, cat, snap, dx + 6, base + 62, 282, 80, mx, my);
    }

    private void renderHoverTip(Canvas c, int mx, int my) {
        if (hoverIdx < 0) return;
        String name = cat.names[hoverIdx];
        int tw = Math.max(c.textWidth(name), hoverTag == null ? 0 : c.textWidth(hoverTag)) + 8;
        int th = hoverTag == null ? 14 : 24;
        int tx = Math.max(2, Math.min(mx + 8, 478 - tw)), ty = Math.max(2, my - th - 6);
        PixelFrame.tooltip(c, tx, ty, tw, th);
        c.text(name, tx + 4, ty + 3, Theme.HI);
        if (hoverTag != null) c.text(hoverTag, tx + 4, ty + 13, Theme.C2);
    }

    // ------------------------------------------------------------------ input
    private void focusSearch(boolean on) {
        searchFocused = on;
        search.setFocused(on);
        list.setFocused(!on);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (snap == null) return false;
        if (search.mouseClicked(mx, my, b)) { focusSearch(true); return true; }
        if (b == 0) focusSearch(false);

        // pins: left opens, right unpins
        int py = y + 242;
        if (my >= py && my < py + SLOT && mx >= x + 38) {
            int i = (mx - (x + 38)) / 24;
            if (i >= 0 && i < pinIdx.length && (mx - (x + 38)) % 24 < SLOT) {
                if (b == 1) { PipConfig.get().pinnedItems.remove(cat.ids[pinIdx[i]]); PipConfig.markDirty(); rebuildPins(); refreshButtonLabels(); }
                else open(cat.ids[pinIdx[i]], true, true);
                return true;
            }
        }
        if (b != 0) return false;

        for (int i = 0; i < buttons.size(); i++) if (buttons.get(i).mouseClicked(mx, my, b)) return true;

        if (my >= y + 22 && my < y + 34 && chipX != null) {
            for (int i = 0; i < CHIPS.length; i++) {
                if (mx >= chipX[i] && mx < chipX[i] + chipW[i]) { chip = i; sChip = i; refilter(); return true; }
            }
        }
        if (list.mouseClicked(mx, my, b)) return true;

        // ingredient / output slots
        for (int i = 0; i < hitN; i++) {
            if (mx >= hitX[i] && mx < hitX[i] + SLOT && my >= hitY[i] && my < hitY[i] + SLOT) { open(cat.ids[hitIdx[i]], true, true); return true; }
        }
        // line lists
        if (selIdx >= 0 && !calc && tab != T_RECIPES) {
            Lines l = tab == T_OBTAIN ? obtain : tab == T_USED ? used : info;
            int i = l.hit(x + 172, y + 106, 282, 128, mx, my);
            if (i >= 0) {
                if (l.recipeId[i] != null && l.target[i] >= 0) { String rid = l.recipeId[i]; open(cat.ids[l.target[i]], true, true); selectRecipe(rid); }
                else if (l.target[i] >= 0) open(cat.ids[l.target[i]], true, true);
                return true;
            }
        }
        if (selIdx >= 0 && calc) {
            int i = calcLines.hit(x + 172, y + 168, 282, 80, mx, my);
            if (i >= 0 && calcLines.target[i] >= 0) { open(cat.ids[calcLines.target[i]], true, true); return true; }
        }
        return false;
    }

    private void selectRecipe(String rid) {
        for (int i = 0; i < recipes.length; i++) if (recipes[i].id.equals(rid)) { rIdx = i; buildRecipeView(); break; }
        tab = T_RECIPES; sTab = T_RECIPES;
    }

    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean any = list.mouseReleased(mx, my, b);
        for (int i = 0; i < buttons.size(); i++) any |= buttons.get(i).mouseReleased(mx, my, b);
        return any;
    }

    @Override public boolean mouseDragged(int mx, int my, int b) { return list.mouseDragged(mx, my, b); }

    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (snap == null) return false;
        int dir = amount < 0 ? 1 : -1;
        if (list.contains(mx, my)) return list.mouseScrolled(mx, my, amount);
        if (selIdx >= 0 && mx >= x + 166) {
            if (calc) { calcLines.scroll(dir, 80); return true; }
            if (tab == T_OBTAIN) { obtain.scroll(dir, 128); return true; }
            if (tab == T_USED) { used.scroll(dir, 128); return true; }
            if (tab == T_INFO) { info.scroll(dir, 128); return true; }
            if (tab == T_RECIPES && recipes.length > 1) { stepRecipe(dir); return true; }
        }
        return false;
    }

    @Override public boolean capturesKeys() { return searchFocused; }
    @Override public boolean consumesEscape() { return searchFocused; }

    @Override public boolean keyPressed(int key) {
        if (snap == null) return false;
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { focusSearch(false); return true; }
            return search.keyPressed(key);
        }
        if (key == GLFW.GLFW_KEY_SLASH || (key == GLFW.GLFW_KEY_F && Modifiers.ctrl)) { focusSearch(true); return true; }
        if (calc && key == GLFW.GLFW_KEY_BACKSPACE) { setQty(calcQty / 10); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE) { if (Modifiers.shift) goForward(); else goBack(); return true; }
        if (key == GLFW.GLFW_KEY_F) { toggleFavSelected(); return true; }
        if (key == GLFW.GLFW_KEY_C) { toggleCalc(); return true; }
        if (key == GLFW.GLFW_KEY_LEFT) { stepRecipe(-1); return true; }
        if (key == GLFW.GLFW_KEY_RIGHT) { stepRecipe(1); return true; }
        return list.keyPressed(key);
    }

    @Override public boolean charTyped(int cp) {
        if (snap == null) return false;
        if (searchFocused) return search.charTyped(cp);
        if (calc && cp >= '0' && cp <= '9') {
            int d = cp - '0';
            calcQty = Math.max(1, Math.min(99999, calcTyping ? calcQty * 10 + d : d));
            calcTyping = true;
            requestCalc();
            return true;
        }
        return false;
    }

    @Override public List<Widget> hoverables() { return hover; }
}
