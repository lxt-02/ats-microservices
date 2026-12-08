package com.ats.interview.infrastructure.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** {@code ats.storage.interview-directory}: Interview Notes templates and imported notes files. */
@Component
@ConfigurationProperties(prefix = "ats.storage")
public class InterviewStorageProperties {

    private String interviewDirectory = "data/interviews";

    public String getInterviewDirectory() {
        return interviewDirectory;
    }

    public void setInterviewDirectory(String interviewDirectory) {
        if (interviewDirectory != null && !interviewDirectory.isBlank()) {
            this.interviewDirectory = interviewDirectory.trim();
        }
    }
}
