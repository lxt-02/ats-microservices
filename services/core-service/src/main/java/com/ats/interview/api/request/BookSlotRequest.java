package com.ats.interview.api.request;

import jakarta.validation.constraints.NotNull;

public record BookSlotRequest(@NotNull(message = "Choose a time") Long slotId) {
}
