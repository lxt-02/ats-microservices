package com.ats.integration.core;

import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.shared.feign.Found;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** {@link InterviewDirectory} of core-service over its internal API. */
@Component
class HttpInterviewDirectory implements InterviewDirectory {

    private final CoreApi core;

    HttpInterviewDirectory(CoreApi core) {
        this.core = core;
    }

    @Override
    public Optional<InterviewInfo> findById(Long interviewId) {
        return Found.in(() -> core.findInterview(interviewId));
    }

    @Override
    public List<InterviewInfo> findByApplicationId(Long applicationId) {
        throw new UnsupportedOperationException("Not needed outside core-service");
    }

    @Override
    public Optional<TemplateFile> loadTemplate(Long templateId) {
        return Found.in(() -> core.findInterviewTemplate(templateId));
    }
}
