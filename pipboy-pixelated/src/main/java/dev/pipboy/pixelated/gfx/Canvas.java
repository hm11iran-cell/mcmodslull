package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Integer-scaled drawing surface for the virtual device screen. All coordinates are virtual pixels.
 * Scaling is a single integer matrix applied once per frame, so no smoothing and no fractional scaling can occur.
 * This is the only class that talks to GuiGraphicsExtractor, so version differences stay in one place.
 */
public final class Canvas {
    public static final Identifier ICONS_TEX = Identifier.fromNamespaceAndPath(Theme.MOD_ID, "textures/gui/icons.png");

    private GuiGraphicsExtractor g;
    private int scale = 1;
    private boolean open;

    public void begin(GuiGraphicsExtractor graphics, int originX, int originY, int integerScale) {
        this.g = graphics;
        this.scale = Math.max(1, integerScale);
        g.pose().pushMatrix();
        g.pose().translate((float) originX, (float) originY);
        g.pose().scale((float) scale, (float) scale);
        open = true;
    }

    public void end() {
        if (open) { g.pose().popMatrix(); open = false; }
    }

    public int scale() { return scale; }

    // ---- primitives ----
    public void fill(int x, int y, int w, int h, int argb) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + h, argb);
    }

    public void hline(int x, int y, int w, int argb) { fill(x, y, w, 1, argb); }
    public void vline(int x, int y, int h, int argb) { fill(x, y, 1, h, argb); }
    public void px(int x, int y, int argb) { fill(x, y, 1, 1, argb); }

    // ---- text (pixel font, Theme.textScale applies only through textScaled) ----
    public void text(String s, int x, int y, int argb) {
        g.text(Minecraft.getInstance().font, TextCache.get(s), x, y, argb, false);
    }

    public void textScaled(String s, int x, int y, int argb, int s2) {
        if (s2 <= 1) { text(s, x, y, argb); return; }
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale((float) s2, (float) s2);
        g.text(Minecraft.getInstance().font, TextCache.get(s), 0, 0, argb, false);
        g.pose().popMatrix();
    }

    /** Draws a prebuilt (cached) Component, used by rich text runs. */
    public void textComponent(net.minecraft.network.chat.Component comp, int x, int y, int argb) {
        g.text(Minecraft.getInstance().font, comp, x, y, argb, false);
    }

    public int componentWidth(net.minecraft.network.chat.Component comp) {
        return Minecraft.getInstance().font.width(comp);
    }

    public int textWidth(String s) {
        return Minecraft.getInstance().font.width(TextCache.get(s));
    }

    public void textCentered(String s, int cx, int y, int argb) {
        text(s, cx - textWidth(s) / 2, y, argb);
    }

    /** Greedy word wrap into at most maxLines lines. Allocates; call at build time, not per frame. */
    public String[] wrap(String s, int maxW, int maxLines) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String trial = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && textWidth(trial) > maxW) { out.add(line.toString()); line.setLength(0); line.append(word); }
            else { line.setLength(0); line.append(trial); }
        }
        if (line.length() > 0) out.add(line.toString());
        while (out.size() > maxLines) out.remove(out.size() - 1);
        return out.toArray(new String[0]);
    }

    public void outline(int x, int y, int w, int h, int argb) {
        hline(x, y, w, argb); hline(x, y + h - 1, w, argb); vline(x, y, h, argb); vline(x + w - 1, y, h, argb);
    }

    // ---- icons (white atlas, tinted by the given ARGB color) ----
    public void icon(Icon icon, int x, int y, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS_TEX, x, y, (float) icon.u, (float) icon.v,
                Icon.CELL, Icon.CELL, Icon.CELL, Icon.CELL, Icon.ATLAS_W, Icon.ATLAS_H, argb);
    }

    /** 16x16 version: the 8x8 sprite drawn at an exact 2x integer scale. */
    public void icon2x(Icon icon, int x, int y, int argb) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(2.0f, 2.0f);
        icon(icon, 0, 0, argb);
        g.pose().popMatrix();
    }
}
