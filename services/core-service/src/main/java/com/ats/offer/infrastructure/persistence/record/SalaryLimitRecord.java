package com.ats.offer.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Row of {@code offer_salary_limits}. */
@Getter
@Setter
@NoArgsConstructor
public class SalaryLimitRecord {

    private String currency;
    private BigDecimal maxSalary;
}
