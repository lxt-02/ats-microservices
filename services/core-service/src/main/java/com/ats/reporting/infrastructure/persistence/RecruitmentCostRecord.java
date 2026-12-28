package com.ats.reporting.infrastructure.persistence;

import com.ats.shared.persistence.AuditableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Row of table {@code recruitment_costs}. */
@Getter
@Setter
@NoArgsConstructor
public class RecruitmentCostRecord extends AuditableRecord {

    private LocalDate costDate;
    private BigDecimal amount;
    private String source;
    private Long jobId;
    private String description;
}
