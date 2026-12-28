package com.ats.job.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code job_alerts}. */
@Getter
@Setter
@NoArgsConstructor
public class JobAlertRecord {

    private Long id;
    private String email;
    private String keyword;
    private Long departmentId;
    private String location;
    private Instant createdAt;
    private Instant confirmedAt;
    private Instant checkedAt;
}
