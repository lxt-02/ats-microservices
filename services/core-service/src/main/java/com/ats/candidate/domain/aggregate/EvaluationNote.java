package com.ats.candidate.domain.aggregate;

import com.ats.candidate.domain.enums.NoteType;

import java.time.Instant;
import java.util.Objects;

/** UC-02.8: an internal comment on an application by a recruiter or hiring manager. */
public class EvaluationNote {

    public static final int MAX_LENGTH = 2000;

    private final Long id;
    private final Long applicationId;
    private final Long authorId;
    private final NoteType type;
    private final String content;
    private final Instant createdAt;

    private EvaluationNote(Long id, Long applicationId, Long authorId, NoteType type, String content,
                           Instant createdAt) {
        this.id = id;
        this.applicationId = Objects.requireNonNull(applicationId, "Application is required");
        this.authorId = Objects.requireNonNull(authorId, "Author is required");
        this.type = type == null ? NoteType.PRE_SCREEN : type;
        this.content = Objects.requireNonNull(content, "Note content is required");
        this.createdAt = createdAt;
    }

    public static EvaluationNote write(Long applicationId, Long authorId, NoteType type, String content,
                                       Instant now) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Note content is required");
        }
        if (content.trim().length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Note must not exceed 2,000 characters");
        }
        return new EvaluationNote(null, applicationId, authorId, type, content.trim(), now);
    }

    public static EvaluationNote restore(Long id, Long applicationId, Long authorId, NoteType type,
                                         String content, Instant createdAt) {
        return new EvaluationNote(id, applicationId, authorId, type, content, createdAt);
    }

    public Long getId() {
        return id;
    }

    public Long getApplicationId() {
        return applicationId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public NoteType getType() {
        return type;
    }

    public String getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
