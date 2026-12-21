package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.map.CloudField;
import dev.pipboy.pixelated.map.MapSampler;
import dev.pipboy.pixelated.skin.SkinTex;
import dev.pipboy.pixelated.map.MapStore;
import dev.pipboy.pixelated.map.WorldKey;
import net.minecraft.resources.Identifier;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.TextField;
import dev.pipboy.pixelated.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.util.List;

/** Local coordinate map with persisted waypoints, tracking and a simple chunk-grid overview. */
public final class MapPage extends Page {
    private final TextField name = new TextField(x + 302, y + 39, 144, "Waypoint name");
    private final Button add = new Button(x + 302, y + 57, 70, 15, "ADD HERE", this::addHere);
    private final Button track = new Button(x + 376, y + 57, 70, 15, "TRACK", this::trackSelected);
    private final Button rename = new Button(x + 302, y + 76, 70, 15, "RENAME", this::renameSelected);
    private final Button color = new Button(x + 376, y + 76, 70, 15, "COLOR", this::colorSelected);
    private final Button hide = new Button(x + 302, y + 95, 70, 15, "HIDE", this::toggleSelected);
    private final Button delete = new Button(x + 376, y + 95, 70, 15, "DELETE", () -> confirm("wp", this::deleteSelected));
    private final Button recenter = new Button(x + 302, y + 224, 70, 15, "RECENTER", () -> { panX = 0; panZ = 0; });
    private final Button servers = new Button(x + 376, y + 224, 70, 15, "SERVERS", () -> { serversView = true; srvSel = -1; refreshServers(); });
    // SERVERS view
    private final Button delWps = new Button(x + 302, y + 160, 144, 15, "DELETE WAYPOINTS", () -> confirm("srvwp", this::deleteServerWaypoints));
    private final Button delMap = new Button(x + 302, y + 179, 144, 15, "DELETE MAP MEMORY", () -> confirm("srvmap", this::deleteServerMap));
    private final Button back = new Button(x + 302, y + 224, 144, 15, "BACK", () -> { serversView = false; confirmId = ""; });
    private final Button zoomIn = new Button(x + 16, y + 29, 14, 13, "+", () -> zoom = Math.max(1, zoom - 1));
    private final Button zoomOut = new Button(x + 16, y + 44, 14, 13, "-", () -> zoom = Math.min(ZMAX, zoom + 1));
    private final Button locate = new Button(x + 16, y + 59, 22, 13, "ME", () -> { panX = 0; panZ = 0; });
    { locate.tooltip = "Jump to your position (C or Home)."; }
    private static final int ZMAX = 6;
    private boolean drawerOpen;
    private int drawerOffset;
    private static final int DRAW_X = 132, DRAW_W = 150, ROW_H = 30, DRAW_ROWS = 6;
    private static final int[] PALETTE = {0xFF3FBF5C, 0xFFE0B040, 0xFF5CC8E0, 0xFFE05C5C, 0xFFB080E0, 0xFFE0E0E0};
    private boolean serversView;
    private int srvSel = -1, srvOffset;
    private java.util.List<String> srvKeys = new java.util.ArrayList<>();
    private java.util.Map<String, Long> srvBytes = new java.util.HashMap<>();
    private String confirmId = ""; private long confirmUntil;
    private boolean renaming;
    private static final MapSampler sampler = new MapSampler();
    public static void releaseTexture() { sampler.release(); }

