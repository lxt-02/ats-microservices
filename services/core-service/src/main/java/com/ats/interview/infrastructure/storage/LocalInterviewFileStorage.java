package com.ats.interview.infrastructure.storage;

import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.infrastructure.configuration.InterviewStorageProperties;
import com.ats.shared.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.UUID;

/** Local disk under {@code ats.storage.interview-directory}; keys are generated, never taken from file names. */
@Component
public class LocalInterviewFileStorage implements InterviewFileStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalInterviewFileStorage.class);

    private final Path root;

    public LocalInterviewFileStorage(InterviewStorageProperties properties) {
        this.root = Path.of(properties.getInterviewDirectory()).toAbsolutePath().normalize();
    }

    @Override
    public String store(String folder, byte[] content) {
        LocalDate today = LocalDate.now();
        String key = "%s/%d/%02d/%s.xlsx".formatted(folder.replaceAll("[^a-z]", ""), today.getYear(),
                today.getMonthValue(), UUID.randomUUID());
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return key;
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not store interview file", ex);
        }
    }

    @Override
    public byte[] load(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (NoSuchFileException ex) {
            throw new ResourceNotFoundException("Interview file is missing from storage");
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read interview file", ex);
        }
    }

    @Override
    public boolean delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
            return true;
        } catch (IOException ex) {
            log.warn("Could not delete interview file {}", key, ex);
            return false;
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
