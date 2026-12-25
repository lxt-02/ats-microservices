package com.ats.offer.application.usecase;

import com.ats.offer.application.event.OfferApprovalCompletedEvent;
import com.ats.offer.application.event.OfferApprovalRequestedEvent;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.service.OfferAccess;
import com.ats.offer.application.service.OfferAssembler;
import com.ats.offer.application.service.OfferLinks;
import com.ats.offer.application.service.OfferLoader;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferLinkRepository.Link;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.shared.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

/** UC-03.8 Approve or Reject Offer: the hiring manager in the portal, every approver through the email link. */
@Service
public class DecideOfferUseCase {

    private final OfferRepository offerRepository;
    private final OfferLoader loader;
    private final OfferLinks links;
    private final OfferAssembler assembler;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public DecideOfferUseCase(OfferRepository offerRepository, OfferLoader loader, OfferLinks links,
                              OfferAssembler assembler, ApplicationEventPublisher events, Clock clock) {
        this.offerRepository = offerRepository;
        this.loader = loader;
        this.links = links;
        this.assembler = assembler;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public OfferResponse decide(Long offerId, boolean approve, String comment, CurrentUser user) {
        Offer offer = loader.lock(offerId);
        if (!OfferAccess.isApproverOf(offer, user)) {
            throw OfferAccess.denied();
        }
        Optional<OfferApproval> current = offer.currentApproval();
        if (current.isPresent() && !Objects.equals(current.get().getApproverUserId(), user.userId())) {
            // Already decided, now it is the next level's turn
            throw OfferRuleViolation.actionNotAllowed(approve ? "approve" : "reject", offer.getStatus());
        }
        return assembler.toResponse(decide(offer, approve, comment, user.actor()));
    }

    /** Opening the link changes nothing (BRULE-20). */
    @Transactional(readOnly = true)
    public OfferResponse viewByLink(String token) {
        Link link = links.approval(token);
        Offer offer = loader.load(link.offerId());
        ensureCurrent(offer, link);
        return assembler.toResponse(offer);
    }

    @Transactional
    public void decideByLink(String token, boolean approve, String comment) {
        Link link = links.approval(token);
        Offer offer = loader.lock(link.offerId());
        OfferApproval step = ensureCurrent(offer, link);
        decide(offer, approve, comment, step.getApproverUserId() == null ? "hr-director"
                : String.valueOf(step.getApproverUserId()));
    }

    private Offer decide(Offer offer, boolean approve, String comment, String actor) {
        offer.decide(approve, comment, actor, clock.instant());
        Offer saved = offerRepository.save(offer);
        saved.currentApproval().ifPresentOrElse(
                next -> events.publishEvent(new OfferApprovalRequestedEvent(saved.getId(), saved.getApplicationId(),
                        saved.getJobId(), next.getId(), false)),
                () -> events.publishEvent(new OfferApprovalCompletedEvent(saved.getId(), saved.getApplicationId(),
                        saved.getJobId(), saved.getStatus() == OfferStatus.APPROVED)));
        return saved;
    }

    private static OfferApproval ensureCurrent(Offer offer, Link link) {
        return offer.currentApproval().filter(step -> step.getId().equals(link.approvalId()))
                .orElseThrow(OfferRuleViolation::unavailable);
    }
}
