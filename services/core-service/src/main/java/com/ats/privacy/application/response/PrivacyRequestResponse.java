package com.ats.privacy.application.response;

import com.ats.privacy.domain.aggregate.PrivacyRequest;
import com.ats.privacy.domain.enums.ErasureService;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.enums.RequestType;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** {@code services}: DONE or PENDING per service. {@code email} is null once it is no longer needed. */
public record PrivacyRequestResponse(Long id, RequestType type, RequestStatus status, String email,
                                     List<Long> candidateIds, Map<ErasureService, String> services,
                                     Instant createdAt, Instant dueAt, Instant finishedAt, String refusalReason) {

    public static PrivacyRequestResponse of(PrivacyRequest request) {
        Map<ErasureService, String> services = new LinkedHashMap<>();
        request.getSteps().forEach((service, confirmed) ->
                services.put(service, confirmed == null ? "PENDING" : "DONE"));
        return new PrivacyRequestResponse(request.getId(), request.getType(), request.getStatus(),
                request.getEmail(), request.getCandidateIds(), services, request.getCreatedAt(), request.getDueAt(),
                request.getFinishedAt(), request.getRefusalReason());
    }
}
