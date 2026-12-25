package com.ats.sla.infrastructure.persistence.record;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Row of {@code sla_holidays}. */
@Getter
@Setter
@NoArgsConstructor
public class HolidayRecord {

    private LocalDate holiday;
    private String holidayName;
}
