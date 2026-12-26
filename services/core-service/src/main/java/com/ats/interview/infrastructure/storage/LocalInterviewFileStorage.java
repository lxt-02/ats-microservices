package com.ats.interview.infrastructure.storage;

import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.infrastructure.configuration.InterviewStorageProperties;
import com.ats.shared.storage.FileProtection;
import com.ats.shared.storage.ProtectedFiles;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/** Keeps the files, encrypted, on the local disk under {@code ats.storage.interview-directory}. */
@Component
public class LocalInterviewFileStorage implements InterviewFileStorage {

    private final ProtectedFiles files;

    public LocalInterviewFileStorage(InterviewStorageProperties properties, FileProtection protection) {
        this.files = protection.folder(properties.getInterviewDirectory());
    }

    @Override
    public String store(String folder, byte[] content) {
        return files.store(folder.replaceAll("[^a-z]", "") + "/", "xlsx", content);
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
