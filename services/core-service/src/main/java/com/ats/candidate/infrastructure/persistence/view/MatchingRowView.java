package com.ats.candidate.infrastructure.persistence.view;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class MatchingRowView {

    private Long applicationId;
    private Long candidateId;
    private String candidateName;
    private String status;
    private Instant appliedAt;
    private String cvParseStatus;
    private Integer experienceMonths;
}
