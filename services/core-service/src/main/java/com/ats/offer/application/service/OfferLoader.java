package com.ats.offer.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Component;

@Component
public class OfferLoader {

    private static final String OFFERED = "OFFERED";

    private final OfferRepository offerRepository;
    private final ApplicationDirectory applications;

    public OfferLoader(OfferRepository offerRepository, ApplicationDirectory applications) {
        this.offerRepository = offerRepository;
        this.applications = applications;
    }

    public Offer load(Long offerId) {
        return offerRepository.findById(offerId).orElseThrow(() -> notFound(offerId));
    }

    public Offer lock(Long offerId) {
        return offerRepository.lockById(offerId).orElseThrow(() -> notFound(offerId));
    }

    public ApplicationInfo application(Long applicationId) {
        return applications.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
    }

    public static void ensureOffered(ApplicationInfo application) {
        if (!OFFERED.equals(application.status())) {
            throw OfferRuleViolation.wrongStage(application.status());
        }
    }

    private static ResourceNotFoundException notFound(Long offerId) {
        return new ResourceNotFoundException("Offer not found: " + offerId);
    }
}
