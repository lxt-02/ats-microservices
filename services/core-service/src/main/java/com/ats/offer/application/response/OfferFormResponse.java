package com.ats.offer.application.response;

import java.util.Arrays;
import java.util.List;

/** What a new offer starts with. */
public record OfferFormResponse(Long applicationId, String candidateName, String jobTitle, OfferResponse.Team team,
                                String currency, int validityDays, OfferResponse.SalaryRange jobSalary,
                                List<String> currencies) {

    public static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
