package com.ats.interview.application.response;

import java.time.Instant;

/** {@code note} is "interviewer is busy" when the time is taken; {@code selected} is the default of the checkbox. */
public record SlotPreviewResponse(Instant startsAt, Instant endsAt, boolean available, boolean selected,
                                  String note) {
}
