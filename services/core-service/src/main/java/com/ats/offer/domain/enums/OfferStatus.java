package com.ats.offer.domain.enums;

/** SRS 1.8. The application stays OFFERED until the offer is accepted, declined or closed. */
public enum OfferStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    SENT,
    ACCEPTED,
    DECLINED,
    EXPIRED,
    WITHDRAWN;

    /** BRULE-16: an application has at most one offer in these states. */
    public boolean isOpen() {
        return this == DRAFT || this == PENDING_APPROVAL || this == APPROVED || this == SENT;
    }
}
