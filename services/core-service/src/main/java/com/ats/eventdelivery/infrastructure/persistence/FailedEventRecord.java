package com.ats.eventdelivery.infrastructure.persistence;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code failed_events}; {@code message} is the event as JSON. */
@Getter
@Setter
@NoArgsConstructor
public class FailedEventRecord {

    private Long id;
    private String eventId;
    private String consumer;
    private String eventType;
    private Instant occurredAt;
    private String message;
    private int attempts;
    private String lastError;
    private Instant lastFailedAt;
}
