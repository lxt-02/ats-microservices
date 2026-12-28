package com.ats.shared.messaging;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code outbox_events} and {@code processed_events}; {@code message} is an {@link EventMessage} as JSON. */
@Getter
@Setter
@NoArgsConstructor
class EventRecord {

    private Long id;
    private String eventId;
    private String eventType;
    private String recordKey;
    private String message;
    private Instant createdAt;
}
