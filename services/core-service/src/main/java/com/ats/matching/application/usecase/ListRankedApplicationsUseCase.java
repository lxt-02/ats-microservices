package com.ats.matching.application.usecase;

import com.ats.candidate.application.contract.MatchingProfiles;
import com.ats.candidate.application.contract.MatchingProfiles.ApplicationProfile;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobRequirements;
import com.ats.job.application.contract.SkillCatalog;
import com.ats.job.application.contract.SkillInfo;
import com.ats.matching.application.response.MatchExplanation;
import com.ats.matching.application.response.RankedApplicationResponse;
import com.ats.matching.application.service.MatchingAccessPolicy;
import com.ats.matching.domain.exception.MatchingRuleViolation;
import com.ats.matching.domain.repository.MatchScoreRepository;
import com.ats.matching.domain.repository.MatchScoreRepository.Ranked;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.web.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** UC-02.22 View Ranked Candidates. Every application is listed, whatever its score (BRULE-24). */
@Service
public class ListRankedApplicationsUseCase {

    private final MatchScoreRepository scores;
    private final MatchingProfiles profiles;
    private final JobDirectory jobs;
    private final SkillCatalog skills;
    private final MatchingAccessPolicy accessPolicy;

    public ListRankedApplicationsUseCase(MatchScoreRepository scores, MatchingProfiles profiles, JobDirectory jobs,
                                         SkillCatalog skills, MatchingAccessPolicy accessPolicy) {
        this.scores = scores;
        this.profiles = profiles;
        this.jobs = jobs;
        this.skills = skills;
        this.accessPolicy = accessPolicy;
    }

    @Transactional(readOnly = true)
    public PageResponse<RankedApplicationResponse> execute(Long jobId, int page, int size, CurrentUser user) {
        accessPolicy.ensureIsRecruiterOf(jobId, user);
        JobRequirements requirements = jobs.findRequirements(jobId).orElseThrow();
        if (requirements.requiredSkillIds().isEmpty() && requirements.preferredSkillIds().isEmpty()) {
            throw MatchingRuleViolation.noSkills();
        }
        List<Ranked> ranked = scores.findRanked(jobId, (page - 1) * size, size);
        Map<Long, ApplicationProfile> byId = profiles
                .findByApplicationIds(ranked.stream().map(Ranked::applicationId).toList()).stream()
                .collect(Collectors.toMap(ApplicationProfile::applicationId, Function.identity()));
        Map<Long, String> skillNames = skills.findAll().stream()
                .collect(Collectors.toMap(SkillInfo::id, SkillInfo::name));
        return PageResponse.of(ranked.stream().map(row -> toResponse(row, byId.get(row.applicationId()), skillNames))
                .filter(Objects::nonNull).toList(), page, size, scores.count(jobId));
    }

    private static RankedApplicationResponse toResponse(Ranked row, ApplicationProfile profile,
                                                        Map<Long, String> skillNames) {
        if (profile == null) {
            return null;
        }
        boolean calculating = profile.cvPending() || row.score() == null;
        return new RankedApplicationResponse(row.applicationId(), profile.applicationCode(), profile.candidateId(),
                profile.candidateName(), profile.status(), profile.appliedAt(), calculating,
                calculating ? null : MatchExplanation.of(row.score(), skillNames),
                calculating ? null : row.formulaVersion(), calculating ? null : row.calculatedAt());
    }
}
