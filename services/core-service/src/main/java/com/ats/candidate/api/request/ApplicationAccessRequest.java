package com.ats.candidate.api.request;

import com.ats.shared.security.CurrentUser;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

/** The user another service acts for. {@code manage}: may the user change the application, not only see it. */
public record ApplicationAccessRequest(@NotNull Long userId, @NotNull Set<String> roles, boolean manage) {

    public CurrentUser user() {
        return new CurrentUser(userId, roles);
    }
}
