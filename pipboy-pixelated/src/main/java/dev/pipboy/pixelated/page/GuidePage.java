package dev.pipboy.pixelated.page;

import dev.pipboy.pixelated.gfx.Canvas;
import dev.pipboy.pixelated.gfx.PixelFrame;
import dev.pipboy.pixelated.theme.Theme;
import dev.pipboy.pixelated.widget.Widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Beginner guide and short mechanics reference. Statements are general and version-neutral where possible. */
public final class GuidePage extends Page {
    private static final Article[] ARTICLES = {
        new Article("GETTING STARTED", "Gather nearby wood, make basic tools, and secure food before exploring far from your starting area.", "A crafting table expands the available crafting patterns. Keep a safe route back to shelter and mark important locations.", "Use the recipe book to discover recipes from materials you have collected. Some recipes are unlocked by obtaining particular items."),
        new Article("FIRST NIGHT", "A sheltered, lit space is safer than remaining exposed after dark. A simple enclosed room is enough for a first base.", "Place light sources, close openings, and keep an exit available. Beds can set a respawn point when the surrounding conditions allow sleeping.", "Hostile mob spawning depends on game rules, difficulty, light and the mob's own conditions."),
        new Article("TOOLS AND CRAFTING", "Tool materials affect speed, durability and which blocks can be harvested. Use the appropriate tool when a block requires one.", "Crafting recipes may use shaped or shapeless patterns. A stonecutter provides alternate recipes for many stone building blocks.", "Smithing uses templates for supported upgrades and cosmetic changes. Keep templates safe because some recipes consume them."),
        new Article("FOOD AND FARMING", "Food restores hunger and can also affect natural health regeneration. Different foods have different saturation values.", "Crops need suitable farmland and light to grow. Growth is affected by random ticks and nearby crop layout.", "Animals can be bred with their preferred foods. Villagers, bees and fishing offer additional ways to obtain supplies."),
        new Article("SHELTER AND DEFENSE", "Build barriers that prevent unwanted access, illuminate the interior, and leave room to retreat.", "Doors, gates, fences and trapdoors can control routes. Remember that some mobs interact with certain blocks differently.", "A shield can block many incoming attacks when used correctly. Armor and enchantments provide different layers of protection."),
        new Article("MINING AND ORES", "Mining exposes you to falls, lava, hostile mobs and cave hazards. Carry light, food and enough tools for the trip.", "Ore generation depends on the world seed, biome and height range. Consult the current version's ore distribution before planning a long branch mine.", "Some blocks require a minimum tool tier to drop their resource. A tool that is too weak may destroy the block without yielding it."),
        new Article("COMBAT AND MOBS", "Watch mob behavior and attack range. Back away from groups, use terrain for cover and avoid fighting near hazards.", "Different weapons have different attack patterns. Shields, bows, tridents, potions and environmental effects can change an encounter.", "Boss encounters are major progression challenges. Prepare supplies and a safe arena before starting one."),
        new Article("ENCHANTING AND BREWING", "An enchanting table uses lapis lazuli and experience. Nearby bookshelves can improve the available enchantment choices.", "An anvil combines supported items and enchanted books but can increase the future work cost.", "A grindstone removes most non-curse enchantments and can return some experience. Brewing uses a brewing stand and the appropriate ingredients."),
        new Article("THE NETHER", "The Nether is a hazardous dimension with lava, hostile mobs and navigation challenges.", "Build protected paths, mark portal locations, and use coordinates when linking routes between dimensions.", "Horizontal coordinate distances between the Overworld and Nether use a different scale. Confirm the conversion for the current version."),
        new Article("THE END", "The End is a separate dimension reached through a stronghold portal. Prepare equipment, blocks, food and a safe return plan.", "The Ender Dragon encounter involves the arena, healing crystals and careful movement. Protect yourself from falls and the dragon's effects.", "After the main encounter, additional End structures and progression become available."),
        new Article("REDSTONE BASICS", "Redstone components transmit or respond to signals. Dust carries power, while repeaters and comparators provide more specialized behavior.", "Pistons move blocks, observers detect block updates, hoppers transfer items, and rails move minecarts.", "Build and test one section at a time. Signal strength, direction and timing matter for more complex circuits."),
        new Article("TIPS AND SHORTCUTS", "Use coordinates, named containers and organized storage to reduce wasted trips.", "Carry spare tools, food, blocks and light sources on longer journeys. Keep valuable resources in a secure location.", "Server rules, mods and datapacks may alter ordinary mechanics. Treat server-specific instructions as authoritative for that world.")
    };

