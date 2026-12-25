package com.ats.offer.application.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** What the candidate sees. {@code answer} is ACCEPTED or DECLINED once given. */
public record PublicOfferResponse(String candidateName, String jobTitle, String team, BigDecimal baseSalary,
                                  String currency, LocalDate startDate, Instant expiresAt, String notes,
                                  String answer) {
}
