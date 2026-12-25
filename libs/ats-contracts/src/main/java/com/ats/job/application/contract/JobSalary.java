package com.ats.job.application.contract;

import java.math.BigDecimal;

/** Salary range of a job; {@code min} and {@code max} may be missing, {@code currency} never is. */
public record JobSalary(BigDecimal min, BigDecimal max, String currency) {
}
