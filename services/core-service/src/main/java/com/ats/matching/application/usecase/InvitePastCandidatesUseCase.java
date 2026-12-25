package com.ats.matching.application.usecase;

import com.ats.candidate.application.contract.MatchingProfiles;
import com.ats.candidate.application.contract.MatchingProfiles.PastCandidate;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.contract.JobRequirements;
import com.ats.job.application.contract.SkillCatalog;
import com.ats.job.application.contract.SkillInfo;
import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.matching.application.event.JobInvitationSentEvent;
import com.ats.matching.application.response.MatchExplanation;
import com.ats.matching.application.response.PastCandidateResponse;
import com.ats.matching.application.service.MatchingAccessPolicy;
import com.ats.matching.domain.exception.MatchingRuleViolation;
import com.ats.matching.domain.repository.JobInvitationRepository;
import com.ats.matching.domain.repository.JobInvitationRepository.Invitation;
import com.ats.matching.domain.valueobject.MatchScore;
import com.ats.privacy.application.contract.PrivacyConsents;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** UC-02.23 Find Past Candidates for a Job. Inviting creates no application: the candidate decides. */
@Service
public class InvitePastCandidatesUseCase {

    private static final String PUBLISHED = "PUBLISHED";
    private static final int SUGGESTIONS = 20;
    private static final int CONSENT_BATCH = 1000;
    private static final Duration RECENT = Duration.ofDays(30);

    private final MatchingProfiles profiles;
    private final PrivacyConsents consents;
    private final JobDirectory jobs;
    private final SkillCatalog skills;
    private final JobInvitationRepository invitations;
    private final MatchingAccessPolicy accessPolicy;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public InvitePastCandidatesUseCase(MatchingProfiles profiles, PrivacyConsents consents, JobDirectory jobs,
                                       SkillCatalog skills, JobInvitationRepository invitations,
                                       MatchingAccessPolicy accessPolicy, ApplicationEventPublisher events,
                                       Clock clock) {
        this.profiles = profiles;
        this.consents = consents;
        this.jobs = jobs;
        this.skills = skills;
        this.invitations = invitations;
        this.accessPolicy = accessPolicy;
        this.events = events;
        this.clock = clock;
    }

    private record Match(PastCandidate candidate, MatchScore score) {
    }

    @Transactional(readOnly = true)
    public List<PastCandidateResponse> suggest(Long jobId, CurrentUser user) {
        ensurePublished(accessPolicy.ensureIsRecruiterOf(jobId, user));
        JobRequirements job = jobs.findRequirements(jobId).orElseThrow();
        List<Match> best = findAvailable(job, null, user).stream()
                .map(candidate -> new Match(candidate, MatchScore.calculate(job.requiredSkillIds(),
                        job.preferredSkillIds(), job.minExperienceYears(), candidate.skillIds(),
                        candidate.experienceMonths())))
                .sorted(Comparator.comparing((Match match) -> match.score().score()).reversed()
                        .thenComparing(match -> match.score().requiredMatched(), Comparator.reverseOrder())
                        .thenComparing(match -> match.candidate().candidateId()))
                .limit(SUGGESTIONS).toList();
        Map<Long, String> skillNames = skills.findAll().stream()
                .collect(Collectors.toMap(SkillInfo::id, SkillInfo::name));
        List<Invitation> earlier = invitations.findByCandidateIds(
                best.stream().map(match -> match.candidate().candidateId()).toList());
        return best.stream().map(match -> {
            Long id = match.candidate().candidateId();
            return new PastCandidateResponse(id, match.candidate().candidateName(),
                    MatchExplanation.of(match.score(), skillNames),
                    earlier.stream().filter(invitation -> invitation.candidateId().equals(id)
                            && invitation.jobId().equals(jobId)).map(Invitation::invitedAt).findFirst().orElse(null),
                    earlier.stream().filter(invitation -> invitation.candidateId().equals(id)
                            && isRecentElsewhere(invitation, jobId)).map(Invitation::invitedAt)
                            .max(Comparator.naturalOrder()).orElse(null));
        }).toList();
    }

