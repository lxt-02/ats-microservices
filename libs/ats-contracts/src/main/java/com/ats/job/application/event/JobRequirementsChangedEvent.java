package com.ats.job.application.event;

/** Skills, their levels or the minimum experience of a job were changed: its applications are scored again. */
public record JobRequirementsChangedEvent(Long jobId) {
}
