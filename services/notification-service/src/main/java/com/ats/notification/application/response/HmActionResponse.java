package com.ats.notification.application.response;

import java.time.Instant;
import java.util.List;

/** What the hiring manager sees when opening the actionable link (no login needed). */
public record HmActionResponse(Long applicationId, String applicationCode, String candidateName, String jobTitle,
                               String stageName, List<String> skills, List<String> experience, Instant expiresAt,
                               boolean usable, String decision) {
}
