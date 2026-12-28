package com.ats.user.application.contract;

import com.ats.user.application.response.UserResponse;

import java.util.List;
import java.util.Optional;

/**
 * What the Auth module may do with user accounts. Deleted users are never returned.
 * {@code provider} is an auth provider name such as {@code "GOOGLE"}.
 */
public interface UserAccountContract {

    /** Status name of an account that may sign in. */
    String ACTIVE_STATUS = "ACTIVE";

    Optional<UserResponse> findById(Long userId);

    /** Accounts that may sign in and have this role, e.g. to tell every admin. */
    List<UserResponse> findActiveByRole(String role);

    Optional<UserResponse> findByEmail(String email);

    Optional<UserResponse> findByExternalIdentity(String provider, String subject);

    /** Self-registration of a candidate after an external provider has verified the email. */
    UserResponse registerExternalCandidate(String fullName, String email, String provider, String subject,
                                           String actor);

    /**
     * Links an external identity to an existing account (e.g. a recruiter pre-provisioned by an admin).
     *
     * @throws com.ats.shared.exception.ConflictException when the account already uses another sign-in method
     */
    UserResponse linkExternalIdentity(Long userId, String provider, String subject, String actor);

    /**
     * UC-01.7: self-registration of a candidate with a password (hashed by the caller). The email is not verified.
     *
     * @throws com.ats.shared.exception.ConflictException when the email is already used
     */
    UserResponse registerLocalCandidate(String fullName, String email, String passwordHash);

    /** The password hash of the account with this email, if it has one (UC-01.9). */
    Optional<LocalCredentials> findLocalCredentials(String email);

    void changePassword(Long userId, String passwordHash, String actor);

    void markEmailVerified(Long userId, String actor);

    /** Sign-in data of an account with a password; never leaves the Auth module. */
    record LocalCredentials(Long userId, String passwordHash) {
    }
}
