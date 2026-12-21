package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.guide.GuideArt;
import dev.pipboy.pixelated.guide.GuideData;
import dev.pipboy.pixelated.guide.GuideLive;
import dev.pipboy.pixelated.screen.Nav;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.Widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** GUIDE: chapter list with read marks and search, paged reader, small pixel art, live-data blocks and jump links. */
public final class GuidePage extends Page {
    private static final int ROW = 12, TOC_W = 150;

    private GuideData data;
    private List<Integer> shown = new ArrayList<>();
    private int selected, pageIdx, tocOffset;
    private String search = "";
    private boolean searchOpen;
    private final Button prev, next;
    private final List<Widget> hover = new ArrayList<>();
    /** Link hit boxes for the current frame: x, y, w, h. */
    private final List<int[]> linkBox = new ArrayList<>();
    private final List<GuideData.Link> linkRef = new ArrayList<>();
    private int[] adv;
    private long advAt;

    public GuidePage() {
        prev = new Button(x + TOC_W + 12, y + h - 24, 40, 14, "<", () -> page(-1));
        next = new Button(x + w - 52, y + h - 24, 40, 14, ">", () -> page(1));
        hover.add(prev); hover.add(next);
    }

    private void ensure() {
        if (data != null) return;
        String lang = "en_us";
        try { lang = net.minecraft.client.Minecraft.getInstance().options.languageCode; } catch (Throwable ignored) { /* default */ }
        data = GuideData.load(lang);
        refilter();
    }

    @Override public void onShow() {
        ensure();
        if (selected == 0 && pageIdx == 0) { int i = data.indexOf(PipConfig.get().guideLast); if (i >= 0) select(i); }
    }

    @Override public void onNav(String arg) {
        ensure();
        search = ""; searchOpen = false; refilter();
        int i = data.indexOf(arg);
        if (i >= 0) select(i);
    }

    private void refilter() {
        shown = data.search(search);
        if (!shown.contains(selected) && !shown.isEmpty()) select(shown.get(0));
    }

    private void select(int chapter) {
        selected = Math.max(0, Math.min(data.chapters.size() - 1, chapter));
        pageIdx = 0;
        PipConfig.get().guideLast = data.chapters.get(selected).id;
        int pos = shown.indexOf(selected);
        int rows = Math.max(1, (h - 34) / ROW);
        if (pos >= 0) { if (pos < tocOffset) tocOffset = pos; else if (pos >= tocOffset + rows) tocOffset = pos - rows + 1; }
        adv = null;
    }

    private GuideData.Chapter chapter() { return data.chapters.get(selected); }

    private void page(int d) {
        GuideData.Chapter ch = chapter();
        pageIdx = Math.max(0, Math.min(ch.pages.size() - 1, pageIdx + d));
    }

    private void markRead() {
        GuideData.Chapter ch = chapter();
        if (pageIdx == ch.pages.size() - 1 && !PipConfig.get().guideRead.contains(ch.id)) { PipConfig.get().guideRead.add(ch.id); PipConfig.markDirty(); }
    }

    @Override public void render(Canvas c, int mx, int my) {
        ensure();
        if (data.chapters.isEmpty()) { c.text("GUIDE FILES NOT FOUND", x + 20, y + 20, Theme.WARN); return; }
        linkBox.clear(); linkRef.clear();
        // ---- table of contents
        PixelFrame.panel(c, x + 4, y + 3, TOC_W, h - 8, true);
        c.text("[ CHAPTERS ]  " + PipConfig.get().guideRead.size() + "/" + data.chapters.size(), x + 12, y + 9, Theme.HI);
        int rows = Math.max(1, (h - 34) / ROW);
        for (int r = 0; r < rows && tocOffset + r < shown.size(); r++) {
            int idx = shown.get(tocOffset + r);
            GuideData.Chapter ch = data.chapters.get(idx);
            int yy = y + 24 + r * ROW;
            boolean sel = idx == selected;
            if (sel) c.fill(x + 8, yy - 1, TOC_W - 8, ROW, Theme.C0);
            boolean read = PipConfig.get().guideRead.contains(ch.id);
            String t = ch.title.length() > 19 ? ch.title.substring(0, 19) : ch.title;
            c.text((read ? "x " : "  ") + t, x + 12, yy + 1, sel ? Theme.HI : read ? Theme.C2 : Theme.C3);
        }
        if (shown.isEmpty()) c.text("NO MATCHES", x + 14, y + 26, Theme.C2);
        c.text(searchOpen ? "SEARCH: " + search + Theme.CURSOR : "/ = SEARCH", x + 12, y + h - 18, searchOpen ? Theme.HI : Theme.C1);

        // ---- reader
        int rx = x + TOC_W + 8, rw = w - TOC_W - 12;
        PixelFrame.panel(c, rx, y + 3, rw, h - 8, true);
        if (shown.isEmpty()) return;
        GuideData.Chapter ch = chapter();
        GuideData.Page pg = ch.pages.get(Math.min(pageIdx, ch.pages.size() - 1));
        c.text("[ " + ch.title + " ]", rx + 10, y + 9, Theme.HI);
        c.text("MINECRAFT " + GuideLive.version().toUpperCase(Locale.ROOT) + (ch.since != null && GuideLive.version().startsWith(ch.since) ? "   NEW IN THIS VERSION" : ""), rx + 10, y + 21, Theme.C1);
        int tx = rx + 10, yy = y + 36;
        int textW = rw - 20;
        if (GuideArt.has(pg.art)) { GuideArt.draw(c, pg.art, rx + rw - 48, y + 34, 3, Theme.HI, Theme.C3, Theme.C1); textW -= 44; }
        c.text(pg.h, tx, yy, Theme.HI); yy += 14;
        for (String para : pg.p) for (String line : c.wrap(para, textW, 8)) { c.text(line, tx, yy, Theme.C3); yy += 11; }
        yy += 4;
        for (String b : pg.b) for (String line : c.wrap("- " + b, rw - 24, 3)) { c.text(line, tx + 2, yy, Theme.C2); yy += 11; }
        if (pg.live != null) { yy += 6; liveBlock(c, pg.live, tx, yy); }
        // links
        int ly = y + h - 24 - Math.min(3, pg.links.size()) * 12 - 4;
        for (GuideData.Link l : pg.links) {
            if (linkRef.size() >= 3) break;
            boolean hv = mx >= tx && mx < tx + rw - 24 && my >= ly - 1 && my < ly + 11;
            c.text("> " + l.label, tx, ly, hv ? Theme.HI : Theme.C3);
            linkBox.add(new int[]{tx, ly - 1, rw - 24, 12}); linkRef.add(l);
            ly += 12;
        }
        c.text("PAGE " + (pageIdx + 1) + "/" + ch.pages.size(), rx + rw / 2 - 20, y + h - 20, Theme.C2);
        prev.enabled = pageIdx > 0; next.enabled = pageIdx < ch.pages.size() - 1;
        prev.render(c, mx, my); next.render(c, mx, my);
        markRead();
    }

