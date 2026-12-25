package com.ats.candidate.application.usecase;

import com.ats.candidate.application.command.UpdateCandidateProfileCommand;
import com.ats.candidate.application.contract.ExperienceYears;
import com.ats.candidate.application.event.CandidateProfileChangedEvent;
import com.ats.candidate.application.response.CandidateProfileResponse;
import com.ats.candidate.application.service.CandidateAccessPolicy;
import com.ats.candidate.application.service.CandidateClock;
import com.ats.candidate.application.service.CandidateLoader;
import com.ats.candidate.domain.aggregate.Candidate;
import com.ats.candidate.domain.repository.CandidateRepository;
import com.ats.job.application.contract.SkillCatalog;
import com.ats.shared.exception.ConflictException;
import com.ats.shared.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Manual completion of a profile, e.g. after a partial parse (MSG-CV-002). */
@Service
public class UpdateCandidateProfileUseCase {

    private final CandidateLoader candidateLoader;
    private final CandidateAccessPolicy accessPolicy;
    private final CandidateRepository candidateRepository;
    private final SkillCatalog skillCatalog;
    private final GetCandidateProfileUseCase getProfile;
    private final ApplicationEventPublisher events;
    private final CandidateClock clock;

    public UpdateCandidateProfileUseCase(CandidateLoader candidateLoader, CandidateAccessPolicy accessPolicy,
                                         CandidateRepository candidateRepository, SkillCatalog skillCatalog,
                                         GetCandidateProfileUseCase getProfile, ApplicationEventPublisher events,
                                         CandidateClock clock) {
        this.candidateLoader = candidateLoader;
        this.accessPolicy = accessPolicy;
        this.candidateRepository = candidateRepository;
        this.skillCatalog = skillCatalog;
        this.getProfile = getProfile;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public CandidateProfileResponse execute(UpdateCandidateProfileCommand command, CurrentUser user) {
        accessPolicy.ensureCanView(command.candidateId(), user);
        Candidate candidate = candidateLoader.load(command.candidateId());

        Set<Long> skillIds = command.skillIds() == null ? Set.of() : command.skillIds();
        Set<Long> unknown = new HashSet<>(skillIds);
        unknown.removeAll(skillCatalog.findExistingIds(skillIds));
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException("Unknown skill ids: " + unknown);
        }
        if (command.email() != null && !command.email().isBlank()) {
            String email = command.email().trim().toLowerCase(Locale.ROOT);
            // An imported duplicate already shares its email; only taking over another one is refused
            Optional.of(email).filter(value -> !value.equals(candidate.getEmail()))
                    .flatMap(candidateRepository::findByEmail)
                    .filter(other -> !other.getId().equals(candidate.getId()))
                    .ifPresent(other -> {
                        throw new ConflictException("Another candidate already uses this email: " + email);
                    });
        }
        candidate.editProfile(command.fullName(), command.email(), command.phone(), skillIds, user.actor(),
                clock.now());
        Integer months = ExperienceYears.toMonths(command.experienceYears());
        if (months != null && !months.equals(candidate.getExperienceMonths())) {
            candidate.enterExperience(months, user.actor(), clock.now());
        }
        candidateRepository.findOtherIdByEmailOrPhone(candidate.getId(), candidate.getEmail(), candidate.getPhone())
                .filter(otherId -> otherId < candidate.getId())
                .ifPresentOrElse(otherId -> candidate.markDuplicateOf(otherId, user.actor(), clock.now()),
                        () -> candidate.clearDuplicate(user.actor(), clock.now()));
        candidateRepository.save(candidate);
        events.publishEvent(new CandidateProfileChangedEvent(candidate.getId()));
        return getProfile.execute(candidate.getId(), user);
    }
}
