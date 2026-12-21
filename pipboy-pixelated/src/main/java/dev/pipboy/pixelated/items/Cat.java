package dev.pipboy.pixelated.items;

import java.util.Set;

/**
 * Rule-based item categories for the filter chips. The game has no category registry a client can read
 * reliably, so these use item tags from data files, Minecraft's own block/food flags and path rules.
 * They are a browsing aid and are described as approximate in the UI; they never hide an item from ALL.
 */
public final class Cat {
    private Cat() {}

    public static final int BLOCKS = 1, TOOLS = 2, COMBAT = 4, FOOD = 8, REDSTONE = 16, BREWING = 32, DECOR = 64, MATERIALS = 128;
    public static final String[] NAMES = {"blocks", "tools", "combat", "food", "redstone", "brewing", "decor", "materials"};

    /** Mask for a chip/category word such as "blocks" (also accepts a trailing s-less form), or 0. */
    public static int fromName(String s) {
        for (int i = 0; i < NAMES.length; i++) {
            String n = NAMES[i];
            if (n.equals(s) || (n.endsWith("s") && n.substring(0, n.length() - 1).equals(s))) return 1 << i;
        }
        return 0;
    }

    private static final Set<String> REDSTONE_IDS = Set.of("redstone", "redstone_block", "redstone_torch", "repeater", "comparator", "piston",
            "sticky_piston", "observer", "hopper", "dropper", "dispenser", "lever", "tripwire_hook", "target", "daylight_detector",
            "note_block", "tnt", "lightning_rod", "sculk_sensor", "calibrated_sculk_sensor", "crafter", "slime_block", "honey_block",
            "rail", "powered_rail", "detector_rail", "activator_rail", "redstone_lamp", "bell");
    private static final Set<String> BREWING_IDS = Set.of("potion", "splash_potion", "lingering_potion", "tipped_arrow", "glass_bottle",
            "brewing_stand", "cauldron", "blaze_powder", "blaze_rod", "nether_wart", "fermented_spider_eye", "ghast_tear", "magma_cream",
            "rabbit_foot", "phantom_membrane", "dragon_breath", "glistering_melon_slice", "spider_eye", "pufferfish", "turtle_helmet",
            "experience_bottle", "honey_bottle");
    private static final Set<String> TOOLS_IDS = Set.of("shears", "flint_and_steel", "fishing_rod", "brush", "spyglass", "compass", "clock",
            "lead", "name_tag", "carrot_on_a_stick", "warped_fungus_on_a_stick", "bucket", "water_bucket", "lava_bucket", "milk_bucket",
            "saddle", "elytra", "recovery_compass", "map", "filled_map");
    private static final Set<String> COMBAT_IDS = Set.of("bow", "crossbow", "trident", "mace", "shield", "totem_of_undying", "arrow",
            "spectral_arrow", "wind_charge", "turtle_helmet", "elytra");
    private static final Set<String> MATERIAL_WORDS_EXACT = Set.of("stick", "string", "feather", "leather", "bone", "flint", "clay_ball", "brick",
            "nether_brick", "paper", "slime_ball", "gunpowder", "coal", "charcoal", "diamond", "emerald", "lapis_lazuli", "quartz",
            "amethyst_shard", "netherite_scrap", "ender_pearl", "ender_eye", "prismarine_shard", "prismarine_crystals", "glowstone_dust",
            "sugar", "egg", "ink_sac", "glow_ink_sac", "rabbit_hide", "scute", "armadillo_scute", "heart_of_the_sea", "nautilus_shell",
            "echo_shard", "disc_fragment_5", "copper_ingot", "iron_ingot", "gold_ingot", "netherite_ingot", "book", "snowball");

    public static int classify(String id, boolean blockItem, boolean food, TagIndex tags) {
        int p = id.indexOf(':');
        String path = p < 0 ? id : id.substring(p + 1);
        int m = 0;
        if (blockItem) m |= BLOCKS;
        if (food) m |= FOOD;

        // tools
        if (tags.contains("minecraft:pickaxes", id) || tags.contains("minecraft:axes", id) || tags.contains("minecraft:shovels", id)
                || tags.contains("minecraft:hoes", id) || path.endsWith("_pickaxe") || path.endsWith("_axe") || path.endsWith("_shovel")
                || path.endsWith("_hoe") || TOOLS_IDS.contains(path)) m |= TOOLS;

        // combat (weapons and armor)
        if (tags.contains("minecraft:swords", id) || tags.contains("minecraft:arrows", id)
                || tags.contains("minecraft:head_armor", id) || tags.contains("minecraft:chest_armor", id)
                || tags.contains("minecraft:leg_armor", id) || tags.contains("minecraft:foot_armor", id)
                || tags.contains("minecraft:enchantable/weapon", id) || tags.contains("minecraft:enchantable/bow", id)
                || tags.contains("minecraft:enchantable/crossbow", id) || tags.contains("minecraft:enchantable/trident", id)
                || tags.contains("minecraft:enchantable/mace", id) || tags.contains("minecraft:enchantable/armor", id)
                || path.endsWith("_sword") || path.endsWith("_helmet") || path.endsWith("_chestplate") || path.endsWith("_leggings")
                || path.endsWith("_boots") || path.endsWith("_spear") || path.endsWith("_horse_armor") || COMBAT_IDS.contains(path)) m |= COMBAT;

        // redstone
        if (REDSTONE_IDS.contains(path) || path.endsWith("_button") || path.endsWith("_pressure_plate") || path.endsWith("_rail")
                || path.contains("redstone")) m |= REDSTONE;

        // brewing
        if (BREWING_IDS.contains(path) || path.endsWith("_potion")) m |= BREWING;

        // decor
        if (tags.contains("minecraft:banners", id) || tags.contains("minecraft:beds", id) || tags.contains("minecraft:candles", id)
                || tags.contains("minecraft:wool_carpets", id) || tags.contains("minecraft:wool", id) || tags.contains("minecraft:flowers", id)
                || tags.contains("minecraft:saplings", id) || tags.contains("minecraft:signs", id) || tags.contains("minecraft:hanging_signs", id)
                || tags.contains("minecraft:terracotta", id) || tags.contains("minecraft:skulls", id)
                || path.contains("banner") || path.contains("painting") || path.contains("candle") || path.contains("carpet")
                || path.endsWith("_bed") || path.equals("flower_pot") || path.endsWith("lantern") || path.endsWith("_head")
                || path.endsWith("_skull") || path.equals("item_frame") || path.equals("glow_item_frame") || path.endsWith("_sign")
                || path.endsWith("stained_glass") || path.endsWith("stained_glass_pane") || path.endsWith("_concrete")
                || path.endsWith("_glazed_terracotta") || path.endsWith("_wool")) m |= DECOR;

        // materials: crafting and smelting ingredients that are not blocks
        if (!blockItem && (MATERIAL_WORDS_EXACT.contains(path) || path.endsWith("_ingot") || path.endsWith("_nugget") || path.startsWith("raw_")
                || path.endsWith("_shard") || path.endsWith("_dust") || path.endsWith("_scrap") || path.endsWith("_dye")
                || path.endsWith("_upgrade_smithing_template") || path.endsWith("_armor_trim_smithing_template"))) m |= MATERIALS;
        return m;
    }
}
