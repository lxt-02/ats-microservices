package com.ats.interview.domain.aggregate;

import java.time.Instant;
import java.util.Objects;

/**
 * A company-standard Interview Notes Excel template (UC-04.6), attached to Technical Interview invitations.
 * The system never generates per-candidate copies (BR-02.3).
 */
public class InterviewTemplate {

    private static final int MAX_NAME = 255;

    private final Long id;
    private String name;
    private final String fileName;
    private final String storageKey;
    private final long sizeBytes;
    private boolean active;
    private final Instant createdAt;
    private final String createdBy;
    private Instant updatedAt;
    private String updatedBy;

    private InterviewTemplate(Long id, String name, String fileName, String storageKey, long sizeBytes,
                              boolean active, Instant createdAt, String createdBy, Instant updatedAt,
                              String updatedBy) {
        this.id = id;
        this.name = name;
        this.fileName = fileName;
        this.storageKey = Objects.requireNonNull(storageKey);
        this.sizeBytes = sizeBytes;
        this.active = active;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.updatedAt = updatedAt;
        this.updatedBy = updatedBy;
    }

    public static InterviewTemplate upload(String name, String fileName, String storageKey, long sizeBytes,
                                           String actor, Instant now) {
        return new InterviewTemplate(null, validName(name, fileName), fileName, storageKey, sizeBytes, true, now,
                actor, now, actor);
    }

    public static InterviewTemplate restore(Long id, String name, String fileName, String storageKey, long sizeBytes,
                                            boolean active, Instant createdAt, String createdBy, Instant updatedAt,
                                            String updatedBy) {
        return new InterviewTemplate(id, name, fileName, storageKey, sizeBytes, active, createdAt, createdBy,
                updatedAt, updatedBy);
    }

    public void update(String newName, boolean newActive, String actor, Instant now) {
        name = validName(newName, fileName);
        active = newActive;
        updatedAt = now;
        updatedBy = actor;
    }

    private static String validName(String name, String fileName) {
        String value = name == null || name.isBlank() ? fileName : name.trim();
        if (value == null || value.isBlank() || value.length() > MAX_NAME) {
            throw new IllegalArgumentException("Template name is required (max " + MAX_NAME + " characters)");
        }
        return value;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getFileName() { return fileName; }
    public String getStorageKey() { return storageKey; }
    public long getSizeBytes() { return sizeBytes; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCreatedBy() { return createdBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }
}
