package com.ats.candidate.infrastructure.storage;

import com.ats.candidate.application.port.out.CvFileStorage;
import com.ats.candidate.infrastructure.configuration.CvStorageProperties;
import com.ats.shared.storage.FileProtection;
import com.ats.shared.storage.ProtectedFiles;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

/** Keeps CV files, encrypted, on the local disk under {@code ats.storage.cv-directory}. */
@Component
public class LocalCvFileStorage implements CvFileStorage {

    private final ProtectedFiles files;

    public LocalCvFileStorage(CvStorageProperties properties, FileProtection protection) {
        this.files = protection.folder(properties.getCvDirectory());
    }

    @Override
    public String store(byte[] content, String fileName) {
        String lower = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        return files.store("", lower.endsWith(".docx") ? "docx" : "pdf", content);
    }

    @Override
    public byte[] load(String key) {
        return files.load(key);
    }

    @Override
    public boolean delete(String key) {
        return files.delete(key);
    }

    @Override
    public List<String> findOlderThan(Instant before) {
        return files.findOlderThan(before);
    }
}
