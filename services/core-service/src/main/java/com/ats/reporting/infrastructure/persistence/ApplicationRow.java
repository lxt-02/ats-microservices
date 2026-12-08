package com.ats.reporting.infrastructure.persistence;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class ApplicationRow {

    private Long applicationId;
    private Long jobId;
    private String source;
    private String utmSource;
    private String utmMedium;
    private String utmCampaign;
    private String status;
    private Instant appliedAt;
    private Boolean hmApproved;
    private Long assignedDepartmentId;
}
