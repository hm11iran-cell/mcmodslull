package dev.pipboy.pixelated.widget;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.UiSounds;
import dev.pipboy.pixelated.theme.Theme;

import java.util.function.Consumer;

/** Mechanical lever switch with a label. */
public final class Toggle extends Widget {
    public String label;
    public boolean on;
    private final Consumer<Boolean> onChange;

    public Toggle(int x, int y, int w, String label, boolean on, Consumer<Boolean> onChange) {
        super(x, y, w, 12); this.label = label; this.on = on; this.onChange = onChange;
    }

    @Override
    public void render(Canvas c, int mx, int my) {
        if (!visible) return;
        boolean hover = contains(mx, my);
        if (hover) c.fill(x, y, w, h, Theme.C0);
        c.icon(on ? Icon.LEVER_ON : Icon.LEVER_OFF, x + 2, y + 2, on ? Theme.HI : Theme.C2);
        c.text(label, x + 14, y + 2, Theme.C3);
        String st = on ? "ON" : "OFF";
        c.text(st, x + w - c.textWidth(st) - 2, y + 2, on ? Theme.HI : Theme.C1);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b == 0 && enabled && contains(mx, my)) {
            on = !on; UiSounds.toggle(on);
            if (onChange != null) onChange.accept(on);
            return true;
        }
        return false;
    }
}
