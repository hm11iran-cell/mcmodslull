import dev.pipboy.pixelated.map.MapMemory;
import java.nio.file.*;
public class MapMemoryTest {
    static int fails;
    static void check(boolean b, String m) { if (!b) { fails++; System.out.println("FAIL " + m); } }
    public static void main(String[] a) throws Exception {
        MapMemory m = new MapMemory();
        check(m.get("o", 0, 0) == -1, "empty");
        m.put("o", 4, 8, 0x123456); m.put("o", 5, 8, 0xFFFFFF);        // 5 is off the 4-grid: ignored
        check(m.get("o", 4, 8) == 0x123456, "get");
        check(m.get("o", 5, 8) == 0x123456, "same sample cell");
        check(m.get("n", 4, 8) == -1, "other dim");
        m.put("o", -4, -4, 0xABCDEF);
        check(m.get("o", -4, -4) == 0xABCDEF, "negative coords");
        check(m.chunkCount() == 2, "chunks " + m.chunkCount());
        Path f = Files.createTempDirectory("mm").resolve("x.bin");
        m.save(f);
        MapMemory r = MapMemory.load(f);
        check(r.get("o", 4, 8) == 0x123456 && r.get("o", -4, -4) == 0xABCDEF && r.chunkCount() == 2, "roundtrip");
        Files.write(f, new byte[]{1, 2, 3});
        check(MapMemory.load(f).chunkCount() == 0, "corrupt -> empty");
        MapMemory big = new MapMemory();
        for (int i = 0; i < MapMemory.CAP + 500; i++) big.put("o", i * 16, 0, 1);
        check(big.chunkCount() == MapMemory.CAP, "cap " + big.chunkCount());
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
    }
}
