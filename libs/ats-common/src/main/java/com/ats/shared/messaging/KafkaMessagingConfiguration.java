package com.ats.shared.messaging;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** The Kafka side: topics, the listener, and what happens after a failed attempt. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "ats.messaging.enabled", matchIfMissing = true)
public class KafkaMessagingConfiguration {

    private static final Logger log = LoggerFactory.getLogger(KafkaMessagingConfiguration.class);
    private static final int PARTITIONS = 3;
    private static final int MAX_ERROR = 500;

    @Bean
    KafkaAdmin.NewTopics eventTopics(MessagingProperties properties) {
        NewTopic events = TopicBuilder.name(properties.getTopic()).partitions(PARTITIONS).build();
        NewTopic failed = TopicBuilder.name(properties.getFailedTopic()).partitions(1).build();
        return new KafkaAdmin.NewTopics(events, failed);
    }

    /** Used by Spring Boot for every {@code @KafkaListener}. */
    @Bean
    DefaultErrorHandler eventErrorHandler(KafkaTemplate<String, String> kafka, ObjectMapper json,
                                          MessagingProperties properties, Clock clock,
                                          @Value("${spring.application.name}") String consumer) {
        int attempts = properties.getRetryDelays().size() + 1;
        DefaultErrorHandler handler = new DefaultErrorHandler((record, failure) -> {
            if (!record.topic().equals(properties.getTopic()) && !(rootOf(failure) instanceof JacksonException)) {
                throw new IllegalStateException("Kept until it is stored in the failed list", failure);
            }
            if (!record.topic().equals(properties.getTopic())) {
                log.error("Message at offset {} of {} is unreadable, skipped", record.offset(), record.topic());
                return;
            }
            EventMessage event;
            try {
                event = json.readValue((String) record.value(), EventMessage.class);
            } catch (JacksonException ex) {
                log.error("Message at offset {} of {} is unreadable, skipped", record.offset(), record.topic());
                return;
            }
            String error = describe(failure);
            log.error("Event {} ({}) failed {} times: {}", event.id(), event.type(), attempts, error, failure);
            send(kafka, properties.getFailedTopic(), event.key(), json.writeValueAsString(
                    new FailedEventMessage(consumer, attempts, error, clock.instant(), event)));
        }, delays(properties));
        // Every failure gets all its attempts, e.g. also a ClassCastException, which Spring would give up at once
        handler.setClassifications(Map.of(), true);
        return handler;
    }

    @Bean
    EventListenerAdapter eventListenerAdapter(EventConsumer consumer, ObjectMapper json) {
        return new EventListenerAdapter(consumer, json);
    }

    static class EventListenerAdapter {

        private final EventConsumer consumer;
        private final ObjectMapper json;

        EventListenerAdapter(EventConsumer consumer, ObjectMapper json) {
            this.consumer = consumer;
            this.json = json;
        }

        @KafkaListener(id = "events", idIsGroup = false, topics = "${ats.messaging.topic:ats.events}",
                groupId = "${spring.application.name}")
        void on(ConsumerRecord<String, String> record) {
            consumer.consume(json.readValue(record.value(), EventMessage.class));
        }
    }

    /** The cause in one line for the admin, without email addresses (UC-04.10: no personal data). */
    static String describe(Throwable failure) {
        Throwable cause = rootOf(failure);
        String text = (cause.getClass().getSimpleName() + ": " + cause.getMessage())
                .replaceAll("\\s+", " ").replaceAll("[^\\s@<>\"]+@[^\\s@<>\"]+", "[email]");
        return text.substring(0, Math.min(text.length(), MAX_ERROR));
    }

    private static Throwable rootOf(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }

    /** Fails when Kafka did not take it; then the event is tried again instead of being lost. */
    private static void send(KafkaTemplate<String, String> kafka, String topic, String key, String value) {
        try {
            kafka.send(topic, key, value).get(15, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not write to " + topic, ex);
        }
    }

    private static BackOff delays(MessagingProperties properties) {
        return () -> {
            Iterator<Duration> delays = properties.getRetryDelays().iterator();
            return () -> delays.hasNext() ? delays.next().toMillis() : BackOffExecution.STOP;
        };
    }
}
