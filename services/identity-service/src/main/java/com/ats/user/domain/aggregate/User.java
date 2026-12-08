package com.ats.user.domain.aggregate;

import com.ats.user.domain.enums.AuthProvider;
import com.ats.user.domain.enums.UserRole;
import com.ats.user.domain.enums.UserStatus;
import com.ats.user.domain.exception.UserRuleViolation;
import com.ats.user.domain.valueobject.Email;
import com.ats.user.domain.valueobject.PhoneNumber;
import com.ats.user.domain.valueobject.UserId;

import java.time.Instant;
import java.util.Objects;

/**
 * User aggregate. {@code departmentId} references the Organization module by id only.
 */
public class User {

    private final UserId id;
    private Long departmentId;
    private String fullName;
    private Email email;
    private String passwordHash;
    private PhoneNumber phoneNumber;
    private UserRole role;
    private AuthProvider authProvider;
    private String externalSubjectId;
    private UserStatus status;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    private boolean deleted;
    private Instant deletedAt;
    /** When the user proved they own the email address (null = not verified). */
    private Instant emailVerifiedAt;

    private User(UserId id, Long departmentId, String fullName, Email email, String passwordHash,
                 PhoneNumber phoneNumber, UserRole role, AuthProvider authProvider, String externalSubjectId,
                 UserStatus status, Instant createdAt, Instant updatedAt, String createdBy,
                 String updatedBy, boolean deleted, Instant deletedAt, Instant emailVerifiedAt) {
        this.id = id;
        this.departmentId = departmentId;
        this.fullName = requireText(fullName, "Full name is required");
        this.email = Objects.requireNonNull(email, "Email is required");
        this.phoneNumber = phoneNumber;
        this.role = Objects.requireNonNull(role, "User role is required");
        this.authProvider = Objects.requireNonNull(authProvider, "Auth provider is required");
        this.externalSubjectId = normalizeNullable(externalSubjectId);
        this.passwordHash = normalizeNullable(passwordHash);
        this.status = Objects.requireNonNull(status, "User status is required");
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.createdBy = normalizeNullable(createdBy);
        this.updatedBy = normalizeNullable(updatedBy);
        this.deleted = deleted;
        this.deletedAt = deletedAt;
        this.emailVerifiedAt = emailVerifiedAt;
        validateAuthenticationIdentity();
    }

    public static User create(String fullName, Email email, String passwordHash, PhoneNumber phoneNumber,
                              UserRole role, Long departmentId, String createdBy) {
        Instant now = Instant.now();
        return new User(null, departmentId, fullName, email, passwordHash, phoneNumber, role, AuthProvider.LOCAL, null,
                UserStatus.ACTIVE, now, now, createdBy, createdBy, false, null, now);
    }

    public static User createExternal(String fullName, Email email, PhoneNumber phoneNumber, UserRole role,
                                      Long departmentId, AuthProvider authProvider,
                                      String externalSubjectId, String createdBy) {
        Instant now = Instant.now();
        return new User(null, departmentId, fullName, email, null, phoneNumber, role, authProvider,
                externalSubjectId, UserStatus.ACTIVE, now, now, createdBy, createdBy, false, null, now);
    }

    /**
     * UC-01.7 Register Account: a candidate signs up with email and password (already hashed). The email is not
     * verified until the candidate opens the verification link.
     */
    public static User registerCandidate(String fullName, Email email, String passwordHash) {
        Instant now = Instant.now();
        return new User(null, null, fullName, email, requireText(passwordHash, "Password is required"),
                PhoneNumber.of(null), UserRole.CANDIDATE, AuthProvider.LOCAL, null, UserStatus.ACTIVE, now, now,
                "self-registration", "self-registration", false, null, null);
    }

