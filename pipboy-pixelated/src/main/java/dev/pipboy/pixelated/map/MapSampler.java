package dev.pipboy.pixelated.map;

import dev.pipboy.pixelated.gfx.DynTex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.awt.image.BufferedImage;

/**
 * Builds the explored-area map from block map colors of chunks the client has loaded. One CELLS x CELLS color grid is
 * filled incrementally on the client thread (at most 1500 cells per frame) and, when complete, uploaded as ONE texture that
 * replaces the previous one. A rebuild starts when the player enters a new chunk, the zoom or dimension changes, or after 3 s.
 * Unloaded chunks stay transparent; nothing is requested from the server.
 */
public final class MapSampler {
    public static final int CELLS = 108, SCALE = 2;          // texture is CELLS*SCALE = 216 px
    private final int[] colors = new int[CELLS * CELLS];
    private final int[] heights = new int[CELLS * CELLS];
    private int next = CELLS * CELLS;                         // idle until a rebuild starts
    private int blocksPerCell = 1, centerX, centerZ;
    private long lastBuild;
    private String dim = "";
    private int lastChunkX = Integer.MIN_VALUE, lastChunkZ;
    private Identifier current;
    private int counter;
    private MapMemory memory;
    public void setMemory(MapMemory m) { memory = m; }

    public Identifier texture() { return current; }
    public int blocksPerCell() { return blocksPerCell; }
    public int centerX() { return centerX; }
    public int centerZ() { return centerZ; }

    /** Call every frame while the MAP tab is visible. (panX, panZ) is the pan offset in blocks. */
    public void tick(ClientLevel level, double px, double pz, int py, int zoom, int panX, int panZ) {
        int bpc = 1 << (Math.max(1, Math.min(6, zoom)) - 1);         // 1 .. 32 blocks per cell
        int cxm = (int) Math.floor(px) + panX, czm = (int) Math.floor(pz) + panZ;
        String d = level.dimension().identifier().toString();
        long now = System.currentTimeMillis();
        boolean chunkChanged = (cxm >> 4) != lastChunkX || (czm >> 4) != lastChunkZ;
        if ((bpc != blocksPerCell || !d.equals(dim)) || (next >= colors.length && (chunkChanged || now - lastBuild > 3000))) {   // zoom/dimension change restarts at once, even mid-build
            blocksPerCell = bpc; dim = d; centerX = cxm; centerZ = czm; next = 0; lastBuild = now;
            lastChunkX = cxm >> 4; lastChunkZ = czm >> 4;
        }
        if (next >= colors.length) return;
        boolean ceiling = level.dimensionType().hasCeiling();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int end = Math.min(colors.length, next + 1500);
        for (; next < end; next++) {
            int cx = next % CELLS, cz = next / CELLS;
            int wx = centerX + (cx - CELLS / 2) * blocksPerCell, wz = centerZ + (cz - CELLS / 2) * blocksPerCell;
            mp.set(wx, 0, wz);
            if (!level.hasChunkAt(mp)) {                                  // not loaded: use remembered color (darkened) when we have one
                int rem = memory == null ? -1 : memory.get(dim, wx, wz);
                colors[next] = rem < 0 ? 0 : 0xFF000000 | ((rem >> 1) & 0x7F7F7F) + 0x0A0A0A;
                continue;
            }
            int y;
            if (ceiling) {                                           // nether-like: first solid block below the player
                y = Math.min(py + 2, level.getMaxY()); int floor = Math.max(level.getMinY(), y - 40);
                while (y > floor && level.getBlockState(mp.set(wx, y, wz)).isAir()) y--;
            } else y = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz) - 1;
            mp.set(wx, y, wz);
            BlockState st = level.getBlockState(mp);
            int col = st.getMapColor(level, mp).col;
            heights[next] = y;
            if (memory != null) memory.put(dim, wx, wz, col);
            int shade = 0;
            if (cz > 0 && colors[next - CELLS] != 0) shade = Integer.signum(y - heights[next - CELLS]) * 18;   // relief: lighter when higher than the cell to the north
            colors[next] = 0xFF000000 | shadeRgb(col, shade);
        }
        if (next >= colors.length) upload();
    }

    private static int shadeRgb(int rgb, int d) {
        int r = Math.max(0, Math.min(255, ((rgb >> 16) & 255) + d)), g = Math.max(0, Math.min(255, ((rgb >> 8) & 255) + d)), b = Math.max(0, Math.min(255, (rgb & 255) + d));
        return r << 16 | g << 8 | b;
    }

    private void upload() {
        BufferedImage img = new BufferedImage(CELLS * SCALE, CELLS * SCALE, BufferedImage.TYPE_INT_ARGB);
        for (int z = 0; z < CELLS; z++) for (int x = 0; x < CELLS; x++) {
            int col = colors[z * CELLS + x];
            for (int dz = 0; dz < SCALE; dz++) for (int dx = 0; dx < SCALE; dx++) img.setRGB(x * SCALE + dx, z * SCALE + dz, col);
        }
        Identifier id = Identifier.fromNamespaceAndPath("pipboy_pixelated", "map/m" + (counter++));
        try {
            DynTex.register(id, img);
            Identifier old = current; current = id;
            if (old != null) DynTex.release(old);
        } catch (Exception e) { /* keep the previous texture */ }
    }

    public void release() { if (current != null) { DynTex.release(current); current = null; } next = colors.length; lastChunkX = Integer.MIN_VALUE; }
}
