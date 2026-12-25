package com.ats.sla.application.response;

import com.ats.sla.domain.enums.AlertLevel;

import java.time.Instant;

/** An alert shown in the portal, with the text of MSG-SLA-001. */
public record SlaAlertResponse(Long id, Long applicationId, AlertLevel level, String message, Instant raisedAt) {
}
