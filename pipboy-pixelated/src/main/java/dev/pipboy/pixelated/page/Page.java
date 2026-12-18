package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.widget.Widget;

/** A tab's content area (inside the device screen, below the shortcut row). */
public abstract class Page extends Widget {
    public static final int PX = 8, PY = 44, PW = 464, PH = 286;

    protected Page() { super(PX, PY, PW, PH); }

    public void onShow() {}
    /** Widgets that may show tooltips. */
    public java.util.List<Widget> hoverables() { return java.util.List.of(); }
    /** True while the page needs Esc / letters for itself (a running game). */
    public boolean consumesEscape() { return false; }
    public boolean capturesKeys() { return false; }
}
