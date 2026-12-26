package com.ats.shared.web;

import org.slf4j.MDC;

import java.util.UUID;

/** NFR-QA-11: one id in the logs of every service that handles a request or its events. */
public final class CorrelationId {

    public static final String HEADER = "X-Correlation-Id";
    private static final String KEY = "correlationId";

    private CorrelationId() {
    }

    public static String currentOrNew() {
        String current = MDC.get(KEY);
        return current == null ? UUID.randomUUID().toString() : current;
    }

    /** Runs the action with this id; a missing or strange one is replaced. */
    public static void run(String id, Runnable action) {
        String before = MDC.get(KEY);
        MDC.put(KEY, id != null && id.matches("[A-Za-z0-9._-]{1,64}") ? id : UUID.randomUUID().toString());
        try {
            action.run();
        } finally {
            if (before == null) {
                MDC.remove(KEY);
            } else {
                MDC.put(KEY, before);
            }
        }
    }
}
