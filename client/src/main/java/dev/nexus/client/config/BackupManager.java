package dev.nexus.client.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Zips the instance's {@code config/} folder and Nexus profiles ({@code nexus/}) into
 * {@code nexus/backups/}. Restores are queued and applied by {@link dev.nexus.client.NexusPreLaunch}
 * at the next start, before any mod reads its config (restoring while running would be
 * overwritten by mods saving on exit). Keeps the newest {@link #KEEP} automatic backups.
 */
public final class BackupManager {
    private static final Logger LOG = LoggerFactory.getLogger("Nexus");
    public static final int KEEP = 10;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Path gameDir, backups, pendingRestore;

    public BackupManager(Path gameDir) {
        this.gameDir = gameDir;
        this.backups = gameDir.resolve("nexus").resolve("backups");
        this.pendingRestore = gameDir.resolve("nexus").resolve("pending-restore.txt");
    }

    public Path dir() { return backups; }

    public List<Path> list() {
        if (!Files.isDirectory(backups)) return List.of();
        try (Stream<Path> s = Files.list(backups)) {
            return s.filter(p -> p.toString().endsWith(".zip")).sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed()).toList();
        } catch (IOException e) { return List.of(); }
    }

    /** Creates a backup; label is "manual" or "auto". Returns the zip. */
    public Path create(String label) throws IOException {
        Files.createDirectories(backups);
        Path zip = backups.resolve("backup-" + LocalDateTime.now().format(STAMP) + "-" + label + ".zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            add(out, gameDir.resolve("config"), "config/");
            add(out, gameDir.resolve("nexus"), "nexus/");
        }
        prune();
        return zip;
    }

    private void add(ZipOutputStream out, Path root, String prefix) throws IOException {
        if (!Files.isDirectory(root)) return;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                String rel = root.relativize(p).toString().replace('\\', '/');
                if (prefix.equals("nexus/") && (rel.startsWith("backups/") || rel.startsWith("exports/") || rel.endsWith(".tmp"))) continue;
                if (Files.size(p) > 16_000_000) continue; // configs only; skip caches/huge files
                out.putNextEntry(new ZipEntry(prefix + rel));
                Files.copy(p, out);
                out.closeEntry();
            }
        }
    }

    private void prune() throws IOException {
        List<Path> auto = list().stream().filter(p -> p.getFileName().toString().endsWith("-auto.zip")).toList();
        for (int i = KEEP; i < auto.size(); i++) Files.deleteIfExists(auto.get(i));
    }

    public void queueRestore(Path zip) throws IOException {
        if (!zip.getParent().equals(backups)) throw new IOException("Only backups from nexus/backups can be restored");
        Files.writeString(pendingRestore, zip.getFileName().toString());
    }

    public String pendingRestore() {
        try { return Files.isRegularFile(pendingRestore) ? Files.readString(pendingRestore).trim() : null; } catch (IOException e) { return null; }
    }

    public void cancelRestore() throws IOException { Files.deleteIfExists(pendingRestore); }

    /** Applies a queued restore. Called from the pre-launch entrypoint only. Zip-slip safe. */
    public void applyPendingRestore() {
        String name = pendingRestore();
        if (name == null) return;
        try {
            Path zip = backups.resolve(name);
            if (!zip.normalize().startsWith(backups) || !Files.isRegularFile(zip)) throw new IOException("Backup " + name + " not found");
            create("before-restore");
            Path root = gameDir.toAbsolutePath().normalize();
            try (ZipFile z = new ZipFile(zip.toFile())) {
                Enumeration<? extends ZipEntry> en = z.entries();
                while (en.hasMoreElements()) {
                    ZipEntry e = en.nextElement();
                    if (e.isDirectory()) continue;
                    String n = e.getName();
                    if (!(n.startsWith("config/") || n.startsWith("nexus/"))) continue;
                    Path dest = root.resolve(n).normalize();
                    if (!dest.startsWith(root)) continue; // zip-slip guard
                    Files.createDirectories(dest.getParent());
                    try (InputStream in = z.getInputStream(e); OutputStream o = Files.newOutputStream(dest)) { in.transferTo(o); }
                }
            }
            LOG.info("Restored configuration backup {}", name);
        } catch (Exception e) {
            LOG.error("Configuration restore failed", e);
        } finally {
            try { cancelRestore(); } catch (IOException ignored) {}
        }
    }
}
