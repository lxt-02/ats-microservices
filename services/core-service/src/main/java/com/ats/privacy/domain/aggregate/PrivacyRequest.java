package com.ats.privacy.domain.aggregate;

import com.ats.privacy.domain.enums.ErasureService;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.enums.RequestType;
import com.ats.privacy.domain.exception.PrivacyRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A request about the data of one person, who can have several profiles. An erasure stays in progress until every
 * service has confirmed it. The email address is dropped as soon as it is no longer needed for the last email.
 */
public class PrivacyRequest {

    private static final int MAX_REASON = 1000;

    private final Long id;
    private final RequestType type;
    private RequestStatus status;
    private String email;
    private final List<Long> candidateIds;
    /** Confirmation time per service; null while it is missing. Empty for requests that erase nothing. */
    private final Map<ErasureService, Instant> steps = new EnumMap<>(ErasureService.class);
    private final Instant createdAt;
    private final Instant dueAt;
    private Instant finishedAt;
    private String finishedBy;
    private String refusalReason;
    private Instant alertedAt;

    private PrivacyRequest(Long id, RequestType type, RequestStatus status, String email, List<Long> candidateIds,
                           Map<ErasureService, Instant> steps, Instant createdAt, Instant dueAt, Instant finishedAt,
                           String finishedBy, String refusalReason, Instant alertedAt) {
        this.id = id;
        this.type = type;
        this.status = status;
        this.email = email;
        this.candidateIds = List.copyOf(candidateIds);
        this.steps.putAll(steps);
        this.createdAt = createdAt;
        this.dueAt = dueAt;
        this.finishedAt = finishedAt;
        this.finishedBy = finishedBy;
        this.refusalReason = refusalReason;
        this.alertedAt = alertedAt;
    }

    public static PrivacyRequest erase(RequestType type, String email, List<Long> candidateIds, Instant now,
                                       int dueDays) {
        PrivacyRequest request = new PrivacyRequest(null, type, RequestStatus.IN_PROGRESS, email, candidateIds,
                Map.of(), now, now.plus(Duration.ofDays(dueDays)), null, null, null, null);
        for (ErasureService service : ErasureService.values()) {
            request.steps.put(service, null);
        }
        return request;
    }

    /** UC-01.14, 5a. */
    public static PrivacyRequest routeToAdmin(String email, List<Long> candidateIds, Instant now, int dueDays) {
        return new PrivacyRequest(null, RequestType.ERASURE, RequestStatus.WAITING_FOR_ADMIN, email, candidateIds,
                Map.of(), now, now.plus(Duration.ofDays(dueDays)), null, null, null, null);
    }

    /** An export or a withdrawal, which is done at once. */
    public static PrivacyRequest done(RequestType type, List<Long> candidateIds, String actor, Instant now) {
        return new PrivacyRequest(null, type, RequestStatus.COMPLETED, null, candidateIds, Map.of(), now, now, now,
                actor, null, null);
    }

    public static PrivacyRequest restore(Long id, RequestType type, RequestStatus status, String email,
                                         List<Long> candidateIds, Map<ErasureService, Instant> steps,
                                         Instant createdAt, Instant dueAt, Instant finishedAt, String finishedBy,
                                         String refusalReason, Instant alertedAt) {
        return new PrivacyRequest(id, type, status, email, candidateIds, steps, createdAt, dueAt, finishedAt,
                finishedBy, refusalReason, alertedAt);
    }

    /** Returns true when this was the last missing confirmation. Confirming twice changes nothing. */
    public boolean confirm(ErasureService service, String actor, Instant now) {
        if (status != RequestStatus.IN_PROGRESS || steps.get(service) != null) {
            return false;
        }
        steps.put(service, now);
        if (!pendingServices().isEmpty()) {
            return false;
        }
        finish(RequestStatus.COMPLETED, actor, now);
        if (type == RequestType.RETENTION) {
            email = null;
        }
        return true;
    }

    public List<ErasureService> pendingServices() {
        return steps.entrySet().stream().filter(step -> step.getValue() == null).map(Map.Entry::getKey).toList();
    }

    public void ensureInProgress(String action) {
        require(action, RequestStatus.IN_PROGRESS);
    }

    /** The admin has handled it outside the ATS. The candidate gets no email saying that the data was removed. */
    public void close(String actor, Instant now) {
        require("close", RequestStatus.WAITING_FOR_ADMIN);
        finish(RequestStatus.CLOSED, actor, now);
        email = null;
    }

    public void refuse(String reason, String actor, Instant now) {
        require("refuse", RequestStatus.WAITING_FOR_ADMIN);
        if (reason == null || reason.isBlank() || reason.length() > MAX_REASON) {
            throw PrivacyRuleViolation.invalidField("reason",
                    "Enter a reason of at most 1,000 characters. It is sent to the candidate.");
        }
        refusalReason = reason.trim();
        finish(RequestStatus.REFUSED, actor, now);
    }

    /** SRS 3.11.2: the address is removed once the last email has been sent. */
    public void lastEmailSent() {
        if (finishedAt != null) {
            email = null;
        }
    }

    public void markAlerted(Instant now) {
        alertedAt = now;
    }

    private void finish(RequestStatus result, String actor, Instant now) {
        status = result;
        finishedAt = now;
        finishedBy = actor;
    }

    private void require(String action, RequestStatus expected) {
        if (status != expected) {
            throw PrivacyRuleViolation.actionNotAllowed(action, status);
        }
    }

    public Long getId() { return id; }
    public RequestType getType() { return type; }
    public RequestStatus getStatus() { return status; }
    public String getEmail() { return email; }
    public List<Long> getCandidateIds() { return candidateIds; }
    public Map<ErasureService, Instant> getSteps() { return Collections.unmodifiableMap(steps); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDueAt() { return dueAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public String getFinishedBy() { return finishedBy; }
    public String getRefusalReason() { return refusalReason; }
    public Instant getAlertedAt() { return alertedAt; }
}
