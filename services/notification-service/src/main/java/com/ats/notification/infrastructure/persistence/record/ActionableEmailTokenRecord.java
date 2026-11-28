package com.ats.notification.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code actionable_email_tokens}. */
@Getter
@Setter
@NoArgsConstructor
public class ActionableEmailTokenRecord {

    private Long id;
    private String tokenHash;
    private Long applicationId;
    private Long hiringManagerId;
    private Instant expiresAt;
    private Instant usedAt;
    private String decision;
    private Instant createdAt;
}
