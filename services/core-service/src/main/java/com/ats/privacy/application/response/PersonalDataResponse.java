package com.ats.privacy.application.response;

import java.time.Instant;

/** The page behind the link: what the person can choose. */
public record PersonalDataResponse(boolean inTalentPool, Instant linkExpiresAt) {
}
