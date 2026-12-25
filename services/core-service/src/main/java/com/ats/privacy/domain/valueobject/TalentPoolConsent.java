package com.ats.privacy.domain.valueobject;

import java.time.Instant;

/** The latest answer of a candidate to "keep my profile"; {@code withdrawnAt} is null while it stands. */
public record TalentPoolConsent(Long candidateId, Instant givenAt, Instant withdrawnAt) {
}
