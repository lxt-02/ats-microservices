package com.ats.interview.domain.repository;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewRound;

import java.util.List;
import java.util.Optional;

public interface InterviewRepository {

    Interview save(Interview interview);

    Optional<Interview> findById(Long id);

    /** Interviews of an application, oldest first. */
    List<Interview> findByApplicationId(Long applicationId);

    Optional<Interview> findScheduled(Long applicationId, InterviewRound round);
}
