package com.ats.privacy.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code privacy_notices}. */
@Getter
@Setter
@NoArgsConstructor
public class PrivacyNoticeRecord {

    private String version;
    private String content;
    private Instant publishedAt;
}
