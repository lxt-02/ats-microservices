package com.ats.offer.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.response.PublicOfferResponse;
import com.ats.offer.application.service.OfferAssembler;
import com.ats.offer.application.service.OfferClosing;
import com.ats.offer.application.service.OfferLinks;
import com.ats.offer.application.service.OfferLoader;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.valueobject.OfferTerms;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/** UC-01.12 Respond to Offer: the candidate, through the link in the offer email, without an account. */
@Service
public class RespondToOfferUseCase {

    private static final String CANDIDATE = "candidate";

    private final OfferLoader loader;
    private final OfferLinks links;
    private final OfferClosing closing;
    private final OfferAssembler assembler;
    private final ApplicationDirectory applications;
    private final Clock clock;

    public RespondToOfferUseCase(OfferLoader loader, OfferLinks links, OfferClosing closing,
                                 OfferAssembler assembler, ApplicationDirectory applications, Clock clock) {
        this.loader = loader;
        this.links = links;
        this.closing = closing;
        this.assembler = assembler;
        this.applications = applications;
        this.clock = clock;
    }

    /** Opening the link changes nothing, so an email scanner cannot answer for the candidate. */
    @Transactional(readOnly = true)
    public PublicOfferResponse view(String token) {
        Offer offer = loader.load(links.candidate(token).offerId());
        if (!answered(offer) && !offer.canBeAnswered(clock.instant())) {
            throw OfferRuleViolation.unavailable();
        }
        return toResponse(offer);
    }

    /** A second answer does not change the first one; the recorded answer is returned. */
    @Transactional
    public PublicOfferResponse answer(String token, boolean accept, String reason) {
        Offer offer = loader.lock(links.candidate(token).offerId());
        if (answered(offer)) {
            return toResponse(offer);
        }
        Instant now = clock.instant();
        offer.answer(accept, accept ? null : reason, CANDIDATE, now);
        Offer saved = closing.save(offer);
        applications.moveTo(saved.getApplicationId(), accept ? "HIRED" : "OFFER_DECLINED",
                accept ? "Offer accepted by the candidate" : "Offer declined by the candidate"
                        + (saved.getCloseReason() == null ? "" : ": " + saved.getCloseReason()), CANDIDATE);
        return toResponse(saved);
    }

    private static boolean answered(Offer offer) {
        return offer.getStatus() == OfferStatus.ACCEPTED || offer.getStatus() == OfferStatus.DECLINED;
    }

    private PublicOfferResponse toResponse(Offer offer) {
        OfferTerms terms = offer.getTerms();
        OfferResponse.Team team = assembler.team(offer.getApplicationId());
        return new PublicOfferResponse(assembler.candidateName(offer.getApplicationId()),
                assembler.jobTitle(offer.getJobId()), team == null ? null : team.name(), terms.baseSalary(),
                terms.currency().name(), terms.startDate(), offer.getExpiresAt(), terms.candidateNotes(),
                answered(offer) ? offer.getStatus().name() : null);
    }
}