    private static final class Article {
        final String title;
        final String[] paragraphs;
        Article(String title, String... paragraphs) { this.title = title; this.paragraphs = paragraphs; }
    }

    private int selected;
    private String search = "";
    private boolean searchOpen;

    @Override public void render(Canvas c, int mx, int my) {
        PixelFrame.panel(c, x + 4, y + 3, 144, h - 8, true);
        c.text("[ CHAPTERS ]", x + 12, y + 9, Theme.HI);
        int shown = 0;
        for (int i = 0; i < ARTICLES.length; i++) {
            Article a = ARTICLES[i];
            if (!search.isEmpty() && !a.title.toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))) continue;
            int yy = y + 26 + shown * 19;
            if (i == selected) c.fill(x + 9, yy - 2, 134, 17, Theme.C0);
            String title = a.title.length() > 19 ? a.title.substring(0, 19) : a.title;
            c.text((i == selected ? "> " : "  ") + title, x + 12, yy + 2, i == selected ? Theme.HI : Theme.C3);
            shown++;
        }
        PixelFrame.panel(c, x + 156, y + 3, w - 164, h - 8, true);
        Article a = ARTICLES[selected];
        c.text("[ " + a.title + " ]", x + 168, y + 10, Theme.HI);
        c.text("MINECRAFT MECHANICS // GENERAL GUIDE", x + 168, y + 24, Theme.C1);
        int yy = y + 48;
        for (String paragraph : a.paragraphs) {
            for (String line : wrap(paragraph, 41)) { c.text(line, x + 168, yy, Theme.C3); yy += 12; }
            yy += 10;
        }
        c.text("UP/DOWN CHAPTER   WHEEL PAGE   SEARCH: /", x + 168, y + h - 18, Theme.C1);
        if (searchOpen) { c.fill(x + 170, y + 215, 260, 22, Theme.C0); c.text("SEARCH: " + search + Theme.CURSOR, x + 176, y + 222, Theme.HI); }
    }

    private String[] wrap(String input, int max) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : input.split(" ")) {
            if (line.length() > 0 && line.length() + word.length() + 1 > max) { out.add(line.toString()); line.setLength(0); }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out.toArray(new String[0]);
    }

    @Override public boolean mouseClicked(int mx, int my, int b) {
        if (b != 0) return false;
        if (mx >= x + 8 && mx <= x + 146 && my >= y + 24 && my < y + 24 + ARTICLES.length * 19) {
            int idx = (my - (y + 24)) / 19;
            if (idx >= 0 && idx < ARTICLES.length) selected = idx;
            return true;
        }
        return false;
    }
    @Override public boolean mouseScrolled(int mx, int my, double amount) { selected = Math.max(0, Math.min(ARTICLES.length - 1, selected + (amount < 0 ? 1 : -1))); return true; }
    @Override public boolean keyPressed(int key) {
        if (key == 265 || key == 263) selected = Math.max(0, selected - 1);
        else if (key == 264 || key == 262) selected = Math.min(ARTICLES.length - 1, selected + 1);
        else if (key == 47) searchOpen = !searchOpen;
        else if (key == 259 && searchOpen && !search.isEmpty()) search = search.substring(0, search.length() - 1);
        return true;
    }
    @Override public boolean charTyped(int cp) { if (searchOpen && cp >= 32 && cp < 127 && search.length() < 24) { search += (char) cp; return true; } return false; }
    @Override public List<Widget> hoverables() { return List.of(); }
}