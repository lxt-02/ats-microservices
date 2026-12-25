package com.ats.interview.domain.repository;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewRound;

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

    /** Scheduled interviews of the interviewer, in every job and round, that overlap this time. */
    List<Interview> findOverlapping(String interviewerEmail, Instant start, int durationMinutes);
}
