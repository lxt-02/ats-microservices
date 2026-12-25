package com.ats.offer.domain.aggregate;

import com.ats.offer.domain.enums.ApproverRole;

import java.time.Instant;

/**
 * One approval step. The steps are fixed at submission (BRULE-17); an offer that is submitted again after a rejection
 * gets new steps, and the old ones are kept.
 */
public class OfferApproval {

    private final Long id;
    private final int submission;
    private final int level;
    private final ApproverRole role;
    private final Long approverUserId;
    private final String approverName;
    private final String approverEmail;
    private final String reason;
    private Instant requestedAt;
    private Instant remindedAt;
    private Boolean approved;
    private String comment;
    private Instant decidedAt;

    public OfferApproval(Long id, int submission, int level, ApproverRole role, Long approverUserId,
                         String approverName, String approverEmail, String reason, Instant requestedAt,
                         Instant remindedAt, Boolean approved, String comment, Instant decidedAt) {
        this.id = id;
        this.submission = submission;
        this.level = level;
        this.role = role;
        this.approverUserId = approverUserId;
        this.approverName = approverName;
        this.approverEmail = approverEmail;
        this.reason = reason;
        this.requestedAt = requestedAt;
        this.remindedAt = remindedAt;
        this.approved = approved;
        this.comment = comment;
        this.decidedAt = decidedAt;
    }

    void request(Instant now) {
        requestedAt = now;
    }

    void decide(boolean approve, String decisionComment, Instant now) {
        approved = approve;
        comment = decisionComment;
        decidedAt = now;
    }

    void markReminded(Instant now) {
        remindedAt = now;
    }

    public boolean isDecided() { return approved != null; }
    public Long getId() { return id; }
    public int getSubmission() { return submission; }
    public int getLevel() { return level; }
    public ApproverRole getRole() { return role; }
    public Long getApproverUserId() { return approverUserId; }
    public String getApproverName() { return approverName; }
    public String getApproverEmail() { return approverEmail; }
    public String getReason() { return reason; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getRemindedAt() { return remindedAt; }
    public Boolean getApproved() { return approved; }
    public String getComment() { return comment; }
    public Instant getDecidedAt() { return decidedAt; }
}
