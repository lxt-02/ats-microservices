package com.ats.shared.messaging;

import java.util.Set;

/** What a service does with events of other services. */
public interface EventHandler {

    Set<String> types();

    /**
     * Collects what is needed, e.g. from other services, outside a transaction. The returned effect runs in the
     * transaction that marks the event as processed, so it happens exactly once. Any exception counts as a failed
     * attempt.
     */
    Runnable prepare(EventMessage event);
}
