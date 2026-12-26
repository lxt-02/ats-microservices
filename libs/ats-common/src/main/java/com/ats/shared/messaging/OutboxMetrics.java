package com.ats.shared.messaging;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** NFR-QA-11: undelivered events and the age of the oldest one. */
@Component
class OutboxMetrics implements MeterBinder {

    private final EventMapper mapper;
    private final Clock clock;

    OutboxMetrics(EventMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        Gauge.builder("ats.outbox.undelivered", mapper, EventMapper::countUnpublished)
                .description("Events waiting to be sent to Kafka").strongReference(true).register(registry);
        Gauge.builder("ats.outbox.oldest.age", this, OutboxMetrics::oldestAge).baseUnit("seconds")
                .description("Age of the oldest event waiting").strongReference(true).register(registry);
    }

    private double oldestAge() {
        Instant oldest = mapper.findOldestUnpublished();
        return oldest == null ? 0 : Math.max(0, Duration.between(oldest, clock.instant()).toSeconds());
    }
}
