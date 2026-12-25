package com.ats.user.infrastructure.persistence.record;

import com.ats.shared.persistence.SoftDeletableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code users}. */
@Getter
@Setter
@NoArgsConstructor
public class UserRecord extends SoftDeletableRecord {

    private Long departmentId;
    private String fullName;
    private String email;
    private String passwordHash;
    private String phone;
    private String role;
    private String authProvider;
    private String externalSubjectId;
    private String status;
    private Instant emailVerifiedAt;
}
