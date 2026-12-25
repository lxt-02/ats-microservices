package com.ats.interview.infrastructure.persistence.record;

import com.ats.shared.persistence.BaseRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code booking_invitations}. */
@Getter
@Setter
@NoArgsConstructor
public class BookingInvitationRecord extends BaseRecord {

    private Long applicationId;
    private Long jobId;
    private String interviewRound;
    private Instant expiresAt;
    private Long interviewId;
    private boolean rescheduleUsed;
    private boolean revoked;
    private Instant unsuitableAt;
    private Instant createdAt;
    private String createdBy;
}
