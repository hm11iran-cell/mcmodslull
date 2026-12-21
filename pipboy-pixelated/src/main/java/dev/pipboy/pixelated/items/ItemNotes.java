package dev.pipboy.pixelated.items;

import java.util.HashMap;
import java.util.Map;

/** Short original notes: what an item is for, plus a joke for the few interesting ones. Vanilla ids only; anything else has no note. */
public final class ItemNotes {
    public record Note(String purpose, String joke) {}

    private static final Map<String, Note> N = new HashMap<>();
    private static void n(String id, String purpose, String joke) { N.put("minecraft:" + id, new Note(purpose, joke)); }

    static {
        n("crafting_table", "Opens the 3x3 crafting grid. Almost everything past tools starts here.", "The only desk job where you build the office out of the desk.");
        n("furnace", "Smelts ores, cooks food and burns logs into charcoal.", "Hot take: it has never once been told to chill.");
        n("torch", "Lights an area so hostile mobs stop spawning on lit blocks.", "Cheaper than therapy for a fear of the dark.");
        n("diamond_pickaxe", "Mines everything up to obsidian and ancient debris prep.", "Ore veins hear it coming and start updating their résumés.");
        n("netherite_ingot", "Upgrades diamond gear into netherite, stronger and fireproof.", "A diamond that went to the gym and came back angrier.");
        n("elytra", "Glide with a chestplate-slot wing pair; pair it with fireworks to climb.", "Turns \"I'll be back in a minute\" into a three-day trip.");
        n("totem_of_undying", "Held in a hand, it saves you once from lethal damage.", "A life insurance policy with no paperwork and a lot of sparkles.");
        n("ender_pearl", "Throw it to teleport to where it lands; you take a little fall damage.", "Fast travel, with trust issues about where it lands.");
        n("eye_of_ender", "Points toward the nearest stronghold and activates end portal frames.", "A very expensive compass that only knows one address.");
        n("golden_apple", "Heals and gives short regeneration and absorption.", "An apple a day keeps the zombies away, if you can afford the gold.");
        n("enchanted_golden_apple", "A much stronger golden apple, for emergencies.", "Break glass in case of Warden.");
        n("bucket", "Carries water, lava, milk, fish or powder snow.", "The most versatile container; sadly it won't hold your opinions.");
        n("water_bucket", "Cancels fall damage, extinguishes fire and moves water around.", "The \"undo\" key for lava and bad landings.");
        n("lava_bucket", "Fuel for furnaces and a way to make obsidian; very dangerous to carry carelessly.", "A hot drink that is absolutely not a drink.");
        n("tnt", "Explodes after a short fuse; used for mining and demolition.", "Quick way to meet your neighbors, or at least their chickens.");
        n("beacon", "Gives nearby players area effects when powered by a pyramid of mineral blocks.", "A lighthouse for people who already know where they're going.");
        n("shulker_box", "Portable storage that keeps its contents when broken.", "A suitcase with better manners than any airline.");
        n("ender_chest", "Shared personal storage reachable from every ender chest you place.", "Your attic, but it follows you around the multiverse.");
        n("trident", "Throwable weapon; with Riptide it launches you in water or rain.", "Poseidon's idea of a fidget toy.");
        n("fishing_rod", "Catches fish, treasure and junk, and can pull mobs and items.", "Patience in stick form, now with occasional boots.");
        n("compass", "Points to the world spawn point.", "Always pointing home, like a very polite relative.");
        n("recovery_compass", "Points to where you last died.", "A reminder, with a needle, of exactly where it went wrong.");
        n("clock", "Shows the time of day in the overworld.", "Right twice a day, mostly accurate otherwise.");
        n("bed", "Sets your respawn point and skips the night when everyone sleeps.", "The only furniture that explodes in the Nether, which says something.");
        n("shield", "Blocks melee attacks, arrows and many hits while raised.", "Has all the answers, as long as you raise it in time.");
        n("bow", "Fires arrows at range; hold to charge for more damage.", "Stringing people along, one arrow at a time.");
        n("book", "Crafting ingredient for bookshelves, enchanted books and writable books.", "Knowledge: the original item you carry but never read.");
        n("bookshelf", "Placed around an enchanting table to raise the available enchantment levels.", "Holds a lot of books and none of the reading.");
        n("enchanting_table", "Spend lapis and levels to enchant gear with random choices.", "Gambling, but the house is made of obsidian.");
        n("anvil", "Combines and renames items, and repairs gear with materials.", "Heavy, expensive and still more reliable than most plans.");
        n("grindstone", "Removes enchantments, returning a little experience.", "Marie Kondo for your gear: does it spark joy? No? Out.");
        n("cake", "Restores hunger when eaten from a placed block, slice by slice.", "The cake is real, and it is on the counter.");
        n("firework_rocket", "Launches elytra flyers and can be fired as an explosive.", "Celebrates and propels you into trouble in one item.");
    }

    private ItemNotes() {}

    public static Note get(String id) { return N.get(id); }
}
