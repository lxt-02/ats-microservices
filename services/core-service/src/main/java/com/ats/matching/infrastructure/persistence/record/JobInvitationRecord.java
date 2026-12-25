package com.ats.matching.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code job_invitations}. */
@Getter
@Setter
@NoArgsConstructor
public class JobInvitationRecord {

    private Long id;
    private Long jobId;
    private Long candidateId;
    private String invitedBy;
    private Instant invitedAt;
}
