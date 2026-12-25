package com.ats.offer.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of {@code offer_policy}. */
@Getter
@Setter
@NoArgsConstructor
public class OfferPolicyRecord {

    private String hrDirectorEmail;
    private int defaultValidityDays;
}
