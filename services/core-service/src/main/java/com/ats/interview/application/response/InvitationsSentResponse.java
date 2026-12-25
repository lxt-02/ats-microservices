package com.ats.interview.application.response;

import java.util.List;

/** {@code warning} is set when there are fewer open slots than invited candidates (MSG-SLOT-003). */
public record InvitationsSentResponse(List<BookingInvitationResponse> invitations, int openSlots, String warning) {
}
