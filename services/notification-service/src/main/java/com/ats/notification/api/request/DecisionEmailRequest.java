package com.ats.notification.api.request;

import com.ats.notification.application.command.DecisionEmailCommand;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record DecisionEmailRequest(
        @NotEmpty(message = "Choose at least one candidate") @Size(max = 200) List<Long> applicationIds,
        @NotNull(message = "Decision is required") Decision decision,
        @Size(max = 2000) String message
) {

    public enum Decision {
        REJECTION,
        PROGRESSION
    }

    public DecisionEmailCommand toCommand() {
        return new DecisionEmailCommand(applicationIds, decision.name(), message);
    }
}
