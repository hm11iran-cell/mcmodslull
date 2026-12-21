package dev.pipboy.pixelated.mini;

/**
 * Pure placement of the inventory mini panel: picks a side, avoids the area used by the recipe book and the potion effects
 * list, and refuses when there is not enough room. No Minecraft classes so it can be tested.
 */
public final class MiniLayout {
    private MiniLayout() {}

    public static final int PANEL_W = 150, PANEL_H = 170, GAP = 6;

    /** @return {x, y} of the panel, or null when it should be hidden. */
    public static int[] place(int screenW, int screenH, int guiLeft, int guiTop, int guiW, int guiH, boolean preferLeft,
                              boolean leftBusy, boolean rightBusy) {
        int leftRoom = guiLeft - GAP - 4, rightRoom = screenW - (guiLeft + guiW) - GAP - 4;
        boolean leftOk = !leftBusy && leftRoom >= PANEL_W, rightOk = !rightBusy && rightRoom >= PANEL_W;
        boolean useLeft = preferLeft ? leftOk || !rightOk && false : !rightOk && leftOk;
        if (preferLeft && !leftOk && rightOk) useLeft = false;
        if (!leftOk && !rightOk) return null;
        if (useLeft && !leftOk) useLeft = false;
        if (!useLeft && !rightOk) useLeft = true;
        int x = useLeft ? guiLeft - GAP - PANEL_W : guiLeft + guiW + GAP;
        int y = Math.max(4, Math.min(screenH - PANEL_H - 4, guiTop));
        if (screenH < PANEL_H + 8) return null;
        return new int[]{x, y};
    }
}
