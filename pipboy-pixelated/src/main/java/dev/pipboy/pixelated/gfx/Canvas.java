package dev.pipboy.pixelated.gfx;

import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import dev.pipboy.pixelated.mc.McBridge;

/**
 * Integer-scaled drawing surface for the virtual device screen. All coordinates are virtual pixels.
 * Scaling is a single integer matrix applied once per frame, so no smoothing and no fractional scaling can occur.
 * This is the only class that talks to GuiGraphicsExtractor, so version differences stay in one place.
 */
public final class Canvas {
    public static final Identifier ICONS16_TEX = Identifier.fromNamespaceAndPath(Theme.MOD_ID, "textures/gui/icons16.png");
    public static final Identifier NOISE_TEX = Identifier.fromNamespaceAndPath(Theme.MOD_ID, "textures/gui/noise.png");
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

    /** Blits a (w x h) region at (u, v) of a 64x64 skin texture into a dw x dh rectangle (integer scale, no smoothing intended). */
    public void skin(Identifier tex, int x, int y, int dw, int dh, float u, float v, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, u, v, dw, dh, w, h, 64, 64, argb);
    }

    /** Draws a dynamic texture 1:1 (texture is generated at exactly w x h so no scaling or smoothing happens). */
    public void texture(Identifier tex, int x, int y, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0f, 0f, w, h, w, h, w, h, 0xFFFFFFFF);
    }

    /** Blits a w x h region (max 64x64) of the 128x128 static texture, tinted/alpha-scaled by argb. */
    public void noise(int x, int y, int u, int v, int w, int h, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, NOISE_TEX, x, y, (float) u, (float) v, w, h, w, h, 128, 128, argb);
    }

    public static final Identifier GLYPH_TEX = Identifier.fromNamespaceAndPath(Theme.MOD_ID, "textures/gui/glyphs.png");

    /** One scrolling code-stream column: an 8px-wide strip (strip 0-15) of the 128x128 glyph texture, scrolled by UV and wrapped. */
    public void glyphColumn(int x, int y, int h, int strip, int scroll, int argb) {
        int v = ((scroll % 128) + 128) % 128, drawn = 0;
        while (drawn < h) {
            int seg = Math.min(128 - v, h - drawn);
            g.blit(RenderPipelines.GUI_TEXTURED, GLYPH_TEX, x, y + drawn, (float) (strip * 8), (float) v, 8, seg, 8, seg, 128, 128, argb);
            drawn += seg; v = 0;
        }
    }

    /** 16x16 detailed hand-drawn sprite (native 16px atlas, no scaling). */
    public void icon2x(Icon icon, int x, int y, int argb) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS16_TEX, x, y, (float) icon.u16, (float) icon.v16,
                Icon.CELL16, Icon.CELL16, Icon.CELL16, Icon.CELL16, Icon.ATLAS16_W, Icon.ATLAS16_H, argb);
    }

    // ---- item icons (real item models; falls back to a framed initial when the vanilla call is unavailable) ----
    public void item(ItemStack stack, int x, int y, String fallbackLabel) {
        if (stack != null && !stack.isEmpty() && McBridge.drawItem(g, stack, x, y)) return;
        fill(x + 1, y + 1, 14, 14, Theme.C0);
        outline(x + 1, y + 1, 14, 14, Theme.C1);
        if (fallbackLabel != null && !fallbackLabel.isEmpty()) text(fallbackLabel.substring(0, 1).toUpperCase(java.util.Locale.ROOT), x + 5, y + 4, Theme.C2);
    }

    /** 32x32 version at an exact 2x integer scale. */
    public void item2x(ItemStack stack, int x, int y, String fallbackLabel) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(2.0f, 2.0f);
        item(stack, 0, 0, fallbackLabel);
        g.pose().popMatrix();
    }

    /** Soft darkening of the screen edges: 3 px bands that fade out over depth px. rgb = 0xRRGGBB, maxAlpha 0..255 at the very edge. */
    public void vignette(int x, int y, int w, int h, int depth, int rgb, int maxAlpha) {
        if (maxAlpha <= 0) return;
        int bands = Math.max(1, depth / 3);
        for (int i = 0; i < bands; i++) {
            float k = 1f - i / (float) bands;
            int a = Math.round(maxAlpha * k * k);
            if (a <= 0) break;
            int col = (a << 24) | (rgb & 0xFFFFFF), t = i * 3;
            fill(x + t, y + t, w - 2 * t, 3, col);                 // top
            fill(x + t, y + h - t - 3, w - 2 * t, 3, col);         // bottom
            fill(x + t, y + t + 3, 3, h - 2 * t - 6, col);         // left
            fill(x + w - t - 3, y + t + 3, 3, h - 2 * t - 6, col); // right
        }
    }
}
