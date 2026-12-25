package com.ats.interview.application.service;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewRepository;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Locale;

/**
 * BRULE-21: the interviews of one interviewer (matched by email, ignoring case) never overlap, across all jobs and
 * rounds. Call {@link #lock} first, in the same transaction.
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
        boolean busy = interviewRepository.findOverlapping(interview.getInterviewerEmail(),
                        interview.getScheduledAt(), interview.getDurationMinutes()).stream()
                .anyMatch(other -> !other.getId().equals(interview.getId()));
        if (busy) {
            throw InterviewRuleViolation.interviewerBusy(interview.getApplicationId(), interview.getScheduledAt());
        }
    }
}
