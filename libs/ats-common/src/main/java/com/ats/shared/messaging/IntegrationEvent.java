package com.ats.shared.messaging;

/**
 * An event other services receive. Publish it as a Spring event inside the transaction of the change: it is saved in
 * the outbox with it. The type is the class name without "Event". It carries identifiers and states only, never names,
 * contact details, salaries or link tokens (BRULE-30); mark a component that must stay in the service with
 * {@code @JsonIgnore}.
 */
public interface IntegrationEvent {

    /** Events with the same key are delivered in order, e.g. {@code application-12}. */
    String recordKey();

    static String typeOf(Class<? extends IntegrationEvent> event) {
        return event.getSimpleName().replaceFirst("Event$", "");
    }
}
