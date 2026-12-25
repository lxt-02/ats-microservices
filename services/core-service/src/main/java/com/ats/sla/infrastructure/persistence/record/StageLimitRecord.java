package com.ats.sla.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of {@code sla_stage_limits}. */
@Getter
@Setter
@NoArgsConstructor
public class StageLimitRecord {

    private String stage;
    private int limitHours;
    private boolean enabled;
    private String escalationContact;
}
