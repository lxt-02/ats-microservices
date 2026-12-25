package com.ats.interview.application.service;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.valueobject.BusyPeriod;
import com.ats.interview.domain.valueobject.InterviewSlot;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * BRULE-21: the open slots and interviews of one interviewer (matched by email, ignoring case) never overlap, across
 * all jobs and rounds. Call {@link #lock} first, in the same transaction.
 */
@Component
public class InterviewerCalendar {

    private final InterviewRepository interviewRepository;

    public InterviewerCalendar(InterviewRepository interviewRepository) {
        this.interviewRepository = interviewRepository;
    }

    /** Always in the same order, so two batches with the same interviewers cannot block each other. */
    public void lock(Collection<String> emails) {
        emails.stream().map(email -> email.trim().toLowerCase(Locale.ROOT)).distinct().sorted()
                .forEach(interviewRepository::lockInterviewer);
    }

    /** The interview may be new or have a new time; it does not clash with its own earlier time. */
    public void ensureFree(Interview interview) {
        boolean busy = findBusy(interview.getInterviewerEmail(), interview.getScheduledAt(), interview.endsAt())
                .stream().anyMatch(other -> other.interviewId() == null
                        || !other.interviewId().equals(interview.getId()));
        if (busy) {
            throw InterviewRuleViolation.interviewerBusy(interview.getApplicationId(), interview.getScheduledAt());
        }
    }

    /** Slots of one interviewer, ordered by start. */
    public void ensureFree(List<InterviewSlot> slots) {
        List<BusyPeriod> busy = findBusy(slots.getFirst().interviewer().email(), slots.getFirst().startsAt(),
                slots.getLast().endsAt());
        for (InterviewSlot slot : slots) {
            if (busy.stream().anyMatch(other -> other.overlaps(slot.startsAt(), slot.endsAt()))) {
                throw InterviewRuleViolation.interviewerBusy(slot.startsAt());
            }
        }
    }

    public List<BusyPeriod> findBusy(String email, Instant from, Instant to) {
        return interviewRepository.findBusy(email.trim().toLowerCase(Locale.ROOT), from, to);
    }
}
