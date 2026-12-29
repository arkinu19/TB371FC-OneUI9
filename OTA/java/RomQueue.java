package com.idm.fotaagent.enabler.ui.userinit;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** A verified download becomes visible to the boot scanner only at installation. */
final class RomQueue {
    private static final String READY = ".ready";
    private static final LinkOption NO_LINKS = LinkOption.NOFOLLOW_LINKS;

    private RomQueue() {}

    static final class Conflict extends IOException {
        Conflict(String message) { super(message); }
    }

    private static final class Integrity extends IOException {
        Integrity(String message) { super(message); }
    }

    static File ready(File dir, String zipName) {
        if (zipName == null || zipName.length() > 140 || !zipName.endsWith(".zip")
                || zipName.contains("..") || !zipName.matches("[A-Za-z0-9][A-Za-z0-9._-]*")
                || zipName.split("\\.", 2)[0].toUpperCase(Locale.ROOT)
                    .matches("CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]")) {
            throw new IllegalArgumentException("Invalid ROM ZIP filename");
        }
        return new File(dir, zipName + READY);
    }

    static synchronized void requireClear(File dir)throws IOException{
        checkQueue(directory(dir));
    }

    static synchronized File stage(File dir, File part, String zipName, String sha, long size)
            throws IOException {
        File staged = ready(dir, zipName);
        Path directory = directory(dir);
        Path source = child(directory, part);
        if (!source.getFileName().toString().equals(zipName + ".part"))
            throw new IOException("Unexpected ROM download path");
        Path target = directory.resolve(staged.getName());
        verify(source, sha, size);
        BasicFileAttributes existing = attributes(target);
        if (existing == null) {
            rename(source, target);
            return staged;
        }
        if (!existing.isRegularFile()) throw new Conflict("Unsafe staged ROM at the destination");
        try {
            verify(target, sha, size);
        } catch (Integrity mismatch) {
            Path saved = target.resolveSibling(target.getFileName() + ".saved-" + UUID.randomUUID());
            rename(target, saved);
            try {
                rename(source, target);
            } catch (IOException failed) {
                try {
                    rename(saved, target);
                } catch (IOException restoreFailed) {
                    failed.addSuppressed(restoreFailed);
                }
                throw failed;
            }
        }
        return staged;
    }

    static synchronized File importMatching(File dir,String name,String sha,long size) throws IOException {
        File deferred = ready(dir,name);
        Path root = directory(dir);
        Path active = root.resolve(name);
        Path cached = root.resolve(deferred.getName());
        checkQueue(root);
        if (attributes(active) != null) {
            boolean good = true;
            try { verify(active,sha,size); }
            catch (Integrity damaged) {
                // A broken copy with the official name. Keep it, but out of the way of the real one.
                good = false;
                setAside(active,".damaged-");
            }
            if (good) {
                if (attributes(cached) != null) {
                    try {
                        verify(cached,sha,size);
                        Files.delete(active); // The same bytes are already staged.
                        return deferred;
                    } catch (Integrity stale) { setAside(cached,".saved-"); }
                }
                rename(active,cached);
                return deferred;
            }
        }
        if (attributes(cached)==null) return null;
        try { verify(cached,sha,size); }
        catch (Integrity stale) { return null; } // stage() preserves an outdated file
        return deferred;
    }
    private static void setAside(Path file,String mark) throws IOException {
        rename(file, file.resolveSibling(file.getFileName() + mark + UUID.randomUUID()));
    }

    static synchronized void defer(File dir, File zip) throws IOException {
        Path directory = directory(dir);
        Path source = child(directory, zip);
        Path target = directory.resolve(ready(dir, zip.getName()).getName());
        regularFile(source);
        rename(source, target);
    }

    private static Path directory(File dir) throws IOException {
        Path result = dir.toPath().toAbsolutePath().normalize();
        BasicFileAttributes entry = attributes(result);
        if (entry == null || !entry.isDirectory()) throw new IOException("Invalid ROM queue directory");
        return result;
    }

