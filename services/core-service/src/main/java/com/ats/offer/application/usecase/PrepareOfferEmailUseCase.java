package com.ats.offer.application.usecase;

import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.offer.application.contract.OfferEmail;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.service.OfferAssembler;
import com.ats.offer.application.service.OfferLinks;
import com.ats.offer.application.service.OfferLoader;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferLinkRepository.Link;
import com.ats.offer.domain.valueobject.OfferTerms;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * For notification-service, after an OfferSent or OfferApprovalRequested event: the content of the email with a new
 * one-time link. Refused when the offer has moved on, so no outdated email is sent.
 */
@Service
public class PrepareOfferEmailUseCase {

    private final OfferLoader loader;
    private final OfferLinks links;
    private final OfferAssembler assembler;
    private final Clock clock;

    public PrepareOfferEmailUseCase(OfferLoader loader, OfferLinks links, OfferAssembler assembler, Clock clock) {
        this.loader = loader;
        this.links = links;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Transactional
    public OfferEmail forCandidate(Long offerId) {
        Offer offer = loader.lock(offerId);
        if (!offer.canBeAnswered(clock.instant())) {
            throw OfferRuleViolation.unavailable();
        }
        ApplicationInfo application = loader.application(offer.getApplicationId());
        return email(offer, application, application.candidateEmail(), application.candidateName(), null);
    }

    @Transactional
    public OfferEmail forApprover(Long offerId, Long approvalId) {
        Offer offer = loader.lock(offerId);
        OfferApproval step = offer.currentApproval().filter(current -> current.getId().equals(approvalId))
                .orElseThrow(OfferRuleViolation::unavailable);
        return email(offer, loader.application(offer.getApplicationId()), step.getApproverEmail(),
                step.getApproverName(), step);
    }

    private OfferEmail email(Offer offer, ApplicationInfo application, String email, String name,
                             OfferApproval step) {
        OfferTerms terms = offer.getTerms();
        OfferResponse.Team team = assembler.team(offer.getApplicationId());
        OfferResponse.SalaryRange salary = step == null ? null : assembler.jobSalary(offer.getJobId());
        String token = links.issue(new Link(offer.getId(), step == null ? null : step.getId()));
        return new OfferEmail(offer.getId(), offer.getApplicationId(), email, name, token,
                application.candidateName(), assembler.jobTitle(offer.getJobId()), team == null ? null : team.name(),
                terms.baseSalary(), terms.currency().name(), terms.startDate(), offer.getExpiresAt(),
                terms.candidateNotes(), step == null ? null : terms.internalNotes(),
                salary == null ? null : salary.min(), salary == null ? null : salary.max(),
                salary == null ? null : salary.currency(), step == null ? null : step.getReason());
    }
}
