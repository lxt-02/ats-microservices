package com.ats.interview.domain.aggregate;

import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.InterviewStatus;
import com.ats.interview.domain.exception.InterviewRuleViolation;

import java.time.Duration;
import java.time.Instant;

/**
 * BRULE-22: lets a candidate book one interview of a round within 7 days, and move it once, up to 24 hours before the
 * start. After the booking the invitation lasts until the interview starts.
 */
public class BookingInvitation {

    /** A candidate cannot book a time that starts earlier than this. */
    public static final Duration BOOK_AHEAD = Duration.ofHours(4);
    private static final Duration VALIDITY = Duration.ofDays(7);
    private static final Duration RESCHEDULE_AHEAD = Duration.ofHours(24);

    private final Long id;
    private final Long applicationId;
    private final Long jobId;
    private final InterviewRound round;
    private final Instant expiresAt;
    private Long interviewId;
    private boolean rescheduleUsed;
    private boolean revoked;
    private Instant unsuitableAt;
    private final Instant createdAt;
    private final String createdBy;

    public BookingInvitation(Long id, Long applicationId, Long jobId, InterviewRound round, Instant expiresAt,
                             Long interviewId, boolean rescheduleUsed, boolean revoked, Instant unsuitableAt,
                             Instant createdAt, String createdBy) {
        this.id = id;
        this.applicationId = applicationId;
        this.jobId = jobId;
        this.round = round;
        this.expiresAt = expiresAt;
        this.interviewId = interviewId;
        this.rescheduleUsed = rescheduleUsed;
        this.revoked = revoked;
        this.unsuitableAt = unsuitableAt;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }

    public static BookingInvitation invite(Long applicationId, Long jobId, InterviewRound round, String actor,
                                           Instant now) {
        return new BookingInvitation(null, applicationId, jobId, round, now.plus(VALIDITY), null, false, false, null,
                now, actor);
    }

    /** Replaced by a newer invitation. */
    public void revoke() {
        revoked = true;
    }

    public boolean isBooked() {
        return interviewId != null;
    }

    public boolean canBook(Instant now) {
        return !revoked && !isBooked() && now.isBefore(expiresAt);
    }

    /** The booked interview can still be seen with the link: it is planned and has not started. */
    public boolean covers(Interview interview, Instant now) {
        return !revoked && interview.getStatus() == InterviewStatus.SCHEDULED
                && now.isBefore(interview.getScheduledAt());
    }

    public boolean canReschedule(Interview interview, Instant now) {
        return covers(interview, now) && !rescheduleUsed
                && !now.isAfter(interview.getScheduledAt().minus(RESCHEDULE_AHEAD));
    }

    public void book(Long bookedInterviewId, Instant now) {
        if (!canBook(now)) {
            throw InterviewRuleViolation.invitationUnavailable();
        }
        interviewId = bookedInterviewId;
        unsuitableAt = null;
    }

    public void useReschedule(Interview interview, Instant now) {
        if (!canReschedule(interview, now)) {
            throw InterviewRuleViolation.rescheduleNotAllowed();
        }
        rescheduleUsed = true;
        unsuitableAt = null;
    }

    /** Returns false when it was already reported, so the recruiter is told once. */
    public boolean reportUnsuitable(Instant now) {
        if (unsuitableAt != null) {
            return false;
        }
        unsuitableAt = now;
        return true;
    }

    public Long getId() { return id; }
    public Long getApplicationId() { return applicationId; }
    public Long getJobId() { return jobId; }
    public InterviewRound getRound() { return round; }
    public Instant getExpiresAt() { return expiresAt; }
    public Long getInterviewId() { return interviewId; }
    public boolean isRescheduleUsed() { return rescheduleUsed; }
    public boolean isRevoked() { return revoked; }
    public Instant getUnsuitableAt() { return unsuitableAt; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCreatedBy() { return createdBy; }
}
