package com.ats.offer.infrastructure.persistence.record;

import com.ats.shared.persistence.BaseRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code offer_approvals}. */
@Getter
@Setter
@NoArgsConstructor
public class OfferApprovalRecord extends BaseRecord {

    private Long offerId;
    private int submission;
    private int approvalLevel;
    private String approverRole;
    private Long approverUserId;
    private String approverName;
    private String approverEmail;
    private String reason;
    private Instant requestedAt;
    private Instant remindedAt;
    private Boolean approved;
    private String decisionComment;
    private Instant decidedAt;
}
