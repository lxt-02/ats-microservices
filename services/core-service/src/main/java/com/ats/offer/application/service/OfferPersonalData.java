package com.ats.offer.application.service;

import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.privacy.application.contract.PersonalData;
import com.ats.privacy.application.contract.PersonalDataHolder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** First, so that an open offer gives its opening back before the application is closed. */
@Service
@Order(1)
public class OfferPersonalData implements PersonalDataHolder {

    private static final String ACTOR = "privacy";

    private final OfferRepository offerRepository;
    private final OfferClosing closing;

    public OfferPersonalData(OfferRepository offerRepository, OfferClosing closing) {
        this.offerRepository = offerRepository;
        this.closing = closing;
    }

    /** Offers that were sent, without the internal notes. */
    @Override
    public PersonalData export(Subject subject) {
        return new PersonalData("offers", subject.applicationIds().stream()
                .flatMap(id -> offerRepository.findByApplicationId(id).stream())
                .filter(offer -> offer.getSentAt() != null).map(OfferPersonalData::describe).toList(), Map.of());
    }

    private static Map<String, Object> describe(Offer offer) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sentAt", offer.getSentAt());
        data.put("baseSalary", offer.getTerms().baseSalary());
        data.put("currency", offer.getTerms().currency());
        data.put("startDate", offer.getTerms().startDate());
        data.put("notes", offer.getTerms().candidateNotes());
        data.put("status", offer.getStatus());
        return data;
    }

    @Override
    public void erase(Subject subject, Instant now) {
        for (Long applicationId : subject.applicationIds()) {
            offerRepository.lockOpen(applicationId).ifPresent(offer -> {
                if (offer.getStatus() == OfferStatus.SENT) {
                    offer.withdraw(null, ACTOR, now);
                } else {
                    offer.closeUnsent(null, ACTOR, now);
                }
                closing.save(offer);
            });
            offerRepository.eraseNotes(applicationId);
        }
    }

    @Override
    public boolean deleteFiles(Subject subject) {
        return true;
    }
}
