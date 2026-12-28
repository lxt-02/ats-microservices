package com.ats.shared.messaging;

import com.ats.shared.web.CorrelationId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Saves events in the transaction of the change they report; {@link EventRelay} sends them. */
@Component
public class EventOutbox {

    private static final Logger log = LoggerFactory.getLogger(EventOutbox.class);

    private static final int VERSION = 1;

    private final EventMapper mapper;
    private final ObjectMapper json;
    private final Clock clock;

    EventOutbox(EventMapper mapper, ObjectMapper json, Clock clock) {
        this.mapper = mapper;
        this.json = json;
        this.clock = clock;
    }

    /** Fails without a transaction: the event could be lost or report a change that never happened. */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void on(IntegrationEvent event) {
        save(new EventMessage(UUID.randomUUID().toString(), IntegrationEvent.typeOf(event.getClass()), VERSION,
                clock.instant(), CorrelationId.currentOrNew(), event.recordKey(), json.valueToTree(event)));
    }

    /** Sends an event once more, with its own id: whoever has processed it ignores it (UC-04.10). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void resend(EventMessage message) {
        save(message);
    }

    private void save(EventMessage message) {
        EventRecord record = new EventRecord();
        record.setEventId(message.id());
        record.setEventType(message.type());
        record.setRecordKey(message.key());
        record.setMessage(json.writeValueAsString(message));
        Instant now = clock.instant();
        record.setCreatedAt(now);
        mapper.insertOutbox(record);
        log.info("Saved event {} {} of {}", message.type(), message.id(), message.key());
    }
}
