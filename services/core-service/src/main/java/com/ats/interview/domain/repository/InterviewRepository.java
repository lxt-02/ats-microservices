package com.ats.interview.domain.repository;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.valueobject.BusyPeriod;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InterviewRepository {

    Interview save(Interview interview);

    Optional<Interview> findById(Long id);

    /** Interviews of an application, oldest first. */
    List<Interview> findByApplicationId(Long applicationId);

    Optional<Interview> findScheduled(Long applicationId, InterviewRound round);

    /**
     * Until the transaction ends, nobody else can plan an interview for this interviewer, so two recruiters cannot
     * book the same time at once.
     */
    void lockInterviewer(String email);

    /** The interview cannot change until the transaction ends. */
    Optional<Interview> lockById(Long id);

    /**
     * Open slots and scheduled interviews of the interviewer, in every job and round, that overlap this time. Read in
     * one statement, so a slot that is being booked is seen either as the slot or as the interview.
     */
    List<BusyPeriod> findBusy(String interviewerEmail, Instant start, Instant end);

    /** Interviews that start within the next {@code hours} hours and have not had this reminder. */
    List<Long> findIdsToRemind(int hours, Instant now);

    /**
     * Marks the reminder as done; false when another instance was faster or the interview was moved or cancelled.
     */
    boolean claimReminder(Long id, int hours, Instant now);

    /** When the current time of the interview was chosen. */
    Instant findPlannedAt(Long id);
}
