package com.ats.support;

import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/** Events published while answering HTTP requests; Spring's ApplicationEvents only sees those of the test thread. */
@Component
public class RecordedEvents {

    private final List<Object> events = new CopyOnWriteArrayList<>();

    @EventListener
    public void record(PayloadApplicationEvent<?> event) {
        events.add(event.getPayload());
    }

    public void clear() {
        events.clear();
    }

    public <T> Stream<T> stream(Class<T> type) {
        return events.stream().filter(type::isInstance).map(type::cast);
    }
}