    /** All or nothing. {@code confirmed}: the recruiter has seen the warning about recent invitations (4a). */
    @Transactional
    public int invite(Long jobId, Set<Long> candidateIds, boolean confirmed, CurrentUser user) {
        ensurePublished(accessPolicy.ensureIsRecruiterOf(jobId, user));
        List<Invitation> earlier = invitations.findByCandidateIds(candidateIds);
        Set<Long> unavailable = new LinkedHashSet<>(candidateIds);
        findAvailable(jobs.findRequirements(jobId).orElseThrow(), candidateIds, user)
                .forEach(candidate -> unavailable.remove(candidate.candidateId()));
        earlier.stream().filter(invitation -> invitation.jobId().equals(jobId))
                .forEach(invitation -> unavailable.add(invitation.candidateId()));
        if (!unavailable.isEmpty()) {
            throw MatchingRuleViolation.cannotBeInvited(unavailable);
        }
        Set<Long> recent = earlier.stream().filter(invitation -> isRecentElsewhere(invitation, jobId))
                .map(Invitation::candidateId).collect(Collectors.toSet());
        if (!confirmed && !recent.isEmpty()) {
            throw MatchingRuleViolation.recentlyInvited(recent);
        }
        for (Long candidateId : candidateIds) {
            try {
                events.publishEvent(new JobInvitationSentEvent(
                        invitations.add(jobId, candidateId, user.actor(), clock.instant())));
            } catch (DuplicateKeyException ex) {
                throw MatchingRuleViolation.cannotBeInvited(List.of(candidateId));
            }
        }
        return candidateIds.size();
    }

    /** Empty when the invitation has become pointless: consent withdrawn, data erased or job closed. */
    @Transactional(readOnly = true)
    public Optional<JobInvitationEmail> prepareEmail(Long invitationId) {
        Invitation invitation = invitations.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found: " + invitationId));
        Optional<JobInfo> job = jobs.findById(invitation.jobId()).filter(JobInfo::acceptingApplications);
        if (job.isEmpty() || consents.findInTalentPool(List.of(invitation.candidateId())).isEmpty()) {
            return Optional.empty();
        }
        return profiles.findContact(invitation.candidateId()).filter(contact -> contact.email() != null)
                .map(contact -> new JobInvitationEmail(invitationId, contact.email(), contact.name(),
                        invitation.jobId(), job.get().title()));
    }

    /** Past candidates with a valid consent for the talent pool. */
    private List<PastCandidate> findAvailable(JobRequirements job, Collection<Long> candidateIds, CurrentUser user) {
        Set<Long> skillIds = new HashSet<>(job.requiredSkillIds());
        skillIds.addAll(job.preferredSkillIds());
        List<PastCandidate> found = profiles.findPastCandidates(job.jobId(), skillIds, candidateIds, user);
        List<PastCandidate> available = new ArrayList<>();
        for (int from = 0; from < found.size(); from += CONSENT_BATCH) {
            List<PastCandidate> batch = found.subList(from, Math.min(from + CONSENT_BATCH, found.size()));
            Set<Long> agreed = consents.findInTalentPool(batch.stream().map(PastCandidate::candidateId).toList());
            batch.stream().filter(candidate -> agreed.contains(candidate.candidateId())).forEach(available::add);
        }
        return available;
    }

    private boolean isRecentElsewhere(Invitation invitation, Long jobId) {
        return !invitation.jobId().equals(jobId)
                && invitation.invitedAt().isAfter(clock.instant().minus(RECENT));
    }

    private static void ensurePublished(JobInfo job) {
        if (!PUBLISHED.equals(job.status())) {
            throw MatchingRuleViolation.jobNotPublished();
        }
    }
}
