package com.ats.user.application.service;

import com.ats.user.application.response.UserResponse;
import com.ats.user.domain.aggregate.User;

/** Builds the published {@link UserResponse} (ats-contracts) from the User aggregate. */
public final class UserResponses {

    private UserResponses() {
    }

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId() == null ? null : user.getId().value(),
                user.getDepartmentId(),
                user.getFullName(),
                user.getEmail().value(),
                user.getPhoneNumber() == null ? null : user.getPhoneNumber().value(),
                user.getRole().name(),
                user.getAuthProvider().name(),
                user.getExternalSubjectId(),
                user.getStatus().name(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                user.getCreatedBy(),
                user.getUpdatedBy(),
                user.isEmailVerified()
        );
    }
}
