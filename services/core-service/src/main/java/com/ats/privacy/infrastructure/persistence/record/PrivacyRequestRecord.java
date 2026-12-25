package com.ats.privacy.infrastructure.persistence.record;

import com.ats.shared.persistence.BaseRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code privacy_requests}. */
@Getter
@Setter
@NoArgsConstructor
public class PrivacyRequestRecord extends BaseRecord {

    private String requestType;
    private String status;
    private String email;
    private Instant createdAt;
    private Instant dueAt;
    private Instant finishedAt;
    private String finishedBy;
    private String refusalReason;
    private Instant alertedAt;
}
