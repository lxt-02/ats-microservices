package com.ats.candidate.application.response;

import java.time.Instant;

/**
 * An application as the candidate sees it in the portal. {@code status} is a candidate-facing label: UNDER_REVIEW,
 * INTERVIEWING, OFFERED, HIRED, OFFER_DECLINED, TRANSFERRED or NOT_SELECTED (internal stages stay internal).
 */
public record MyApplicationResponse(Long applicationId, String applicationCode, Long jobId, String jobTitle,
                                    Instant appliedAt, String status) {

    public static String candidateStatus(String internal) {
        return switch (internal) {
            case "NEW", "CV_SCREENING" -> "UNDER_REVIEW";
            case "CV_PASSED", "TECHNICAL_INTERVIEW", "TECH_PASSED", "HM_INTERVIEW" -> "INTERVIEWING";
            case "OFFERED" -> "OFFERED";
            case "HIRED" -> "HIRED";
            case "OFFER_DECLINED" -> "OFFER_DECLINED";
            case "TRANSFERRED" -> "TRANSFERRED";
            default -> "NOT_SELECTED";
        };
    }
}
