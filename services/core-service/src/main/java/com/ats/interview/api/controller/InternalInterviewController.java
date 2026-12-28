package com.ats.interview.api.controller;

import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service API behind {@link InterviewDirectory}; guarded by the internal token, not by user JWTs. */
@RestController
@RequestMapping("/internal")
public class InternalInterviewController {

    private final InterviewDirectory interviews;

    public InternalInterviewController(InterviewDirectory interviews) {
        this.interviews = interviews;
    }

    @GetMapping("/interviews/{id}")
    public InterviewInfo findById(@PathVariable Long id) {
        return interviews.findById(id).orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
    }

    @GetMapping("/interview-templates/{id}/file")
    public TemplateFile template(@PathVariable Long id) {
        return interviews.loadTemplate(id).orElseThrow(() -> new ResourceNotFoundException("Template not found"));
    }
}
