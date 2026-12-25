package com.ats.offer.application.contract;

/** What the candidate module tells the offer module when the recruiter records an answer (UC-02.18). */
public interface OfferOutcomes {

    /**
     * Closes the offer of an application, in the caller's transaction, before the application changes.
     * Accepting needs a sent offer that has not expired (HTTP 409 otherwise); declining closes whatever is open.
     */
    void record(Long applicationId, boolean accepted, String note, String actor);
}
