package com.ats.sla.domain.valueobject;

import java.time.LocalTime;

/** A part of the working day without a break. */
public record WorkingPeriod(LocalTime start, LocalTime end) {
}
