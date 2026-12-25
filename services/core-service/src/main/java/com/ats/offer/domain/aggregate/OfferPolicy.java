package com.ats.offer.domain.aggregate;

import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.valueobject.OfferTerms;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * UC-04.7: who approves over-budget offers, how long an offer is valid by default, and the salary limit per currency
 * for jobs without a maximum salary. {@code hrDirectorEmail} is null until an admin has saved the policy.
 */
public record OfferPolicy(String hrDirectorEmail, int defaultValidityDays, Map<OfferCurrency, BigDecimal> limits) {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public OfferPolicy {
        Map<OfferCurrency, BigDecimal> sorted = new EnumMap<>(OfferCurrency.class);
        sorted.putAll(limits);
        limits = Collections.unmodifiableMap(sorted);
    }

    /** What an admin saves: complete and valid. */
    public static OfferPolicy of(String hrDirectorEmail, Integer defaultValidityDays,
                                 Map<OfferCurrency, BigDecimal> limits) {
        String email = hrDirectorEmail == null ? "" : hrDirectorEmail.trim();
        if (email.length() > 255 || !EMAIL.matcher(email).matches()) {
            throw OfferRuleViolation.invalidField("hrDirectorEmail", "Enter the email address of the HR director. "
                    + "Without it, over-budget offers could not be approved.");
        }
        if (defaultValidityDays == null || defaultValidityDays < OfferTerms.MIN_VALIDITY
                || defaultValidityDays > OfferTerms.MAX_VALIDITY) {
            throw OfferRuleViolation.invalidField("defaultValidityDays", "Validity must be between 1 and 14 days.");
        }
        Map<OfferCurrency, BigDecimal> given = limits == null ? Map.of() : limits;
        for (BigDecimal limit : given.values()) {
            if (limit == null || limit.signum() <= 0 || limit.stripTrailingZeros().scale() > 2
                    || limit.precision() - limit.scale() > 13) {
                throw OfferRuleViolation.invalidField("limits",
                        "A salary limit must be greater than 0 with at most 2 decimals.");
            }
        }
        return new OfferPolicy(email, defaultValidityDays, given);
    }
}
