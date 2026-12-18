package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Live vitals preview. The full STAT tab (pixel skin, effects, stats) arrives in Stage 8. Reads cached player state only. */
public final class StatPage extends Page {
    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 8, y + 12, 220, 120, true);
        c.text("[ VITALS ]", x + 16, y + 8, Theme.C3);
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) { c.text("NO SIGNAL - JOIN A WORLD", x + 20, y + 40, Theme.C2); return; }
        int hp = Math.round(p.getHealth() / 2f);
        int food = Math.round(p.getFoodData().getFoodLevel() / 2f);
        c.icon(Icon.HEART, x + 20, y + 28, Theme.WARN);
        for (int i = 0; i < 10; i++) c.icon(Icon.HEART, x + 32 + i * 9, y + 28, i < hp ? Theme.WARN : Theme.C0);
        c.icon(Icon.HUNGER, x + 20, y + 44, Theme.AMBER_CAUTION);
        for (int i = 0; i < 10; i++) c.icon(Icon.HUNGER, x + 32 + i * 9, y + 44, i < food ? Theme.AMBER_CAUTION : Theme.C0);
        c.icon(Icon.XP, x + 20, y + 60, Theme.C3);
        c.text("LEVEL " + p.experienceLevel, x + 32, y + 60, Theme.C3);
        c.icon(Icon.COMPASS, x + 20, y + 80, Theme.C3);
        c.text("X " + (int) p.getX() + "  Y " + (int) p.getY() + "  Z " + (int) p.getZ(), x + 32, y + 80, Theme.C3);
        c.text("FULL STAT TAB: STAGE 8", x + 20, y + 108, Theme.C1);
    }
}
