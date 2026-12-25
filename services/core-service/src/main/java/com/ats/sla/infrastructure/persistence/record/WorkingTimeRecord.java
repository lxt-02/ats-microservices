package com.ats.sla.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Row of {@code sla_working_time}. */
@Getter
@Setter
@NoArgsConstructor
public class WorkingTimeRecord {

    private String workingDays;
    private String workingHours;
}
