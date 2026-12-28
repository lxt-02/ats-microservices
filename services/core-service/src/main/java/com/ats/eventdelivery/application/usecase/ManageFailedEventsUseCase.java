package com.ats.eventdelivery.application.usecase;

import com.ats.eventdelivery.application.response.FailedEventResponse;
import com.ats.eventdelivery.infrastructure.persistence.FailedEventMapper;
import com.ats.eventdelivery.infrastructure.persistence.FailedEventRecord;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.messaging.EventOutbox;
import com.ats.shared.messaging.FailedEventMessage;
import com.ats.shared.web.PageResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.Collection;
import java.util.List;

/** UC-04.10 Monitor Event Delivery. */
@Service
public class ManageFailedEventsUseCase {

    private static final Logger log = LoggerFactory.getLogger(ManageFailedEventsUseCase.class);

    private final FailedEventMapper mapper;
    private final EventOutbox outbox;
    private final ObjectMapper json;
    private final Clock clock;

    public ManageFailedEventsUseCase(FailedEventMapper mapper, EventOutbox outbox, ObjectMapper json, Clock clock) {
        this.mapper = mapper;
        this.outbox = outbox;
        this.json = json;
        this.clock = clock;
    }

    @Transactional
    public void add(FailedEventMessage failure) {
        EventMessage event = failure.event();
        FailedEventRecord record = new FailedEventRecord();
        record.setEventId(event.id());
        record.setConsumer(failure.consumer());
        record.setEventType(event.type());
        record.setOccurredAt(event.occurredAt());
        record.setMessage(json.writeValueAsString(event));
        record.setAttempts(failure.attempts());
        record.setLastError(failure.error());
        record.setLastFailedAt(failure.failedAt());
        if (mapper.addFailure(record) == 0) {
            mapper.insert(record);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<FailedEventResponse> list(int page, int size) {
        return PageResponse.of(mapper.findFailed(size, (page - 1) * size).stream()
                .map(record -> new FailedEventResponse(record.getId(), record.getEventType(), event(record).key(),
                        record.getOccurredAt(), record.getConsumer(), record.getAttempts(), record.getLastError(),
                        record.getLastFailedAt())).toList(), page, size, mapper.countFailed());
    }

    /**
     * Sends the events again. They leave the list and come back with the new error if they fail again; services that
     * have already processed them ignore them.
     */
    @Transactional
    public void replay(Collection<Long> ids, String actor) {
        for (Long id : ids.stream().distinct().sorted().toList()) {
            FailedEventRecord record = lock(id);
            outbox.resend(event(record));
            mapper.markHandled(id, "REPLAYED", actor, clock.instant(), null);
        }
    }

    @Transactional
    public void dismiss(Long id, String reason, String actor) {
        FailedEventRecord record = lock(id);
        mapper.markHandled(id, "DISMISSED", actor, clock.instant(), reason.trim());
        log.info("Event {} ({}) dismissed by user {}: {}", record.getEventId(), record.getEventType(), actor,
                reason.trim());
    }

    private FailedEventRecord lock(Long id) {
        FailedEventRecord record = mapper.lockFailed(id);
        if (record == null) {
            throw new ResourceNotFoundException("Failed event not found: " + id);
        }
        return record;
    }

    private EventMessage event(FailedEventRecord record) {
        return json.readValue(record.getMessage(), EventMessage.class);
    }
}
