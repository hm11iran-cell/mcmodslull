package dev.pipboy.pixelated.backup;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;

/**
 * Backup and restore of everything the mod saves: the settings/data JSON and the remembered maps.
 * Pure Java (paths are passed in). Zips live in {configDir}/pipboy_backups. Import validates entry names (no path escapes)
 * and sizes, writes to a temp file first, and keeps the previous JSON as .before_import.
 */
public final class BackupIO {
    public static final String JSON = "pipboy_pixelated.json";
    public static final String MAPS = "pipboy_maps/";
    private static final long MAX_ENTRY = 64L << 20, MAX_TOTAL = 256L << 20;

    private BackupIO() {}

    public static Path dir(Path config) { return config.resolve("pipboy_backups"); }

    /** @return the created zip. */
    public static Path export(Path config) throws IOException {
        Files.createDirectories(dir(config));
        Path out = dir(config).resolve("pipboy_backup_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".zip");
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(out)))) {
            Path json = config.resolve(JSON);
            if (Files.exists(json)) put(z, JSON, json);
            Path maps = config.resolve("pipboy_maps");
            if (Files.isDirectory(maps)) try (DirectoryStream<Path> ds = Files.newDirectoryStream(maps)) {
                for (Path p : ds) if (Files.isRegularFile(p)) put(z, MAPS + p.getFileName(), p);
            }
        }
        return out;
    }

    private static void put(ZipOutputStream z, String name, Path p) throws IOException {
        z.putNextEntry(new ZipEntry(name)); Files.copy(p, z); z.closeEntry();
    }

    /** Backups, newest first. */
    public static List<Path> list(Path config) {
        List<Path> out = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir(config), "pipboy_backup_*.zip")) { for (Path p : ds) out.add(p); } catch (IOException ignored) { }
        out.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        return out;
    }

    /** @return number of files restored. Throws if the zip is not a Pip-Boy backup. */
    public static int restore(Path config, Path zip) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        long total = 0;
        try (ZipInputStream in = new ZipInputStream(new BufferedInputStream(Files.newInputStream(zip)))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                String n = e.getName();
                if (e.isDirectory()) continue;
                boolean ok = n.equals(JSON) || (n.startsWith(MAPS) && n.indexOf('/', MAPS.length()) < 0 && !n.contains("..") && n.length() > MAPS.length());
                if (!ok) continue;                                   // ignore anything else, never trust names
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int r; long size = 0;
                while ((r = in.read(buf)) > 0) { size += r; total += r; if (size > MAX_ENTRY || total > MAX_TOTAL) throw new IOException("backup too large"); bo.write(buf, 0, r); }
                files.put(n, bo.toByteArray());
            }
        }
        if (!files.containsKey(JSON)) throw new IOException("not a Pip-Boy backup (no " + JSON + ")");
        Path json = config.resolve(JSON);
        if (Files.exists(json)) Files.copy(json, config.resolve(JSON + ".before_import"), StandardCopyOption.REPLACE_EXISTING);
        Files.createDirectories(config.resolve("pipboy_maps"));
        int n = 0;
        for (var e : files.entrySet()) {
            Path target = config.resolve(e.getKey()).normalize();
            if (!target.startsWith(config.normalize())) continue;
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.write(tmp, e.getValue());
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            n++;
        }
        return n;
    }
}