    private static Path child(Path directory, File file) throws IOException {
        Path path = file.toPath().toAbsolutePath();
        if (!directory.equals(path.getParent())) throw new IOException("ROM file is outside the queue");
        return path;
    }

    private static BasicFileAttributes attributes(Path path) throws IOException {
        try {
            return Files.readAttributes(path, BasicFileAttributes.class, NO_LINKS);
        } catch (NoSuchFileException absent) {
            return null;
        }
    }

    private static BasicFileAttributes regularFile(Path path) throws IOException {
        BasicFileAttributes entry = attributes(path);
        if (entry == null || !entry.isRegularFile()) throw new IOException("Missing or unsafe ROM file");
        return entry;
    }

    private static void checkQueue(Path directory) throws IOException {
        checkEntries(directory);
        Path parent = directory.getParent();
        if (parent == null || !"OTA".equalsIgnoreCase(directory.getFileName().toString())) return;
        for (String name : new String[]{"OTA", "ota", "Ota"}) {
            Path alias = parent.resolve(name);
            if (directory.equals(alias)) continue;
            BasicFileAttributes entry = attributes(alias);
            if (entry == null) continue;
            if (!entry.isDirectory()) throw new IOException("Unsafe ROM queue path");
            if (!Files.isSameFile(directory, alias)) checkEntries(alias);
        }
    }

    // Other ZIPs in the folder are not an operation. The boot scan installs only what the project signed.
    private static void checkEntries(Path directory) throws IOException {
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            for (Path candidate : entries) {
                String name = candidate.getFileName().toString().toLowerCase(Locale.ROOT);
                if ("rollback".equals(name)) throw new Conflict("A complete rollback is already queued");
            }
        }
    }

    private static void rename(Path source, Path target) throws IOException {
        regularFile(source);
        if (attributes(target) != null) throw new Conflict("ROM queue destination already exists");
        Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
    }

    static File archived(File dir,String name,String hash,long size){
        try{
            Path folder=directory(dir).resolve("applied");
            if(!Files.isDirectory(folder,NO_LINKS))return null;
            ready(dir,name);
            Path file=folder.resolve(name);
            verify(file,hash,size);
            return file.toFile();
        }catch(IOException invalid){return null;}
    }
    static synchronized void checkRestore(File dir,File staged,String hash,long size)throws IOException{
        Path root=directory(dir);
        checkQueue(root);
        if(staged!=null){
            Path file=child(root,staged);
            if(!staged.getName().endsWith(".zip.ready"))throw new Conflict("Expected a staged package");
            verify(file,hash,size);
            checkQueue(root);
        }
    }

    private static void verify(Path source, String expectedSha, long size) throws IOException {
        if (expectedSha == null || !expectedSha.matches("[0-9a-fA-F]{64}"))
            throw new IOException("No trusted SHA-256 for this ROM file");
        BasicFileAttributes before = regularFile(source);
        if (size > 0 && before.size() != size) throw new Integrity("ROM size mismatch");
        MessageDigest sha;
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IOException("SHA-256 unavailable", unavailable);
        }
        byte[] buffer = new byte[128 * 1024];
        long count = 0;
        try (InputStream input = Files.newInputStream(source, NO_LINKS)) {
            int length;
            while ((length = input.read(buffer)) != -1) {
                sha.update(buffer, 0, length);
                count += length;
            }
        }
        BasicFileAttributes after = regularFile(source);
        if (count != before.size() || count != after.size()
                || !before.lastModifiedTime().equals(after.lastModifiedTime())
                || !Objects.equals(before.fileKey(), after.fileKey()))
            throw new IOException("ROM file changed during verification");

        byte[] bytes = sha.digest();
        char[] actual = new char[bytes.length * 2];
        String digits = "0123456789abcdef";
        for (int i = 0; i < bytes.length; i++) {
            actual[i * 2] = digits.charAt((bytes[i] & 0xff) >>> 4);
            actual[i * 2 + 1] = digits.charAt(bytes[i] & 0x0f);
        }
        if (!expectedSha.equalsIgnoreCase(new String(actual))) throw new Integrity("ROM SHA-256 mismatch");
    }
}
