package com.ats.interview.application.contract;

import java.util.List;
import java.util.Optional;

/** What other modules may read about interviews. */
public interface InterviewDirectory {

    Optional<InterviewInfo> findById(Long interviewId);

    List<InterviewInfo> findByApplicationId(Long applicationId);

    Optional<TemplateFile> loadTemplate(Long templateId);
}
