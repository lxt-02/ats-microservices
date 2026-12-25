package com.ats.interview.infrastructure.persistence.record;

import com.ats.shared.persistence.AuditableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of table {@code interview_templates}. */
@Getter
@Setter
@NoArgsConstructor
public class InterviewTemplateRecord extends AuditableRecord {

    private String templateName;
    private String fileName;
    private String storageKey;
    private Long sizeBytes;
    private Boolean active;
}
