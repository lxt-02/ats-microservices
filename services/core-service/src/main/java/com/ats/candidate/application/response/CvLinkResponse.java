package com.ats.candidate.application.response;

import java.time.Instant;

/** {@code url} is a path on this API. */
public record CvLinkResponse(String url, Instant expiresAt) {
}
