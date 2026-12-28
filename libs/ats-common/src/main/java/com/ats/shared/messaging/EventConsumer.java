package com.ats.shared.messaging;

import com.ats.shared.web.CorrelationId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Hands an event to its {@link EventHandler} unless it was processed before (BRULE-30). */
@Component
public class EventConsumer {

    private static final Logger log = LoggerFactory.getLogger(EventConsumer.class);

    private final Map<String, EventHandler> handlers = new HashMap<>();
    private final EventMapper mapper;
    private final ObjectMapper json;
    private final TransactionTemplate transaction;
    private final Clock clock;

    EventConsumer(List<EventHandler> handlers, EventMapper mapper, ObjectMapper json,
                  PlatformTransactionManager transactions, Clock clock) {
        for (EventHandler handler : handlers) {
            for (String type : handler.types()) {
                if (this.handlers.put(type, handler) != null) {
                    throw new IllegalStateException("Two handlers for event " + type);
                }
            }
        }
        this.mapper = mapper;
        this.json = json;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    /** Events this service has no handler for are ignored. */
    public void consume(EventMessage event) {
        EventHandler handler = handlers.get(event.type());
        if (handler == null || mapper.isProcessed(event.id())) {
            return;
        }
        CorrelationId.run(event.correlationId(), () -> {
            Runnable effect = handler.prepare(event);
            transaction.executeWithoutResult(status -> {
                if (mapper.insertProcessed(processed(event)) == 1) {
                    effect.run();
                }
            });
            log.info("Processed event {} {} of {}", event.type(), event.id(), event.key());
        });
    }

    /** An event this service has processed. */
    public Optional<EventMessage> find(String eventId) {
        return Optional.ofNullable(mapper.findProcessedMessage(eventId))
                .map(message -> json.readValue(message, EventMessage.class));
    }

    private EventRecord processed(EventMessage event) {
        EventRecord record = new EventRecord();
        record.setEventId(event.id());
        record.setEventType(event.type());
        record.setMessage(json.writeValueAsString(event));
        record.setCreatedAt(clock.instant());
        return record;
    }
}
