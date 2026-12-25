package com.ats.sla.infrastructure.persistence.record;

import com.ats.shared.persistence.BaseRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of {@code sla_clocks}. */
@Getter
@Setter
@NoArgsConstructor
public class StageClockRecord extends BaseRecord {

    private Long applicationId;
    private Long jobId;
    private String stage;
    private int limitHours;
    private String escalationContact;
    private Instant enteredAt;
    private Instant startsAt;
    private Instant warnAt;
    private Instant dueAt;
    private Instant escalateAt;
    private Instant stoppedAt;
}
