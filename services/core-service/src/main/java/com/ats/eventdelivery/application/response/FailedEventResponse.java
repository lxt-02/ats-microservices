package com.ats.eventdelivery.application.response;

import java.time.Instant;

/** {@code recordKey} says which record is affected, e.g. {@code application-12}; no personal data. */
public record FailedEventResponse(Long id, String eventType, String recordKey, Instant occurredAt, String consumer,
                                  int attempts, String lastError, Instant failedAt) {
}
