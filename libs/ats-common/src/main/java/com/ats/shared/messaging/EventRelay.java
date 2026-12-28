package com.ats.shared.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sends the outbox to Kafka, in order and one instance at a time. An event is marked only once Kafka has it, so after a
 * crash it may be sent twice but is never lost. While Kafka is down the events wait in the database.
 */
@Component
@ConditionalOnProperty(name = "ats.messaging.enabled", matchIfMissing = true)
public class EventRelay {

    private static final Logger log = LoggerFactory.getLogger(EventRelay.class);
    private static final int BATCH = 100;
    private static final Duration KEEP_PUBLISHED = Duration.ofDays(7);
    /** Longer than Kafka keeps the events, so a repeated delivery is always recognised. */
    private static final Duration KEEP_PROCESSED = Duration.ofDays(60);

    private final EventMapper mapper;
    private final KafkaTemplate<String, String> kafka;
    private final MessagingProperties properties;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private boolean failing;

    EventRelay(EventMapper mapper, KafkaTemplate<String, String> kafka, MessagingProperties properties,
               PlatformTransactionManager transactions, Clock clock) {
        this.mapper = mapper;
        this.kafka = kafka;
        this.properties = properties;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${ats.messaging.relay-delay:1000}")
    public void sendAll() {
        while (Boolean.TRUE.equals(transaction.execute(status -> sendBatch()))) {
            // keep going while full batches come back
        }
    }

    @Scheduled(cron = "${ats.messaging.cleanup-cron:0 30 3 * * *}")
    public void deleteOld() {
        Instant now = clock.instant();
        transaction.executeWithoutResult(status -> {
            mapper.deletePublished(now.minus(KEEP_PUBLISHED));
            mapper.deleteProcessed(now.minus(KEEP_PROCESSED));
        });
    }

    /** Stops at the first failure, so later events never overtake it. True when there may be more to send. */
    private boolean sendBatch() {
        if (mapper.lockRelay() == null) {
            return false;
        }
        List<EventRecord> batch = mapper.findUnpublished(BATCH);
        for (EventRecord event : batch) {
            try {
                kafka.send(properties.getTopic(), event.getRecordKey(), event.getMessage()).get(15, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return false;
            } catch (Exception ex) {
                if (!failing) {
                    log.warn("Kafka is not available, events wait in the outbox: {}", ex.getMessage());
                }
                failing = true;
                return false;
            }
            failing = false;
            mapper.markPublished(event.getId(), clock.instant());
        }
        return batch.size() == BATCH;
    }
}
