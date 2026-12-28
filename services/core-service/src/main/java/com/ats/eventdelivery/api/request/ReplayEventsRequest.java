package com.ats.eventdelivery.api.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReplayEventsRequest(
        @NotEmpty(message = "Choose at least one event")
        @Size(max = 200, message = "Choose at most 200 events")
        List<@NotNull Long> ids
) {
}
