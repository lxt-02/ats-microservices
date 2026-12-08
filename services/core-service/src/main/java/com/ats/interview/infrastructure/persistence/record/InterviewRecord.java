package com.ats.interview.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Row of table {@code interviews}. */
@Getter
@Setter
@NoArgsConstructor
public class InterviewRecord {

    private Long id;
    private Long applicationId;
    private Long jobId;
    private Long candidateId;
    private String interviewRound;
    private String status;
    private Instant scheduledAt;
    private Integer durationMinutes;
    private String location;
    private String interviewerName;
    private String interviewerEmail;
    private Long interviewerUserId;
    private Long templateId;
    private String notesInterviewerName;
    private LocalDate interviewDate;
    private String result;
    private BigDecimal score;
    private String comments;
    private String notesFileKey;
    private String notesFileName;
    private Instant notesImportedAt;
    private String cancelReason;
    private Instant createdAt;
    private String createdBy;
    private Instant updatedAt;
    private String updatedBy;
}
