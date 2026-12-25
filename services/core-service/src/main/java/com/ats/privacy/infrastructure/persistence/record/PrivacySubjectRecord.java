package com.ats.privacy.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of {@code privacy_request_candidates}. */
@Getter
@Setter
@NoArgsConstructor
public class PrivacySubjectRecord {

    private Long requestId;
    private Long candidateId;
}
