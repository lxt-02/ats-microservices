package com.ats.offer.domain.exception;

import com.ats.offer.domain.enums.OfferStatus;
import com.ats.shared.exception.RuleViolationException;

import java.util.List;
import java.util.Map;

/** Offer rules (BRULE-16, 17, 19, 20). The openings limit is a job rule: JOB_R9. */
public final class OfferRuleViolation {

    private OfferRuleViolation() {
    }

    /** OFFER_R1: a value that is not allowed, even in a draft. */
    public static RuleViolationException invalidField(String field, String message) {
        return new RuleViolationException("OFFER_R1", message, true, Map.of("fields", List.of(field)));
    }

    /** OFFER_R1: required fields are missing at submission. */
    public static RuleViolationException missingFields(List<String> fields) {
        return new RuleViolationException("OFFER_R1", "Please fill in all required fields marked with (*) before "
                + "submitting.", true, Map.of("fields", List.copyOf(fields)));
    }

    /** OFFER_R2 (BRULE-16): one open offer per application. */
    public static RuleViolationException openOfferExists() {
        return new RuleViolationException("OFFER_R2", "This candidate already has an open offer.", false);
    }

    /** OFFER_R3 (SRS 1.8): the action is not possible in this status. */
    public static RuleViolationException actionNotAllowed(String action, OfferStatus status) {
        return new RuleViolationException("OFFER_R3", "Cannot " + action + " an offer in status " + status + ".",
                false, Map.of("status", status.name()));
    }

    /** OFFER_R4: offers are made to candidates in the Offered stage. */
    public static RuleViolationException wrongStage(String status) {
        return new RuleViolationException("OFFER_R4", "The candidate must be in the Offered stage.", false,
                Map.of("status", status));
    }

    /** OFFER_R5 (MSG-OFFER-005): the link, or the offer behind it, can no longer be used. */
    public static RuleViolationException unavailable() {
        return new RuleViolationException("OFFER_R5",
                "This offer is no longer available. Please contact the recruiter for details.", false);
    }

    /** OFFER_R6: rejecting an offer, or withdrawing it and closing the application, needs a reason. */
    public static RuleViolationException reasonRequired() {
        return new RuleViolationException("OFFER_R6", "A reason is required.", true);
    }

    /** OFFER_R7: level 1 is the hiring manager of the job. */
    public static RuleViolationException noHiringManager() {
        return new RuleViolationException("OFFER_R7",
                "This job has no active hiring manager. Assign one before submitting the offer.", false);
    }

    /** OFFER_R8: the HR director's address comes from the approval policy. */
    public static RuleViolationException noHrDirector() {
        return new RuleViolationException("OFFER_R8", "This offer needs the approval of the HR director, but no "
                + "address is set. Ask an administrator to complete the offer approval policy.", false);
    }

    /** OFFER_R9: the candidate must be able to answer before the first working day. */
    public static RuleViolationException startDateTooEarly() {
        return new RuleViolationException("OFFER_R9",
                "The start date must be later than the last day of validity.", true,
                Map.of("fields", List.of("startDate")));
    }

    /** OFFER_R10 (UC-02.18, 1b / 1c): only a sent offer that is still valid can be accepted. */
    public static RuleViolationException nothingToAccept() {
        return new RuleViolationException("OFFER_R10",
                "There is no sent and valid offer to accept. Only Offer Declined can be recorded.", false);
    }
}
