package com.ats.privacy.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code privacy_request_steps}. */
@Getter
@Setter
@NoArgsConstructor
public class PrivacyStepRecord {

    private Long requestId;
    private String serviceName;
    private Instant confirmedAt;
}
