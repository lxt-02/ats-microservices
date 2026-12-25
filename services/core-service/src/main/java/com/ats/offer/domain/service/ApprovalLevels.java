package com.ats.offer.domain.service;

import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.offer.domain.enums.ApproverRole;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.valueobject.RequiredApproval;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** BRULE-17: the hiring manager always approves; the HR director does when the salary is over budget. */
public final class ApprovalLevels {

    private ApprovalLevels() {
    }

    /** {@code jobMaximum} may be null. */
    public static List<RequiredApproval> required(BigDecimal salary, OfferCurrency currency, BigDecimal jobMaximum,
                                                  String jobCurrency, OfferPolicy policy) {
        List<RequiredApproval> levels = new ArrayList<>();
        levels.add(new RequiredApproval(1, ApproverRole.HIRING_MANAGER, "Hiring manager of the job"));
        String reason = overBudget(salary, currency, jobMaximum, jobCurrency, policy);
        if (reason != null) {
            levels.add(new RequiredApproval(2, ApproverRole.HR_DIRECTOR, reason));
        }
        return levels;
    }

    private static String overBudget(BigDecimal salary, OfferCurrency currency, BigDecimal jobMaximum,
                                     String jobCurrency, OfferPolicy policy) {
        if (!currency.name().equals(jobCurrency)) {
            return "The offer is not in the currency of the job";
        }
        if (jobMaximum != null) {
            return salary.compareTo(jobMaximum) > 0 ? "Salary is above the job maximum" : null;
        }
        BigDecimal limit = policy.limits().get(currency);
        if (limit == null) {
            return "The job has no maximum salary and no limit is set for " + currency;
        }
        return salary.compareTo(limit) > 0 ? "Salary is above the limit for jobs without a maximum" : null;
    }
}
