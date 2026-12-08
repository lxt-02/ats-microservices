package com.ats.interview.domain.repository;

import com.ats.interview.domain.aggregate.InterviewTemplate;

import java.util.List;
import java.util.Optional;

public interface InterviewTemplateRepository {

    InterviewTemplate save(InterviewTemplate template);

    Optional<InterviewTemplate> findById(Long id);

    /** Newest first. */
    List<InterviewTemplate> findAll(Boolean active);
}
