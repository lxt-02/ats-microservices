package com.ats.job.application.response;

import com.ats.job.domain.aggregate.Skill;

/** {@code level}: REQUIRED or PREFERRED. */
public record JobSkillResponse(Long id, String name, String category, String level) {

    public static JobSkillResponse of(Skill skill, boolean preferred) {
        return new JobSkillResponse(skill.getId(), skill.getName(), skill.getCategory(),
                preferred ? "PREFERRED" : "REQUIRED");
    }
}
