package com.ats.candidate.application.contract;

import java.time.Instant;
import java.util.List;

/**
 * Read-only view of a job application and its candidate for other modules. {@code status} is an
 * ApplicationStatus name, {@code stageName} its Kanban label.
 */
public record ApplicationInfo(
        Long id,
        String code,
        Long jobId,
        Long candidateId,
        String candidateName,
        String candidateEmail,
        String candidatePhone,
        Long cvId,
        String status,
        String stageName,
        Instant appliedAt,
        List<String> skills,
        List<String> experience
) {

    public ApplicationInfo {
        skills = skills == null ? List.of() : List.copyOf(skills);
        experience = experience == null ? List.of() : List.copyOf(experience);
    }
}