    /** Compact map for the inventory panel: same sampler and texture as the MAP tab, fixed zoom, no overlays except waypoints and you. */
    public static void drawMini(Canvas c, int x, int y, int size) {
        LocalPlayer p = Minecraft.getInstance().player;
        var level = Minecraft.getInstance().level;
        c.fill(x, y, size, size, Theme.BG);
        if (p == null || level == null) { c.textCentered("NO WORLD DATA", x + size / 2, y + size / 2, Theme.C2); return; }
        sampler.setMemory(MapStore.memory()); sampler.tick(level, p.getX(), p.getZ(), (int) p.getY(), 0, 0, 0);
        Identifier tex = sampler.texture();
        int ts = MapSampler.CELLS * MapSampler.SCALE;
        if (tex == null) { c.textCentered("MAPPING...", x + size / 2, y + size / 2, Theme.C2); return; }
        int off = (ts - size) / 2;
        { int B = 6, n = size / B; long ms = System.currentTimeMillis(); for (int gy = 0; gy < n; gy++) for (int gx = 0; gx < n; gx++) { int lv = CloudField.level(gx, gy, ms, !PipConfig.get().reducedMotion); if (lv > 0) c.fill(x + gx * B, y + gy * B, B, B, lv == 1 ? Theme.C0 : Theme.C1); } }
        c.texture(tex, x - off, y - off, ts, ts);     // centre crop; the panel clips by drawing the frame over the overflow
        int bpc = Math.max(1, sampler.blocksPerCell()), sc = MapSampler.SCALE;
        double ox = x + size / 2.0 - sampler.centerX() / (double) bpc * sc, oz = y + size / 2.0 - sampler.centerZ() / (double) bpc * sc;
        String dim = p.level().dimension().identifier().toString();
        String wk = WorldKey.current();
        for (PipConfig.WaypointEntry wp : PipConfig.get().waypoints) {
            if (!dim.equals(wp.dimension) || !wp.visible || !(wp.server.isEmpty() || wp.server.equals(wk))) continue;
            int wx = (int) (ox + wp.x / (double) bpc * sc), wy = (int) (oz + wp.z / (double) bpc * sc);
            if (wx > x + 2 && wx < x + size - 3 && wy > y + 2 && wy < y + size - 3) c.fill(wx - 2, wy - 2, 5, 5, wp.name.equals(PipConfig.get().trackedWaypoint) ? Theme.AMBER_CAUTION : Theme.HI);
        }
        int ax = (int) (ox + p.getX() / bpc * sc), ay = (int) (oz + p.getZ() / bpc * sc);
        if (ax > x + 6 && ax < x + size - 7 && ay > y + 6 && ay < y + size - 7) drawPlayer(c, ax, ay, p);
    }
    private int selected = -1, zoom = 1, offset, panX, panZ, dragX = Integer.MIN_VALUE, dragZ;
    private boolean nameFocused;

    private PipConfig cfg() { return PipConfig.get(); }

    /** Waypoints of the world you are in. Legacy entries (no world yet) are claimed by the first world that gets here. */
    private java.util.List<PipConfig.WaypointEntry> view() {
        String k = WorldKey.current();
        java.util.List<PipConfig.WaypointEntry> out = new java.util.ArrayList<>();
        boolean claimed = false;
        for (PipConfig.WaypointEntry w : cfg().waypoints) {
            if (w.server == null) w.server = "";
            if (w.server.isEmpty() && !k.equals("unknown")) { w.server = k; claimed = true; }
            if (w.server.equals(k) || w.server.isEmpty()) out.add(w);
        }
        if (claimed) PipConfig.markDirty();
        return out;
    }
    private PipConfig.WaypointEntry sel(java.util.List<PipConfig.WaypointEntry> v) { return selected >= 0 && selected < v.size() ? v.get(selected) : null; }

    private void confirm(String id, Runnable action) {
        long now = System.currentTimeMillis();
        if (id.equals(confirmId) && now < confirmUntil) { confirmId = ""; action.run(); }
        else { confirmId = id; confirmUntil = now + 3000; }
    }
    private boolean confirming(String id) { return id.equals(confirmId) && System.currentTimeMillis() < confirmUntil; }

    private void addHere() {
        LocalPlayer p = Minecraft.getInstance().player;
        java.util.List<PipConfig.WaypointEntry> v = view();
        if (p == null || cfg().waypoints.size() >= 500 || v.size() >= 200) return;
        PipConfig.WaypointEntry w = new PipConfig.WaypointEntry();
        String custom = name.text.toString().trim();
        w.name = custom.isEmpty() ? "Waypoint " + (v.size() + 1) : custom;
        w.x = (int) Math.floor(p.getX());
        w.y = (int) Math.floor(p.getY());
        w.z = (int) Math.floor(p.getZ());
        w.dimension = p.level().dimension().identifier().toString();
        w.server = WorldKey.current();
        w.color = PALETTE[v.size() % PALETTE.length];
        cfg().waypoints.add(w);
        selected = v.size();
        name.clear();
        PipConfig.markDirty();
    }

    private void trackSelected() {
        PipConfig.WaypointEntry w = sel(view());
        if (w == null) return;
        cfg().trackedWaypoint = w.name.equals(cfg().trackedWaypoint) ? "" : w.name;
        PipConfig.markDirty();
    }

    private void renameSelected() {
        PipConfig.WaypointEntry w = sel(view());
        String n = name.text.toString().trim();
        if (w == null || n.isEmpty()) return;
        if (w.name.equals(cfg().trackedWaypoint)) cfg().trackedWaypoint = n;
        w.name = n; name.clear(); renaming = false; PipConfig.markDirty();
    }

    private void colorSelected() {
        PipConfig.WaypointEntry w = sel(view());
        if (w == null) return;
        int i = 0; for (int k = 0; k < PALETTE.length; k++) if (PALETTE[k] == w.color) i = k;
        w.color = PALETTE[(i + 1) % PALETTE.length]; PipConfig.markDirty();
    }

