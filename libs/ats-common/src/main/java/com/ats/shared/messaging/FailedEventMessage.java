package com.ats.shared.messaging;

import java.time.Instant;

/** Content of the dead-letter topic: {@code consumer} gave up on {@code event} after {@code attempts}. */
public record FailedEventMessage(String consumer, int attempts, String error, Instant failedAt, EventMessage event) {
}
