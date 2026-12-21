package dev.pipboy.pixelated.gfx;

/** Original 8x8 icon set, order matches tools/gen_assets.py and textures/gui/icons.png (8 columns). */
public enum Icon {
    STAT, ITEMS, MAP, DATA, RADIO, GUIDE, SETTINGS, SEARCH,
    STAR, BOOKMARK, ARROW_L, ARROW_R, ARROW_U, ARROW_D, CLOSE, PLAY,
    PAUSE, NEXT, PREV, VOLUME, LOCK, WARNING, LED, HEART,
    HUNGER, XP, COMPASS, WAYPOINT, NOTE, CHECK_OFF, CHECK_ON, FOLDER,
    COVER, LEVER_ON, LEVER_OFF, ARCADE, ENCHANT, BUNKER;

    public static final int CELL = 8;
    public static final int COLUMNS = 8;
    public static final int ATLAS_W = 64;
    public static final int ATLAS_H = 40;

    /** Detailed 16x16 atlas (textures/gui/icons16.png), same order, 8 columns, 128x80. */
    public static final int CELL16 = 16;
    public static final int ATLAS16_W = 128;
    public static final int ATLAS16_H = 80;

    public final int u16 = (ordinal() % COLUMNS) * CELL16;
    public final int v16 = (ordinal() / COLUMNS) * CELL16;
    public final int u = (ordinal() % COLUMNS) * CELL;
    public final int v = (ordinal() / COLUMNS) * CELL;
}
