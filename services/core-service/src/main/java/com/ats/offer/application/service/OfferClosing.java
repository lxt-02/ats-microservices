package com.ats.offer.application.service;

import com.ats.job.application.contract.JobOpenings;
import com.ats.offer.application.event.OfferClosedEvent;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.repository.OfferRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Saves an offer that has just ended. The opening reserved by a sent offer is released, except when the candidate
 * accepted: then the hire takes it over (see {@code JobOpenings.fillOpening}).
 */
@Component
public class OfferClosing {

    private final OfferRepository offerRepository;
    private final JobOpenings jobOpenings;
    private final ApplicationEventPublisher events;

    public OfferClosing(OfferRepository offerRepository, JobOpenings jobOpenings, ApplicationEventPublisher events) {
        this.offerRepository = offerRepository;
        this.jobOpenings = jobOpenings;
        this.events = events;
    }

    public Offer save(Offer offer) {
        Offer saved = offerRepository.save(offer);
        if (saved.getSentAt() != null) {
            if (saved.getStatus() != OfferStatus.ACCEPTED) {
                jobOpenings.releaseOpening(saved.getJobId());
            }
            events.publishEvent(new OfferClosedEvent(saved.getId(), saved.getApplicationId(), saved.getJobId(),
                    saved.getStatus().name()));
        }
        return saved;
    }
}
