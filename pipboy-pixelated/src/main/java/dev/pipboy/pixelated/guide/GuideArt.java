package dev.pipboy.pixelated.guide;

import dev.pipboy.pixelated.gfx.Canvas;

import java.util.Map;

/** Small original 12x12 pixel illustrations for guide pages ('#' bright, 'o' mid, '.' dim, space empty). Drawn with fills, scaled by an integer. */
public final class GuideArt {
    private GuideArt() {}

    private static final Map<String, String[]> ART = Map.of(
        "log", new String[]{"  ########  ", " #oooooooo# ", "#o########o#", "#o#oooooo#o#", "#o#o####o#o#", "#o#o#oo#o#o#", "#o#o####o#o#", "#o#oooooo#o#", "#o########o#", " #oooooooo# ", "  ########  ", "            "},
        "house", new String[]{"     ##     ", "    ####    ", "   ######   ", "  ########  ", " ##########", "############", " #oooooooo# ", " #oo####oo# ", " #oo#oo#oo# ", " #oo#oo#oo# ", " ########## ", "            "},
        "pick", new String[]{"  ########  ", " ##oooooo## ", "##o      o##", "#o   ##   o#", "     ##     ", "     ##     ", "     ##     ", "     ##     ", "     ##     ", "     ##     ", "     ##     ", "            "},
        "apple", new String[]{"      #     ", "     #      ", "   ##  ##   ", "  ########  ", " ##########", " ##oo######", " ##o#######", " ########## ", "  ########  ", "   ######   ", "    ####    ", "            "},
        "sword", new String[]{"          ##", "         ###", "        ### ", "       ###  ", "  #   ###   ", "  ## ###    ", "   ####     ", "    ##      ", "   ####     ", "  ##  ##    ", " ##         ", "            "},
        "portal", new String[]{" ########## ", " #........# ", " #.oooooo.# ", " #.o####o.# ", " #.o####o.# ", " #.o####o.# ", " #.o####o.# ", " #.o####o.# ", " #.oooooo.# ", " #........# ", " ########## ", "            "},
        "eye", new String[]{"            ", "   ######   ", " ##oooooo## ", "#oo######oo#", "#o###oo###o#", "#o##o##o##o#", "#o###oo###o#", "#oo######oo#", " ##oooooo## ", "   ######   ", "            ", "            "},
        "redstone", new String[]{"            ", "    ##      ", "   ####     ", "  ######    ", "   o####    ", "    ##o###  ", "      #####o", "     ###### ", "      ####  ", "       ##   ", "            ", "            "},
        "book", new String[]{" ########## ", "#oooooooooo#", "#o########o#", "#o#oooooo#o#", "#o########o#", "#o#oooooo#o#", "#o########o#", "#o#oooooo#o#", "#o########o#", "#oooooooooo#", " ########## ", "            "},
        "star", new String[]{"     ##     ", "     ##     ", "    ####    ", "############", " ########## ", "  ########  ", "  ########  ", " ####  #### ", " ###    ### ", "##        ##", "            ", "            "}
    );

    public static boolean has(String id) { return id != null && ART.containsKey(id); }

    public static void draw(Canvas c, String id, int x, int y, int scale, int hi, int mid, int dim) {
        String[] rows = ART.get(id);
        if (rows == null) return;
        for (int r = 0; r < rows.length; r++) for (int col = 0; col < rows[r].length(); col++) {
            char ch = rows[r].charAt(col);
            if (ch == ' ') continue;
            c.fill(x + col * scale, y + r * scale, scale, scale, ch == '#' ? hi : ch == 'o' ? mid : dim);
        }
    }
}
