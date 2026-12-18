package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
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
    private final Button add = new Button(x + 302, y + 57, 68, 15, "ADD HERE", this::addHere);
    private final Button track = new Button(x + 374, y + 57, 72, 15, "TRACK", this::trackSelected);
    private final Button delete = new Button(x + 302, y + 76, 144, 15, "DELETE SELECTED", this::deleteSelected);
    private final Button recenter = new Button(x + 302, y + 95, 144, 15, "RECENTER", () -> zoom = 1);
    private int selected = -1, zoom = 1, offset;
    private boolean nameFocused;

    private PipConfig cfg() { return PipConfig.get(); }

    private void addHere() {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || cfg().waypoints.size() >= 200) return;
        PipConfig.WaypointEntry w = new PipConfig.WaypointEntry();
        String custom = name.text.toString().trim();
        w.name = custom.isEmpty() ? "Waypoint " + (cfg().waypoints.size() + 1) : custom;
        w.x = (int) Math.floor(p.getX());
        w.y = (int) Math.floor(p.getY());
        w.z = (int) Math.floor(p.getZ());
        w.dimension = p.level().dimension().identifier().toString();
        cfg().waypoints.add(w);
        selected = cfg().waypoints.size() - 1;
        name.clear();
        PipConfig.markDirty();
    }

    private void trackSelected() {
        if (selected < 0 || selected >= cfg().waypoints.size()) return;
        cfg().trackedWaypoint = cfg().waypoints.get(selected).name;
        PipConfig.markDirty();
    }

    private void deleteSelected() {
        if (selected < 0 || selected >= cfg().waypoints.size()) return;
        String n = cfg().waypoints.get(selected).name;
        cfg().waypoints.remove(selected);
        if (n.equals(cfg().trackedWaypoint)) cfg().trackedWaypoint = "";
        selected = Math.min(selected, cfg().waypoints.size() - 1);
        PipConfig.markDirty();
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 2, w - 8, h - 6, true);
        int mapX = x + 12, mapY = y + 25, mapW = 270, mapH = 222;
        PixelFrame.panel(c, mapX, mapY, mapW, mapH, false);
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) c.textCentered("NO WORLD DATA", mapX + mapW / 2, mapY + mapH / 2, Theme.C2);
        else {
            c.text("DIMENSION: " + p.level().dimension().identifier(), mapX + 8, mapY + 8, Theme.C2);
            int cx = mapX + mapW / 2, cy = mapY + mapH / 2 + 5;
            int step = 18 / zoom;
            for (int i = -6; i <= 6; i++) {
                c.vline(cx + i * step, mapY + 25, mapH - 34, Theme.C0);
                c.hline(mapX + 8, cy + i * step, mapW - 16, Theme.C0);
            }
            c.icon(Icon.ARROW_U, cx - 4, cy - 4, Theme.HI);
            c.text("YOU  " + (int) p.getX() + " / " + (int) p.getZ(), mapX + 8, mapY + mapH - 18, Theme.C3);
            String dimension = p.level().dimension().identifier().toString();
            for (int i = 0; i < cfg().waypoints.size(); i++) {
                PipConfig.WaypointEntry wp = cfg().waypoints.get(i);
                if (!dimension.equals(wp.dimension)) continue;
                int dx = (int) ((wp.x - p.getX()) / (double) (16 * zoom) * step);
                int dz = (int) ((wp.z - p.getZ()) / (double) (16 * zoom) * step);
                int wx = cx + dx, wy = cy + dz;
                if (wx > mapX + 5 && wx < mapX + mapW - 8 && wy > mapY + 24 && wy < mapY + mapH - 24)
                    c.fill(wx - 2, wy - 2, 5, 5, wp.name.equals(cfg().trackedWaypoint) ? Theme.AMBER_CAUTION : Theme.C3);
            }
        }
        PixelFrame.panel(c, x + 292, y + 25, 154, 222, true);
        c.text("[ WAYPOINTS ]", x + 302, y + 31, Theme.HI);
        name.render(c, mx, my);
        add.render(c, mx, my); track.render(c, mx, my); delete.render(c, mx, my); recenter.render(c, mx, my);
        int count = cfg().waypoints.size();
        for (int i = 0; i < Math.min(7, count); i++) {
            int idx = i + offset;
            if (idx >= count) break;
            PipConfig.WaypointEntry wp = cfg().waypoints.get(idx);
            int yy = y + 120 + i * 17;
            if (idx == selected) c.fill(x + 300, yy - 1, 138, 15, Theme.C0);
            String label = (wp.name.equals(cfg().trackedWaypoint) ? "[>] " : "[ ] ") + wp.name;
            if (label.length() > 22) label = label.substring(0, 19) + "...";
            c.text(label, x + 304, yy + 2, idx == selected ? Theme.HI : Theme.C3);
        }
        if (p != null && !cfg().trackedWaypoint.isEmpty()) {
            for (PipConfig.WaypointEntry wp : cfg().waypoints) {
                if (wp.name.equals(cfg().trackedWaypoint) && wp.dimension.equals(p.level().dimension().identifier().toString())) {
                    double d = Math.sqrt(Math.pow(wp.x - p.getX(), 2) + Math.pow(wp.y - p.getY(), 2) + Math.pow(wp.z - p.getZ(), 2));
                    c.text("TRACK " + wp.name + "  " + (int) d + "M", x + 12, y + h - 18, Theme.AMBER_CAUTION);
                    break;
                }
            }
        }
        c.text("WHEEL: ZOOM " + zoom + "X   MAX 200 WAYPOINTS", x + 292, y + 263, Theme.C1);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (name.mouseClicked(mx, my, b)) { nameFocused = true; name.setFocused(true); return true; }
        nameFocused = false; name.setFocused(false);
        if (add.mouseClicked(mx, my, b) || track.mouseClicked(mx, my, b) || delete.mouseClicked(mx, my, b) || recenter.mouseClicked(mx, my, b)) return true;
        int listY = y + 120;
        if (mx >= x + 300 && mx < x + 440 && my >= listY && my < listY + 7 * 17) {
            int i = offset + (my - listY) / 17;
            if (i < cfg().waypoints.size()) { selected = i; return true; }
        }
        return false;
    }

    @Override public boolean mouseReleased(int mx, int my, int b) {
        return add.mouseReleased(mx, my, b) | track.mouseReleased(mx, my, b) | delete.mouseReleased(mx, my, b) | recenter.mouseReleased(mx, my, b);
    }
    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (mx < x + 290) zoom = Math.max(1, Math.min(4, zoom + (amount < 0 ? 1 : -1)));
        else offset = Math.max(0, Math.min(Math.max(0, cfg().waypoints.size() - 7), offset - (int) Math.signum(amount)));
        return true;
    }
    @Override public boolean capturesKeys() { return nameFocused; }
    @Override public boolean keyPressed(int key) {
        if (nameFocused) {
            if (key == 257 || key == 335) { addHere(); nameFocused = false; name.setFocused(false); return true; }
            return name.keyPressed(key);
        }
        return false;
    }
    @Override public boolean charTyped(int cp) { return nameFocused && name.charTyped(cp); }
    @Override public List<Widget> hoverables() { return List.of(name, add, track, delete, recenter); }
}