package com.ats.candidate.application.response;

import com.ats.candidate.domain.aggregate.EvaluationNote;
import com.ats.candidate.domain.enums.NoteType;

import java.time.Instant;

public record EvaluationNoteResponse(Long id, Long authorId, NoteType type, String content, Instant createdAt) {

    public static EvaluationNoteResponse from(EvaluationNote note) {
        return new EvaluationNoteResponse(note.getId(), note.getAuthorId(), note.getType(), note.getContent(),
                note.getCreatedAt());
    }
}
