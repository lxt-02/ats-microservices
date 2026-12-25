package com.ats.privacy.infrastructure.persistence.record;

import com.ats.shared.persistence.BaseRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code privacy_links}. */
@Getter
@Setter
@NoArgsConstructor
public class PrivacyLinkRecord extends BaseRecord {

    private String email;
    private Instant createdAt;
    private Instant expiresAt;
}
