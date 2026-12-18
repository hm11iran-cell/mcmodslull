package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.Icon;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.List;

/** Enchanting help plus live held-item inspection; no enchantments are invented as registry data. */
public final class EnchantsPage extends Page {
    private static final String[] GUIDE = {
        "ENCHANTING TABLE", "BOOKSHELF SETUP", "ANVIL COMBINING", "GRINDSTONE", "ENCHANTED BOOKS", "HELD ITEM ANALYZER"
    };
    private static final String[][] DETAILS = {
        {"Place the enchanting table with clear space around it.", "Insert lapis lazuli and spend experience to select one of the offered enchantments.", "The offered choices depend on the item, available levels and nearby bookshelves."},
        {"Bookshelves can strengthen the enchanting table when placed with the required air gap.", "Decorations or blocks that obstruct the bookshelf arrangement can prevent it from contributing.", "Check the displayed choices rather than assuming a setup is active."},
        {"An anvil can combine compatible enchanted items and enchanted books.", "The order of operations affects the accumulated prior-work cost.", "Some combinations can become too expensive in ordinary survival play."},
        {"A grindstone removes most non-curse enchantments.", "It can combine durability for supported items and return some experience.", "Curses are not removed by a grindstone."},
        {"Enchanted books can be found through several game systems, depending on the world and version.", "Use an anvil to apply a compatible book to an item.", "Modded enchantments may add their own rules and incompatibilities."},
        {"The item in your main hand is shown below.", "This panel reports the item's registry identity and basic stack properties.", "Exact enchantment data depends on the live registry and item data components."}
    };
    private int selected;

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 3, 150, h - 8, true);
        c.text("[ ENCHANTING ]", x + 12, y + 9, Theme.HI);
        for (int i = 0; i < GUIDE.length; i++) {
            int yy = y + 30 + i * 22;
            if (i == selected) c.fill(x + 9, yy - 2, 140, 18, Theme.C0);
            c.text((i == selected ? "> " : "  ") + GUIDE[i], x + 12, yy + 2, i == selected ? Theme.HI : Theme.C3);
        }
        PixelFrame.panel(c, x + 162, y + 3, w - 170, 170, true);
        c.text("[ " + GUIDE[selected] + " ]", x + 174, y + 10, Theme.HI);
        int yy = y + 32;
        for (String line : DETAILS[selected]) { c.text(line, x + 174, yy, Theme.C3); yy += 18; }
        PixelFrame.panel(c, x + 162, y + 181, w - 170, 82, true);
        c.icon(Icon.ITEMS, x + 174, y + 191, Theme.C2);
        c.text("HELD ITEM", x + 188, y + 191, Theme.HI);
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) c.text("NO PLAYER", x + 174, y + 211, Theme.C2);
        else {
            var stack = p.getMainHandItem();
            c.text(stack.getHoverName().getString(), x + 174, y + 211, Theme.C3);
            c.text("ID: " + BuiltInRegistries.ITEM.getKey(stack.getItem()), x + 174, y + 225, Theme.C2);
            c.text("COUNT " + stack.getCount() + "   MAX " + stack.getMaxStackSize(), x + 174, y + 239, Theme.C2);
        }
        c.text("DATA SOURCE: LIVE HELD ITEM + GAME GUIDE", x + 12, y + h - 18, Theme.C1);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0) return false;
        if (mx >= x + 8 && mx < x + 154 && my >= y + 27 && my < y + 27 + GUIDE.length * 22) {
            selected = Math.max(0, Math.min(GUIDE.length - 1, (my - (y + 27)) / 22));
            return true;
        }
        return false;
    }
    @Override public boolean mouseScrolled(int mx, int my, double amount) { selected = Math.max(0, Math.min(GUIDE.length - 1, selected + (amount < 0 ? 1 : -1))); return true; }
    @Override public boolean keyPressed(int key) {
        if (key == 265 || key == 263) selected = Math.max(0, selected - 1);
        else if (key == 264 || key == 262) selected = Math.min(GUIDE.length - 1, selected + 1);
        return true;
    }
    @Override public List<Widget> hoverables() { return List.of(); }
}