    private void toggleSelected() {
        PipConfig.WaypointEntry w = sel(view());
        if (w == null) return;
        w.visible = !w.visible; PipConfig.markDirty();
    }

    private void deleteSelected() {
        PipConfig.WaypointEntry w = sel(view());
        if (w == null) return;
        if (w.name.equals(cfg().trackedWaypoint)) cfg().trackedWaypoint = "";
        cfg().waypoints.remove(w);
        selected = Math.min(selected, view().size() - 1);
        PipConfig.markDirty();
    }

    // ---- SERVERS view
    private void refreshServers() {
        java.util.TreeSet<String> keys = new java.util.TreeSet<>();
        for (PipConfig.WaypointEntry w : cfg().waypoints) if (w.server != null && !w.server.isEmpty()) keys.add(w.server);
        srvBytes = new java.util.HashMap<>(MapStore.saved());
        keys.addAll(srvBytes.keySet());
        srvKeys = new java.util.ArrayList<>(keys);
        srvSel = Math.min(srvSel, srvKeys.size() - 1);
    }
    private int wpCount(String k) { int n = 0; for (PipConfig.WaypointEntry w : cfg().waypoints) if (k.equals(w.server)) n++; return n; }
    private void deleteServerWaypoints() {
        if (srvSel < 0 || srvSel >= srvKeys.size()) return;
        String k = srvKeys.get(srvSel);
        cfg().waypoints.removeIf(w -> k.equals(w.server));
        if (cfg().trackedWaypoint != null && cfg().waypoints.stream().noneMatch(w -> w.name.equals(cfg().trackedWaypoint))) cfg().trackedWaypoint = "";
        PipConfig.markDirty(); selected = -1; refreshServers();
    }
    private void deleteServerMap() {
        if (srvSel < 0 || srvSel >= srvKeys.size()) return;
        MapStore.delete(srvKeys.get(srvSel)); sampler.release(); refreshServers();
    }
    private static String kb(long b) { return b < 1024 ? b + " B" : b < 1048576 ? (b / 1024) + " KB" : String.format(java.util.Locale.ROOT, "%.1f MB", b / 1048576.0); }
    private static String dimTag(String d) { return d.endsWith("overworld") ? "OW" : d.endsWith("the_nether") ? "NE" : d.endsWith("the_end") ? "EN" : "??"; }

    /** Animated pixel clouds over areas with no data. The map texture is transparent there, so this is drawn first. Chunky 4x4 cloud pixels, merged into runs. */
    private void drawClouds(Canvas c, int tx, int ty, int ts) {
        PipConfig pc = cfg();
        boolean anim = !pc.reducedMotion && !pc.performanceMode;
        int B = pc.performanceMode ? 6 : 4, n = ts / B;
        long ms = System.currentTimeMillis();
        for (int gy = 0; gy < n; gy++) {
            int runStart = 0, runLevel = -1;
            for (int gx = 0; gx <= n; gx++) {
                int lv = gx < n ? CloudField.level(gx, gy, ms, anim) : -2;
                if (lv != runLevel) {
                    if (runLevel > 0) c.fill(tx + runStart * B, ty + gy * B, (gx - runStart) * B, B, runLevel == 1 ? Theme.C0 : Theme.C1);
                    runStart = gx; runLevel = lv;
                }
            }
        }
    }

    /** The player on the map: their skin face (with hat layer) in a dark frame and a small pip showing where they look. Falls back to an arrow. */
    private static void drawPlayer(Canvas c, int ax, int ay, LocalPlayer p) {
        Identifier skin = SkinTex.texture(p);
        double yaw = Math.toRadians(p.getYRot());
        int px = ax + (int) Math.round(-Math.sin(yaw) * 8), py = ay + (int) Math.round(Math.cos(yaw) * 8);
        c.fill(ax - 5, ay - 5, 10, 10, 0xFF000000);
        if (skin != null) {
            c.skin(skin, ax - 4, ay - 4, 8, 8, 8f, 8f, 8, 8, 0xFFFFFFFF);       // face
            c.skin(skin, ax - 4, ay - 4, 8, 8, 40f, 8f, 8, 8, 0xFFFFFFFF);      // hat layer
        } else c.icon(Icon.ARROW_U, ax - 4, ay - 4, Theme.HI);
        c.fill(px - 1, py - 1, 3, 3, 0xFF000000); c.px(px, py, Theme.HI);
    }

