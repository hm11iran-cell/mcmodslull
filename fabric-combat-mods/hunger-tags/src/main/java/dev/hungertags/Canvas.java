package dev.hungertags;

/** Tiny drawing surface so shared code never touches GuiGraphics / GuiGraphicsExtractor directly. */
public interface Canvas {
    void fill(int x1, int y1, int x2, int y2, int argb);
    void text(String s, int x, int y, int argb);
    int width(String s);
    int guiWidth();
    int guiHeight();
    float partialTick();
}
