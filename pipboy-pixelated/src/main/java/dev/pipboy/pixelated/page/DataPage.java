package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.text.RichText;
import dev.pipboy.pixelated.widget.Button;
import dev.pipboy.pixelated.widget.RichTextField;
import dev.pipboy.pixelated.widget.TextField;
import dev.pipboy.pixelated.widget.Widget;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Persistent NOTES / TO-DO / LOG module. Data is stored in the user's Pip-Boy config JSON. */
public final class DataPage extends Page {
    private static final String[] TABS = {"NOTES", "TO-DO", "LOG"};
    private final Button[] tabButtons = new Button[3];
    private final TextField input = new TextField(x + 12, y + 34, 286, "Write a note or task...");
    private final Button addButton = new Button(x + 304, y + 34, 58, 14, "ADD", this::addEntry);
    private final Button deleteButton = new Button(x + 368, y + 34, 78, 14, "DELETE", this::deleteEntry);
    private final Button actionButton = new Button(x + 368, y + 52, 78, 14, "PIN", this::togglePinOrDone);
    private final RichTextField editor = new RichTextField(x + 300, y + 96, 140, 162);
    private int editorNote = -1;
    private int tab, selected = -1, offset;
    private boolean inputFocused;

    public DataPage() {
        for (int i = 0; i < tabButtons.length; i++) {
            final int idx = i;
            tabButtons[i] = new Button(x + 12 + i * 86, y + 8, 80, 16, TABS[i], () -> selectTab(idx));
        }
        addButton.tooltip = "Create a note or task";
        deleteButton.tooltip = "Delete the selected entry";
    }

    private void selectTab(int next) {
        tab = next; selected = -1; offset = 0; inputFocused = false; input.setFocused(false);
        editorNote = -1; editor.setFocused(false);
        actionButton.label = tab == 0 ? "PIN" : tab == 1 ? "DONE" : "CLEAR";
    }

    private PipConfig cfg() { return PipConfig.get(); }

    @Override public void onShow() {
        if (cfg().activityLog.size() > 200) cfg().activityLog.subList(0, cfg().activityLog.size() - 200).clear();
    }

    private void addEntry() {
        String value = input.text.toString().trim();
        if (value.isEmpty()) return;
        if (tab == 0) {
            if (cfg().notes.size() >= 200) return;
            PipConfig.NoteEntry e = new PipConfig.NoteEntry(); e.title = value; e.body = "";
            cfg().notes.add(0, e);
        } else if (tab == 1) {
            if (cfg().tasks.size() >= 500) return;
            PipConfig.TodoEntry e = new PipConfig.TodoEntry(); e.text = value;
            cfg().tasks.add(0, e);
        } else {
            cfg().activityLog.add(0, stamp() + "  " + value);
            while (cfg().activityLog.size() > 200) cfg().activityLog.remove(cfg().activityLog.size() - 1);
        }
        selected = 0; offset = 0; editorNote = -1; editor.setFocused(false); input.clear(); PipConfig.markDirty();
    }

    private String stamp() { return LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm")); }
    private int size() { return tab == 0 ? cfg().notes.size() : tab == 1 ? cfg().tasks.size() : cfg().activityLog.size(); }

    private void deleteEntry() {
        if (selected < 0 || selected >= size()) return;
        if (tab == 0) cfg().notes.remove(selected);
        else if (tab == 1) cfg().tasks.remove(selected);
        else cfg().activityLog.remove(selected);
        selected = Math.min(selected, size() - 1);
        editorNote = -1; editor.setFocused(false);
        PipConfig.markDirty();
    }

    private void togglePinOrDone() {
        if (selected < 0 || selected >= size()) return;
        if (tab == 0) cfg().notes.get(selected).pinned = !cfg().notes.get(selected).pinned;
        else if (tab == 1) cfg().tasks.get(selected).done = !cfg().tasks.get(selected).done;
        else { cfg().activityLog.clear(); selected = -1; }
        PipConfig.markDirty();
    }

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 3, w - 8, h - 8, true);
        for (int i = 0; i < tabButtons.length; i++) { tabButtons[i].selected = tab == i; tabButtons[i].render(c, mx, my); }
        input.placeholder = tab == 0 ? "New note title..." : tab == 1 ? "Add a task..." : "Add a log entry...";
        input.render(c, mx, my);
        addButton.render(c, mx, my); deleteButton.render(c, mx, my);
        actionButton.label = tab == 0 ? "PIN" : tab == 1 ? "DONE" : "CLEAR LOG";
        actionButton.w = 78;
        actionButton.render(c, mx, my);

        int listX = x + 12, listY = y + 74, listW = 270, rowH = 19, rows = 10;
        int count = size();
        c.text("ENTRIES " + count + (tab == 0 ? " / 200" : tab == 1 ? " / 500" : " / 200"), listX, y + 60, Theme.C2);
        if (count == 0) c.textCentered(tab == 0 ? "NO NOTES YET" : tab == 1 ? "NO TASKS YET" : "NO LOG ENTRIES", listX + listW / 2, listY + 45, Theme.C1);
        offset = Math.max(0, Math.min(offset, Math.max(0, count - rows)));
        for (int r = 0; r < rows; r++) {
            int idx = offset + r;
            if (idx >= count) break;
            int ry = listY + r * rowH;
            boolean chosen = idx == selected;
            if (chosen) c.fill(listX, ry, listW, rowH - 1, Theme.C0);
            String label;
            if (tab == 0) {
                PipConfig.NoteEntry e = cfg().notes.get(idx); label = (e.pinned ? "[*] " : "[ ] ") + e.title;
            } else if (tab == 1) {
                PipConfig.TodoEntry e = cfg().tasks.get(idx); label = (e.done ? "[x] " : "[ ] ") + e.text;
            } else label = cfg().activityLog.get(idx);
            if (label.length() > 39) label = label.substring(0, 36) + "...";
            c.text(label, listX + 4, ry + 5, chosen ? Theme.HI : Theme.C3);
            c.hline(listX, ry + rowH - 1, listW, Theme.C0);
        }

