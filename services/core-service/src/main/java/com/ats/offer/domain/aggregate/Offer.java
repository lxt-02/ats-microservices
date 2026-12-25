package com.ats.offer.domain.aggregate;

import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.valueobject.OfferTerms;
import com.ats.offer.domain.valueobject.OfferTransition;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One version of a job offer (SRS 1.8). The terms can only change while it is a draft; later a change is a new
 * version that is approved again (BRULE-16). Every status change is recorded as an {@link OfferTransition}.
 */
public class Offer {

    private static final int MAX_TEXT = 2000;
    private static final LocalTime LAST_MOMENT = LocalTime.of(23, 59, 59);

    private final Long id;
    private final Long applicationId;
    private final Long jobId;
    private final int versionNo;
    private OfferTerms terms;
    private OfferStatus status;
    private int submission;
    private final List<OfferApproval> approvals;
    private Instant sentAt;
    private Instant expiresAt;
    private Instant closedAt;
    private String closeReason;
    private final Instant createdAt;
    private final String createdBy;
    private Instant updatedAt;
    private String updatedBy;
    /** Version of the row this copy was read from (optimistic locking). */
    private final int version;
    private final List<OfferTransition> newTransitions = new ArrayList<>();

    private Offer(Long id, Long applicationId, Long jobId, int versionNo, OfferTerms terms, OfferStatus status,
                  int submission, List<OfferApproval> approvals, Instant sentAt, Instant expiresAt, Instant closedAt,
                  String closeReason, Instant createdAt, String createdBy, Instant updatedAt, String updatedBy,
                  int version) {
        this.id = id;
        this.applicationId = Objects.requireNonNull(applicationId);
        this.jobId = Objects.requireNonNull(jobId);
        this.versionNo = versionNo;
        this.terms = Objects.requireNonNull(terms);
        this.status = Objects.requireNonNull(status);
        this.submission = submission;
        this.approvals = new ArrayList<>(approvals);
        this.sentAt = sentAt;
        this.expiresAt = expiresAt;
        this.closedAt = closedAt;
        this.closeReason = closeReason;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.updatedAt = updatedAt;
        this.updatedBy = updatedBy;
        this.version = version;
    }

    public static Offer draft(Long applicationId, Long jobId, int versionNo, OfferTerms terms, String actor,
                              Instant now) {
        Offer offer = new Offer(null, applicationId, jobId, versionNo, terms, OfferStatus.DRAFT, 0, List.of(), null,
                null, null, null, now, actor, now, actor, 0);
        offer.newTransitions.add(new OfferTransition(null, OfferStatus.DRAFT, null, actor, now));
        return offer;
    }

    public static Offer restore(Long id, Long applicationId, Long jobId, int versionNo, OfferTerms terms,
                                OfferStatus status, int submission, List<OfferApproval> approvals, Instant sentAt,
                                Instant expiresAt, Instant closedAt, String closeReason, Instant createdAt,
                                String createdBy, Instant updatedAt, String updatedBy, int version) {
        return new Offer(id, applicationId, jobId, versionNo, terms, status, submission, approvals, sentAt, expiresAt,
                closedAt, closeReason, createdAt, createdBy, updatedAt, updatedBy, version);
    }

    public void edit(OfferTerms newTerms, String actor, Instant now) {
        require("edit", OfferStatus.DRAFT);
        terms = newTerms;
        touch(actor, now);
    }

    /** Checked before the approvers are looked up, so the recruiter first sees what is missing in the form. */
    public void ensureReadyToSubmit(LocalDate today) {
        require("submit", OfferStatus.DRAFT);
        if (!terms.missingFields().isEmpty()) {
            throw OfferRuleViolation.missingFields(terms.missingFields());
        }
        ensureStartsAfterValidity(today);
    }

    /** {@code steps}: the approvers of this submission in order; the first one is asked now. */
    public void submit(List<OfferApproval> steps, LocalDate today, String actor, Instant now) {
        ensureReadyToSubmit(today);
        submission++;
        approvals.addAll(steps);
        currentApproval(true).orElseThrow().request(now);
        change(OfferStatus.PENDING_APPROVAL, null, actor, now);
    }

    /** The step whose turn it is, while the offer waits for approval. */
    public Optional<OfferApproval> currentApproval() {
        return currentApproval(status == OfferStatus.PENDING_APPROVAL);
    }

    private Optional<OfferApproval> currentApproval(boolean waiting) {
        return !waiting ? Optional.empty() : approvals.stream()
                .filter(step -> step.getSubmission() == submission && !step.isDecided())
                .min(Comparator.comparingInt(OfferApproval::getLevel));
    }

