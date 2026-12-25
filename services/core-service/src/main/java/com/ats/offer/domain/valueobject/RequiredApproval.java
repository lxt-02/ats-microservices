package com.ats.offer.domain.valueobject;

import com.ats.offer.domain.enums.ApproverRole;

/** One approval level and why it is needed. */
public record RequiredApproval(int level, ApproverRole role, String reason) {
}
