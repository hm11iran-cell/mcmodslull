package dev.pipboy.pixelated.render;

import dev.pipboy.pixelated.ClientStatus;
import dev.pipboy.pixelated.config.PipConfig;
import dev.pipboy.pixelated.gfx.TextCache;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** First-person wrist-check close-up, drawn as sharp-edged pixel blocks during the arm raise/lower motion. */
public final class WristDeviceOverlay {
    private WristDeviceOverlay() {}

    public static void render(GuiGraphicsExtractor g, int screenW, int screenH, float progress) {
        if (progress <= 0.001f) return;
        float eased = progress * progress * (3.0f - 2.0f * progress);
        PipConfig cfg = PipConfig.get();
        boolean left = cfg.deviceArmLeft;
        int shift = Math.round((1.0f - eased) * 176.0f);
        int baseX = screenW / 2 + (left ? -94 : 26);
        int top = screenH - 198 + shift;

        // Forearm and sleeve. Stepped rectangles keep the whole overlay crisp at every GUI scale.
        g.fill(baseX + 13, top + 83, baseX + 65, top + 190, 0xFF202C26);
        g.fill(baseX + 17, top + 79, baseX + 61, top + 160, 0xFF9B7056);
        g.fill(baseX + 13, top + 146, baseX + 65, top + 184, 0xFF263A32);
        g.fill(baseX + 17, top + 146, baseX + 61, top + 153, 0xFF718071);
        g.fill(baseX + 22, top + 158, baseX + 56, top + 185, 0xFF34463C);
        g.fill(baseX + 19, top + 180, baseX + 59, top + 188, 0xFF141B17);

        // Hand at the end of the forearm, with blocky fingers and knuckle highlights.
        g.fill(baseX + 19, top + 12, baseX + 58, top + 48, 0xFFB98868);
        g.fill(baseX + 16, top + 20, baseX + 22, top + 43, 0xFFB98868);
        g.fill(baseX + 56, top + 18, baseX + 62, top + 42, 0xFFB98868);
        g.fill(baseX + 22, top + 9, baseX + 54, top + 17, 0xFFD19B76);
        g.fill(baseX + 26, top + 14, baseX + 31, top + 18, 0xFFE1B08A);
        g.fill(baseX + 43, top + 14, baseX + 48, top + 18, 0xFFE1B08A);

        // Wrist straps and chunky case.
        g.fill(baseX + 5, top + 39, baseX + 73, top + 112, 0xFF171E1A);
        g.fill(baseX + 9, top + 36, baseX + 69, top + 108, 0xFF657168);
        g.fill(baseX + 13, top + 40, baseX + 65, top + 104, 0xFF303D35);
        g.fill(baseX + 18, top + 44, baseX + 60, top + 100, 0xFF9A9C80);
        g.fill(baseX + 21, top + 47, baseX + 57, top + 97, 0xFF17231A);

        // Phosphor display with a visible title, status rows, and segmented meter.
        g.fill(baseX + 25, top + 51, baseX + 53, top + 90, 0xFF06140B);
        g.fill(baseX + 27, top + 53, baseX + 51, top + 55, 0xFF8CFFA2);
        g.fill(baseX + 27, top + 59, baseX + 47, top + 60, 0xFF42C66B);
        g.fill(baseX + 27, top + 64, baseX + 49, top + 65, 0xFF42C66B);
        g.fill(baseX + 27, top + 70, baseX + 43, top + 71, 0xFF42C66B);
        g.fill(baseX + 27, top + 77, baseX + 50, top + 78, 0xFF42C66B);
        int danger = ClientStatus.dangerLevel();
        int led = danger >= 2 ? Theme.WARN : danger == 1 ? Theme.AMBER_CAUTION : 0xFF4DDA72;
        g.fill(baseX + 17, top + 47, baseX + 21, top + 51, led);
        g.fill(baseX + 56, top + 47, baseX + 60, top + 51, 0xFFD2B274);
        g.fill(baseX + 23, top + 94, baseX + 55, top + 97, 0xFFB09A69);

        Minecraft mc = Minecraft.getInstance();
        String owner = mc.player == null || !cfg.showOwner ? "PIP-BOY"
                : (cfg.deviceLabel == null || cfg.deviceLabel.isBlank() ? mc.player.getName().getString() : cfg.deviceLabel);
        if (owner.length() > 14) owner = owner.substring(0, 11) + "...";
        g.text(mc.font, TextCache.get(owner), baseX + 22, top + 58, 0xFFB8FFC2, false);
        g.text(mc.font, TextCache.get("HP " + (mc.player == null ? "--" : Math.round(mc.player.getHealth()))),
                baseX + 22, top + 68, 0xFF65E780, false);
        g.text(mc.font, TextCache.get("STAT"), baseX + 22, top + 79, 0xFF65E780, false);
    }
}