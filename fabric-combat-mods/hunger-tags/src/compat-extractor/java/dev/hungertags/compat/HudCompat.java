package dev.hungertags.compat;

import dev.hungertags.Canvas;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.function.Consumer;

/** extractor group (26.2+): retained-mode GuiGraphicsExtractor (drawString -> text). */
public final class HudCompat {
    private HudCompat() {}

    public static void register(Identifier id, Consumer<Canvas> painter) {
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, id,
                (g, dt) -> painter.accept(new Surface(g, dt)));
    }

    private record Surface(GuiGraphicsExtractor g, DeltaTracker dt) implements Canvas {
        public void fill(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
        public void text(String s, int x, int y, int argb) { g.text(Minecraft.getInstance().font, s, x, y, argb); }
        public int width(String s) { return Minecraft.getInstance().font.width(s); }
        public int guiWidth() { return g.guiWidth(); }
        public int guiHeight() { return g.guiHeight(); }
        public float partialTick() { return dt.getGameTimeDeltaPartialTick(true); }
    }
}
