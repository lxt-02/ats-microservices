package com.ats.offer.api.request;

import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.offer.domain.enums.OfferCurrency;

import java.math.BigDecimal;
import java.util.Map;

/** {@code limits}: monthly salary per currency, e.g. {@code {"VND": 50000000}}. */
public record OfferPolicyRequest(String hrDirectorEmail, Integer defaultValidityDays,
                                 Map<OfferCurrency, BigDecimal> limits) {

    public OfferPolicy toPolicy() {
        return OfferPolicy.of(hrDirectorEmail, defaultValidityDays, limits);
    }
}
