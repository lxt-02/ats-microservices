package com.ats.interview.application.service;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.aggregate.InterviewTemplate;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.repository.InterviewTemplateRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

@Component
public class InterviewLoader {

    private final InterviewRepository interviewRepository;
    private final InterviewTemplateRepository templateRepository;

    public InterviewLoader(InterviewRepository interviewRepository, InterviewTemplateRepository templateRepository) {
        this.interviewRepository = interviewRepository;
        this.templateRepository = templateRepository;
    }

    public Interview interview(Long id) {
        return interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + id));
    }

    public Interview lockInterview(Long id) {
        return interviewRepository.lockById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + id));
    }

    public InterviewTemplate template(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview template not found: " + id));
    }
}
