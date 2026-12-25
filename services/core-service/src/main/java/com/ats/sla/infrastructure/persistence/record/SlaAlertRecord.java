package com.ats.sla.infrastructure.persistence.record;

import com.ats.shared.persistence.BaseRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code sla_alerts}. */
@Getter
@Setter
@NoArgsConstructor
public class SlaAlertRecord extends BaseRecord {

    private Long clockId;
    private String alertLevel;
    private String recipientRole;
    private Long recipientUserId;
    private Instant raisedAt;
}