    /** BRULE-17: levels decide in order. A rejection needs a reason and brings the offer back to the draft. */
    public void decide(boolean approve, String comment, String actor, Instant now) {
        require(approve ? "approve" : "reject", OfferStatus.PENDING_APPROVAL);
        String clean = clean(comment);
        if (!approve && clean == null) {
            throw OfferRuleViolation.reasonRequired();
        }
        currentApproval().orElseThrow().decide(approve, clean, now);
        Optional<OfferApproval> next = currentApproval();
        if (!approve) {
            change(OfferStatus.DRAFT, clean, actor, now);
        } else if (next.isPresent()) {
            next.get().request(now);
            touch(actor, now);
        } else {
            change(OfferStatus.APPROVED, clean, actor, now);
        }
    }

    public void markReminded(Instant now) {
        currentApproval().ifPresent(step -> step.markReminded(now));
    }

    /** BRULE-19: valid until 23:59:59 of the last day. */
    public void send(ZoneId zone, String actor, Instant now) {
        require("send", OfferStatus.APPROVED);
        LocalDate today = LocalDate.ofInstant(now, zone);
        ensureStartsAfterValidity(today);
        sentAt = now;
        expiresAt = terms.lastValidDay(today).atTime(LAST_MOMENT).atZone(zone).toInstant();
        change(OfferStatus.SENT, null, actor, now);
    }

    public boolean canBeAnswered(Instant now) {
        return status == OfferStatus.SENT && expiresAt.isAfter(now);
    }

    public void answer(boolean accepted, String note, String actor, Instant now) {
        if (!canBeAnswered(now)) {
            throw OfferRuleViolation.unavailable();
        }
        close(accepted ? OfferStatus.ACCEPTED : OfferStatus.DECLINED, note, actor, now);
    }

    /** Returns false when the offer was answered or withdrawn meanwhile, or is still valid. */
    public boolean expire(String actor, Instant now) {
        if (status != OfferStatus.SENT || expiresAt.isAfter(now)) {
            return false;
        }
        close(OfferStatus.EXPIRED, null, actor, now);
        return true;
    }

    /** Discard a draft, or take back an approved or sent offer. */
    public void withdraw(String reason, String actor, Instant now) {
        if (status == OfferStatus.PENDING_APPROVAL || !status.isOpen()) {
            throw OfferRuleViolation.actionNotAllowed("withdraw", status);
        }
        close(OfferStatus.WITHDRAWN, reason, actor, now);
    }

    /** The candidate declined before the offer was sent: whatever is open ends, also while it waits for approval. */
    public void closeUnsent(String reason, String actor, Instant now) {
        if (status.isOpen() && status != OfferStatus.SENT) {
            close(OfferStatus.WITHDRAWN, reason, actor, now);
        }
    }

    private void ensureStartsAfterValidity(LocalDate today) {
        if (!terms.startDate().isAfter(terms.lastValidDay(today))) {
            throw OfferRuleViolation.startDateTooEarly();
        }
    }

    private void require(String action, OfferStatus expected) {
        if (status != expected) {
            throw OfferRuleViolation.actionNotAllowed(action, status);
        }
    }

    private void close(OfferStatus outcome, String reason, String actor, Instant now) {
        closedAt = now;
        closeReason = clean(reason);
        change(outcome, closeReason, actor, now);
    }

    private void change(OfferStatus target, String note, String actor, Instant now) {
        newTransitions.add(new OfferTransition(status, target, note, actor, now));
        status = target;
        touch(actor, now);
    }

    private void touch(String actor, Instant now) {
        updatedAt = now;
        updatedBy = actor;
    }

    private static String clean(String value) {
        String clean = value == null || value.isBlank() ? null : value.trim();
        return clean == null ? null : clean.substring(0, Math.min(clean.length(), MAX_TEXT));
    }

    public List<OfferTransition> getNewTransitions() { return List.copyOf(newTransitions); }
    public Long getId() { return id; }
    public Long getApplicationId() { return applicationId; }
    public Long getJobId() { return jobId; }
    public int getVersionNo() { return versionNo; }
    public OfferTerms getTerms() { return terms; }
    public OfferStatus getStatus() { return status; }
    public int getSubmission() { return submission; }
    public List<OfferApproval> getApprovals() { return List.copyOf(approvals); }
    public Instant getSentAt() { return sentAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getClosedAt() { return closedAt; }
    public String getCloseReason() { return closeReason; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCreatedBy() { return createdBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }
    public int getVersion() { return version; }
}
