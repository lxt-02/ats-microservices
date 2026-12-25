package com.ats.sla.domain.valueobject;

import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.enums.SlaRole;

import java.time.Instant;

public record SlaAlert(Long id, Long clockId, AlertLevel level, SlaRole recipientRole, Long recipientUserId,
                       Instant raisedAt) {
}
