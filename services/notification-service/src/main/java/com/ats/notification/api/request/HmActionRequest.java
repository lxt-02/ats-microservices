package com.ats.notification.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record HmActionRequest(
        @NotNull(message = "Decision is required") Decision decision,
        @Size(max = 2000) String comment
) {

    public enum Decision {
        APPROVE,
        REJECT
    }
}
