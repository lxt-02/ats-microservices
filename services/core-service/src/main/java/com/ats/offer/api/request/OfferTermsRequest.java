package com.ats.offer.api.request;

import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.valueobject.OfferTerms;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Every field may be left out in a draft. {@code version}: when editing, the one the form was opened with. */
public record OfferTermsRequest(BigDecimal baseSalary, OfferCurrency currency, LocalDate startDate,
                                Integer validityDays, String candidateNotes, String internalNotes, Integer version) {

    public OfferTerms toTerms() {
        return new OfferTerms(baseSalary, currency, startDate, validityDays, candidateNotes, internalNotes);
    }
}