        PixelFrame.panel(c, x + 294, y + 74, 152, 190, true);
        if (tab == 0 && selected >= 0 && selected < count) {
            PipConfig.NoteEntry note = cfg().notes.get(selected);
            if (editorNote != selected) {
                editor.setDocument(RichText.fromJson(note.bodyJson, note.body));
                editorNote = selected;
            }
            String head = note.title.length() > 22 ? note.title.substring(0, 21) + "~" : note.title;
            c.text("[ " + head + " ]", x + 302, y + 82, Theme.HI);
            editor.render(c, mx, my);
            if (editor.consumeChanged()) {
                note.bodyJson = editor.doc.toJson();
                note.body = editor.doc.toString();
                note.updatedAt = System.currentTimeMillis();
                PipConfig.markDirty();
            }
        } else {
            c.text("[ ENTRY DETAILS ]", x + 302, y + 82, Theme.HI);
            if (selected >= 0 && selected < count) {
                String[] lines;
                if (tab == 1) {
                    PipConfig.TodoEntry e = cfg().tasks.get(selected);
                    lines = new String[]{e.text, "PRIORITY: " + e.priority, "STATUS: " + (e.done ? "DONE" : "ACTIVE"), "", "Click DONE to toggle", "the task state."};
                } else lines = new String[]{cfg().activityLog.get(selected), "", "Log entries are", "kept locally."};
                int yy = y + 100;
                for (String line : lines) { c.text(line, x + 302, yy, Theme.C3); yy += 13; }
            } else {
                c.text("Select an entry", x + 302, y + 112, Theme.C2);
                c.text("from the list.", x + 302, y + 125, Theme.C2);
            }
        }
        c.text("CLICK ROW TO SELECT / TASK TOGGLE", x + 12, y + h - 18, Theme.C1);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        for (Button button : tabButtons) if (button.mouseClicked(mx, my, b)) return true;
        if (tab == 0 && editorNote >= 0) {
            if (editor.mouseClicked(mx, my, b)) { inputFocused = false; input.setFocused(false); return true; }
            editor.setFocused(false);
        }
        if (input.mouseClicked(mx, my, b)) { inputFocused = true; input.setFocused(true); return true; }
        inputFocused = false; input.setFocused(false);
        if (addButton.mouseClicked(mx, my, b) || deleteButton.mouseClicked(mx, my, b) || actionButton.mouseClicked(mx, my, b)) return true;
        int listX = x + 12, listY = y + 74, listW = 270, rowH = 19, rows = 10;
        if (mx >= listX && mx < listX + listW && my >= listY && my < listY + rows * rowH) {
            int idx = offset + (my - listY) / rowH;
            if (idx < size()) { selected = idx; if (tab == 1 && mx < listX + 28) togglePinOrDone(); return true; }
        }
        return false;
    }

    @Override public boolean mouseDragged(int mx, int my, int b) { return tab == 0 && editorNote >= 0 && editor.mouseDragged(mx, my, b); }

    @Override public boolean mouseReleased(int mx, int my, int b) {
        boolean result = tab == 0 && editorNote >= 0 && editor.mouseReleased(mx, my, b);
        for (Button button : tabButtons) result |= button.mouseReleased(mx, my, b);
        return addButton.mouseReleased(mx, my, b) | deleteButton.mouseReleased(mx, my, b) | actionButton.mouseReleased(mx, my, b) | result;
    }

    @Override public boolean mouseScrolled(int mx, int my, double amount) {
        if (tab == 0 && editorNote >= 0 && editor.contains(mx, my) && editor.mouseScrolled(mx, my, amount)) return true;
        offset = Math.max(0, Math.min(Math.max(0, size() - 10), offset - (int) Math.signum(amount) * 2));
        return true;
    }

    @Override public boolean capturesKeys() { return inputFocused || editor.isFocused(); }
    @Override public boolean consumesEscape() { return inputFocused || editor.isFocused(); }
    @Override public boolean keyPressed(int key) {
        if (editor.isFocused()) return editor.keyPressed(key);
        if (inputFocused) {
            if (key == 256 || key == 27) { inputFocused = false; input.setFocused(false); return true; }
            if (key == 257 || key == 335) { addEntry(); return true; }
            return input.keyPressed(key);
        }
        if (key == 265) { selected = Math.max(0, selected - 1); return true; }
        if (key == 264) { selected = Math.min(size() - 1, selected + 1); return true; }
        if (key == 259) { deleteEntry(); return true; }
        return false;
    }

    @Override public boolean charTyped(int cp) { return editor.isFocused() ? editor.charTyped(cp) : inputFocused && input.charTyped(cp); }
    @Override public List<Widget> hoverables() {
        List<Widget> all = new ArrayList<>();
        all.add(input); all.add(addButton); all.add(deleteButton); all.add(actionButton);
        return all;
    }
}