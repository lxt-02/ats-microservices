package com.ats.interview.application.service;

import com.ats.shared.infrastructure.time.ClockConfiguration;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Component
public class InterviewClock {

    private final Clock clock;

    public InterviewClock(Clock clock) {
        this.clock = clock;
    }

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ClockConfiguration.BUSINESS_ZONE);
    }
}
