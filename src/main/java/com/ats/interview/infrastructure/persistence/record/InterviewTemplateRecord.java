package com.ats.interview.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code interview_templates}. */
@Getter
@Setter
@NoArgsConstructor
public class InterviewTemplateRecord {

    private Long id;
    private String templateName;
    private String fileName;
    private String storageKey;
    private Long sizeBytes;
    private Boolean active;
    private Instant createdAt;
    private String createdBy;
    private Instant updatedAt;
    private String updatedBy;
}
