package com.ats.shared.messaging;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

/** What travels through Kafka. The same {@code id} always means the same event, however often it is delivered. */
public record EventMessage(String id, String type, int version, Instant occurredAt, String correlationId, String key,
                           JsonNode data) {
}
