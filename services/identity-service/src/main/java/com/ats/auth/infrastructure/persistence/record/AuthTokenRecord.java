package com.ats.auth.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code auth_tokens}. */
@Getter
@Setter
@NoArgsConstructor
public class AuthTokenRecord {

    private Long id;
    private Long userId;
    private String purpose;
    private String tokenHash;
    private Instant expiresAt;
    private Instant usedAt;
    private Instant createdAt;
}
