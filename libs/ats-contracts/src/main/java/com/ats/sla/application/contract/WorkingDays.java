package com.ats.sla.application.contract;

import java.time.LocalDate;

/** The working calendar an admin maintains (UC-04.8), for other modules. */
public interface WorkingDays {

    /** Not a weekend day and not a public holiday. */
    boolean isWorkingDay(LocalDate day);
}
