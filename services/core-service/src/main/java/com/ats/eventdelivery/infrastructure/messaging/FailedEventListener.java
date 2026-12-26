package com.ats.eventdelivery.infrastructure.messaging;

import com.ats.eventdelivery.application.usecase.ManageFailedEventsUseCase;
import com.ats.eventdelivery.infrastructure.persistence.FailedEventMapper;
import com.ats.shared.messaging.FailedEventMessage;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Keeps the dead-letter topic of all services in the database, where admins can work with it. */
@Component
@ConditionalOnProperty(name = "ats.messaging.enabled", matchIfMissing = true)
public class FailedEventListener {

    private final ManageFailedEventsUseCase useCase;
    private final ObjectMapper json;

    public FailedEventListener(ManageFailedEventsUseCase useCase, ObjectMapper json, FailedEventMapper mapper,
                               MeterRegistry metrics) {
        this.useCase = useCase;
        this.json = json;
        Gauge.builder("ats.events.failed", mapper, FailedEventMapper::countFailed)
                .description("Events an admin has to look at").strongReference(true).register(metrics);
    }

    @KafkaListener(id = "failed-events", topics = "${ats.messaging.failed-topic:ats.events.failed}",
            groupId = "${spring.application.name}")
    public void on(ConsumerRecord<String, String> record) {
        useCase.add(json.readValue(record.value(), FailedEventMessage.class));
    }
}