    private void drawMarker(Canvas c, int cx, int cy, int col, boolean tracked) {
        int outer = tracked ? Theme.AMBER_CAUTION : 0xFF000000;
        for (int d = -3; d <= 3; d++) { int wv = 3 - Math.abs(d); c.fill(cx - wv, cy + d, 2 * wv + 1, 1, outer); }
        for (int d = -2; d <= 2; d++) { int wv = 2 - Math.abs(d); c.fill(cx - wv, cy + d, 2 * wv + 1, 1, col); }
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 2, w - 8, h - 6, true);
        int mapX = x + 12, mapY = y + 25, mapW = 270, mapH = 222;
        PixelFrame.panel(c, mapX, mapY, mapW, mapH, false);
        LocalPlayer p = Minecraft.getInstance().player;
        java.util.List<PipConfig.WaypointEntry> view = view();
        if (p == null) c.textCentered("NO WORLD DATA", mapX + mapW / 2, mapY + mapH / 2, Theme.C2);
        else {
            var level = Minecraft.getInstance().level;
            if (level != null) { sampler.setMemory(MapStore.memory()); sampler.tick(level, p.getX(), p.getZ(), (int) p.getY(), zoom, panX, panZ); }
            int tx = mapX + (mapW - MapSampler.CELLS * MapSampler.SCALE) / 2, ty = mapY + 3, ts = MapSampler.CELLS * MapSampler.SCALE;
            c.fill(tx, ty, ts, ts, Theme.BG);
            drawClouds(c, tx, ty, ts);
            Identifier tex = sampler.texture();
            if (tex != null) c.texture(tex, tx, ty, ts, ts); else c.textCentered("MAPPING...", tx + ts / 2, ty + ts / 2, Theme.C2);
            int bpc = Math.max(1, sampler.blocksPerCell()), sc = MapSampler.SCALE;
            // world (block) -> screen
            double ox = tx + ts / 2.0 - sampler.centerX() / (double) bpc * sc, oz = ty + ts / 2.0 - sampler.centerZ() / (double) bpc * sc;
            if (cfg().mapGrid || cfg().mapChunks) {
                int minX = sampler.centerX() - ts / 2 / sc * bpc, maxX = sampler.centerX() + ts / 2 / sc * bpc;
                int minZ = sampler.centerZ() - ts / 2 / sc * bpc, maxZ = sampler.centerZ() + ts / 2 / sc * bpc;
                if (cfg().mapChunks && bpc <= 2) for (int bx = Math.floorDiv(minX, 16) * 16; bx <= maxX; bx += 16) { int sx = (int) (ox + bx / (double) bpc * sc); if (sx >= tx && sx < tx + ts) c.vline(sx, ty, ts, 0x50000000 | (Theme.C2 & 0xFFFFFF)); }
                if (cfg().mapChunks && bpc <= 2) for (int bz = Math.floorDiv(minZ, 16) * 16; bz <= maxZ; bz += 16) { int sz = (int) (oz + bz / (double) bpc * sc); if (sz >= ty && sz < ty + ts) c.hline(tx, sz, ts, 0x50000000 | (Theme.C2 & 0xFFFFFF)); }
                if (cfg().mapGrid) {
                    for (int bx = Math.floorDiv(minX, 64) * 64; bx <= maxX; bx += 64) { int sx = (int) (ox + bx / (double) bpc * sc); if (sx >= tx && sx < tx + ts) c.vline(sx, ty, ts, 0x60000000 | (Theme.C3 & 0xFFFFFF)); }
                    for (int bz = Math.floorDiv(minZ, 64) * 64; bz <= maxZ; bz += 64) { int sz = (int) (oz + bz / (double) bpc * sc); if (sz >= ty && sz < ty + ts) c.hline(tx, sz, ts, 0x60000000 | (Theme.C3 & 0xFFFFFF)); }
                }
            }
            String dimension = p.level().dimension().identifier().toString();
            mapTx = tx; mapTy = ty; mapOx = ox; mapOz = oz; mapBpc = bpc;
            if (cfg().mapWaypoints) for (int i = 0; i < view.size(); i++) {
                PipConfig.WaypointEntry wp = view.get(i);
                if (!dimension.equals(wp.dimension) || !wp.visible) continue;
                int wx = (int) (ox + wp.x / (double) bpc * sc), wy = (int) (oz + wp.z / (double) bpc * sc);
                if (wx > tx + 3 && wx < tx + ts - 4 && wy > ty + 3 && wy < ty + ts - 4) {
                    boolean tr = wp.name.equals(cfg().trackedWaypoint);
                    drawMarker(c, wx, wy, wp.color, tr);
                    if (i == selected || tr) {
                        String lab = wp.name.length() > 16 ? wp.name.substring(0, 16) : wp.name;
                        int lw = c.textWidth(lab) + 4, lx = Math.min(wx + 6, tx + ts - lw - 1);
                        c.fill(lx, wy - 4, lw, 10, 0xC0000000); c.text(lab, lx + 2, wy - 3, i == selected ? Theme.HI : Theme.AMBER_CAUTION);
                    }
                }
            }
            int ax = (int) (ox + p.getX() / bpc * sc), ay = (int) (oz + p.getZ() / bpc * sc);
            if (ax > tx + 6 && ax < tx + ts - 7 && ay > ty + 6 && ay < ty + ts - 7) drawPlayer(c, ax, ay, p);
            else { int ex = Math.max(tx + 6, Math.min(tx + ts - 7, ax)), ey = Math.max(ty + 6, Math.min(ty + ts - 7, ay)); c.fill(ex - 2, ey - 2, 5, 5, Theme.HI); }   // off-screen: marker pinned to the edge; press ME
            c.text(dimension.replace("minecraft:", "").toUpperCase(java.util.Locale.ROOT) + "  1:" + bpc, mapX + 6, mapY + mapH - 12, Theme.C2);
            boolean nether = dimension.endsWith("the_nether"), over = dimension.endsWith("overworld");
            if (nether || over) c.text((nether ? "OVERWORLD " : "NETHER ") + (nether ? (int) (p.getX() * 8) + " " + (int) (p.getZ() * 8) : (int) (p.getX() / 8) + " " + (int) (p.getZ() / 8)), mapX + 6, mapY + mapH - 24, Theme.C1);
            c.text("X " + (int) p.getX() + "  Y " + (int) p.getY() + "  Z " + (int) p.getZ(), mapX + mapW - 120, mapY + mapH - 12, Theme.C3);
            // coordinates under the cursor
            if (mx >= tx && mx < tx + ts && my >= ty && my < ty + ts) {
                int bx = (int) Math.floor((mx - ox) / sc * bpc), bz = (int) Math.floor((my - oz) / sc * bpc);
                c.text("CURSOR " + bx + ", " + bz, mapX + mapW - 120, mapY + mapH - 24, Theme.C2);
            }
            c.text(dev.pipboy.pixelated.map.WorldKey.pretty(WorldKey.current()).toUpperCase(java.util.Locale.ROOT), mapX + 6, mapY + mapH - 36, Theme.C1);
        }
        zoomIn.render(c, mx, my); zoomOut.render(c, mx, my); locate.render(c, mx, my);
        c.text("ZOOM " + (ZMAX + 1 - zoom) + "/" + ZMAX, x + 34, y + 33, Theme.C2);
        renderDrawer(c, mx, my, view, p);
        PixelFrame.panel(c, x + 292, y + 25, 154, 222, true);
        if (serversView) renderServers(c, mx, my);
        else {
            c.text("[ WAYPOINTS ]", x + 302, y + 31, Theme.HI);
            PipConfig.WaypointEntry cur = sel(view);
            hide.label = cur != null && !cur.visible ? "SHOW" : "HIDE";
            delete.label = confirming("wp") ? "SURE?" : "DELETE";
            track.label = cur != null && cur.name.equals(cfg().trackedWaypoint) ? "UNTRACK" : "TRACK";
            name.render(c, mx, my);
            add.render(c, mx, my); track.render(c, mx, my); rename.render(c, mx, my); color.render(c, mx, my); hide.render(c, mx, my); delete.render(c, mx, my);
            recenter.render(c, mx, my); servers.render(c, mx, my);
            c.text("THIS WORLD: " + view.size(), x + 302, y + 114, Theme.C2);
            for (int i = 0; i < Math.min(5, view.size()); i++) {
                int idx = i + offset;
                if (idx >= view.size()) break;
                PipConfig.WaypointEntry wp = view.get(idx);
                int yy = y + 124 + i * 17;
                if (idx == selected) c.fill(x + 300, yy - 1, 138, 15, Theme.C0);
                c.fill(x + 303, yy + 3, 5, 5, wp.color);
                String d = "";
                if (p != null && p.level().dimension().identifier().toString().equals(wp.dimension)) d = (int) Math.sqrt(Math.pow(wp.x - p.getX(), 2) + Math.pow(wp.z - p.getZ(), 2)) + "M"; else d = dimTag(wp.dimension);
                String label = wp.name; int maxW = 138 - 16 - c.textWidth(d) - 6;
                while (label.length() > 3 && c.textWidth(label) > maxW) label = label.substring(0, label.length() - 1);
                int col = !wp.visible ? Theme.C1 : idx == selected ? Theme.HI : Theme.C3;
                c.text((wp.name.equals(cfg().trackedWaypoint) ? ">" : "") + label, x + 311, yy + 2, col);
                c.text(d, x + 436 - c.textWidth(d), yy + 2, Theme.C2);
            }
            if (view.isEmpty()) c.text("NONE YET. WALK SOMEWHERE", x + 302, y + 130, Theme.C1);
            if (p != null && !cfg().trackedWaypoint.isEmpty()) {
                for (PipConfig.WaypointEntry wp : view) {
                    if (wp.name.equals(cfg().trackedWaypoint) && wp.dimension.equals(p.level().dimension().identifier().toString())) {
                        double d = Math.sqrt(Math.pow(wp.x - p.getX(), 2) + Math.pow(wp.y - p.getY(), 2) + Math.pow(wp.z - p.getZ(), 2));
                        c.text("TRACK " + wp.name + "  " + (int) d + "M", x + 12, y + h - 18, Theme.AMBER_CAUTION);
                        break;
                    }
                }
            }
        }
        c.text(serversView ? "SERVERS: CLICK ONE, THEN DELETE" : "WHEEL ZOOM  DRAG PAN  CLICK PIN SELECTS", x + 292, y + 263, Theme.C1);
    }

    /** Slide-out list over the right side of the map: coordinates, EDIT and DEL per waypoint. */
    private void renderDrawer(Canvas c, int mx, int my, java.util.List<PipConfig.WaypointEntry> view, LocalPlayer p) {
        int tabX = drawerOpen ? x + DRAW_X - 11 : x + 282 - 11, tabY = y + 120;
        c.fill(tabX, tabY, 11, 34, Theme.BG); c.outline(tabX, tabY, 11, 34, Theme.C2);
        c.icon(drawerOpen ? Icon.ARROW_R : Icon.ARROW_L, tabX + 2, tabY + 13, Theme.HI);
        if (!drawerOpen) return;
        int dx = x + DRAW_X, dy = y + 25;
        c.fill(dx, dy, DRAW_W, 222, 0xF0000000 | (Theme.BG & 0xFFFFFF)); c.outline(dx, dy, DRAW_W, 222, Theme.C2);
        c.text("[ WAYPOINTS " + view.size() + " ]", dx + 6, dy + 5, Theme.HI);
        for (int i = 0; i < DRAW_ROWS; i++) {
            int idx = i + drawerOffset; if (idx >= view.size()) break;
            PipConfig.WaypointEntry wp = view.get(idx);
            int ry = dy + 18 + i * ROW_H;
            if (idx == selected) c.fill(dx + 3, ry - 1, DRAW_W - 6, ROW_H - 2, Theme.C0);
            c.fill(dx + 6, ry + 3, 5, 5, wp.color);
            String nm = wp.name; while (nm.length() > 3 && c.textWidth(nm) > DRAW_W - 24) nm = nm.substring(0, nm.length() - 1);
            c.text(nm, dx + 15, ry + 2, wp.visible ? (idx == selected ? Theme.HI : Theme.C3) : Theme.C1);
            c.text(wp.x + " " + wp.y + " " + wp.z + " " + dimTag(wp.dimension), dx + 15, ry + 12, Theme.C2);
            boolean confirmDel = confirming("dr" + idx);
            drawMini(c, mx, my, dx + DRAW_W - 70, ry + 18, 30, "EDIT", false);
            drawMini(c, mx, my, dx + DRAW_W - 36, ry + 18, 30, confirmDel ? "SURE?" : "DEL", confirmDel);
        }
        if (view.isEmpty()) c.text("NO WAYPOINTS IN THIS WORLD", dx + 6, dy + 24, Theme.C1);
        if (view.size() > DRAW_ROWS) c.text("WHEEL SCROLLS", dx + 6, dy + 210, Theme.C1);
    }
    private void drawMini(Canvas c, int mx, int my, int bx, int by, int bw, String label, boolean warn) {
        boolean hov = mx >= bx && mx < bx + bw && my >= by && my < by + 11;
        c.fill(bx, by, bw, 11, hov ? Theme.C1 : Theme.C0); c.outline(bx, by, bw, 11, warn ? Theme.AMBER_CAUTION : Theme.C2);
        c.text(label, bx + (bw - c.textWidth(label)) / 2, by + 2, warn ? Theme.AMBER_CAUTION : Theme.HI);
    }

    /** True when the click was inside the drawer or its tab. */
    private boolean drawerClick(int mx, int my, int b) {
        int tabX = drawerOpen ? x + DRAW_X - 11 : x + 282 - 11, tabY = y + 120;
        if (b == 0 && mx >= tabX && mx < tabX + 11 && my >= tabY && my < tabY + 34) { drawerOpen = !drawerOpen; return true; }
        if (!drawerOpen) return false;
        int dx = x + DRAW_X, dy = y + 25;
        if (mx < dx || mx >= dx + DRAW_W || my < dy || my >= dy + 222) return false;
        java.util.List<PipConfig.WaypointEntry> view = view();
        for (int i = 0; i < DRAW_ROWS; i++) {
            int idx = i + drawerOffset; if (idx >= view.size()) break;
            int ry = dy + 18 + i * ROW_H;
            if (my < ry - 1 || my >= ry + ROW_H - 2) continue;
            PipConfig.WaypointEntry wp = view.get(idx);
            if (my >= ry + 18 && my < ry + 29 && mx >= dx + DRAW_W - 70 && mx < dx + DRAW_W - 40) {            // EDIT: put the name in the field, Enter renames
                selected = idx; name.setText(wp.name); nameFocused = true; name.setFocused(true); renaming = true; return true;
            }
            if (my >= ry + 18 && my < ry + 29 && mx >= dx + DRAW_W - 36 && mx < dx + DRAW_W - 6) { selected = idx; confirm("dr" + idx, this::deleteSelected); return true; }
            selected = idx;
            var pl = Minecraft.getInstance().player;                                                              // row click: select and center the map on it
            if (pl != null) { panX = wp.x - (int) Math.floor(pl.getX()); panZ = wp.z - (int) Math.floor(pl.getZ()); }
            return true;
        }
        return true;
    }

    private int mapTx, mapTy, mapBpc = 1; private double mapOx, mapOz;

    private void renderServers(Canvas c, int mx, int my) {
        c.text("[ SERVERS / WORLDS ]", x + 302, y + 31, Theme.HI);
        for (int i = 0; i < Math.min(6, srvKeys.size()); i++) {
            int idx = i + srvOffset; if (idx >= srvKeys.size()) break;
            String k = srvKeys.get(idx); int yy = y + 41 + i * 17;
            if (idx == srvSel) c.fill(x + 300, yy - 1, 138, 15, Theme.C0);
            String label = WorldKey.pretty(k).toUpperCase(java.util.Locale.ROOT);
            while (label.length() > 3 && c.textWidth(label) > 128) label = label.substring(0, label.length() - 1);
            c.text((k.equals(WorldKey.current()) ? "*" : "") + label, x + 304, yy + 2, idx == srvSel ? Theme.HI : Theme.C3);
        }
        if (srvKeys.isEmpty()) c.text("NOTHING SAVED YET", x + 302, y + 50, Theme.C1);
        if (srvSel >= 0 && srvSel < srvKeys.size()) {
            String k = srvKeys.get(srvSel);
            c.text(wpCount(k) + " WAYPOINTS", x + 302, y + 146, Theme.C2);
            c.text("MAP " + kb(srvBytes.getOrDefault(k, 0L)), x + 380, y + 146, Theme.C2);
        } else c.text("SELECT A SERVER ABOVE", x + 302, y + 146, Theme.C1);
        boolean ok = srvSel >= 0 && srvSel < srvKeys.size();
        delWps.enabled = ok; delMap.enabled = ok;
        delWps.label = confirming("srvwp") ? "SURE? CLICK AGAIN" : "DELETE WAYPOINTS";
        delMap.label = confirming("srvmap") ? "SURE? CLICK AGAIN" : "DELETE MAP MEMORY";
        delWps.render(c, mx, my); delMap.render(c, mx, my); back.render(c, mx, my);
        c.text("* = YOU ARE HERE", x + 302, y + 205, Theme.C1);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (!serversView || mx < x + 290) { if (zoomIn.mouseClicked(mx, my, b) || zoomOut.mouseClicked(mx, my, b) || locate.mouseClicked(mx, my, b)) return true; if (drawerClick(mx, my, b)) return true; }
        if (serversView) {
            if (delWps.mouseClicked(mx, my, b) || delMap.mouseClicked(mx, my, b) || back.mouseClicked(mx, my, b)) return true;
            if (mx >= x + 300 && mx < x + 440 && my >= y + 41 && my < y + 41 + 6 * 17) { int i = srvOffset + (my - (y + 41)) / 17; if (i < srvKeys.size()) { srvSel = i; confirmId = ""; } return true; }
            return false;
        }
        if (name.mouseClicked(mx, my, b)) { nameFocused = true; name.setFocused(true); return true; }
        nameFocused = false; name.setFocused(false);
        if (add.mouseClicked(mx, my, b) || track.mouseClicked(mx, my, b) || rename.mouseClicked(mx, my, b) || color.mouseClicked(mx, my, b) || hide.mouseClicked(mx, my, b)
                || delete.mouseClicked(mx, my, b) || recenter.mouseClicked(mx, my, b) || servers.mouseClicked(mx, my, b)) return true;
        if (mx >= x + 12 && mx < x + 282 && my >= y + 25 && my < y + 247 && b == 0) {
            java.util.List<PipConfig.WaypointEntry> v = view();       // click on a pin = select it
            var pl = Minecraft.getInstance().player;
            if (pl != null) for (int i = 0; i < v.size(); i++) {
                PipConfig.WaypointEntry wp = v.get(i);
                if (!wp.visible || !wp.dimension.equals(pl.level().dimension().identifier().toString())) continue;
                int wx = (int) (mapOx + wp.x / (double) mapBpc * MapSampler.SCALE), wy = (int) (mapOz + wp.z / (double) mapBpc * MapSampler.SCALE);
                if (Math.abs(mx - wx) <= 4 && Math.abs(my - wy) <= 4) { selected = i; offset = Math.max(0, Math.min(Math.max(0, v.size() - 5), i - 2)); return true; }
            }
            dragX = mx; dragZ = my; return true;
        }
        int listY = y + 124;
        if (mx >= x + 300 && mx < x + 440 && my >= listY && my < listY + 5 * 17) {
            int i = offset + (my - listY) / 17;
            if (i < view().size()) { selected = i; return true; }
        }
        return false;
    }

    @Override public boolean mouseDragged(int mx, int my, int b) {
        if (dragX == Integer.MIN_VALUE) return false;
        int bpc = Math.max(1, sampler.blocksPerCell());
        panX -= (mx - dragX) / MapSampler.SCALE * bpc; panZ -= (my - dragZ) / MapSampler.SCALE * bpc;
        if (Math.abs(mx - dragX) >= MapSampler.SCALE) dragX = mx;
        if (Math.abs(my - dragZ) >= MapSampler.SCALE) dragZ = my;
        return true;
    }
    /** From search: select the waypoint with this name and center the map on it. */
    @Override public void onNav(String arg) {
        java.util.List<PipConfig.WaypointEntry> v = view();
        for (int i = 0; i < v.size(); i++) if (v.get(i).name.equals(arg)) {
            selected = i; offset = Math.max(0, Math.min(Math.max(0, v.size() - 5), i - 2));
            var pl = Minecraft.getInstance().player; PipConfig.WaypointEntry wp = v.get(i);
            if (pl != null) { panX = wp.x - (int) Math.floor(pl.getX()); panZ = wp.z - (int) Math.floor(pl.getZ()); }
            return;
        }
    }
    @Override public void onShow() { dragX = Integer.MIN_VALUE; serversView = false; confirmId = ""; MapStore.flush(); }
    @Override public boolean mouseReleased(int mx, int my, int b) {
        dragX = Integer.MIN_VALUE;
        boolean r = false;
        for (Button bt : new Button[]{zoomIn, zoomOut, locate, add, track, rename, color, hide, delete, recenter, servers, delWps, delMap, back}) r |= bt.mouseReleased(mx, my, b);
        return r;
    }
    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (serversView) { srvOffset = Math.max(0, Math.min(Math.max(0, srvKeys.size() - 6), srvOffset - (int) Math.signum(amount))); return true; }
        if (drawerOpen && mx >= x + DRAW_X && mx < x + 282) { drawerOffset = Math.max(0, Math.min(Math.max(0, view().size() - DRAW_ROWS), drawerOffset - (int) Math.signum(amount))); return true; }
        if (mx < x + 290) zoom = Math.max(1, Math.min(ZMAX, zoom + (amount < 0 ? 1 : -1)));
        else offset = Math.max(0, Math.min(Math.max(0, view().size() - 5), offset - (int) Math.signum(amount)));
        return true;
    }
    @Override public boolean capturesKeys() { return nameFocused && !serversView; }
    @Override public boolean keyPressed(int key) {
        if (nameFocused) {
            if (key == 257 || key == 335) { if (selected >= 0 && !name.text.toString().isBlank() && renaming) renameSelected(); else addHere(); renaming = false; nameFocused = false; name.setFocused(false); return true; }
            return name.keyPressed(key);
        }
        if (key == 67 || key == 268) { panX = 0; panZ = 0; return true; }                  // C / Home: jump to me
        if (key == 61 || key == 334) { zoom = Math.max(1, zoom - 1); return true; }      // = / numpad +
        if (key == 45 || key == 333) { zoom = Math.min(ZMAX, zoom + 1); return true; }      // - / numpad -
        return false;
    }
    @Override public boolean charTyped(int cp) { return nameFocused && name.charTyped(cp); }
    @Override public List<Widget> hoverables() { return serversView ? List.of(delWps, delMap, back) : List.of(zoomIn, zoomOut, locate, name, add, track, rename, color, hide, delete, recenter, servers); }
}