    public static User restore(UserId id, Long departmentId, String fullName, Email email,
                               String passwordHash, PhoneNumber phoneNumber, UserRole role,
                               AuthProvider authProvider, String externalSubjectId, UserStatus status, Instant createdAt,
                               Instant updatedAt, String createdBy, String updatedBy,
                               boolean deleted, Instant deletedAt, Instant emailVerifiedAt) {
        return new User(id, departmentId, fullName, email, passwordHash, phoneNumber, role, authProvider, externalSubjectId,
                status, createdAt, updatedAt, createdBy, updatedBy, deleted, deletedAt, emailVerifiedAt);
    }

    public void changeProfile(String fullName, PhoneNumber phoneNumber, Long departmentId, String updatedBy) {
        ensureNotDeleted();
        this.fullName = requireText(fullName, "Full name is required");
        this.phoneNumber = phoneNumber;
        this.departmentId = departmentId;
        markUpdated(updatedBy);
    }

    public void changeRole(UserRole role, String updatedBy) {
        ensureNotDeleted();
        this.role = Objects.requireNonNull(role, "User role is required");
        markUpdated(updatedBy);
    }

    public void linkExternalIdentity(AuthProvider authProvider, String externalSubjectId, String updatedBy) {
        ensureNotDeleted();
        this.authProvider = Objects.requireNonNull(authProvider, "Auth provider is required");
        this.externalSubjectId = normalizeNullable(externalSubjectId);
        validateAuthenticationIdentity();
        // The identity provider has verified the email address
        if (emailVerifiedAt == null) {
            emailVerifiedAt = Instant.now();
        }
        markUpdated(updatedBy);
    }

    /** Password set or reset by the user (hash computed by the Auth module). */
    public void changePassword(String newPasswordHash, String updatedBy) {
        ensureNotDeleted();
        this.passwordHash = requireText(newPasswordHash, "Password is required");
        markUpdated(updatedBy);
    }

    public void verifyEmail(String updatedBy) {
        ensureNotDeleted();
        if (emailVerifiedAt == null) {
            emailVerifiedAt = Instant.now();
            markUpdated(updatedBy);
        }
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    /**
     * A pre-provisioned account (e.g. a recruiter invited by an admin, without password)
     * or an account of the same provider that has no subject yet can be linked to an external identity.
     */
    public boolean canLinkExternalIdentity(AuthProvider provider) {
        if (deleted || provider == null || provider == AuthProvider.LOCAL) {
            return false;
        }
        if (authProvider == provider) {
            return externalSubjectId == null;
        }
        return authProvider == AuthProvider.LOCAL && passwordHash == null;
    }

    public boolean isActive() {
        return !deleted && status == UserStatus.ACTIVE;
    }

    public void activate(String updatedBy) {
        ensureNotDeleted();
        this.status = UserStatus.ACTIVE;
        markUpdated(updatedBy);
    }

    public void deactivate(String updatedBy) {
        ensureNotDeleted();
        this.status = UserStatus.INACTIVE;
        markUpdated(updatedBy);
    }

    public void lock(String updatedBy) {
        ensureNotDeleted();
        this.status = UserStatus.LOCKED;
        markUpdated(updatedBy);
    }

    public void markDeleted(String updatedBy) {
        if (deleted) {
            return;
        }
        this.deleted = true;
        this.deletedAt = Instant.now();
        markUpdated(updatedBy);
    }

    private void ensureNotDeleted() {
        if (deleted) {
            throw UserRuleViolation.deletedUserCannotBeChanged();
        }
    }

    private void validateAuthenticationIdentity() {
        if (authProvider == AuthProvider.LOCAL) {
            return;
        }

        if (externalSubjectId == null) {
            throw UserRuleViolation.externalSubjectRequired();
        }
    }

    private void markUpdated(String updatedBy) {
        this.updatedAt = Instant.now();
        this.updatedBy = normalizeNullable(updatedBy);
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String normalizeNullable(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public UserId getId() {
        return id;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public String getFullName() {
        return fullName;
    }

    public Email getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public PhoneNumber getPhoneNumber() {
        return phoneNumber;
    }

    public UserRole getRole() {
        return role;
    }

    public AuthProvider getAuthProvider() {
        return authProvider;
    }

    public String getExternalSubjectId() {
        return externalSubjectId;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }
}
