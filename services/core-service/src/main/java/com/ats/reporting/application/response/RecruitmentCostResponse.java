package com.ats.reporting.application.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecruitmentCostResponse(Long id, LocalDate date, BigDecimal amount, String source, Long jobId,
                                      String jobTitle, String description) {
}
