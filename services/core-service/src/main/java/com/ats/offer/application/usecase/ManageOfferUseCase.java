package com.ats.offer.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.job.application.contract.JobOpenings;
import com.ats.offer.application.event.OfferApprovalRequestedEvent;
import com.ats.offer.application.event.OfferSentEvent;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.service.OfferAccess;
import com.ats.offer.application.service.OfferApprovers;
import com.ats.offer.application.service.OfferAssembler;
import com.ats.offer.application.service.OfferClosing;
import com.ats.offer.application.service.OfferLoader;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.shared.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** UC-02.19 submit and UC-02.20 send, revise, withdraw. The recruiter of the job only. */
@Service
public class ManageOfferUseCase {

    private final OfferRepository offerRepository;
    private final OfferLoader loader;
    private final OfferAccess access;
    private final OfferApprovers approvers;
    private final OfferClosing closing;
    private final OfferAssembler assembler;
    private final JobOpenings jobOpenings;
    private final ApplicationDirectory applications;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ManageOfferUseCase(OfferRepository offerRepository, OfferLoader loader, OfferAccess access,
                              OfferApprovers approvers, OfferClosing closing, OfferAssembler assembler,
                              JobOpenings jobOpenings, ApplicationDirectory applications,
                              ApplicationEventPublisher events, Clock clock) {
        this.offerRepository = offerRepository;
        this.loader = loader;
        this.access = access;
        this.approvers = approvers;
        this.closing = closing;
        this.assembler = assembler;
        this.jobOpenings = jobOpenings;
        this.applications = applications;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public OfferResponse submit(Long offerId, CurrentUser user) {
        Offer offer = lockOffered(offerId, user);
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, ClockConfiguration.BUSINESS_ZONE);
        offer.ensureReadyToSubmit(today);
        offer.submit(approvers.stepsFor(offer), today, user.actor(), now);
        Offer saved = offerRepository.save(offer);
        events.publishEvent(new OfferApprovalRequestedEvent(saved.getId(), saved.getApplicationId(),
                saved.getJobId(), saved.currentApproval().orElseThrow().getId(), false));
        return assembler.toResponse(saved);
    }

    /** BRULE-18: refused when every opening is filled or reserved; the offer then stays approved. */
    @Transactional
    public OfferResponse send(Long offerId, CurrentUser user) {
        Offer offer = lockOffered(offerId, user);
        offer.send(ClockConfiguration.BUSINESS_ZONE, user.actor(), clock.instant());
        Offer saved = offerRepository.save(offer);
        jobOpenings.reserveOpening(saved.getJobId());
        events.publishEvent(new OfferSentEvent(saved.getId(), saved.getApplicationId(), saved.getJobId()));
        return assembler.toResponse(saved);
    }

    /**
     * BRULE-16: a new draft with the same terms, which is approved again. An approved or sent offer is withdrawn; an
     * offer that expired or ended otherwise can be the starting point as well, if it is the newest version.
     */
    @Transactional
    public OfferResponse revise(Long offerId, CurrentUser user) {
        Offer offer = lockOffered(offerId, user);
        Instant now = clock.instant();
        List<Offer> versions = offerRepository.findByApplicationId(offer.getApplicationId());
        boolean newest = versions.get(0).getId().equals(offer.getId());
        if (!newest || offer.getStatus() == OfferStatus.DRAFT
                || offer.getStatus() == OfferStatus.PENDING_APPROVAL || offer.getStatus() == OfferStatus.ACCEPTED) {
            throw OfferRuleViolation.actionNotAllowed("revise", offer.getStatus());
        }
        if (offer.getStatus().isOpen()) {
            offer.withdraw("Replaced by a revised version", user.actor(), now);
            closing.save(offer);
        }
        return assembler.toResponse(offerRepository.save(Offer.draft(offer.getApplicationId(), offer.getJobId(),
                versions.size() + 1, offer.getTerms(), user.actor(), now)));
    }

    /** {@code closeApplication}: the company takes the offer back and rejects the candidate; needs a reason. */
    @Transactional
    public OfferResponse withdraw(Long offerId, String reason, boolean closeApplication, CurrentUser user) {
        Offer offer = lockOffered(offerId, user);
        if (closeApplication && (reason == null || reason.isBlank())) {
            throw OfferRuleViolation.reasonRequired();
        }
        offer.withdraw(reason, user.actor(), clock.instant());
        if (closeApplication) {
            applications.moveTo(offer.getApplicationId(), "REJECTED", reason, user.actor());
        }
        return assembler.toResponse(closing.save(offer));
    }

    private Offer lockOffered(Long offerId, CurrentUser user) {
        Offer offer = loader.lock(offerId);
        access.ensureIsRecruiterOf(offer.getJobId(), user);
        OfferLoader.ensureOffered(loader.application(offer.getApplicationId()));
        return offer;
    }
}