    private void liveBlock(Canvas c, String key, int tx, int yy) {
        if (key.equals("advancements")) {
            long now = System.currentTimeMillis();
            if (adv == null || now - advAt > 2000) { adv = GuideLive.advancements(); advAt = now; }
            for (int i = 0; i < GuideLive.MILESTONES.length; i++) {
                String mark = adv[i] == 1 ? "[x] " : adv[i] == 0 ? "[ ] " : "[?] ";
                int col = i % 2, row = i / 2;
                c.text(mark + GuideLive.MILESTONES[i][1], tx + col * 140, yy + row * 11, adv[i] == 1 ? Theme.HI : adv[i] == 0 ? Theme.C3 : Theme.C1);
            }
            return;
        }
        c.text(GuideLive.line(key), tx, yy, Theme.HI);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0 || data == null || data.chapters.isEmpty()) return false;
        if (prev.mouseClicked(mx, my, b) || next.mouseClicked(mx, my, b)) return true;
        for (int i = 0; i < linkBox.size(); i++) {
            int[] r = linkBox.get(i);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                GuideData.Link l = linkRef.get(i);
                if (l.tab.equals("guide")) { int ix = data.indexOf(l.id); if (ix >= 0) { search = ""; refilter(); select(ix); } }
                else Nav.request(l.tab, l.id);
                return true;
            }
        }
        if (mx >= x + 8 && mx < x + TOC_W + 4 && my >= y + 23) {
            int pos = tocOffset + (my - (y + 23)) / ROW;
            if (pos >= 0 && pos < shown.size()) { select(shown.get(pos)); return true; }
        }
        return false;
    }

    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (data == null) return false;
        if (mx < x + TOC_W + 6) { tocOffset = Math.max(0, Math.min(Math.max(0, shown.size() - 1), tocOffset + (amount < 0 ? 1 : -1))); return true; }
        page(amount < 0 ? 1 : -1);
        return true;
    }

    @Override public boolean keyPressed(int key) {
        if (data == null) return false;
        if (searchOpen) {
            if (key == 256 || key == 257 || key == 335) { searchOpen = false; return true; }
            if (key == 259 && !search.isEmpty()) { search = search.substring(0, search.length() - 1); refilter(); return true; }
            return true;
        }
        int pos = shown.indexOf(selected);
        if (key == 265 && pos > 0) select(shown.get(pos - 1));
        else if (key == 264 && pos >= 0 && pos < shown.size() - 1) select(shown.get(pos + 1));
        else if (key == 263 || key == 266) page(-1);
        else if (key == 262 || key == 267) page(1);
        else if (key == 47) searchOpen = true;
        else return false;
        return true;
    }

    @Override public boolean charTyped(int cp) {
        if (!searchOpen || cp < 32 || cp >= 127 || search.length() >= 24) return searchOpen;
        search += (char) cp; refilter();
        return true;
    }

    @Override public boolean capturesKeys() { return searchOpen; }
    @Override public boolean consumesEscape() { return searchOpen; }
    @Override public List<Widget> hoverables() { return hover; }
}
