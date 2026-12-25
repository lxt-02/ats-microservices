package com.ats.offer.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of {@code offer_links}. */
@Getter
@Setter
@NoArgsConstructor
public class OfferLinkRecord {

    private Long offerId;
    private Long approvalId;
}
