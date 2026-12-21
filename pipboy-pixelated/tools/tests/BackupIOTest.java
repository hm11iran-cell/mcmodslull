import dev.pipboy.pixelated.backup.BackupIO;
import java.io.*; import java.nio.file.*; import java.util.zip.*;
public class BackupIOTest {
    static int fails; static void check(boolean b, String m) { if (!b) { fails++; System.out.println("FAIL " + m); } }
    public static void main(String[] a) throws Exception {
        Path cfg = Files.createTempDirectory("cfg");
        Files.writeString(cfg.resolve("pipboy_pixelated.json"), "{\"a\":1}");
        Files.createDirectories(cfg.resolve("pipboy_maps")); Files.write(cfg.resolve("pipboy_maps/sp_w.bin"), new byte[]{1,2,3});
        Path z = BackupIO.export(cfg);
        check(Files.exists(z) && BackupIO.list(cfg).size() == 1, "export + list");
        Files.writeString(cfg.resolve("pipboy_pixelated.json"), "{\"a\":2}"); Files.delete(cfg.resolve("pipboy_maps/sp_w.bin"));
        int n = BackupIO.restore(cfg, z);
        check(n == 2, "restored " + n);
        check(Files.readString(cfg.resolve("pipboy_pixelated.json")).equals("{\"a\":1}"), "json restored");
        check(Files.readString(cfg.resolve("pipboy_pixelated.json.before_import")).equals("{\"a\":2}"), "previous kept");
        check(Files.size(cfg.resolve("pipboy_maps/sp_w.bin")) == 3, "map restored");
        // malicious zip: path escape + no json
        Path bad = cfg.resolve("evil.zip");
        try (ZipOutputStream o = new ZipOutputStream(Files.newOutputStream(bad))) { o.putNextEntry(new ZipEntry("../evil.txt")); o.write(1); o.closeEntry(); o.putNextEntry(new ZipEntry("pipboy_maps/../../x")); o.write(1); o.closeEntry(); }
        boolean threw = false; try { BackupIO.restore(cfg, bad); } catch (IOException e) { threw = true; }
        check(threw, "no json -> rejected");
        check(!Files.exists(cfg.getParent().resolve("evil.txt")), "no escape");
        // zip with json + escape entry: escape ignored
        Path mix = cfg.resolve("mix.zip");
        try (ZipOutputStream o = new ZipOutputStream(Files.newOutputStream(mix))) { o.putNextEntry(new ZipEntry("pipboy_pixelated.json")); o.write("{}".getBytes()); o.closeEntry(); o.putNextEntry(new ZipEntry("pipboy_maps/../../evil2")); o.write(1); o.closeEntry(); }
        check(BackupIO.restore(cfg, mix) == 1, "only json restored");
        check(!Files.exists(cfg.getParent().resolve("evil2")), "no escape 2");
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
    }
}
