package com.ats.offer.domain.valueobject;

import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.exception.OfferRuleViolation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * SCR-OFFER-001. {@code baseSalary} is the monthly gross amount. A draft may be incomplete, but what is filled in is
 * valid. {@code internalNotes} are for the approvers only.
 */
public record OfferTerms(BigDecimal baseSalary, OfferCurrency currency, LocalDate startDate, Integer validityDays,
                         String candidateNotes, String internalNotes) {

    public static final int MIN_VALIDITY = 1;
    public static final int MAX_VALIDITY = 14;
    private static final int MAX_NOTES = 2000;
    private static final BigDecimal SALARY_LIMIT = new BigDecimal("10000000000000");

    public OfferTerms {
        if (baseSalary != null) {
            if (baseSalary.signum() <= 0 || baseSalary.stripTrailingZeros().scale() > 2
                    || baseSalary.compareTo(SALARY_LIMIT) >= 0) {
                throw OfferRuleViolation.invalidField("baseSalary",
                        "Base salary must be greater than 0 with at most 2 decimals.");
            }
            baseSalary = baseSalary.setScale(2, RoundingMode.UNNECESSARY);
        }
        if (validityDays != null && (validityDays < MIN_VALIDITY || validityDays > MAX_VALIDITY)) {
            throw OfferRuleViolation.invalidField("validityDays", "Validity must be between 1 and 14 days.");
        }
        candidateNotes = notes("candidateNotes", candidateNotes);
        internalNotes = notes("internalNotes", internalNotes);
    }

    public List<String> missingFields() {
        List<String> missing = new ArrayList<>();
        if (baseSalary == null) {
            missing.add("baseSalary");
        }
        if (currency == null) {
            missing.add("currency");
        }
        if (startDate == null) {
            missing.add("startDate");
        }
        if (validityDays == null) {
            missing.add("validityDays");
        }
        return missing;
    }

    /** BRULE-19: the last day on which an offer sent on {@code sentOn} can be answered. */
    public LocalDate lastValidDay(LocalDate sentOn) {
        return sentOn.plusDays(validityDays);
    }

    private static String notes(String field, String value) {
        String clean = value == null || value.isBlank() ? null : value.trim();
        if (clean != null && clean.length() > MAX_NOTES) {
            throw OfferRuleViolation.invalidField(field, "Notes must not exceed 2,000 characters.");
        }
        return clean;
    }
}
