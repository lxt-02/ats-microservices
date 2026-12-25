package com.ats.matching.application.response;

import com.ats.candidate.application.contract.ExperienceYears;
import com.ats.matching.domain.valueobject.MatchScore;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * How a score was calculated. {@code incomplete}: no years of experience could be read from the CV, so that part counts
 * as 0 until a recruiter enters them.
 */
public record MatchExplanation(Integer score, boolean incomplete, List<MatchScore.Part> parts,
                               List<String> matchedSkills, List<String> missingSkills, BigDecimal experienceYears,
                               int minExperienceYears) {

    public static MatchExplanation of(MatchScore score, Map<Long, String> skillNames) {
        return new MatchExplanation(score.score(), score.incomplete(), score.parts(),
                names(score.matchedSkillIds(), skillNames), names(score.missingSkillIds(), skillNames),
                ExperienceYears.ofMonths(score.experienceMonths()), score.minExperienceYears());
    }

    private static List<String> names(List<Long> ids, Map<Long, String> names) {
        return ids.stream().map(names::get).filter(Objects::nonNull).sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }
}
