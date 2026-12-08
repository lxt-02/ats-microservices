package com.ats.interview.api.request;

import jakarta.validation.constraints.Size;

public record CancelInterviewRequest(@Size(max = 500) String reason) {
}
