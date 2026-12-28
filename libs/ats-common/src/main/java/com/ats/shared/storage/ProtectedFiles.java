package com.ats.shared.storage;

import com.ats.shared.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Files in one folder on the local disk, scanned and encrypted. Keys are generated ({@code yyyy/MM/<uuid>.<ext>}),
 * never taken from the name of an upload.
 */
public class ProtectedFiles {

    private static final Logger log = LoggerFactory.getLogger(ProtectedFiles.class);

    private final Path root;
    private final VirusScanner scanner;
    private final FileCipher cipher;

    ProtectedFiles(Path root, VirusScanner scanner, FileCipher cipher) {
        this.root = root.toAbsolutePath().normalize();
        this.scanner = scanner;
        this.cipher = cipher;
    }

    /** {@code prefix} is put in front of the key, e.g. {@code notes/}, or empty. */
    public String store(String prefix, String extension, byte[] content) {
        scanner.check(content);
        LocalDate today = LocalDate.now();
        String key = "%s%d/%02d/%s.%s".formatted(prefix, today.getYear(), today.getMonthValue(), UUID.randomUUID(),
                extension);
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, cipher.encrypt(content), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return key;
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not store the file", ex);
        }
    }

    public byte[] load(String key) {
        try {
            return cipher.decrypt(Files.readAllBytes(resolve(key)));
        } catch (NoSuchFileException ex) {
            throw new ResourceNotFoundException("The file is missing from storage");
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read the file", ex);
        }
    }

    /** False when the file could not be deleted. */
    public boolean delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
            return true;
        } catch (IOException ex) {
            log.warn("Could not delete file {}", key, ex);
            return false;
        }
    }

    /** Keys of the files written before {@code before}. */
    public List<String> findOlderThan(Instant before) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> file.toFile().lastModified() < before.toEpochMilli())
                    .map(file -> root.relativize(file).toString().replace('\\', '/')).toList();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not list the files", ex);
        }
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return path;
    }
}
