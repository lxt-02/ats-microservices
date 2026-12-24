package com.ats.job.infrastructure.persistence.record;

import com.ats.shared.persistence.AuditableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of table {@code skills}. */
@Getter
@Setter
@NoArgsConstructor
public class SkillRecord extends AuditableRecord {

    private String skillName;
    private String category;
    private boolean deleted;
}
