package com.ats.privacy.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code candidate_consents}. */
@Getter
@Setter
@NoArgsConstructor
public class ConsentRecord {

    private Long candidateId;
    private Instant givenAt;
    private Instant withdrawnAt;
}
