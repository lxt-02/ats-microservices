package com.ats.candidate.application.contract;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Experience is kept in months and shown in years with one decimal. */
public final class ExperienceYears {

    private static final BigDecimal MONTHS = BigDecimal.valueOf(12);

    private ExperienceYears() {
    }

    public static BigDecimal ofMonths(Integer months) {
        return months == null ? null : BigDecimal.valueOf(months).divide(MONTHS, 1, RoundingMode.HALF_UP);
    }

    public static Integer toMonths(BigDecimal years) {
        return years == null ? null : years.multiply(MONTHS).setScale(0, RoundingMode.HALF_UP).intValueExact();
    }
}
