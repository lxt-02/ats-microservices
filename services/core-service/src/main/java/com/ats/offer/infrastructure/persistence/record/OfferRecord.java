package com.ats.offer.infrastructure.persistence.record;

import com.ats.shared.persistence.AuditableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Row of {@code offers}. */
@Getter
@Setter
@NoArgsConstructor
public class OfferRecord extends AuditableRecord {

    private Long applicationId;
    private Long jobId;
    private int versionNo;
    private BigDecimal baseSalary;
    private String currency;
    private LocalDate startDate;
    private Integer validityDays;
    private String candidateNotes;
    private String internalNotes;
    private String status;
    private int submission;
    private Instant sentAt;
    private Instant expiresAt;
    private Instant closedAt;
    private String closeReason;
    private int version;
}
