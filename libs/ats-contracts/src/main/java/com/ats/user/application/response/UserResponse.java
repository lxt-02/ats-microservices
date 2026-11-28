package com.ats.user.application.response;


import java.time.Instant;

/** Enum values are exposed as their names so other modules do not depend on this module's domain. */
public record UserResponse(
        Long id,
        Long departmentId,
        String fullName,
        String email,
        String phone,
        String role,
        String authProvider,
        String externalSubjectId,
        String status,
        Instant createdAt,
        Instant updatedAt,
        String createdBy,
        String updatedBy,
        boolean emailVerified
) {
}
