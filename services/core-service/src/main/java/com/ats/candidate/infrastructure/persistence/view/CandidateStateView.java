package com.ats.candidate.infrastructure.persistence.view;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class CandidateStateView {

    private Long candidateId;
    private String email;
    private int hiredCount;
    private int openCount;
    private Instant lastClosedAt;
}
