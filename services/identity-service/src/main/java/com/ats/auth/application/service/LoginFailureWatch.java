package com.ats.auth.application.service;

import com.ats.auth.application.event.RepeatedLoginFailuresEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * NFR-SEC-03: tells the admins about 10 failed logins from one address within 15 minutes, once per 15 minutes. Counted
 * in memory: a restart only starts the count again, and an attacker cannot fill the database.
 */
@Component
public class LoginFailureWatch {

    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_ADDRESSES = 10_000;
    private static final Logger log = LoggerFactory.getLogger(LoginFailureWatch.class);

    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final Map<String, Count> counts = new HashMap<>();

    public LoginFailureWatch(ApplicationEventPublisher events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    private record Count(Instant since, int failures) {
    }

    /** Call it in the transaction of the login. */
    public void failed(String ipAddress) {
        if (ipAddress != null && count(ipAddress) == MAX_FAILURES) {
            log.warn("{} failed logins from {}", MAX_FAILURES, ipAddress);
            events.publishEvent(new RepeatedLoginFailuresEvent(ipAddress, MAX_FAILURES, (int) WINDOW.toMinutes()));
        }
    }

    private synchronized int count(String ipAddress) {
        Instant now = clock.instant();
        if (counts.size() >= MAX_ADDRESSES) {
            counts.values().removeIf(count -> isOver(count, now));
        }
        Count updated = counts.compute(ipAddress, (address, count) -> count == null || isOver(count, now)
                ? new Count(now, 1) : new Count(count.since(), count.failures() + 1));
        return updated.failures();
    }

    private static boolean isOver(Count count, Instant now) {
        return !now.isBefore(count.since().plus(WINDOW));
    }
}
