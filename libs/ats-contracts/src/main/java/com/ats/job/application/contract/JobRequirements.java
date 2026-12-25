package com.ats.job.application.contract;

import java.util.Set;

/** What a candidate is compared with. {@code minExperienceYears} is 0 when experience does not matter. */
public record JobRequirements(Long jobId, Set<Long> requiredSkillIds, Set<Long> preferredSkillIds,
                              int minExperienceYears) {
}
