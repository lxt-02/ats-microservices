package com.ats.offer.application.service;

import com.ats.offer.application.contract.OfferOutcomes;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/** UC-02.18 with an offer in the system: the offer, the opening and the application change together. */
@Service
public class OfferOutcomesService implements OfferOutcomes {

    private final OfferRepository offerRepository;
    private final OfferClosing closing;
    private final Clock clock;

    public OfferOutcomesService(OfferRepository offerRepository, OfferClosing closing, Clock clock) {
        this.offerRepository = offerRepository;
        this.closing = closing;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long applicationId, boolean accepted, String note, String actor) {
        Optional<Offer> open = offerRepository.lockOpen(applicationId);
        Instant now = clock.instant();
        if (accepted) {
            Offer offer = open.filter(candidate -> candidate.canBeAnswered(now))
                    .orElseThrow(OfferRuleViolation::nothingToAccept);
            offer.answer(true, note, actor, now);
            closing.save(offer);
            return;
        }
        open.ifPresent(offer -> {
            if (offer.canBeAnswered(now)) {
                offer.answer(false, note, actor, now);
            } else if (offer.getStatus() == OfferStatus.SENT) {
                offer.expire(actor, now);
            } else {
                offer.closeUnsent("The candidate declined before the offer was sent", actor, now);
            }
            closing.save(offer);
        });
    }
}
